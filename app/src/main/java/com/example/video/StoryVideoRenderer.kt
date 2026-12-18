package com.example.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.StoryProject
import com.example.domain.StoryScene
import com.example.utils.ProjectMediaStorage
import com.example.utils.SecuritySanitizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class SceneTimelineSegment(
    val scene: StoryScene,
    val startTimeMs: Long,
    val durationMs: Long
) {
    val endTimeMs: Long get() = startTimeMs + durationMs
}

data class VideoRenderProgress(
    val fraction: Float,
    val messageMy: String
)

sealed interface VideoRenderResult {
    data class Success(
        val outputFile: File,
        val durationMs: Long,
        val fileSizeBytes: Long
    ) : VideoRenderResult

    data class Failure(
        val messageMy: String
    ) : VideoRenderResult
}

/**
 * 100% Free, on-device 9:16 (720x1280) H.264 + AAC MP4 Video Renderer built with
 * standard Android MediaCodec & MediaMuxer (no external paid binaries or APIs).
 */
class StoryVideoRenderer(private val context: Context) {

    companion object {
        const val VIDEO_WIDTH = 720
        const val VIDEO_HEIGHT = 1280
        const val VIDEO_FPS = 15
        const val VIDEO_BITRATE = 2_400_000
        const val AUDIO_SAMPLE_RATE = 44_100
        const val AUDIO_CHANNELS = 1
        const val AUDIO_BITRATE = 128_000
        private const val CODEC_TIMEOUT_US = 10_000L

        fun computeSceneTimeline(scenes: List<StoryScene>): List<SceneTimelineSegment> {
            var cursorMs = 0L
            return scenes.map { scene ->
                val rawDuration = if (scene.audioDurationMs > 0L) {
                    scene.audioDurationMs + 350L
                } else {
                    (scene.estimatedDurationSeconds.coerceIn(3, 20)) * 1000L
                }
                val safeDuration = rawDuration.coerceAtLeast(2_500L)
                val seg = SceneTimelineSegment(
                    scene = scene,
                    startTimeMs = cursorMs,
                    durationMs = safeDuration
                )
                cursorMs += safeDuration
                seg
            }
        }

        fun resamplePcmMono16(
            samples: ShortArray,
            sourceSampleRate: Int,
            sourceChannels: Int,
            targetSampleRate: Int = AUDIO_SAMPLE_RATE
        ): ShortArray {
            if (samples.isEmpty() || sourceSampleRate <= 0 || sourceChannels <= 0) {
                return ShortArray(0)
            }
            val monoFrameCount = samples.size / sourceChannels
            if (monoFrameCount <= 0) return ShortArray(0)

            val mono = if (sourceChannels == 1) {
                samples
            } else {
                ShortArray(monoFrameCount) { frameIdx ->
                    var sum = 0
                    val base = frameIdx * sourceChannels
                    for (ch in 0 until sourceChannels) {
                        sum += samples[base + ch].toInt()
                    }
                    (sum / sourceChannels).toShort()
                }
            }

            if (sourceSampleRate == targetSampleRate) {
                return mono
            }

            val targetCount = ((mono.size.toDouble() * targetSampleRate) / sourceSampleRate)
                .roundToInt()
                .coerceAtLeast(1)
            val ratio = (mono.size - 1).coerceAtLeast(0).toDouble() / (targetCount - 1).coerceAtLeast(1)
            return ShortArray(targetCount) { i ->
                val srcPos = i * ratio
                val idx0 = srcPos.toInt().coerceIn(0, mono.size - 1)
                val idx1 = (idx0 + 1).coerceIn(0, mono.size - 1)
                val frac = srcPos - idx0
                val interpolated = mono[idx0] * (1.0 - frac) + mono[idx1] * frac
                interpolated.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        fun alignPcmToDuration(
            monoSamples: ShortArray,
            durationMs: Long,
            sampleRate: Int = AUDIO_SAMPLE_RATE
        ): ShortArray {
            val targetSamples = ((durationMs * sampleRate) / 1000L).toInt().coerceAtLeast(1)
            val output = ShortArray(targetSamples)
            val copyCount = min(monoSamples.size, targetSamples)
            if (copyCount > 0) {
                System.arraycopy(monoSamples, 0, output, 0, copyCount)
            }
            return output
        }

        fun decodeWavToPcm16(wavFile: File): Pair<ShortArray, Pair<Int, Int>>? {
            if (!wavFile.exists() || wavFile.length() < 44L) return null
            val bytes = wavFile.readBytes()
            if (bytes.size < 44) return null
            val riff = String(bytes, 0, 4, Charsets.US_ASCII)
            val wave = String(bytes, 8, 4, Charsets.US_ASCII)
            if (riff != "RIFF" || wave != "WAVE") return null

            var offset = 12
            var channels = 1
            var sampleRate = 22050
            var bitsPerSample = 16
            var pcmDataStart = -1
            var pcmDataSize = 0

            while (offset + 8 <= bytes.size) {
                val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
                val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .int
                val dataOffset = offset + 8
                if (chunkSize < 0 || dataOffset + chunkSize > bytes.size) break
                when (chunkId) {
                    "fmt " -> if (chunkSize >= 16) {
                        val fmtBuf = ByteBuffer.wrap(bytes, dataOffset, 16).order(ByteOrder.LITTLE_ENDIAN)
                        val audioFormat = fmtBuf.short.toInt() and 0xFFFF
                        if (audioFormat != 1) return null
                        channels = fmtBuf.short.toInt() and 0xFFFF
                        sampleRate = fmtBuf.int
                        fmtBuf.int // byteRate
                        fmtBuf.short // blockAlign
                        bitsPerSample = fmtBuf.short.toInt() and 0xFFFF
                    }
                    "data" -> {
                        pcmDataStart = dataOffset
                        pcmDataSize = chunkSize
                        break
                    }
                }
                offset = dataOffset + chunkSize + (chunkSize and 1)
            }

            if (pcmDataStart < 0 || pcmDataSize <= 0 || bitsPerSample != 16) return null
            val sampleCount = pcmDataSize / 2
            val shorts = ShortArray(sampleCount)
            ByteBuffer.wrap(bytes, pcmDataStart, sampleCount * 2)
                .order(ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer()
                .get(shorts)
            return shorts to (sampleRate to channels)
        }
    }

    suspend fun renderProjectVideo(
        project: StoryProject,
        includeSubtitles: Boolean = true,
        onProgress: (VideoRenderProgress) -> Unit
    ): VideoRenderResult = withContext(Dispatchers.Default) {
        if (project.scenes.isEmpty()) {
            return@withContext VideoRenderResult.Failure("ဗီဒီယိုထုတ်လုပ်ရန် ဇာတ်ဝင်ခန်းများ မရှိသေးပါ။")
        }
        val missingImage = project.scenes.firstOrNull {
            it.imageFilePath.isNullOrBlank() || !File(it.imageFilePath).exists()
        }
        if (missingImage != null) {
            return@withContext VideoRenderResult.Failure(
                "အခန်း ${missingImage.sceneNumber} အတွက် ပုံဖိုင် မတွေ့ရှိပါ။ Image Gallery တွင် ပြန်လည်စစ်ဆေးပါ။"
            )
        }

        val targetFile = ProjectMediaStorage.createExportVideoFile(context, project.id)
        val tempFile = File(targetFile.parentFile, "rendering_${project.id}.mp4")
        if (tempFile.exists()) tempFile.delete()

        val timeline = computeSceneTimeline(project.scenes)
        val totalDurationMs = timeline.lastOrNull()?.endTimeMs ?: 0L
        if (totalDurationMs <= 0L) {
            return@withContext VideoRenderResult.Failure("ဗီဒီယို ကြာချိန် တွက်ချက်၍မရပါ။")
        }

        val burmeseTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_myanmar)
        }.getOrNull() ?: Typeface.DEFAULT

        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            onProgress(VideoRenderProgress(0.05f, "အသံနှင့် ပုံဒေတာများ ပြင်ဆင်နေပါသည်..."))

            // 1. Prepare synchronized 44.1kHz mono PCM track for all scenes
            val sceneAudioTracks = timeline.mapIndexed { idx, segment ->
                currentCoroutineContext().ensureActive()
                onProgress(
                    VideoRenderProgress(
                        fraction = 0.05f + 0.15f * (idx.toFloat() / timeline.size),
                        messageMy = "အခန်း ${segment.scene.sceneNumber} Voiceover အသံဖိုင် စီစဉ်နေသည်..."
                    )
                )
                val decoded = segment.scene.audioFilePath?.let { path ->
                    decodeAudioFileToMono44k(File(path))
                } ?: ShortArray(0)
                alignPcmToDuration(decoded, segment.durationMs)
            }

            // Concatenate all scene audio samples
            val totalPcmSamples = sceneAudioTracks.sumOf { it.size }
            val combinedPcm = ShortArray(totalPcmSamples)
            var writePos = 0
            sceneAudioTracks.forEach { chunk ->
                System.arraycopy(chunk, 0, combinedPcm, writePos, chunk.size)
                writePos += chunk.size
            }

            // 2. Initialize Muxer and Encoders
            val activeMuxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer

            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, VIDEO_WIDTH, VIDEO_HEIGHT).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, AUDIO_SAMPLE_RATE, AUDIO_CHANNELS).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }

            val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            val audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var videoEos = false
            var audioEos = false

            val videoBufferInfo = MediaCodec.BufferInfo()
            val audioBufferInfo = MediaCodec.BufferInfo()

            // Pre-encode state for Video frames
            val frameDurationUs = 1_000_000L / VIDEO_FPS
            val totalVideoFrames = max(1, ((totalDurationMs * VIDEO_FPS) / 1000L).toInt())
            var currentFrameIndex = 0
            var videoInputDone = false

            // Pre-encode state for Audio samples
            var pcmCursor = 0
            var audioInputDone = false
            val bytesPerAudioChunk = 2048 // 1024 mono 16-bit samples

            // Frame drawing buffers
            val frameBitmap = Bitmap.createBitmap(VIDEO_WIDTH, VIDEO_HEIGHT, Bitmap.Config.ARGB_8888)
            val frameCanvas = Canvas(frameBitmap)
            val argbPixels = IntArray(VIDEO_WIDTH * VIDEO_HEIGHT)

            var cachedSceneIdx = -1
            var cachedSceneBitmap: Bitmap? = null

            // Helper to start muxer once both encoders emit INFO_OUTPUT_FORMAT_CHANGED
            fun tryStartMuxer() {
                if (!muxerStarted && videoTrackIndex >= 0 && audioTrackIndex >= 0) {
                    activeMuxer.start()
                    muxerStarted = true
                }
            }

            try {
                while (!videoEos || !audioEos) {
                    currentCoroutineContext().ensureActive()

                    // Feed Video Encoder when it has capacity and muxer isn't waiting on audio format
                    if (!videoInputDone && (muxerStarted || videoTrackIndex < 0)) {
                        val inIdx = videoEncoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inIdx >= 0) {
                            if (currentFrameIndex >= totalVideoFrames) {
                                videoEncoder.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    currentFrameIndex * frameDurationUs,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                videoInputDone = true
                            } else {
                                val timeMs = (currentFrameIndex * 1000L) / VIDEO_FPS
                                val segIdx = timeline.indexOfFirst { timeMs < it.endTimeMs }
                                    .let { if (it < 0) timeline.lastIndex else it }
                                val segment = timeline[segIdx]

                                if (segIdx != cachedSceneIdx) {
                                    cachedSceneBitmap?.recycle()
                                    cachedSceneBitmap = loadScaledSceneBitmap(File(segment.scene.imageFilePath!!))
                                    cachedSceneIdx = segIdx

                                    val pct = 0.20f + 0.72f * (currentFrameIndex.toFloat() / totalVideoFrames)
                                    onProgress(
                                        VideoRenderProgress(
                                            fraction = pct.coerceIn(0.20f, 0.95f),
                                            messageMy = "Scene ${segment.scene.sceneNumber}/${timeline.size} (${segment.scene.sceneTitle}) Render ထုတ်နေသည်..."
                                        )
                                    )
                                }

                                val localProgress = ((timeMs - segment.startTimeMs).toFloat() / segment.durationMs.toFloat())
                                    .coerceIn(0f, 1f)

                                drawSceneFrame(
                                    canvas = frameCanvas,
                                    bitmap = cachedSceneBitmap,
                                    sceneIndex = segIdx,
                                    localProgress = localProgress,
                                    narrationText = if (includeSubtitles) segment.scene.narrationText else "",
                                    typeface = burmeseTypeface
                                )

                                val image = videoEncoder.getInputImage(inIdx)
                                val buffer = videoEncoder.getInputBuffer(inIdx)
                                val ptsUs = currentFrameIndex * frameDurationUs

                                if (image != null) {
                                    frameBitmap.getPixels(argbPixels, 0, VIDEO_WIDTH, 0, 0, VIDEO_WIDTH, VIDEO_HEIGHT)
                                    writeArgbToYuvImage(argbPixels, VIDEO_WIDTH, VIDEO_HEIGHT, image)
                                    val size = buffer?.capacity() ?: (VIDEO_WIDTH * VIDEO_HEIGHT * 3 / 2)
                                    videoEncoder.queueInputBuffer(inIdx, 0, size, ptsUs, 0)
                                } else if (buffer != null) {
                                    frameBitmap.getPixels(argbPixels, 0, VIDEO_WIDTH, 0, 0, VIDEO_WIDTH, VIDEO_HEIGHT)
                                    writeArgbToI420Buffer(argbPixels, VIDEO_WIDTH, VIDEO_HEIGHT, buffer)
                                    videoEncoder.queueInputBuffer(inIdx, 0, VIDEO_WIDTH * VIDEO_HEIGHT * 3 / 2, ptsUs, 0)
                                }
                                currentFrameIndex++
                            }
                        }
                    }

                    // Drain Video Encoder
                    if (!videoEos) {
                        val outIdx = videoEncoder.dequeueOutputBuffer(videoBufferInfo, CODEC_TIMEOUT_US)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                videoTrackIndex = activeMuxer.addTrack(videoEncoder.outputFormat)
                                tryStartMuxer()
                            }
                            outIdx >= 0 -> {
                                val encoded = videoEncoder.getOutputBuffer(outIdx)
                                if (encoded != null && (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && videoBufferInfo.size > 0 && muxerStarted) {
                                    encoded.position(videoBufferInfo.offset)
                                    encoded.limit(videoBufferInfo.offset + videoBufferInfo.size)
                                    activeMuxer.writeSampleData(videoTrackIndex, encoded, videoBufferInfo)
                                }
                                videoEncoder.releaseOutputBuffer(outIdx, false)
                                if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    videoEos = true
                                }
                            }
                        }
                    }

                    // Feed Audio Encoder
                    if (!audioInputDone && (muxerStarted || audioTrackIndex < 0)) {
                        val inIdx = audioEncoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inIdx >= 0) {
                            val inBuf = audioEncoder.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                if (pcmCursor >= combinedPcm.size) {
                                    val ptsUs = (pcmCursor * 1_000_000L) / AUDIO_SAMPLE_RATE
                                    audioEncoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    audioInputDone = true
                                } else {
                                    val maxSamples = min(bytesPerAudioChunk / 2, min(inBuf.remaining() / 2, combinedPcm.size - pcmCursor))
                                    val ptsUs = (pcmCursor * 1_000_000L) / AUDIO_SAMPLE_RATE
                                    inBuf.order(ByteOrder.LITTLE_ENDIAN)
                                    for (i in 0 until maxSamples) {
                                        inBuf.putShort(combinedPcm[pcmCursor + i])
                                    }
                                    audioEncoder.queueInputBuffer(inIdx, 0, maxSamples * 2, ptsUs, 0)
                                    pcmCursor += maxSamples
                                }
                            }
                        }
                    }

                    // Drain Audio Encoder
                    if (!audioEos) {
                        val outIdx = audioEncoder.dequeueOutputBuffer(audioBufferInfo, CODEC_TIMEOUT_US)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                audioTrackIndex = activeMuxer.addTrack(audioEncoder.outputFormat)
                                tryStartMuxer()
                            }
                            outIdx >= 0 -> {
                                val encoded = audioEncoder.getOutputBuffer(outIdx)
                                if (encoded != null && (audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && audioBufferInfo.size > 0 && muxerStarted) {
                                    encoded.position(audioBufferInfo.offset)
                                    encoded.limit(audioBufferInfo.offset + audioBufferInfo.size)
                                    activeMuxer.writeSampleData(audioTrackIndex, encoded, audioBufferInfo)
                                }
                                audioEncoder.releaseOutputBuffer(outIdx, false)
                                if ((audioBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    audioEos = true
                                }
                            }
                        }
                    }
                }
            } finally {
                cachedSceneBitmap?.recycle()
                frameBitmap.recycle()
                runCatching { videoEncoder.stop() }
                runCatching { videoEncoder.release() }
                runCatching { audioEncoder.stop() }
                runCatching { audioEncoder.release() }
            }

            if (muxerStarted) {
                runCatching { activeMuxer.stop() }
            }
            runCatching { activeMuxer.release() }
            muxer = null
            muxerStarted = false

            if (!tempFile.exists() || tempFile.length() <= 1024L) {
                return@withContext VideoRenderResult.Failure("MP4 ဗီဒီယိုဖိုင် ထုတ်လုပ်မှု မပြည့်စုံပါ။")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            val measuredDuration = ProjectMediaStorage.measureVideoDurationMs(targetFile)
                .takeIf { it > 0L } ?: totalDurationMs

            onProgress(VideoRenderProgress(1f, "MP4 ဗီဒီယို ထုတ်လုပ်ပြီးစီးပါပြီ။"))
            VideoRenderResult.Success(
                outputFile = targetFile,
                durationMs = measuredDuration,
                fileSizeBytes = targetFile.length()
            )
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            val safeMsg = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage)
                .ifBlank { "Unknown" }
            VideoRenderResult.Failure("ဗီဒီယို Render ထုတ်ရာတွင် အမှားဖြစ်ပွားပါသည် ($safeMsg)။")
        } finally {
            if (muxerStarted) {
                muxer?.let { runCatching { it.stop() } }
            }
            muxer?.let { runCatching { it.release() } }
        }
    }

    private fun loadScaledSceneBitmap(imageFile: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
        val targetW = (VIDEO_WIDTH * 1.12f).roundToInt()
        val targetH = (VIDEO_HEIGHT * 1.12f).roundToInt()
        var inSample = 1
        while (bounds.outWidth / (inSample * 2) >= targetW && bounds.outHeight / (inSample * 2) >= targetH) {
            inSample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            imageFile.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = inSample }
        ) ?: return Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)

        // Center-crop into 9:16 with slight 1.12x overscan margin for Ken Burns zoom/pan
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = max(targetW.toFloat() / decoded.width, targetH.toFloat() / decoded.height)
        val dx = (targetW - decoded.width * scale) / 2f
        val dy = (targetH - decoded.height * scale) / 2f
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(dx, dy)
        }
        canvas.drawBitmap(decoded, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (decoded != out) decoded.recycle()
        return out
    }

    private fun drawSceneFrame(
        canvas: Canvas,
        bitmap: Bitmap?,
        sceneIndex: Int,
        localProgress: Float,
        narrationText: String,
        typeface: Typeface
    ) {
        canvas.drawColor(Color.BLACK)
        if (bitmap != null) {
            // Smooth Ken Burns alternating zoom in / out
            val zoomIn = sceneIndex % 2 == 0
            val zoom = if (zoomIn) {
                0.90f + (0.08f * localProgress)
            } else {
                0.98f - (0.08f * localProgress)
            }
            val scaledW = bitmap.width * zoom
            val scaledH = bitmap.height * zoom
            val dx = (VIDEO_WIDTH - scaledW) / 2f + ((localProgress - 0.5f) * (if (zoomIn) -14f else 14f))
            val dy = (VIDEO_HEIGHT - scaledH) / 2f

            val matrix = Matrix().apply {
                postScale(zoom, zoom)
                postTranslate(dx, dy)
            }
            canvas.drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // Subtle fade in/out at scene boundaries
        val alphaEdge = when {
            localProgress < 0.06f -> (1f - (localProgress / 0.06f)) * 0.45f
            localProgress > 0.94f -> ((localProgress - 0.94f) / 0.06f) * 0.45f
            else -> 0f
        }
        if (alphaEdge > 0.01f) {
            canvas.drawColor(Color.argb((alphaEdge * 255).toInt(), 0, 0, 0))
        }

        // Burmese Subtitle Overlay
        if (narrationText.isNotBlank()) {
            val scrimHeight = 310f
            val scrimPaint = Paint().apply {
                shader = LinearGradient(
                    0f,
                    VIDEO_HEIGHT - scrimHeight,
                    0f,
                    VIDEO_HEIGHT.toFloat(),
                    intArrayOf(Color.TRANSPARENT, Color.argb(195, 10, 20, 35)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, VIDEO_HEIGHT - scrimHeight, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), scrimPaint)

            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 31f
                this.typeface = typeface
                setShadowLayer(4f, 0f, 2f, Color.argb(200, 0, 0, 0))
            }
            val layout = StaticLayout.Builder
                .obtain(narrationText.trim(), 0, narrationText.trim().length, textPaint, VIDEO_WIDTH - 72)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(6f, 1.0f)
                .setMaxLines(4)
                .build()

            canvas.save()
            val yPos = VIDEO_HEIGHT - layout.height - 64f
            canvas.translate(36f, yPos)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun decodeAudioFileToMono44k(audioFile: File): ShortArray {
        if (!audioFile.exists() || audioFile.length() <= 0L) return ShortArray(0)
        // Fast path for WAV files (Nara Mini V1 primary format)
        decodeWavToPcm16(audioFile)?.let { (samples, meta) ->
            return resamplePcmMono16(samples, meta.first, meta.second, AUDIO_SAMPLE_RATE)
        }

        // General path via MediaExtractor + MediaCodec for MP3/OGG/M4A
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        return try {
            extractor.setDataSource(audioFile.absolutePath)
            var trackIdx = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIdx = i
                    trackFormat = fmt
                    break
                }
            }
            if (trackIdx < 0 || trackFormat == null) return ShortArray(0)

            extractor.selectTrack(trackIdx)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            var srcSampleRate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var srcChannels = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(trackFormat, null, null, 0)
                start()
            }

            val pcmOut = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)!!
                        val readSize = extractor.readSampleData(buf, 0)
                        if (readSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, readSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = decoder.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val chunk = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.get(chunk)
                            pcmOut.write(chunk)
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val rawBytes = pcmOut.toByteArray()
            val shorts = ShortArray(rawBytes.size / 2)
            ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
            resamplePcmMono16(shorts, srcSampleRate, srcChannels, AUDIO_SAMPLE_RATE)
        } catch (_: Exception) {
            ShortArray(0)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun writeArgbToYuvImage(argb: IntArray, width: Int, height: Int, image: Image) {
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixelStride = vPlane.pixelStride

        for (j in 0 until height) {
            val yRowOffset = j * yRowStride
            val uvRow = j shr 1
            val uRowOffset = uvRow * uRowStride
            val vRowOffset = uvRow * vRowStride

            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yBuf.put(yRowOffset + i * yPixelStride, y.coerceIn(0, 255).toByte())

                if ((j and 1) == 0 && (i and 1) == 0) {
                    val uvCol = i shr 1
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    uBuf.put(uRowOffset + uvCol * uPixelStride, u.coerceIn(0, 255).toByte())
                    vBuf.put(vRowOffset + uvCol * vPixelStride, v.coerceIn(0, 255).toByte())
                }
            }
        }
    }

    private fun writeArgbToI420Buffer(argb: IntArray, width: Int, height: Int, buffer: ByteBuffer) {
        buffer.clear()
        val ySize = width * height
        val uvSize = ySize / 4
        var yIndex = 0
        var uIndex = ySize
        var vIndex = ySize + uvSize

        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                buffer.put(yIndex++, y.coerceIn(0, 255).toByte())

                if ((j and 1) == 0 && (i and 1) == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    buffer.put(uIndex++, u.coerceIn(0, 255).toByte())
                    buffer.put(vIndex++, v.coerceIn(0, 255).toByte())
                }
            }
        }
    }
}
