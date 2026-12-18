package com.aistorystudio.app.domain.video

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Manages scoped export directory, SAF Save-to-Gallery copy, and FileProvider Share intents
 * with zero broad storage permissions.
 */
class ExportManager(private val context: Context) {

    fun exportsDir(projectId: Long): File {
        return File(context.filesDir, "AIStoryStudio/Projects/project_$projectId/Exports").apply {
            if (!exists()) mkdirs()
        }
    }

    fun newOutputMp4File(projectId: Long, resolutionLabel: String): File {
        val safeTag = resolutionLabel.filter { it.isLetterOrDigit() }.lowercase().ifBlank { "720p" }
        return File(exportsDir(projectId), "story_p${projectId}_${safeTag}_${System.currentTimeMillis()}.mp4")
    }

    fun copyToUserUri(sourcePath: String, destinationUri: Uri): Result<Unit> {
        val source = File(sourcePath)
        if (!source.exists() || source.length() <= 0L) {
            return Result.failure(IllegalStateException("Export လုပ်ထားသော MP4 ဖိုင် မတွေ့ရှိပါ။"))
        }
        return runCatching {
            val outStream = context.contentResolver.openOutputStream(destinationUri)
                ?: throw IllegalStateException("ရွေးချယ်ထားသော နေရာသို့ ဖိုင်သိမ်းဆည်း၍မရပါ။")
            outStream.use { out ->
                source.inputStream().use { input ->
                    input.copyTo(out)
                }
                out.flush()
            }
        }
    }

    fun createShareIntent(sourcePath: String, title: String): Intent? {
        val file = File(sourcePath)
        if (!file.exists() || file.length() <= 0L) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
