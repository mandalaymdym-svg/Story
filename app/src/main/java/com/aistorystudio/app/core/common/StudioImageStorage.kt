package com.aistorystudio.app.core.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class SavedImageMetadata(
    val file: File,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val mimeType: String
)

/**
 * Manages safe, app-specific storage under:
 * /AIStoryStudio/Projects/project_<id>/Characters/
 * /AIStoryStudio/Projects/project_<id>/Scenes/Scene_001/
 * /AIStoryStudio/Projects/project_<id>/References/
 * Requires zero broad storage permissions on Android.
 */
object StudioImageStorage {

    private const val ROOT_FOLDER = "AIStoryStudio"

    fun projectRootDir(context: Context, projectId: Long): File {
        return File(context.filesDir, "$ROOT_FOLDER/Projects/project_$projectId").apply {
            if (!exists()) mkdirs()
        }
    }

    fun charactersDir(context: Context, projectId: Long): File {
        return File(projectRootDir(context, projectId), "Characters").apply {
            if (!exists()) mkdirs()
        }
    }

    fun referencesDir(context: Context, projectId: Long): File {
        return File(projectRootDir(context, projectId), "References").apply {
            if (!exists()) mkdirs()
        }
    }

    fun sceneDir(context: Context, projectId: Long, sceneNumber: Int): File {
        val folderName = String.format(Locale.US, "Scene_%03d", sceneNumber.coerceAtLeast(1))
        return File(projectRootDir(context, projectId), "Scenes/$folderName").apply {
            if (!exists()) mkdirs()
        }
    }

    fun detectMimeAndExtension(bytes: ByteArray): Pair<String, String>? {
        if (bytes.size < 12) return null
        val isPng = bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        if (isPng) return "image/png" to "png"

        val isJpeg = bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        if (isJpeg) return "image/jpeg" to "jpg"

        val isWebp = bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        if (isWebp) return "image/webp" to "webp"

        return null
    }

    fun saveCharacterImageBytes(
        context: Context,
        projectId: Long,
        characterId: Long,
        bytes: ByteArray,
        isReference: Boolean = true
    ): SavedImageMetadata {
        val dir = if (isReference) referencesDir(context, projectId) else charactersDir(context, projectId)
        val prefix = "char_${characterId}_${System.currentTimeMillis()}"
        return writeValidatedImageBytes(dir, prefix, bytes)
    }

    fun saveSceneImageBytes(
        context: Context,
        projectId: Long,
        sceneNumber: Int,
        sceneId: Long,
        bytes: ByteArray
    ): SavedImageMetadata {
        val dir = sceneDir(context, projectId, sceneNumber)
        val prefix = "scene_${sceneId}_${System.currentTimeMillis()}"
        return writeValidatedImageBytes(dir, prefix, bytes)
    }

    fun savePickedCharacterReference(
        context: Context,
        uri: Uri,
        projectId: Long,
        characterId: Long
    ): SavedImageMetadata {
        val dir = referencesDir(context, projectId)
        val prefix = "char_ref_${characterId}_${System.currentTimeMillis()}"
        val bytes = readUriBytes(context, uri)
        return writeValidatedImageBytes(dir, prefix, bytes)
    }

    fun savePickedSceneImage(
        context: Context,
        uri: Uri,
        projectId: Long,
        sceneNumber: Int,
        sceneId: Long
    ): SavedImageMetadata {
        val dir = sceneDir(context, projectId, sceneNumber)
        val prefix = "scene_upload_${sceneId}_${System.currentTimeMillis()}"
        val bytes = readUriBytes(context, uri)
        return writeValidatedImageBytes(dir, prefix, bytes)
    }

    fun saveBitmapAsPng(
        targetDir: File,
        filePrefix: String,
        bitmap: Bitmap
    ): SavedImageMetadata {
        if (!targetDir.exists()) targetDir.mkdirs()
        val tempFile = File(targetDir, "$filePrefix.tmp")
        val targetFile = File(targetDir, "$filePrefix.png")
        try {
            FileOutputStream(tempFile).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("ပုံဖိုင် PNG အဖြစ် သိမ်းဆည်း၍မရပါ။")
                }
                out.flush()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            return SavedImageMetadata(
                file = targetFile,
                width = bitmap.width,
                height = bitmap.height,
                fileSizeBytes = targetFile.length(),
                mimeType = "image/png"
            )
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    fun deleteFileSafely(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    fun cleanupUnreferencedTempFiles(context: Context, projectId: Long) {
        val root = projectRootDir(context, projectId)
        if (!root.exists()) return
        root.walkTopDown()
            .filter { it.isFile && (it.name.endsWith(".tmp") || it.name.startsWith("temp_")) }
            .forEach { runCatching { it.delete() } }
    }

    fun deleteProjectStorage(context: Context, projectId: Long) {
        val root = File(context.filesDir, "$ROOT_FOLDER/Projects/project_$projectId")
        if (root.exists()) {
            runCatching { root.deleteRecursively() }
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    private fun readUriBytes(context: Context, uri: Uri): ByteArray {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("ရွေးချယ်ထားသော ပုံဖိုင်ကို ဖွင့်၍မရပါ။")
        return stream.use { it.readBytes() }
    }

    private fun writeValidatedImageBytes(
        targetDir: File,
        filePrefix: String,
        bytes: ByteArray
    ): SavedImageMetadata {
        val (mimeType, ext) = detectMimeAndExtension(bytes)
            ?: throw IllegalStateException("ရရှိလာသော ဒေတာသည် မှန်ကန်သော PNG/JPEG/WebP ပုံဖိုင်မဟုတ်ပါ။")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalStateException("ပုံဖိုင်ပျက်စီးနေသောကြောင့် ဖတ်ရှု၍မရပါ။")
        }

        if (!targetDir.exists()) targetDir.mkdirs()
        val tempFile = File(targetDir, "$filePrefix.tmp")
        val targetFile = File(targetDir, "$filePrefix.$ext")
        try {
            FileOutputStream(tempFile).use { out ->
                out.write(bytes)
                out.flush()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            return SavedImageMetadata(
                file = targetFile,
                width = bounds.outWidth,
                height = bounds.outHeight,
                fileSizeBytes = targetFile.length(),
                mimeType = mimeType
            )
        } catch (e: Exception) {
            if (targetFile.exists()) targetFile.delete()
            throw e
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }
}
