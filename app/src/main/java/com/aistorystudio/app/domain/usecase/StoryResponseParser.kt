package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.GeneratedStoryBundle
import com.aistorystudio.app.domain.model.SceneStatus
import com.aistorystudio.app.domain.model.StoryScene
import org.json.JSONArray
import org.json.JSONObject

class StoryResponseParser {

    fun extractJsonObjectText(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val noFence = trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val firstBrace = noFence.indexOf('{')
        val lastBrace = noFence.lastIndexOf('}')
        if (firstBrace < 0 || lastBrace <= firstBrace) return null
        return noFence.substring(firstBrace, lastBrace + 1)
    }

    fun parseStoryBundle(
        rawText: String,
        providerUsed: AiProviderId,
        modelUsed: String,
        isMockOutput: Boolean
    ): Result<GeneratedStoryBundle> {
        val jsonText = extractJsonObjectText(rawText)
            ?: return Result.failure(IllegalArgumentException("AI မှ မှန်ကန်သော JSON ဖွဲ့စည်းပုံ ပြန်မရရှိပါ။"))

        return runCatching {
            val root = JSONObject(jsonText)
            val title = root.optString("title").trim()
            val storySummary = root.optString("storySummary").trim()
            val fullStory = root.optString("fullStory").trim()

            val charsArray = root.optJSONArray("characters") ?: JSONArray()
            val characters = parseCharactersArray(charsArray)

            val scenesArray = root.optJSONArray("scenes") ?: JSONArray()
            val scenes = (0 until scenesArray.length()).mapNotNull { idx ->
                val obj = scenesArray.optJSONObject(idx) ?: return@mapNotNull null
                parseSceneObject(obj, idx + 1, characters)
            }

            GeneratedStoryBundle(
                title = title,
                storySummary = storySummary,
                fullStory = fullStory,
                characters = characters,
                scenes = scenes,
                providerUsed = providerUsed,
                modelUsed = modelUsed,
                isMockOutput = isMockOutput
            )
        }
    }

    fun parseSingleScene(
        rawText: String,
        fallbackSceneNumber: Int,
        characters: List<CharacterProfile>
    ): Result<StoryScene> {
        val jsonText = extractJsonObjectText(rawText)
            ?: return Result.failure(IllegalArgumentException("Scene JSON ဖတ်ရှု၍မရပါ။"))
        return runCatching {
            val obj = JSONObject(jsonText)
            parseSceneObject(obj, fallbackSceneNumber, characters)
        }
    }

    fun parseCharactersList(rawText: String): Result<List<CharacterProfile>> {
        val jsonText = extractJsonObjectText(rawText)
            ?: return Result.failure(IllegalArgumentException("Character JSON ဖတ်ရှု၍မရပါ။"))
        return runCatching {
            val obj = JSONObject(jsonText)
            val arr = obj.optJSONArray("characters") ?: JSONArray()
            parseCharactersArray(arr)
        }
    }

    private fun parseCharactersArray(arr: JSONArray): List<CharacterProfile> {
        return (0 until arr.length()).mapIndexedNotNull { idx, _ ->
            val obj = arr.optJSONObject(idx) ?: return@mapIndexedNotNull null
            val key = obj.optString("characterKey").trim().ifBlank { "char_${idx + 1}" }
            val name = obj.optString("name").trim()
            if (name.isBlank()) return@mapIndexedNotNull null
            CharacterProfile(
                characterKey = key,
                name = name,
                role = obj.optString("role").trim().ifBlank { "Supporting" },
                ageDescription = obj.optString("ageDescription").trim(),
                genderDescription = obj.optString("genderDescription").trim(),
                appearance = obj.optString("appearance").trim(),
                skinTone = obj.optString("skinTone").trim(),
                faceShape = obj.optString("faceShape").trim(),
                eyeDescription = obj.optString("eyeDescription").trim(),
                hairstyle = obj.optString("hairstyle").trim(),
                bodyShape = obj.optString("bodyShape").trim(),
                heightDescription = obj.optString("heightDescription").trim(),
                clothing = obj.optString("clothing").trim(),
                clothingColors = obj.optString("clothingColors").trim(),
                distinctiveFeatures = obj.optString("distinctiveFeatures").trim(),
                personality = obj.optString("personality").trim(),
                emotionalCharacteristics = obj.optString("emotionalCharacteristics").trim(),
                relationshipsSummary = obj.optString("relationshipsSummary").trim()
            )
        }
    }

    private fun parseSceneObject(
        obj: JSONObject,
        defaultSceneNum: Int,
        characters: List<CharacterProfile>
    ): StoryScene {
        val sceneNum = obj.optInt("sceneNumber", defaultSceneNum).let { if (it <= 0) defaultSceneNum else it }
        val charIdsArr = obj.optJSONArray("characterIds") ?: JSONArray()
        val parsedIds = (0 until charIdsArr.length()).mapNotNull { i ->
            charIdsArr.optString(i).trim().takeIf { it.isNotBlank() }
        }
        val isVisualOnly = obj.optBoolean("isVisualOnly", false)
        val rawDuration = obj.optInt("estimatedDurationSeconds", 0).takeIf { it > 0 }
            ?: obj.optInt("duration", 0).takeIf { it > 0 }
            ?: 8

        val matchedCharacters = characters.filter { it.characterKey in parsedIds }
        val charSnapshotJson = JSONArray().apply {
            matchedCharacters.forEach { char ->
                put(
                    JSONObject().apply {
                        put("characterKey", char.characterKey)
                        put("name", char.name)
                        put("visual", char.toVisualBibleSnippet())
                    }
                )
            }
        }.toString()

        val negativePrompt = obj.optString("negativeImagePrompt").trim()
            .ifBlank { StoryScene.DEFAULT_NEGATIVE_IMAGE_PROMPT }

        return StoryScene(
            sceneNumber = sceneNum,
            title = obj.optString("title").trim().ifBlank { "အခန်း $sceneNum" },
            sceneSummary = obj.optString("sceneSummary").trim(),
            description = obj.optString("description").trim(),
            narration = obj.optString("narration").trim(),
            dialogueText = obj.optString("dialogueText").trim(),
            characterIds = parsedIds,
            characterActions = obj.optString("characterActions").trim(),
            environment = obj.optString("environment").trim(),
            location = obj.optString("location").trim(),
            timeOfDay = obj.optString("timeOfDay").trim(),
            mood = obj.optString("mood").trim(),
            lighting = obj.optString("lighting").trim(),
            cameraDirection = obj.optString("cameraDirection").trim(),
            cameraAngle = obj.optString("cameraAngle").trim(),
            cameraMovement = obj.optString("cameraMovement").trim(),
            visualDescription = obj.optString("visualDescription").trim(),
            imagePrompt = obj.optString("imagePrompt").trim(),
            negativeImagePrompt = negativePrompt,
            estimatedDurationSeconds = rawDuration,
            transitionSuggestion = obj.optString("transitionSuggestion").trim().ifBlank { "Smooth Crossfade" },
            sceneStatus = if (isVisualOnly) SceneStatus.VISUAL_ONLY else SceneStatus.DRAFT,
            characterProfileJson = charSnapshotJson
        )
    }
}
