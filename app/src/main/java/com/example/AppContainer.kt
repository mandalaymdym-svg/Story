package com.example

import android.content.Context
import com.example.ai.GeminiRestStoryProvider
import com.example.ai.GroqStoryWriterProvider
import com.example.ai.HuggingFaceImageProvider
import com.example.ai.ImageGenerationRouter
import com.example.ai.LocalMockStoryProvider
import com.example.ai.NaraMiniTtsProvider
import com.example.ai.PollinationsImageProvider
import com.example.ai.StoryWriterRouter
import com.example.ai.VoiceoverGeneratorProvider
import com.example.data.SettingsRepository
import com.example.data.StoryProjectRepository
import com.example.database.StoryMakerDatabase
import com.example.domain.GenerateStoryUseCase
import com.example.network.GradioNaraTtsClient
import com.example.network.NetworkClientFactory

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    private val database: StoryMakerDatabase by lazy {
        StoryMakerDatabase.getInstance(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext).also { repo ->
            NetworkClientFactory.configureHfTokenResolver {
                repo.resolveEffectiveKey(com.example.domain.ManagedApiKeyProvider.HUGGING_FACE)
            }
        }
    }

    val storyProjectRepository: StoryProjectRepository by lazy {
        StoryProjectRepository(database.storyProjectDao())
    }

    private val geminiProvider by lazy {
        GeminiRestStoryProvider(
            geminiApiService = NetworkClientFactory.geminiApiService,
            settingsRepository = settingsRepository
        )
    }

    private val groqProvider by lazy {
        GroqStoryWriterProvider(
            groqApiService = NetworkClientFactory.groqApiService,
            settingsRepository = settingsRepository
        )
    }

    private val localDemoProvider by lazy { LocalMockStoryProvider() }

    val storyWriterRouter: StoryWriterRouter by lazy {
        StoryWriterRouter(
            geminiProvider = geminiProvider,
            groqProvider = groqProvider,
            localDemoProvider = localDemoProvider
        )
    }

    val generateStoryUseCase: GenerateStoryUseCase by lazy {
        GenerateStoryUseCase(
            router = storyWriterRouter,
            projectRepository = storyProjectRepository,
            settingsRepository = settingsRepository
        )
    }

    private val pollinationsImageProvider by lazy {
        PollinationsImageProvider(
            context = appContext,
            pollinationsApi = NetworkClientFactory.pollinationsImageApi
        )
    }

    private val huggingFaceImageProvider by lazy {
        HuggingFaceImageProvider(
            context = appContext,
            huggingFaceApi = NetworkClientFactory.huggingFaceImageApi
        )
    }

    val imageGenerationRouter: ImageGenerationRouter by lazy {
        ImageGenerationRouter(
            pollinationsProvider = pollinationsImageProvider,
            huggingFaceProvider = huggingFaceImageProvider
        )
    }

    private val gradioNaraTtsClient by lazy {
        GradioNaraTtsClient(
            httpClient = NetworkClientFactory.mediaHttpClient,
            baseUrl = com.example.domain.AiProviderConfig.HF_NARA_SPACE_BASE_URL,
            tokenProvider = {
                settingsRepository.resolveEffectiveKey(com.example.domain.ManagedApiKeyProvider.HUGGING_FACE)
            }
        )
    }

    val voiceoverProvider: VoiceoverGeneratorProvider by lazy {
        NaraMiniTtsProvider(
            context = appContext,
            gradioClient = gradioNaraTtsClient
        )
    }

    val aiConnectionTester: com.example.ai.AiConnectionTester by lazy {
        com.example.ai.AiConnectionTester(
            context = appContext,
            settingsRepository = settingsRepository,
            groqApiService = NetworkClientFactory.groqApiService,
            geminiApiService = NetworkClientFactory.geminiApiService,
            gradioTtsClient = gradioNaraTtsClient
        )
    }

    val storyVideoRenderer: com.example.video.StoryVideoRenderer by lazy {
        com.example.video.StoryVideoRenderer(context = appContext)
    }

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun getInstance(context: Context): AppContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppContainer(context).also { INSTANCE = it }
            }
        }
    }
}
