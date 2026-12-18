package com.aistorystudio.app.core.common

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

data class AudioFileMetadata(
    val file: File,
    val durationMs: Long,
    val sampleRate: Int,
    val channelCount: Int,
    val audioFormat: String,
    val fileSizeBytes: Long
)

/**
 * Part 4 Storage & Audio Duration Analyzer:
 * Stores files safely under /AIStoryStudio/Projects/project_<id>/Audio/{Narration,Music,SoundEffects}/
 * Never estimates duration from character count; measures real media duration & metadata.
 */
object StudioAudioStorage {

    private const val ROOT_FOLDER = "AIStoryStudio"

    fun audioRootDir(context: Context, projectId: Long): File {
        return File(context.filesDir, "$ROOT_FOLDER/Projects/project_$projectId/Audio").apply {
            if (!exists()) mkdirs()
        }
    }

    fun narrationDir(context: Context, projectId: Long): File {
        return File(audioRootDir(context, projectId), "Narration").apply {
            if (!exists()) mkdirs()
        }
    }

    fun musicDir(context: Context, projectId: Long): File {
        return File(audioRootDir(context, projectId), "Music").apply {
            if (!exists()) mkdirs()
        }
    }

    fun sfxDir(context: Context, projectId: Long): File {
        return File(audioRootDir(context, projectId), "SoundEffects").apply {
            if (!exists()) mkdirs()
        }
    }

    fun detectAudioFormatAndExt(bytes: ByteArray): Pair<String, String>? {
        if (bytes.size < 12) return null
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff == "RIFF" && wave == "WAVE") return "audio/wav" to "wav"

        if (riff == "OggS") return "audio/ogg" to "ogg"
        if (riff == "fLaC") return "audio/flac" to "flac"

        val isId3 = bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()
        val isMp3Frame = bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE0) == 0xE0
        if (isId3 || isMp3Frame) return "audio/mpeg" to "mp3"

        val ftyp = String(bytes, 4, 4, Charsets.US_ASCII)
        if (ftyp == "ftyp") return "audio/mp4" to "m4a"

        return null
    }

    fun saveNarrationAudioBytes(
        context: Context,
        projectId: Long,
        sceneId: Long,
        bytes: ByteArray
    ): AudioFileMetadata {
        val (formatMime, ext) = detectAudioFormatAndExt(bytes)
            ?: throw IllegalStateException("ရရှိလာသော ဒေတာသည် မှန်ကန်သော WAV/MP3/OGG အသံဖိုင်မဟုတ်ပါ။")

        val dir = narrationDir(context, projectId)
        val prefix = "narration_s${sceneId}_${System.currentTimeMillis()}"
        val file = writeAtomically(dir, "$prefix.$ext", bytes)
        return analyzeAudioFile(file, fallbackMime = formatMime)
    }

    fun importAudioFromUri(
        context: Context,
        uri: Uri,
        projectId: Long,
        isMusic: Boolean
    ): AudioFileMetadata {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("ရွေးချယ်ထားသော အသံဖိုင်ကို ဖွင့်၍မရပါ။")

        val (formatMime, ext) = detectAudioFormatAndExt(bytes)
            ?: throw IllegalStateException("ရွေးချယ်ထားသော ဖိုင်သည် ပံ့ပိုးထားသည့် WAV/MP3/M4A/OGG အသံဖိုင်မဟုတ်ပါ။")

        val targetDir = if (isMusic) musicDir(context, projectId) else sfxDir(context, projectId)
        val prefix = (if (isMusic) "bgm_" else "sfx_") + System.currentTimeMillis()
        val file = writeAtomically(targetDir, "$prefix.$ext", bytes)
        return analyzeAudioFile(file, fallbackMime = formatMime)
    }

    fun analyzeAudioFile(file: File, fallbackMime: String = "audio/wav"): AudioFileMetadata {
        if (!file.exists() || file.length() <= 0L) {
            throw IllegalStateException("အသံဖိုင် မတွေ့ရှိပါ သို့မဟုတ် ဗလာဖြစ်နေပါသည်။")
        }

        var durationMs = 0L
        var sampleRate = 0
        var channels = 0
        var mimeType = fallbackMime

        // 1. Parse WAV header directly if RIFF/WAVE (fast & works reliably even on Robolectric)
        parseWavHeader(file)?.let { wavInfo ->
            durationMs = wavInfo.durationMs
            sampleRate = wavInfo.sampleRate
            channels = wavInfo.channels
            mimeType = "audio/wav"
        }

        // 2. Measure using MediaMetadataRetriever
        if (durationMs <= 0L) {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(file.absolutePath)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                val sr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull() ?: 0
                if (sr > 0) sampleRate = sr
                val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                if (!mime.isNullOrBlank()) mimeType = mime
            }
            runCatching { retriever.release() }
        }

        // 3. Extract channel count & sample rate from MediaExtractor if still missing
        if (sampleRate == 0 || channels == 0 || durationMs == 0L) {
            val extractor = MediaExtractor()
            runCatching {
                extractor.setDataSource(file.absolutePath)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        mimeType = mime
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (durationMs <= 0L && fmt.containsKey(MediaFormat.KEY_DURATION)) {
                            durationMs = (fmt.getLong(MediaFormat.KEY_DURATION) / 1000L).coerceAtLeast(0L)
                        }
                        break
                    }
                }
            }
            runCatching { extractor.release() }
        }

        return AudioFileMetadata(
            file = file,
            durationMs = durationMs,
            sampleRate = sampleRate,
            channelCount = channels,
            audioFormat = mimeType,
            fileSizeBytes = file.length()
        )
    }

    private data class WavHeaderInfo(
        val sampleRate: Int,
        val channels: Int,
        val durationMs: Long
    )

    private fun parseWavHeader(file: File): WavHeaderInfo? {
        if (file.length() < 44L) return null
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size < 44) return null
            if (String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF" ||
                String(bytes, 8, 4, Charsets.US_ASCII) != "WAVE"
            ) return null

            var offset = 12
            var channels = 1
            var sampleRate = 24_000
            var byteRate = 0
            var dataBytes = 0

            while (offset + 8 <= bytes.size) {
                val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
                val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val dataOffset = offset + 8
                if (chunkSize < 0 || dataOffset + chunkSize > bytes.size) break
                when (chunkId) {
                    "fmt " -> if (chunkSize >= 16) {
                        val fmt = ByteBuffer.wrap(bytes, dataOffset, 16).order(ByteOrder.LITTLE_ENDIAN)
                        fmt.short // audioFormat
                        channels = fmt.short.toInt() and 0xFFFF
                        sampleRate = fmt.int
                        byteRate = fmt.int
                    }
                    "data" -> {
                        dataBytes = chunkSize
                        break
                    }
                }
                offset = dataOffset + chunkSize + (chunkSize and 1)
            }

            if (byteRate <= 0 || dataBytes <= 0) return null
            val durationMs = ((dataBytes.toLong() * 1000L) / byteRate.toLong()).coerceAtLeast(1L)
            WavHeaderInfo(sampleRate = sampleRate, channels = channels, durationMs = durationMs)
        }.getOrNull()
    }

    fun formatDurationMs(ms: Long): String {
        if (ms <= 0L) return "0.0 စက္ကန့်"
        return String.format(Locale.US, "%.1f စက္ကန့်", ms / 1000.0)
    }

    private fun writeAtomically(dir: File, fileName: String, bytes: ByteArray): File {
        if (!dir.exists()) dir.mkdirs()
        val tempFile = File(dir, "$fileName.tmp")
        val targetFile = File(dir, fileName)
        try {
            FileOutputStream(tempFile).use { out ->
                out.write(bytes)
                out.flush()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            return targetFile
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }
}
