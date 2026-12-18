package com.aistorystudio.app.domain.video

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.aistorystudio.app.domain.model.AudioTrackItem
import com.aistorystudio.app.domain.model.SceneSoundEffectBinding
import com.aistorystudio.app.domain.model.TimelineSceneItem
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.tanh

/**
 * Mixes Narration (primary), Background Music (looped + fade in/out, kept subtle under voice),
 * and Scene Sound Effects into a clean 48 kHz mono/stereo 16-bit PCM track with soft clipping protection.
 */
class AudioSynchronizationEngine {

    fun mixProjectAudioToPcm(
        totalDurationMs: Long,
        timeline: List<TimelineSceneItem>,
        bgmTracks: List<AudioTrackItem>,
        sfxTracksById: Map<Long, AudioTrackItem>,
        sfxBindings: List<SceneSoundEffectBinding>,
        includeNarration: Boolean,
        includeBgm: Boolean,
        includeSfx: Boolean
    ): ShortArray {
        val totalSamples = ((totalDurationMs.coerceAtLeast(1000L) * TARGET_SAMPLE_RATE) / 1000L).toInt()
        val mixBuffer = FloatArray(totalSamples)

        // 1. Primary Narration Track
        if (includeNarration) {
            timeline.forEach { item ->
                val audioPath = item.audioPath ?: return@forEach
                val file = File(audioPath)
                if (!file.exists()) return@forEach
                val samples = decodeToMonoFloat48k(file) ?: return@forEach
                val startSample = ((item.startMs * TARGET_SAMPLE_RATE) / 1000L).toInt()
                mixSamplesInto(mixBuffer, samples, startSample, gain = 1.0f, fadeInMs = 30L, fadeOutMs = 40L)
            }
        }

        // 2. Background Music Track (subtle beneath narration with smooth fades and optional loop)
        if (includeBgm) {
            bgmTracks.filter { !it.isMuted }.forEach { bgm ->
                val file = File(bgm.localPath)
                if (!file.exists()) return@forEach
                val rawSamples = decodeToMonoFloat48k(file) ?: return@forEach
                if (rawSamples.isEmpty()) return@forEach
                val startSample = ((bgm.startPositionMs.coerceAtLeast(0L) * TARGET_SAMPLE_RATE) / 1000L).toInt()
                val endSample = if (bgm.endPositionMs > bgm.startPositionMs) {
                    ((bgm.endPositionMs * TARGET_SAMPLE_RATE) / 1000L).toInt().coerceAtMost(totalSamples)
                } else {
                    totalSamples
                }
                val regionLen = (endSample - startSample).coerceAtLeast(0)
                val safeVolume = bgm.volume.coerceIn(0f, 0.45f) // Keep BGM politely below narration
                val fadeInSamples = ((bgm.fadeInMs.coerceAtLeast(0L) * TARGET_SAMPLE_RATE) / 1000L).toInt()
                val fadeOutSamples = ((bgm.fadeOutMs.coerceAtLeast(0L) * TARGET_SAMPLE_RATE) / 1000L).toInt()

                for (i in 0 until regionLen) {
                    val dstIdx = startSample + i
                    if (dstIdx >= totalSamples) break
                    val srcIdx = if (bgm.isLooping) i % rawSamples.size else i
                    if (srcIdx >= rawSamples.size) break
                    var env = 1f
                    if (fadeInSamples > 0 && i < fadeInSamples) {
                        env *= i.toFloat() / fadeInSamples.toFloat()
                    }
                    if (fadeOutSamples > 0 && i > regionLen - fadeOutSamples) {
                        env *= ((regionLen - i).toFloat() / fadeOutSamples.toFloat()).coerceIn(0f, 1f)
                    }
                    mixBuffer[dstIdx] += rawSamples[srcIdx] * safeVolume * env
                }
            }
        }

        // 3. Sound Effects Track
        if (includeSfx) {
            val sceneStartById = timeline.associate { it.sceneId to it.startMs }
            sfxBindings.filter { it.enabled }.forEach { binding ->
                val track = sfxTracksById[binding.audioTrackId] ?: return@forEach
                if (track.isMuted) return@forEach
                val file = File(track.localPath)
                if (!file.exists()) return@forEach
                val samples = decodeToMonoFloat48k(file) ?: return@forEach
                val baseMs = sceneStartById[binding.sceneId] ?: 0L
                val startSample = (((baseMs + binding.timelinePositionMs) * TARGET_SAMPLE_RATE) / 1000L).toInt()
                mixSamplesInto(mixBuffer, samples, startSample, gain = binding.volume.coerceIn(0f, 1.0f), fadeInMs = 15L, fadeOutMs = 30L)
            }
        }

        // Soft limiter to prevent clipping distortion
        return applySoftLimiter(mixBuffer)
    }

    fun applySoftLimiter(buffer: FloatArray): ShortArray {
        val out = ShortArray(buffer.size)
        for (i in buffer.indices) {
            val x = buffer[i]
            val limited = if (abs(x) > 0.85f) tanh(x.toDouble()).toFloat() else x
            out[i] = (limited.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun mixSamplesInto(
        dst: FloatArray,
        src: FloatArray,
        startOffset: Int,
        gain: Float,
        fadeInMs: Long,
        fadeOutMs: Long
    ) {
        val fadeInSamples = ((fadeInMs * TARGET_SAMPLE_RATE) / 1000L).toInt()
        val fadeOutSamples = ((fadeOutMs * TARGET_SAMPLE_RATE) / 1000L).toInt()
        for (i in src.indices) {
            val dstIdx = startOffset + i
            if (dstIdx !in dst.indices) continue
            var env = 1f
            if (fadeInSamples > 0 && i < fadeInSamples) env *= i.toFloat() / fadeInSamples.toFloat()
            if (fadeOutSamples > 0 && i > src.size - fadeOutSamples) {
                env *= ((src.size - i).toFloat() / fadeOutSamples.toFloat()).coerceIn(0f, 1f)
            }
            dst[dstIdx] += src[i] * gain * env
        }
    }

    fun decodeToMonoFloat48k(file: File): FloatArray? {
        // Fast path: direct RIFF/WAVE PCM16 decode (works on Android & JVM tests)
        decodeWavPcm16(file)?.let { (samples, sampleRate) ->
            return resampleLinear(samples, sampleRate, TARGET_SAMPLE_RATE)
        }

        // Android MediaExtractor + MediaCodec fallback for MP3/M4A/OGG
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return runCatching {
            extractor.setDataSource(file.absolutePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return@runCatching null
            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            val srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val floatList = ArrayList<Float>(srcSampleRate * 8)
            val info = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false

            while (!sawOutputEos) {
                if (!sawInputEos) {
                    val inIdx = codec!!.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec!!.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(buf, 0)
                        if (sampleSize < 0) {
                            codec!!.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            codec!!.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec!!.dequeueOutputBuffer(info, 10_000)
                if (outIdx >= 0) {
                    val outBuf = codec!!.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val frameCount = shortBuf.remaining() / channels
                        for (f in 0 until frameCount) {
                            var sum = 0f
                            for (ch in 0 until channels) {
                                sum += shortBuf.get().toFloat() / Short.MAX_VALUE.toFloat()
                            }
                            floatList.add(sum / channels)
                        }
                    }
                    codec!!.releaseOutputBuffer(outIdx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        sawOutputEos = true
                    }
                }
            }

            resampleLinear(floatList.toFloatArray(), srcSampleRate, TARGET_SAMPLE_RATE)
        }.also {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }.getOrNull()
    }

    private fun decodeWavPcm16(file: File): Pair<FloatArray, Int>? {
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size < 44) return null
            if (String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF" ||
                String(bytes, 8, 4, Charsets.US_ASCII) != "WAVE"
            ) return null

            var offset = 12
            var channels = 1
            var sampleRate = 24_000
            var bitsPerSample = 16
            var audioFormat = 1
            var dataOffset = -1
            var dataSize = 0

            while (offset + 8 <= bytes.size) {
                val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
                val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val payloadStart = offset + 8
                if (chunkSize < 0 || payloadStart + chunkSize > bytes.size) break
                when (chunkId) {
                    "fmt " -> if (chunkSize >= 16) {
                        val bb = ByteBuffer.wrap(bytes, payloadStart, 16).order(ByteOrder.LITTLE_ENDIAN)
                        audioFormat = bb.short.toInt() and 0xFFFF
                        channels = (bb.short.toInt() and 0xFFFF).coerceAtLeast(1)
                        sampleRate = bb.int.coerceAtLeast(8000)
                        bb.int // byteRate
                        bb.short // blockAlign
                        bitsPerSample = bb.short.toInt() and 0xFFFF
                    }
                    "data" -> {
                        dataOffset = payloadStart
                        dataSize = chunkSize
                        break
                    }
                }
                offset = payloadStart + chunkSize + (chunkSize and 1)
            }
            if (audioFormat != 1 || bitsPerSample != 16 || dataOffset < 0 || dataSize <= 0) return null

            val totalShorts = dataSize / 2
            val frameCount = totalShorts / channels
            val out = FloatArray(frameCount)
            val bb = ByteBuffer.wrap(bytes, dataOffset, dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (f in 0 until frameCount) {
                var sum = 0f
                for (ch in 0 until channels) {
                    sum += bb.short.toFloat() / Short.MAX_VALUE.toFloat()
                }
                out[f] = sum / channels
            }
            out to sampleRate
        }.getOrNull()
    }

    private fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
        if (input.isEmpty() || srcRate <= 0 || srcRate == dstRate) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = (input.size / ratio).toInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx = pos.toInt()
            val frac = (pos - idx).toFloat()
            val s0 = input[idx.coerceIn(0, input.lastIndex)]
            val s1 = input[(idx + 1).coerceIn(0, input.lastIndex)]
            out[i] = s0 + (s1 - s0) * frac
        }
        return out
    }

    companion object {
        const val TARGET_SAMPLE_RATE = 48_000
    }
}
