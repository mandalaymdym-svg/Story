package com.example.utils

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object ProjectMediaStorage {

    private fun projectRootDir(context: Context, projectId: Long): File {
        return File(context.filesDir, "story_projects/project_$projectId").apply {
            if (!exists()) mkdirs()
        }
    }

    fun imagesDir(context: Context, projectId: Long): File {
        return File(projectRootDir(context, projectId), "images").apply {
            if (!exists()) mkdirs()
        }
    }

    fun audioDir(context: Context, projectId: Long): File {
        return File(projectRootDir(context, projectId), "audio").apply {
            if (!exists()) mkdirs()
        }
    }

    fun exportDir(context: Context, projectId: Long): File {
        return File(projectRootDir(context, projectId), "export").apply {
            if (!exists()) mkdirs()
        }
    }

    fun createExportVideoFile(context: Context, projectId: Long): File {
        return File(exportDir(context, projectId), "story_video_${projectId}.mp4")
    }

    fun findExistingExportVideo(context: Context, projectId: Long): File? {
        val file = createExportVideoFile(context, projectId)
        return file.takeIf { it.exists() && it.length() > 1024L }
    }

    fun createSceneImageFile(context: Context, projectId: Long, sceneNumber: Int, extension: String = "png"): File {
        val safeName = String.format(Locale.US, "scene_%02d.%s", sceneNumber, extension)
        return File(imagesDir(context, projectId), safeName)
    }

    fun createSceneAudioFile(context: Context, projectId: Long, sceneNumber: Int, extension: String = "mp3"): File {
        val safeName = String.format(Locale.US, "scene_%02d.%s", sceneNumber, extension)
        return File(audioDir(context, projectId), safeName)
    }

    private fun hasImageMagicBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val isPng = bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        val isJpeg = bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        val isWebp = bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        val isGif = bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte()
        return isPng || isJpeg || isWebp || isGif
    }

    fun saveImageBytes(
        context: Context,
        projectId: Long,
        sceneNumber: Int,
        bytes: ByteArray,
        extension: String = "png"
    ): File {
        if (!hasImageMagicBytes(bytes)) {
            throw IllegalStateException("ရရှိလာသော ဒေတာသည် မှန်ကန်သော ပုံဖိုင်မဟုတ်ပါ။")
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw IllegalStateException("ရရှိလာသော ဒေတာသည် မှန်ကန်သော ပုံဖိုင်မဟုတ်ပါ။")
        }

        val target = createSceneImageFile(context, projectId, sceneNumber, extension)
        FileOutputStream(target).use { out ->
            out.write(bytes)
            out.flush()
        }
        return target
    }

    fun copyPickedImageFromUri(
        context: Context,
        uri: Uri,
        projectId: Long,
        sceneNumber: Int
    ): File {
        val target = createSceneImageFile(context, projectId, sceneNumber, "jpg")
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("ရွေးချယ်ထားသော ပုံဖိုင်ကို ဖွင့်မရပါ။")
        inputStream.use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output)
                output.flush()
            }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(target.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            target.delete()
            throw IllegalStateException("ရွေးချယ်ထားသော ဖိုင်သည် မှန်ကန်သော ပုံဖိုင်မဟုတ်ပါ။")
        }
        return target
    }

    /**
     * Measures real audio duration using MediaMetadataRetriever.
     * Never estimates duration from text length.
     */
    fun measureAudioDurationMs(audioFile: File): Long {
        if (!audioFile.exists() || audioFile.length() <= 0L) return 0L
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(audioFile.absolutePath)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationStr?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun measureVideoDurationMs(videoFile: File): Long = measureAudioDurationMs(videoFile)

    fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return "0.0 စက္ကန့်"
        val totalSeconds = durationMs / 1000.0
        return String.format(Locale.US, "%.1f စက္ကန့်", totalSeconds)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    fun deleteProjectMedia(context: Context, projectId: Long) {
        val dir = File(context.filesDir, "story_projects/project_$projectId")
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }
}
