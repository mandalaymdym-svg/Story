package com.aistorystudio.app.domain.video

import com.aistorystudio.app.domain.model.RenderPresetConfig
import com.aistorystudio.app.domain.model.TimelineSceneItem
import java.io.File

/**
 * Generates validated, shell-escaped FFmpeg filter-graph commands and honestly probes
 * whether a native `ffmpeg` binary is installed on the Android device.
 *
 * NOTE: `com.arthenica:ffmpeg-kit-*` was archived and removed from Maven Central, so this
 * app ships a zero-license-issue native Android MediaCodec/MediaMuxer engine for reliable
 * on-device MP4 rendering while exposing FFmpeg command inspection & CLI adapter support.
 */
class FFmpegCommandBuilder {

    fun isDeviceFfmpegBinaryAvailable(): Boolean {
        return runCatching {
            val proc = ProcessBuilder("ffmpeg", "-version")
                .redirectErrorStream(true)
                .start()
            val exitCode = proc.waitFor()
            exitCode == 0
        }.getOrDefault(false)
    }

    fun escapePathForShell(rawPath: String): String {
        val sanitized = rawPath.replace("\u0000", "").trim()
        return "'" + sanitized.replace("'", "'\\''") + "'"
    }

    fun escapeTextForDrawtext(rawText: String): String {
        return rawText
            .replace("\\", "\\\\")
            .replace(":", "\\:")
            .replace("'", "\\'")
            .replace("%", "\\%")
            .replace("\n", "\\n")
    }

    fun buildPreviewCommand(
        timeline: List<TimelineSceneItem>,
        preset: RenderPresetConfig,
        outputMp4Path: String
    ): String {
        val res = preset.exportResolution
        val args = mutableListOf<String>()
        args.add("ffmpeg")
        args.add("-y")

        timeline.forEach { item ->
            val durationSec = ((item.endMs - item.startMs).coerceAtLeast(1000L)) / 1000.0
            args.add("-loop")
            args.add("1")
            args.add("-t")
            args.add(String.format(java.util.Locale.US, "%.2f", durationSec))
            args.add("-i")
            args.add(escapePathForShell(item.imagePath ?: "scene_${item.sceneOrder}.png"))
        }

        val scaleFilter = "scale=${res.width}:${res.height}:force_original_aspect_ratio=increase,crop=${res.width}:${res.height},format=yuv420p"
        args.add("-vf")
        args.add("\"$scaleFilter\"")
        args.add("-r")
        args.add(preset.frameRate.toString())
        args.add("-c:v")
        args.add("libx264")
        args.add("-pix_fmt")
        args.add("yuv420p")
        args.add("-c:a")
        args.add("aac")
        args.add("-ar")
        args.add("48000")
        args.add(escapePathForShell(outputMp4Path))
        return args.joinToString(" ")
    }

    fun validateOutputFile(outputFile: File): Boolean =
        outputFile.exists() && outputFile.length() > 1024L && outputFile.extension.equals("mp4", ignoreCase = true)
}
