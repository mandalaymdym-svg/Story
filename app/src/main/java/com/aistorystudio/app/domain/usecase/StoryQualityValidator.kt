package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.GeneratedStoryBundle
import com.aistorystudio.app.domain.model.SceneStatus
import com.aistorystudio.app.domain.model.StoryValidationResult

class StoryQualityValidator {

    fun validate(
        bundle: GeneratedStoryBundle,
        originalIdea: String,
        targetDurationSeconds: Int
    ): StoryValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // 1. Story is not empty
        if (bundle.title.isBlank()) {
            errors += "ပုံပြင်ခေါင်းစဉ် ဗလာဖြစ်နေပါသည်။"
        }
        if (bundle.fullStory.isBlank() || bundle.fullStory.length < 20) {
            errors += "AI မှ ထုတ်ပေးသော ပုံပြင်စာသား ပြည့်စုံမှုမရှိပါ။"
        }

        // 2. Story matches original idea (when idea contains searchable words >= 3 chars)
        val ideaTokens = originalIdea
            .lowercase()
            .split(Regex("[\\s,.;:!?()\\-/]+"))
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinct()
        if (ideaTokens.isNotEmpty()) {
            val combinedCorpus = buildString {
                append(bundle.title).append(' ')
                append(bundle.storySummary).append(' ')
                append(bundle.fullStory).append(' ')
                bundle.scenes.forEach {
                    append(it.title).append(' ').append(it.narration).append(' ').append(it.description).append(' ')
                }
            }.lowercase()
            val hasOverlap = ideaTokens.any { token -> combinedCorpus.contains(token) }
            if (!hasOverlap && !bundle.isMockOutput) {
                warnings += "ထုတ်ပေးထားသော ပုံပြင်သည် မူလစိတ်ကူးနှင့် အနည်းငယ်ကွဲလွဲနိုင်သဖြင့် Editor တွင် စစ်ဆေးပေးပါ။"
            }
        }

        // 3. Character references valid & unique keys
        if (bundle.characters.isEmpty()) {
            errors += "Character Bible တွင် အဓိကဇာတ်ကောင်များ မပါဝင်ပါ။"
        }
        val charKeys = bundle.characters.map { it.characterKey }
        if (charKeys.any { it.isBlank() }) {
            errors += "ဇာတ်ကောင်တစ်ဦးချင်းစီတွင် Character ID မရှိပါ။"
        }
        if (charKeys.size != charKeys.distinct().size) {
            errors += "တူညီနေသော Character ID များ ထပ်နေပါသည်။"
        }
        val validCharKeySet = charKeys.toSet()

        // 4. Scenes exist, sequential, and no duplicates
        if (bundle.scenes.isEmpty()) {
            errors += "ဇာတ်ဝင်ခန်း (Scenes) များ မပါဝင်ပါ။"
        } else {
            val expectedRange = 6..10
            if (bundle.scenes.size !in expectedRange) {
                warnings += "ဇာတ်ဝင်ခန်း အရေအတွက် (${bundle.scenes.size}) သည် အကြံပြုထားသော 6–10 ခန်းအတွင်း မဟုတ်ပါ။"
            }
            val numbers = bundle.scenes.map { it.sceneNumber }
            if (numbers.size != numbers.distinct().size) {
                errors += "ဇာတ်ဝင်ခန်း နံပါတ်များ (Scene Numbers) ထပ်နေပါသည်။"
            }
            val expectedSequential = (1..bundle.scenes.size).toList()
            if (numbers != expectedSequential) {
                errors += "ဇာတ်ဝင်ခန်း နံပါတ်များသည် 1 မှ ${bundle.scenes.size} အထိ အစဉ်လိုက် ဖြစ်ရပါမည်။"
            }
        }

        // 5-10. Per-scene checks
        bundle.scenes.forEach { scene ->
            if (scene.narration.isBlank() && scene.sceneStatus != SceneStatus.VISUAL_ONLY) {
                errors += "အခန်း ${scene.sceneNumber} တွင် Narration စာသား ဗလာဖြစ်နေပါသည်။"
            }
            if (scene.imagePrompt.isBlank()) {
                errors += "အခန်း ${scene.sceneNumber} အတွက် Image Generation Prompt မပါဝင်ပါ။"
            }
            if (scene.estimatedDurationSeconds !in 2..60) {
                errors += "အခန်း ${scene.sceneNumber} ၏ ကြာချိန် (${scene.estimatedDurationSeconds}s) သည် မှန်ကန်မှုမရှိပါ။"
            }
            val brokenRefs = scene.characterIds.filter { it !in validCharKeySet }
            if (brokenRefs.isNotEmpty()) {
                errors += "အခန်း ${scene.sceneNumber} တွင် မရှိသော Character ID (${brokenRefs.joinToString()}) ကို ညွှန်းထားပါသည်။"
            }
        }

        // Total duration check
        val totalDuration = bundle.scenes.sumOf { it.estimatedDurationSeconds }
        if (bundle.scenes.isNotEmpty()) {
            val minReasonable = (targetDurationSeconds * 0.45).toInt().coerceAtLeast(12)
            val maxReasonable = (targetDurationSeconds * 1.75).toInt().coerceAtLeast(45)
            if (totalDuration !in minReasonable..maxReasonable) {
                errors += "စုစုပေါင်း ခန့်မှန်းကြာချိန် (${totalDuration}s) သည် သတ်မှတ်ထားသော ${targetDurationSeconds}s နှင့် အလွန်ကွာဟနေပါသည်။"
            }
        }

        return StoryValidationResult(
            isValid = errors.isEmpty(),
            errorsMy = errors,
            warningsMy = warnings
        )
    }
}
