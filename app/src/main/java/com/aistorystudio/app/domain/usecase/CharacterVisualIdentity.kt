package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.CharacterProfile

data class CharacterVisualIdentity(
    val characterId: Long,
    val characterKey: String,
    val name: String,
    val ageAppearance: String,
    val genderDescription: String,
    val faceStructure: String,
    val skinTone: String,
    val eyeDescription: String,
    val hairstyle: String,
    val bodyShape: String,
    val heightDescription: String,
    val clothing: String,
    val clothingColors: String,
    val distinctiveFeatures: String,
    val explicitStoryOverride: String = ""
) {
    fun toPromptDescriptor(): String {
        val outfitSegment = if (explicitStoryOverride.isNotBlank()) {
            "story-specific appearance event: $explicitStoryOverride"
        } else {
            listOfNotNull(
                clothing.takeIf { it.isNotBlank() }?.let { "wearing $it" },
                clothingColors.takeIf { it.isNotBlank() }?.let { "palette $it" }
            ).joinToString(", ")
        }

        val traits = listOfNotNull(
            name.takeIf { it.isNotBlank() },
            ageAppearance.takeIf { it.isNotBlank() },
            genderDescription.takeIf { it.isNotBlank() },
            skinTone.takeIf { it.isNotBlank() }?.let { "$it skin" },
            faceStructure.takeIf { it.isNotBlank() }?.let { "$it face" },
            eyeDescription.takeIf { it.isNotBlank() }?.let { "$it eyes" },
            hairstyle.takeIf { it.isNotBlank() }?.let { "hair: $it" },
            bodyShape.takeIf { it.isNotBlank() }?.let { "build: $it" },
            heightDescription.takeIf { it.isNotBlank() },
            outfitSegment.takeIf { it.isNotBlank() },
            distinctiveFeatures.takeIf { it.isNotBlank() }?.let { "features: $it" }
        )
        return traits.joinToString(", ")
    }

    companion object {
        fun fromProfile(
            profile: CharacterProfile,
            explicitStoryOverride: String = ""
        ): CharacterVisualIdentity {
            return CharacterVisualIdentity(
                characterId = profile.id,
                characterKey = profile.characterKey,
                name = profile.name,
                ageAppearance = profile.ageDescription,
                genderDescription = profile.genderDescription,
                faceStructure = profile.faceShape.ifBlank { profile.appearance },
                skinTone = profile.skinTone,
                eyeDescription = profile.eyeDescription,
                hairstyle = profile.hairstyle,
                bodyShape = profile.bodyShape,
                heightDescription = profile.heightDescription,
                clothing = profile.clothing,
                clothingColors = profile.clothingColors,
                distinctiveFeatures = profile.distinctiveFeatures,
                explicitStoryOverride = explicitStoryOverride
            )
        }
    }
}
