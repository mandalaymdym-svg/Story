package com.aistorystudio.app.di

import com.aistorystudio.app.core.audio.StudioAudioPlayer
import com.aistorystudio.app.core.common.DefaultDispatchersProvider
import com.aistorystudio.app.core.common.DispatchersProvider
import com.aistorystudio.app.core.database.StudioDatabase
import com.aistorystudio.app.core.network.NetworkClientFactory
import com.aistorystudio.app.core.security.SecureSecretStore
import com.aistorystudio.app.data.local.ProjectLocalDataSource
import com.aistorystudio.app.data.local.StudioPreferencesStore
import com.aistorystudio.app.data.remote.AndroidAudioMetadataProvider
import com.aistorystudio.app.data.remote.CustomCompatibleImageProvider
import com.aistorystudio.app.data.remote.GeminiStoryProvider
import com.aistorystudio.app.data.remote.GradioSchemaInspector
import com.aistorystudio.app.data.remote.GroqStoryProvider
import com.aistorystudio.app.data.remote.HuggingFaceImageProvider
import com.aistorystudio.app.data.remote.MockImageGenerationProvider
import com.aistorystudio.app.data.remote.MockStoryGenerationProvider
import com.aistorystudio.app.data.remote.NaraMiniV1Provider
import com.aistorystudio.app.data.remote.PollinationsImageProvider
import com.aistorystudio.app.data.repository.AudioStudioRepositoryImpl
import com.aistorystudio.app.data.repository.ImageStudioRepositoryImpl
import com.aistorystudio.app.data.repository.ProjectRepositoryImpl
import com.aistorystudio.app.data.repository.ProviderSettingsRepositoryImpl
import com.aistorystudio.app.data.repository.StoryGenerationRepositoryImpl
import com.aistorystudio.app.data.repository.VideoStudioRepositoryImpl
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.provider.AudioProvider
import com.aistorystudio.app.domain.provider.TextToSpeechProvider
import com.aistorystudio.app.domain.repository.AudioStudioRepository
import com.aistorystudio.app.domain.repository.ImageStudioRepository
import com.aistorystudio.app.domain.repository.ProjectRepository
import com.aistorystudio.app.domain.repository.ProviderSettingsRepository
import com.aistorystudio.app.domain.repository.StoryGenerationRepository
import com.aistorystudio.app.domain.repository.VideoStudioRepository
import com.aistorystudio.app.domain.usecase.CharacterReferenceResolver
import com.aistorystudio.app.domain.usecase.CreateProjectUseCase
import com.aistorystudio.app.domain.usecase.GenerateStoryUseCase
import com.aistorystudio.app.domain.usecase.ManageProjectsUseCase
import com.aistorystudio.app.domain.usecase.SceneCharacterPromptBuilder
import com.aistorystudio.app.domain.usecase.StoryQualityValidator
import com.aistorystudio.app.domain.usecase.StoryResponseParser
import com.aistorystudio.app.domain.video.AudioSynchronizationEngine
import com.aistorystudio.app.domain.video.ExportManager
import com.aistorystudio.app.domain.video.FFmpegCommandBuilder
import com.aistorystudio.app.domain.video.NativeMediaCodecRenderEngine
import com.aistorystudio.app.domain.video.SceneMotionEngine
import com.aistorystudio.app.domain.video.SubtitleEngine
import com.aistorystudio.app.domain.video.TimelineEngine
import com.aistorystudio.app.domain.video.TransitionEngine
import com.aistorystudio.app.domain.video.VideoCompositionEngine
import com.aistorystudio.app.domain.video.VideoRenderEngine
import com.aistorystudio.app.feature.characters.CharacterStudioViewModel
import com.aistorystudio.app.feature.create.CreateProjectViewModel
import com.aistorystudio.app.feature.editor.StoryEditorViewModel
import com.aistorystudio.app.feature.home.HomeViewModel
import com.aistorystudio.app.feature.images.ImageStudioViewModel
import com.aistorystudio.app.feature.projects.ProjectsViewModel
import com.aistorystudio.app.feature.settings.SettingsViewModel
import com.aistorystudio.app.feature.videoeditor.VideoEditorViewModel
import com.aistorystudio.app.feature.voice.AudioStudioViewModel
import com.aistorystudio.app.worker.ImageGenerationWorker
import com.aistorystudio.app.worker.StudioWorkScheduler
import com.aistorystudio.app.worker.TtsGenerationWorker
import com.aistorystudio.app.worker.VideoRenderWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val coreModule = module {
    single<DispatchersProvider> { DefaultDispatchersProvider() }
    single { SecureSecretStore(androidContext()) }
    single { StudioPreferencesStore(androidContext()) }
    single { NetworkClientFactory() }
    single { StudioAudioPlayer(androidContext()) }
    single { StudioWorkScheduler(androidContext()) }

    single { StudioDatabase.build(androidContext()) }
    single { get<StudioDatabase>().projectDao() }
    single { get<StudioDatabase>().sceneDao() }
    single { get<StudioDatabase>().characterDao() }
    single { get<StudioDatabase>().mediaAssetDao() }
    single { get<StudioDatabase>().providerConfigDao() }
    single { get<StudioDatabase>().characterImageDao() }
    single { get<StudioDatabase>().sceneImageDao() }
    single { get<StudioDatabase>().imageGenerationJobDao() }
    single { get<StudioDatabase>().sceneAudioDao() }
    single { get<StudioDatabase>().audioTrackDao() }
    single { get<StudioDatabase>().sceneSoundEffectDao() }
    single { get<StudioDatabase>().audioGenerationJobDao() }
    single { get<StudioDatabase>().videoTimelineDao() }
    single { get<StudioDatabase>().subtitleSegmentDao() }
    single { get<StudioDatabase>().renderJobDao() }
}

val providersModule = module {
    single { StoryResponseParser() }
    single { StoryQualityValidator() }
    single { CharacterReferenceResolver() }
    single { SceneCharacterPromptBuilder(get()) }
    single { GradioSchemaInspector() }

    single { GroqStoryProvider(get<NetworkClientFactory>().groqApiService, get()) }
    single { GeminiStoryProvider(get<NetworkClientFactory>().geminiApiService, get()) }
    single { MockStoryGenerationProvider() }

    single {
        val secretStore: SecureSecretStore = get()
        val prefsStore: StudioPreferencesStore = get()
        HuggingFaceImageProvider(
            hubService = get<NetworkClientFactory>().huggingFaceHubService,
            imageService = get<NetworkClientFactory>().huggingFaceImageService,
            tokenProvider = { secretStore.getSecret(AiProviderId.HUGGING_FACE) },
            modelIdProvider = { runBlocking { prefsStore.getSnapshot().hfImageModelId } }
        )
    }
    single { PollinationsImageProvider(get<NetworkClientFactory>().pollinationsImageApiService) }
    single {
        val prefsStore: StudioPreferencesStore = get()
        CustomCompatibleImageProvider(
            okHttpClient = get<NetworkClientFactory>().mediaOkHttpClient,
            endpointProvider = { runBlocking { prefsStore.getSnapshot().customImageEndpointUrl } },
            modelIdProvider = { runBlocking { prefsStore.getSnapshot().customImageModelId } }
        )
    }
    single { MockImageGenerationProvider() }

    single<TextToSpeechProvider> {
        NaraMiniV1Provider(
            okHttpClient = get<NetworkClientFactory>().mediaOkHttpClient,
            schemaInspector = get()
        )
    }
    single<AudioProvider> { AndroidAudioMetadataProvider() }
}

val enginesModule = module {
    single { TimelineEngine() }
    single { SceneMotionEngine() }
    single { TransitionEngine() }
    single { SubtitleEngine() }
    single { AudioSynchronizationEngine() }
    single { FFmpegCommandBuilder() }
    single { VideoCompositionEngine() }
    single<VideoRenderEngine> {
        NativeMediaCodecRenderEngine(get(), get(), get(), get(), get(), get())
    }
    single { ExportManager(androidContext()) }
}

val repositoryModule = module {
    single { ProjectLocalDataSource(androidContext(), get(), get(), get(), get()) }
    single<ProjectRepository> { ProjectRepositoryImpl(get()) }
    single<ProviderSettingsRepository> {
        ProviderSettingsRepositoryImpl(
            providerConfigDao = get(),
            secretStore = get(),
            prefsStore = get(),
            groqStoryProvider = get(),
            geminiStoryProvider = get(),
            mockStoryProvider = get(),
            huggingFaceHubService = get<NetworkClientFactory>().huggingFaceHubService
        )
    }
    single<StoryGenerationRepository> {
        StoryGenerationRepositoryImpl(get(), get(), get(), get(), get(), get())
    }
    single<ImageStudioRepository> {
        ImageStudioRepositoryImpl(androidContext(), get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    single<AudioStudioRepository> {
        AudioStudioRepositoryImpl(androidContext(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    single<VideoStudioRepository> {
        VideoStudioRepositoryImpl(get(), get(), get(), get(), get(), get(), get(), get(), get(), get())
    }

    single { CreateProjectUseCase(get()) }
    single { ManageProjectsUseCase(get()) }
    single { GenerateStoryUseCase(get()) }
}

val workerModule = module {
    workerOf(::ImageGenerationWorker)
    workerOf(::TtsGenerationWorker)
    workerOf(::VideoRenderWorker)
}

val viewModelModule = module {
    viewModelOf(::HomeViewModel)
    viewModelOf(::ProjectsViewModel)
    viewModelOf(::CreateProjectViewModel)
    viewModelOf(::StoryEditorViewModel)
    viewModelOf(::CharacterStudioViewModel)
    viewModelOf(::ImageStudioViewModel)
    viewModelOf(::AudioStudioViewModel)
    viewModelOf(::VideoEditorViewModel)
    viewModelOf(::SettingsViewModel)
}

val allStudioModules = listOf(
    coreModule,
    providersModule,
    enginesModule,
    repositoryModule,
    workerModule,
    viewModelModule
)
