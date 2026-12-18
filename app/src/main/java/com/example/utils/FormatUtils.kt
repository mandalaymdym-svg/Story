package com.example.utils

import com.example.domain.GeneratedScenePayload
import com.example.domain.GeneratedStoryPayload
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    fun formatDate(timestampMillis: Long): String {
        val formatter = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault())
        return formatter.format(Date(timestampMillis))
    }

    fun formatDurationSeconds(seconds: Int): String {
        return when {
            seconds < 60 -> "$seconds စက္ကန့်"
            seconds % 60 == 0 -> "${seconds / 60} မိနစ် ($seconds စက္ကန့်)"
            else -> "${seconds / 60} မိနစ် ${seconds % 60} စက္ကန့်"
        }
    }

    fun formatDurationShort(seconds: Int): String {
        return "$seconds စက္ကန့်"
    }
}

object StoryJsonParser {
    fun parse(rawJson: String, targetDurationSeconds: Int): GeneratedStoryPayload {
        val cleaned = extractJsonObject(rawJson)
        val root = JSONObject(cleaned)

        val title = root.optString("title").trim().ifBlank { "AI ပုံပြင်" }
        val fullStory = root.optString("fullStory").trim()
        val masterCharacter = root.optString("masterCharacterDescription").trim()

        val scenesArray = root.optJSONArray("scenes")
            ?: throw IllegalStateException("Scene စာရင်း မပါဝင်ပါ။")

        val parsedScenes = mutableListOf<GeneratedScenePayload>()
        for (i in 0 until scenesArray.length()) {
            val obj = scenesArray.optJSONObject(i) ?: continue
            val sceneNum = obj.optInt("sceneNumber", i + 1)
            val sceneTitle = obj.optString("sceneTitle").trim().ifBlank { "အခန်း $sceneNum" }
            val sceneDescription = obj.optString("sceneDescription").trim()
            val narrationText = obj.optString("narrationText").trim()
            val rawImagePrompt = obj.optString("imageGenerationPrompt").trim()
            val estDuration = obj.optInt("estimatedDurationSeconds", 8).coerceIn(4, 25)
            val charDesc = obj.optString("characterDescription").trim().ifBlank { masterCharacter }
            val envDesc = obj.optString("environmentDescription").trim()
            val cameraDir = obj.optString("cameraDirection").trim().ifBlank { "Medium wide shot, warm storybook lighting" }
            val mood = obj.optString("moodAndEmotion").trim().ifBlank { "Warm and hopeful" }

            // Ensure Master Character Description consistency is baked into every scene image prompt
            val consistentPrompt = buildConsistentImagePrompt(
                masterCharacter = masterCharacter,
                rawPrompt = rawImagePrompt,
                environment = envDesc,
                camera = cameraDir,
                mood = mood
            )

            parsedScenes.add(
                GeneratedScenePayload(
                    sceneNumber = i + 1,
                    sceneTitle = sceneTitle,
                    sceneDescription = sceneDescription.ifBlank { narrationText },
                    narrationText = narrationText.ifBlank { sceneDescription },
                    imagePrompt = consistentPrompt,
                    estimatedDurationSeconds = estDuration,
                    characterDescription = charDesc,
                    environmentDescription = envDesc,
                    cameraDirection = cameraDir,
                    moodAndEmotion = mood
                )
            )
        }

        if (parsedScenes.isEmpty() || fullStory.isBlank()) {
            throw IllegalStateException("ပုံပြင်အချက်အလက် မပြည့်စုံပါ။")
        }

        // Normalize scene durations if significantly off target while keeping 6-10 scenes intact
        val finalScenes = normalizeDurations(parsedScenes.take(10), targetDurationSeconds)

        return GeneratedStoryPayload(
            title = title,
            fullStory = fullStory,
            masterCharacterDescription = masterCharacter,
            scenes = finalScenes
        )
    }

    private fun buildConsistentImagePrompt(
        masterCharacter: String,
        rawPrompt: String,
        environment: String,
        camera: String,
        mood: String
    ): String {
        val base = rawPrompt.ifBlank { "$environment, $camera, $mood" }
        if (masterCharacter.isBlank()) return base
        val snippet = masterCharacter.take(60)
        return if (base.contains(snippet, ignoreCase = true)) {
            base
        } else {
            "[Character Consistency: $masterCharacter] $base"
        }
    }

    private fun normalizeDurations(
        scenes: List<GeneratedScenePayload>,
        targetTotal: Int
    ): List<GeneratedScenePayload> {
        if (scenes.isEmpty()) return scenes
        val currentTotal = scenes.sumOf { it.estimatedDurationSeconds }.coerceAtLeast(1)
        if (kotlin.math.abs(currentTotal - targetTotal) <= scenes.size * 2) {
            return scenes
        }
        val ratio = targetTotal.toDouble() / currentTotal.toDouble()
        return scenes.map { scene ->
            scene.copy(
                estimatedDurationSeconds = (scene.estimatedDurationSeconds * ratio).toInt().coerceIn(4, 25)
            )
        }
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return trimmed
        }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return trimmed
    }
}
