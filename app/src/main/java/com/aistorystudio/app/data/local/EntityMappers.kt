package com.aistorystudio.app.data.local

import com.aistorystudio.app.core.database.entity.AudioGenerationJobEntity
import com.aistorystudio.app.core.database.entity.AudioTrackEntity
import com.aistorystudio.app.core.database.entity.CharacterEntity
import com.aistorystudio.app.core.database.entity.CharacterImageEntity
import com.aistorystudio.app.core.database.entity.ImageGenerationJobEntity
import com.aistorystudio.app.core.database.entity.MediaAssetEntity
import com.aistorystudio.app.core.database.entity.ProjectEntity
import com.aistorystudio.app.core.database.entity.ProviderConfigEntity
import com.aistorystudio.app.core.database.entity.RenderJobEntity
import com.aistorystudio.app.core.database.entity.RenderPresetEntity
import com.aistorystudio.app.core.database.entity.SceneAudioEntity
import com.aistorystudio.app.core.database.entity.SceneEntity
import com.aistorystudio.app.core.database.entity.SceneImageEntity
import com.aistorystudio.app.core.database.entity.SceneSoundEffectEntity
import com.aistorystudio.app.core.database.entity.SubtitleSegmentEntity
import com.aistorystudio.app.core.database.entity.VideoTimelineEntity
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.AssetType
import com.aistorystudio.app.domain.model.AudioGenerationJobRecord
import com.aistorystudio.app.domain.model.AudioJobStatus
import com.aistorystudio.app.domain.model.AudioTrackItem
import com.aistorystudio.app.domain.model.AudioTrackType
import com.aistorystudio.app.domain.model.CharacterImageCandidate
import com.aistorystudio.app.domain.model.CharacterProfile
import com.aistorystudio.app.domain.model.ColorEffectPreset
import com.aistorystudio.app.domain.model.ConnectionState
import com.aistorystudio.app.domain.model.ExportResolution
import com.aistorystudio.app.domain.model.ImageGenerationJobRecord
import com.aistorystudio.app.domain.model.ImageJobStatus
import com.aistorystudio.app.domain.model.ImageJobType
import com.aistorystudio.app.domain.model.ImageSourceType
import com.aistorystudio.app.domain.model.MediaAsset
import com.aistorystudio.app.domain.model.MediaAssetStatus
import com.aistorystudio.app.domain.model.MotionPreset
import com.aistorystudio.app.domain.model.ProjectStatus
import com.aistorystudio.app.domain.model.ProviderConfig
import com.aistorystudio.app.domain.model.RenderJobRecord
import com.aistorystudio.app.domain.model.RenderJobStatus
import com.aistorystudio.app.domain.model.RenderPresetConfig
import com.aistorystudio.app.domain.model.SceneAudioCandidate
import com.aistorystudio.app.domain.model.SceneImageCandidate
import com.aistorystudio.app.domain.model.SceneSoundEffectBinding
import com.aistorystudio.app.domain.model.SceneStatus
import com.aistorystudio.app.domain.model.SfxCategory
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryProject
import com.aistorystudio.app.domain.model.StoryScene
import com.aistorystudio.app.domain.model.StoryStyle
import com.aistorystudio.app.domain.model.StoryTone
import com.aistorystudio.app.domain.model.SubtitleSegment
import com.aistorystudio.app.domain.model.SubtitleStyleConfig
import com.aistorystudio.app.domain.model.TimelineSceneItem
import com.aistorystudio.app.domain.model.TransitionPreset
import com.aistorystudio.app.domain.model.VisualStyleOption
import org.json.JSONArray
import org.json.JSONObject

fun ProjectEntity.toDomain(
    scenes: List<StoryScene> = emptyList(),
    characters: List<CharacterProfile> = emptyList(),
    mediaAssets: List<MediaAsset> = emptyList()
): StoryProject = StoryProject(
    id = id,
    title = title,
    storyIdea = storyIdea,
    language = StoryLanguage.fromName(language),
    targetDurationSeconds = targetDuration,
    aspectRatio = aspectRatio,
    storyStyle = StoryStyle.fromName(storyStyle),
    customStyleLabel = customStyleLabel,
    storyTone = StoryTone.fromName(storyTone),
    targetAudience = targetAudience,
    additionalInstructions = additionalInstructions,
    fullStory = fullStory,
    storySummary = storySummary,
    isStoryApproved = isStoryApproved,
    isMockGenerated = isMockGenerated,
    lastGenerationProvider = lastGenerationProvider,
    lastGenerationModel = lastGenerationModel,
    projectStatus = ProjectStatus.fromName(projectStatus),
    createdAt = createdAt,
    updatedAt = updatedAt,
    scenes = scenes,
    characters = characters,
    mediaAssets = mediaAssets
)

fun CharacterEntity.toDomain(): CharacterProfile = CharacterProfile(
    id = id,
    projectId = projectId,
    characterKey = characterKey,
    name = name,
    role = role,
    ageDescription = ageDescription,
    genderDescription = genderDescription,
    appearance = appearance,
    skinTone = skinTone,
    faceShape = faceShape,
    eyeDescription = eyeDescription,
    hairstyle = hairstyle,
    bodyShape = bodyShape,
    heightDescription = heightDescription,
    clothing = clothing,
    clothingColors = clothingColors,
    distinctiveFeatures = distinctiveFeatures,
    personality = personality,
    emotionalCharacteristics = emotionalCharacteristics,
    relationshipsSummary = relationshipsSummary,
    referenceImagePath = referenceImagePath
)

fun CharacterProfile.toEntity(projectIdOverride: Long = projectId): CharacterEntity = CharacterEntity(
    id = id,
    projectId = projectIdOverride,
    name = name,
    ageDescription = ageDescription,
    appearance = appearance,
    hairstyle = hairstyle,
    clothing = clothing,
    skinTone = skinTone,
    bodyShape = bodyShape,
    distinctiveFeatures = distinctiveFeatures,
    referenceImagePath = referenceImagePath,
    characterKey = characterKey,
    role = role,
    genderDescription = genderDescription,
    faceShape = faceShape,
    eyeDescription = eyeDescription,
    heightDescription = heightDescription,
    clothingColors = clothingColors,
    personality = personality,
    emotionalCharacteristics = emotionalCharacteristics,
    relationshipsSummary = relationshipsSummary
)

fun SceneEntity.toDomain(): StoryScene {
    val parsedIds = runCatching {
        val arr = JSONArray(characterIdsJson)
        (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
    }.getOrDefault(emptyList())
    return StoryScene(
        id = id,
        projectId = projectId,
        sceneNumber = sceneNumber,
        title = title,
        sceneSummary = sceneSummary,
        description = description,
        narration = narration,
        dialogueText = dialogueText,
        characterIds = parsedIds,
        characterActions = characterActions,
        environment = environment,
        location = location,
        timeOfDay = timeOfDay,
        mood = mood,
        lighting = lighting,
        cameraDirection = cameraDirection,
        cameraAngle = cameraAngle,
        cameraMovement = cameraMovement,
        visualDescription = visualDescription,
        imagePrompt = imagePrompt,
        negativeImagePrompt = negativeImagePrompt.ifBlank { StoryScene.DEFAULT_NEGATIVE_IMAGE_PROMPT },
        estimatedDurationSeconds = duration,
        actualAudioDurationMs = actualAudioDurationMs,
        transitionSuggestion = transitionSuggestion,
        sceneStatus = SceneStatus.fromName(sceneStatus),
        characterProfileJson = characterProfileJson
    )
}

fun StoryScene.toEntity(projectIdOverride: Long = projectId): SceneEntity {
    val idsJson = JSONArray().apply {
        characterIds.forEach { put(it) }
    }.toString()
    return SceneEntity(
        id = id,
        projectId = projectIdOverride,
        sceneNumber = sceneNumber,
        title = title,
        description = description,
        narration = narration,
        imagePrompt = imagePrompt,
        duration = estimatedDurationSeconds,
        characterProfileJson = characterProfileJson,
        environment = environment,
        mood = mood,
        cameraDirection = cameraDirection,
        sceneStatus = sceneStatus.name,
        sceneSummary = sceneSummary,
        dialogueText = dialogueText,
        characterIdsJson = idsJson,
        characterActions = characterActions,
        location = location,
        timeOfDay = timeOfDay,
        lighting = lighting,
        cameraAngle = cameraAngle,
        cameraMovement = cameraMovement,
        visualDescription = visualDescription,
        negativeImagePrompt = negativeImagePrompt,
        transitionSuggestion = transitionSuggestion,
        actualAudioDurationMs = actualAudioDurationMs
    )
}

fun MediaAssetEntity.toDomain(): MediaAsset = MediaAsset(
    id = id,
    projectId = projectId,
    sceneId = sceneId,
    assetType = AssetType.fromName(assetType),
    localPath = localPath,
    durationMs = duration,
    status = MediaAssetStatus.fromName(status),
    createdAt = createdAt
)

fun ProviderConfigEntity.toDomain(
    providerId: AiProviderId,
    maskedSecret: String,
    hasSecret: Boolean
): ProviderConfig = ProviderConfig(
    providerId = providerId,
    selectedModel = selectedModel,
    enabled = enabled,
    lastTestedAt = lastTestedAt,
    connectionStatus = ConnectionState.fromName(connectionStatus),
    maskedSecret = maskedSecret,
    hasSecretSaved = hasSecret,
    authCheckPassed = authCheckPassed,
    generationCheckPassed = generationCheckPassed,
    lastErrorMessageMy = lastErrorMessageMy,
    lastTestPreview = lastTestPreview
)

fun CharacterImageEntity.toDomain(): CharacterImageCandidate = CharacterImageCandidate(
    id = id,
    characterId = characterId,
    projectId = projectId,
    localPath = localPath,
    imageUrl = imageUrl,
    providerName = providerName,
    modelName = modelName,
    width = width,
    height = height,
    fileSizeBytes = fileSize,
    mimeType = mimeType,
    sourceType = ImageSourceType.fromName(sourceType),
    isApproved = isApproved,
    isPrimary = isPrimary,
    createdAt = createdAt
)

fun SceneImageEntity.toDomain(): SceneImageCandidate = SceneImageCandidate(
    id = id,
    sceneId = sceneId,
    projectId = projectId,
    localPath = localPath,
    imageUrl = imageUrl,
    providerName = providerName,
    modelName = modelName,
    prompt = prompt,
    negativePrompt = negativePrompt,
    artStyle = VisualStyleOption.fromName(artStyle),
    width = width,
    height = height,
    fileSizeBytes = fileSize,
    mimeType = mimeType,
    sourceType = ImageSourceType.fromName(sourceType),
    status = status,
    isApproved = isApproved,
    isPrimary = isPrimary,
    createdAt = createdAt
)

fun ImageGenerationJobEntity.toDomain(): ImageGenerationJobRecord = ImageGenerationJobRecord(
    id = id,
    projectId = projectId,
    sceneId = sceneId,
    characterId = characterId,
    jobType = ImageJobType.fromName(jobType),
    providerName = providerName,
    modelName = modelName,
    promptUsed = promptUsed,
    negativePromptUsed = negativePromptUsed,
    artStyle = VisualStyleOption.fromName(artStyle),
    workRequestId = workRequestId,
    status = ImageJobStatus.fromName(status),
    errorMessage = errorMessage,
    createdAt = createdAt,
    completedAt = completedAt
)

fun SceneAudioEntity.toDomain(): SceneAudioCandidate = SceneAudioCandidate(
    id = id,
    projectId = projectId,
    sceneId = sceneId,
    narrationText = narrationText,
    localAudioPath = localAudioPath,
    providerName = providerName,
    voiceId = voiceId,
    actualDurationMs = actualDurationMs,
    sampleRate = sampleRate,
    channelCount = channelCount,
    audioFormat = audioFormat,
    fileSizeBytes = fileSize,
    status = status,
    isApproved = isApproved,
    isPrimary = isPrimary,
    volume = volume,
    createdAt = createdAt
)

fun AudioTrackEntity.toDomain(): AudioTrackItem = AudioTrackItem(
    id = id,
    projectId = projectId,
    trackType = AudioTrackType.fromName(trackType),
    category = SfxCategory.fromName(category),
    localPath = localPath,
    displayName = displayName,
    sourceLicenseInfo = sourceLicenseInfo,
    durationMs = durationMs,
    startPositionMs = startPositionMs,
    endPositionMs = endPositionMs,
    volume = volume,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    isLooping = isLooping,
    isMuted = isMuted,
    createdAt = createdAt
)

fun AudioTrackItem.toEntity(): AudioTrackEntity = AudioTrackEntity(
    id = id,
    projectId = projectId,
    trackType = trackType.name,
    category = category.name,
    localPath = localPath,
    displayName = displayName,
    sourceLicenseInfo = sourceLicenseInfo,
    durationMs = durationMs,
    startPositionMs = startPositionMs,
    endPositionMs = endPositionMs,
    volume = volume,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    isLooping = isLooping,
    isMuted = isMuted,
    createdAt = createdAt
)

fun SceneSoundEffectEntity.toDomain(): SceneSoundEffectBinding = SceneSoundEffectBinding(
    id = id,
    projectId = projectId,
    sceneId = sceneId,
    audioTrackId = audioTrackId,
    timelinePositionMs = timelinePositionMs,
    volume = volume,
    enabled = enabled
)

fun SceneSoundEffectBinding.toEntity(): SceneSoundEffectEntity = SceneSoundEffectEntity(
    id = id,
    projectId = projectId,
    sceneId = sceneId,
    audioTrackId = audioTrackId,
    timelinePositionMs = timelinePositionMs,
    volume = volume,
    enabled = enabled
)

fun AudioGenerationJobEntity.toDomain(): AudioGenerationJobRecord = AudioGenerationJobRecord(
    id = id,
    projectId = projectId,
    sceneId = sceneId,
    voiceId = voiceId,
    speakingRate = speakingRate,
    providerName = providerName,
    workRequestId = workRequestId,
    status = AudioJobStatus.fromName(status),
    errorMessage = errorMessage,
    createdAt = createdAt,
    completedAt = completedAt
)

fun VideoTimelineEntity.toDomain(
    sceneTitle: String = "",
    imagePath: String? = null,
    audioPath: String? = null,
    actualAudioDurationMs: Long = 0L
): TimelineSceneItem {
    val zoomFactor = runCatching {
        JSONObject(motionSettingsJson).optDouble("zoomFactor", 1.08).toFloat()
    }.getOrDefault(1.08f)
    return TimelineSceneItem(
        id = id,
        projectId = projectId,
        sceneId = sceneId,
        sceneOrder = sceneOrder,
        sceneTitle = sceneTitle,
        imagePath = imagePath,
        audioPath = audioPath,
        actualAudioDurationMs = actualAudioDurationMs,
        startMs = startMs,
        endMs = endMs,
        motionPreset = MotionPreset.fromName(motionType),
        customZoomFactor = zoomFactor,
        transitionIn = TransitionPreset.fromName(transitionIn),
        transitionOut = TransitionPreset.fromName(transitionOut),
        transitionDurationMs = transitionDurationMs
    )
}

fun TimelineSceneItem.toEntity(): VideoTimelineEntity {
    val motionJson = JSONObject().apply {
        put("zoomFactor", customZoomFactor.toDouble())
        put("panX", motionPreset.panXDelta.toDouble())
        put("panY", motionPreset.panYDelta.toDouble())
    }.toString()
    return VideoTimelineEntity(
        id = id,
        projectId = projectId,
        sceneId = sceneId,
        sceneOrder = sceneOrder,
        startMs = startMs,
        endMs = endMs,
        motionType = motionPreset.name,
        motionSettingsJson = motionJson,
        transitionIn = transitionIn.name,
        transitionOut = transitionOut.name,
        transitionDurationMs = transitionDurationMs
    )
}

fun SubtitleStyleConfig.toJson(): String = JSONObject().apply {
    put("enabled", enabled)
    put("textColorArgb", textColorArgb)
    put("outlineColorArgb", outlineColorArgb)
    put("fontSizeSp", fontSizeSp.toDouble())
    put("bottomMarginFraction", bottomMarginFraction.toDouble())
    put("outlineWidthPx", outlineWidthPx.toDouble())
    put("backgroundOpacity", backgroundOpacity.toDouble())
    put("lineSpacingExtra", lineSpacingExtra.toDouble())
    put("fontChoice", fontChoice)
}.toString()

fun parseSubtitleStyleConfig(raw: String): SubtitleStyleConfig {
    if (raw.isBlank() || raw == "{}") return SubtitleStyleConfig()
    return runCatching {
        val obj = JSONObject(raw)
        SubtitleStyleConfig(
            enabled = obj.optBoolean("enabled", true),
            textColorArgb = obj.optInt("textColorArgb", 0xFFF5F1E8.toInt()),
            outlineColorArgb = obj.optInt("outlineColorArgb", 0xFF000000.toInt()),
            fontSizeSp = obj.optDouble("fontSizeSp", 22.0).toFloat(),
            bottomMarginFraction = obj.optDouble("bottomMarginFraction", 0.09).toFloat(),
            outlineWidthPx = obj.optDouble("outlineWidthPx", 4.0).toFloat(),
            backgroundOpacity = obj.optDouble("backgroundOpacity", 0.25).toFloat(),
            lineSpacingExtra = obj.optDouble("lineSpacingExtra", 6.0).toFloat(),
            fontChoice = obj.optString("fontChoice", "noto_sans_myanmar")
        )
    }.getOrDefault(SubtitleStyleConfig())
}

fun SubtitleSegmentEntity.toDomain(): SubtitleSegment = SubtitleSegment(
    id = id,
    projectId = projectId,
    sceneId = sceneId,
    text = text,
    startMs = startMs,
    endMs = endMs,
    style = parseSubtitleStyleConfig(styleJson)
)

fun SubtitleSegment.toEntity(): SubtitleSegmentEntity = SubtitleSegmentEntity(
    id = id,
    projectId = projectId,
    sceneId = sceneId,
    text = text,
    startMs = startMs,
    endMs = endMs,
    styleJson = style.toJson()
)

fun RenderPresetEntity.toDomain(): RenderPresetConfig {
    val preset = ColorEffectPreset.fromName(presetName)
    return runCatching {
        val obj = JSONObject(presetSettingsJson)
        val subObj = obj.optJSONObject("subtitleStyle")?.toString() ?: "{}"
        RenderPresetConfig(
            projectId = projectId,
            colorPreset = preset,
            effectsEnabled = obj.optBoolean("effectsEnabled", true),
            brightnessOffset = obj.optDouble("brightnessOffset", preset.brightness.toDouble()).toFloat(),
            contrastFactor = obj.optDouble("contrastFactor", preset.contrast.toDouble()).toFloat(),
            saturationFactor = obj.optDouble("saturationFactor", preset.saturation.toDouble()).toFloat(),
            warmthOffset = obj.optDouble("warmthOffset", preset.warmth.toDouble()).toFloat(),
            vignetteStrength = obj.optDouble("vignetteStrength", preset.vignette.toDouble()).toFloat(),
            exportResolution = ExportResolution.fromLabel(obj.optString("exportResolution", ExportResolution.HD_720P.name)),
            frameRate = obj.optInt("frameRate", 30),
            includeSubtitles = obj.optBoolean("includeSubtitles", true),
            includeNarration = obj.optBoolean("includeNarration", true),
            includeBgm = obj.optBoolean("includeBgm", true),
            includeSfx = obj.optBoolean("includeSfx", true),
            subtitleStyle = parseSubtitleStyleConfig(subObj)
        )
    }.getOrDefault(RenderPresetConfig(projectId = projectId, colorPreset = preset))
}

fun RenderPresetConfig.toEntity(): RenderPresetEntity {
    val settingsJson = JSONObject().apply {
        put("effectsEnabled", effectsEnabled)
        put("brightnessOffset", brightnessOffset.toDouble())
        put("contrastFactor", contrastFactor.toDouble())
        put("saturationFactor", saturationFactor.toDouble())
        put("warmthOffset", warmthOffset.toDouble())
        put("vignetteStrength", vignetteStrength.toDouble())
        put("exportResolution", exportResolution.name)
        put("frameRate", frameRate)
        put("includeSubtitles", includeSubtitles)
        put("includeNarration", includeNarration)
        put("includeBgm", includeBgm)
        put("includeSfx", includeSfx)
        put("subtitleStyle", JSONObject(subtitleStyle.toJson()))
    }.toString()
    return RenderPresetEntity(
        projectId = projectId,
        presetName = colorPreset.name,
        presetSettingsJson = settingsJson
    )
}

fun RenderJobEntity.toDomain(): RenderJobRecord = RenderJobRecord(
    id = id,
    projectId = projectId,
    workRequestId = workRequestId,
    status = RenderJobStatus.fromName(status),
    outputPath = outputPath,
    resolution = resolution,
    frameRate = frameRate,
    durationMs = durationMs,
    fileSizeBytes = fileSize,
    progressFraction = progress,
    errorMessage = errorMessage,
    renderLogs = renderLogs,
    createdAt = createdAt,
    completedAt = completedAt
)
