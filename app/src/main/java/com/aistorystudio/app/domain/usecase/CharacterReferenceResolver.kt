package com.aistorystudio.app.domain.usecase

import com.aistorystudio.app.domain.model.CharacterImageCandidate
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.StoryScene
import java.io.File

data class ResolvedSceneCharacter(
    val profile: CharacterProfile,
    val identity: CharacterVisualIdentity,
    val approvedReferenceImage: CharacterImageCandidate?,
    val validReferencePath: String?
)

class CharacterReferenceResolver {

    fun resolveCharactersForScene(
        scene: StoryScene,
        allCharacters: List<CharacterProfile>,
        characterImages: List<CharacterImageCandidate>,
        appearanceOverridesByKey: Map<String, String> = emptyMap()
    ): List<ResolvedSceneCharacter> {
        if (allCharacters.isEmpty()) return emptyList()

        val byKey = allCharacters.associateBy { it.characterKey.lowercase() }
        val matchedProfiles = scene.characterIds
            .mapNotNull { key -> byKey[key.lowercase()] }
            .ifEmpty {
                // Secondary match if scene mentions character names directly in description/actions
                val corpus = "${scene.description} ${scene.characterActions} ${scene.narration}".lowercase()
                allCharacters.filter { it.name.isNotBlank() && corpus.contains(it.name.lowercase()) }
            }
            .ifEmpty {
                // Fallback to primary character if scene omits characterIds
                listOf(allCharacters.first())
            }
            .distinctBy { it.id to it.characterKey }

        return matchedProfiles.map { profile ->
            val primaryApproved = characterImages
                .filter { it.characterId == profile.id && it.isApproved && it.isPrimary }
                .firstOrNull()
                ?: characterImages.firstOrNull { it.characterId == profile.id && it.isPrimary }

            val candidatePath = primaryApproved?.localPath?.takeIf { File(it).exists() }
                ?: profile.referenceImagePath?.takeIf { File(it).exists() }

            val overrideText = appearanceOverridesByKey[profile.characterKey].orEmpty()
            ResolvedSceneCharacter(
                profile = profile,
                identity = CharacterVisualIdentity.fromProfile(profile, overrideText),
                approvedReferenceImage = primaryApproved,
                validReferencePath = candidatePath
            )
        }
    }
}
