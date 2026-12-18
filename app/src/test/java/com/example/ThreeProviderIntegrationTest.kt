package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiConnectionTester
import com.example.ai.StoryGenerationResult
import com.example.ai.StoryWriterProvider
import com.example.ai.StoryWriterRouter
import com.example.data.SecureKeyStore
import com.example.data.SettingsRepository
import com.example.domain.AiProviderConfig
import com.example.domain.AiProviderType
import com.example.domain.GeneratedScenePayload
import com.example.domain.GeneratedStoryPayload
import com.example.domain.ManagedApiKeyProvider
import com.example.domain.ProviderConnectionState
import com.example.domain.StoryGenerationRequest
import com.example.domain.StoryLanguage
import com.example.network.GeminiApiService
import com.example.network.GeminiCandidate
import com.example.network.GeminiContent
import com.example.network.GeminiGenerateRequest
import com.example.network.GeminiGenerateResponse
import com.example.network.GeminiModelInfo
import com.example.network.GeminiModelsResponse
import com.example.network.GeminiPart
import com.example.network.GradioNaraTtsClient
import com.example.network.GroqApiService
import com.example.network.GroqChatRequest
import com.example.network.GroqChatResponse
import com.example.network.GroqChoice
import com.example.network.GroqChoiceMessage
import com.example.network.GroqModelItem
import com.example.network.GroqModelsResponse
import com.example.utils.SecuritySanitizer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThreeProviderIntegrationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `secure key store encrypts keys and does not store plaintext in shared preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val keyStore = SecureKeyStore(context)

        val secretGroq = "gsk_test_secret_1234567890abcdef"
        val secretGemini = "AIzaSyTestSecretKey1234567890"
        val secretHf = "hf_testSecretToken1234567890"

        keyStore.saveKey(ManagedApiKeyProvider.GROQ, secretGroq)
        keyStore.saveKey(ManagedApiKeyProvider.GEMINI, secretGemini)
        keyStore.saveKey(ManagedApiKeyProvider.HUGGING_FACE, secretHf)

        assertEquals(secretGroq, keyStore.getKey(ManagedApiKeyProvider.GROQ))
        assertEquals(secretGemini, keyStore.getKey(ManagedApiKeyProvider.GEMINI))
        assertEquals(secretHf, keyStore.getKey(ManagedApiKeyProvider.HUGGING_FACE))

        // Verify stored preference values are encrypted ciphertext, not plaintext keys
        val rawPrefs = context.getSharedPreferences("ai_story_maker_encrypted_keys", Context.MODE_PRIVATE)
        val rawGroqStored = rawPrefs.getString("enc_groq_key", "").orEmpty()
        assertTrue(rawGroqStored.contains(":"))
        assertNotEquals(secretGroq, rawGroqStored)
        assertFalse(rawGroqStored.contains(secretGroq))

        keyStore.clearKey(ManagedApiKeyProvider.GROQ)
        keyStore.clearKey(ManagedApiKeyProvider.GEMINI)
        keyStore.clearKey(ManagedApiKeyProvider.HUGGING_FACE)
        assertEquals("", keyStore.getKey(ManagedApiKeyProvider.GROQ))
    }

    @Test
    fun `security sanitizer redacts api keys and bearer tokens from error messages`() {
        val fakeGroq = "gsk_superSecretValue987654321"
        val fakeGemini = "AIzaSyFakeSecretValue987654321"
        val fakeHf = "hf_fakeTokenValue987654321"

        val rawError = "Auth failed for $fakeGroq, key=$fakeGemini, Authorization: Bearer $fakeHf"
        val sanitized = SecuritySanitizer.sanitizeErrorMessage(rawError, fakeGroq, fakeGemini, fakeHf)

        assertFalse(sanitized.contains(fakeGroq))
        assertFalse(sanitized.contains(fakeGemini))
        assertFalse(sanitized.contains(fakeHf))
        assertTrue(sanitized.contains("[REDACTED_KEY]"))

        assertEquals("gsk_••••4321", SecuritySanitizer.maskApiKey(fakeGroq))
    }

    @Test
    fun `free plan guard blocks paid and non-allowlisted models when freeOnlyMode is enabled`() {
        assertTrue(
            AiProviderConfig.isModelAllowedUnderFreeProtection(
                provider = ManagedApiKeyProvider.GROQ,
                modelId = AiProviderConfig.GROQ_PRIMARY_FREE_MODEL,
                freeOnlyMode = true
            )
        )
        assertFalse(
            AiProviderConfig.isModelAllowedUnderFreeProtection(
                provider = ManagedApiKeyProvider.GROQ,
                modelId = "custom-paid-ultra-model",
                freeOnlyMode = true
            )
        )
        assertTrue(
            AiProviderConfig.isModelAllowedUnderFreeProtection(
                provider = ManagedApiKeyProvider.GEMINI,
                modelId = AiProviderConfig.GEMINI_PRIMARY_FREE_MODEL,
                freeOnlyMode = true
            )
        )
        assertFalse(
            AiProviderConfig.isModelAllowedUnderFreeProtection(
                provider = ManagedApiKeyProvider.GEMINI,
                modelId = "gemini-2.5-pro-ultra",
                freeOnlyMode = true
            )
        )
    }

    @Test
    fun `story writer router falls back only to designated free backup and never silent demo`() = runTest {
        val samplePayload = GeneratedStoryPayload(
            title = "စမ်းသပ်ပုံပြင်",
            fullStory = "တစ်ခါတုန်းက",
            masterCharacterDescription = "Boy",
            scenes = List(6) { idx ->
                GeneratedScenePayload(
                    sceneNumber = idx + 1,
                    sceneTitle = "အခန်း ${idx + 1}",
                    sceneDescription = "desc",
                    narrationText = "narration",
                    imagePrompt = "prompt",
                    estimatedDurationSeconds = 8,
                    characterDescription = "Boy",
                    environmentDescription = "Village",
                    cameraDirection = "Wide",
                    moodAndEmotion = "Happy"
                )
            }
        )

        val failingGroq = object : StoryWriterProvider {
            override val providerType = AiProviderType.GROQ_API
            override suspend fun generateStory(
                request: StoryGenerationRequest,
                onStreamingProgress: (String) -> Unit
            ): StoryGenerationResult = StoryGenerationResult.RateLimited(30, "Groq 429")
        }
        val workingGemini = object : StoryWriterProvider {
            override val providerType = AiProviderType.GEMINI_FREE
            override suspend fun generateStory(
                request: StoryGenerationRequest,
                onStreamingProgress: (String) -> Unit
            ): StoryGenerationResult = StoryGenerationResult.Success(
                payload = samplePayload,
                providerUsed = AiProviderType.GEMINI_FREE,
                isDemoResult = false
            )
        }
        val demoSpy = object : StoryWriterProvider {
            override val providerType = AiProviderType.LOCAL_DEMO
            override suspend fun generateStory(
                request: StoryGenerationRequest,
                onStreamingProgress: (String) -> Unit
            ): StoryGenerationResult = error("Demo fallback should NEVER be invoked automatically!")
        }

        val router = StoryWriterRouter(
            geminiProvider = workingGemini,
            groqProvider = failingGroq,
            localDemoProvider = demoSpy
        )
        val req = StoryGenerationRequest("ကြွက်သေ", 60, StoryLanguage.MYANMAR)

        // When backup is Gemini Free -> returns Gemini result
        val routed = router.generateStory(
            providerType = AiProviderType.GROQ_API,
            request = req,
            backupProviderType = AiProviderType.GEMINI_FREE
        )
        assertTrue(routed is StoryGenerationResult.Success)
        assertFalse((routed as StoryGenerationResult.Success).isDemoResult)

        // When backup is disabled (null) -> preserves primary failure and never calls Demo
        val noBackup = router.generateStory(
            providerType = AiProviderType.GROQ_API,
            request = req,
            backupProviderType = null
        )
        assertTrue(noBackup is StoryGenerationResult.RateLimited)
    }

    @Test
    fun `connection tester requires both connection check and real generation check before marking connected`() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = SettingsRepository(context)
            repo.saveManagedApiKey(ManagedApiKeyProvider.GROQ, "gsk_valid_key_1234567890")
            repo.saveManagedApiKey(ManagedApiKeyProvider.GEMINI, "AIzaSyValidKey1234567890")
            repo.saveManagedApiKey(ManagedApiKeyProvider.HUGGING_FACE, "hf_validToken1234567890")

            var groqGenerationCode = 200
            var geminiGenerationCode = 200
            var hfAudioCode = 200

            val fakeGroq = object : GroqApiService {
                override suspend fun listModels(authorization: String): Response<GroqModelsResponse> {
                    return Response.success(
                        GroqModelsResponse(listOf(GroqModelItem(id = AiProviderConfig.GROQ_PRIMARY_FREE_MODEL, active = true)))
                    )
                }

                override suspend fun createChatCompletion(
                    authorization: String,
                    request: GroqChatRequest
                ): Response<GroqChatResponse> {
                    return if (groqGenerationCode == 200) {
                        Response.success(
                            GroqChatResponse(
                                id = "chat_1",
                                choices = listOf(
                                    GroqChoice(
                                        0,
                                        GroqChoiceMessage("assistant", "{\"sampleStory\":\"ကြယ်လေးတစ်ပွင့်\"}")
                                    )
                                )
                            )
                        )
                    } else {
                        Response.error(
                            "rate limited gsk_valid_key_1234567890".toResponseBody("text/plain".toMediaType()),
                            okhttp3.Response.Builder()
                                .request(Request.Builder().url("https://api.groq.com/openai/v1/chat/completions").build())
                                .protocol(Protocol.HTTP_1_1)
                                .code(groqGenerationCode)
                                .message("Rate Limited")
                                .header("Retry-After", "45")
                                .build()
                        )
                    }
                }
            }

            val fakeGemini = object : GeminiApiService {
                override suspend fun listModels(apiKey: String): Response<GeminiModelsResponse> {
                    return Response.success(
                        GeminiModelsResponse(
                            listOf(GeminiModelInfo(name = "models/${AiProviderConfig.GEMINI_PRIMARY_FREE_MODEL}"))
                        )
                    )
                }

                override suspend fun generateContent(
                    model: String,
                    apiKey: String,
                    request: GeminiGenerateRequest
                ): Response<GeminiGenerateResponse> {
                    return if (geminiGenerationCode == 200) {
                        Response.success(
                            GeminiGenerateResponse(
                                listOf(GeminiCandidate(GeminiContent("model", listOf(GeminiPart("{\"text\":\"မင်္ဂလာပါ\"}")))))
                            )
                        )
                    } else {
                        Response.error(
                            "quota exceeded".toResponseBody("text/plain".toMediaType()),
                            okhttp3.Response.Builder()
                                .request(Request.Builder().url("https://generativelanguage.googleapis.com/v1beta/models").build())
                                .protocol(Protocol.HTTP_1_1)
                                .code(geminiGenerationCode)
                                .message("Quota")
                                .header("Retry-After", "60")
                                .build()
                        )
                    }
                }
            }

            val fakeHfClient = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val req = chain.request()
                    val url = req.url.toString()
                    val (code, bodyBytes, contentType) = when {
                        url.contains("whoami-v2") -> {
                            Triple(200, """{"name":"tester_user"}""".toByteArray(), "application/json")
                        }
                        url.contains("/gradio_api/info") -> {
                            val infoJson = """
                                {
                                  "named_endpoints": {
                                    "/synthesize": {
                                      "parameters": [
                                        {"parameter_name": "text", "label": "Text", "type": {"type": "string"}, "parameter_has_default": false},
                                        {"parameter_name": "voice", "label": "Voice", "type": {"type": "string", "enum": ["shoon"]}, "parameter_has_default": true, "parameter_default": "shoon"},
                                        {"parameter_name": "speed", "label": "Speed", "type": {"type": "number"}, "parameter_has_default": true, "parameter_default": 1.0}
                                      ]
                                    }
                                  }
                                }
                            """.trimIndent()
                            Triple(200, infoJson.toByteArray(), "application/json")
                        }
                        url.endsWith("/gradio_api/call/synthesize") -> {
                            if (hfAudioCode == 429) {
                                Triple(429, "rate limit".toByteArray(), "text/plain")
                            } else {
                                Triple(200, """{"event_id":"evt_123"}""".toByteArray(), "application/json")
                            }
                        }
                        url.contains("/gradio_api/call/synthesize/evt_123") -> {
                            val sse = "event: complete\ndata: [{\"path\":\"/tmp/test.wav\"}]\n\n"
                            Triple(200, sse.toByteArray(), "text/event-stream")
                        }
                        url.contains("/gradio_api/file=") -> {
                            val wavHeader = byteArrayOf(
                                'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
                                36, 0, 0, 0, 'W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte()
                            )
                            Triple(200, wavHeader, "audio/wav")
                        }
                        else -> Triple(404, "not found".toByteArray(), "text/plain")
                    }
                    okhttp3.Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(code)
                        .message(if (code == 200) "OK" else "ERR")
                        .body(bodyBytes.toResponseBody(contentType.toMediaType()))
                        .build()
                }
                .build()

            val tester = AiConnectionTester(
                context = context,
                settingsRepository = repo,
                groqApiService = fakeGroq,
                geminiApiService = fakeGemini,
                gradioTtsClient = GradioNaraTtsClient(fakeHfClient) { repo.resolveEffectiveKey(ManagedApiKeyProvider.HUGGING_FACE) }
            )

            // 1. Groq: connection succeeds, generation returns 429 -> MUST be FAILED (NOT CONNECTED)
            groqGenerationCode = 429
            val groqPartial = tester.testProvider(ManagedApiKeyProvider.GROQ)
            assertEquals(ProviderConnectionState.FAILED, groqPartial.diagnostics.connectionState)
            assertTrue(groqPartial.diagnostics.connectionTestPassed)
            assertFalse(groqPartial.diagnostics.generationTestPassed)
            assertEquals(45, groqPartial.diagnostics.retryAfterSeconds)

            // 2. Groq: both connection and generation succeed -> CONNECTED
            groqGenerationCode = 200
            val groqOk = tester.testProvider(ManagedApiKeyProvider.GROQ)
            assertEquals(ProviderConnectionState.CONNECTED, groqOk.diagnostics.connectionState)
            assertTrue(groqOk.diagnostics.connectionTestPassed)
            assertTrue(groqOk.diagnostics.generationTestPassed)
            assertTrue(groqOk.generationPreviewMy.contains("ကြယ်လေး"))

            // 3. Gemini: connection ok, generation 429 -> FAILED
            geminiGenerationCode = 429
            val geminiPartial = tester.testProvider(ManagedApiKeyProvider.GEMINI)
            assertEquals(ProviderConnectionState.FAILED, geminiPartial.diagnostics.connectionState)
            assertTrue(geminiPartial.diagnostics.connectionTestPassed)
            assertFalse(geminiPartial.diagnostics.generationTestPassed)

            // 4. Gemini: both succeed -> CONNECTED
            geminiGenerationCode = 200
            val geminiOk = tester.testProvider(ManagedApiKeyProvider.GEMINI)
            assertEquals(ProviderConnectionState.CONNECTED, geminiOk.diagnostics.connectionState)

            // 5. Hugging Face / Nara Mini V1: both schema + Burmese TTS pass -> CONNECTED
            hfAudioCode = 200
            val hfOk = tester.testProvider(ManagedApiKeyProvider.HUGGING_FACE)
            assertEquals(ProviderConnectionState.CONNECTED, hfOk.diagnostics.connectionState)
            assertTrue(hfOk.diagnostics.connectionTestPassed)
            assertTrue(hfOk.diagnostics.generationTestPassed)

            // Cleanup test keys
            repo.saveManagedApiKey(ManagedApiKeyProvider.GROQ, "")
            repo.saveManagedApiKey(ManagedApiKeyProvider.GEMINI, "")
            repo.saveManagedApiKey(ManagedApiKeyProvider.HUGGING_FACE, "")
        }

    @Test
    fun `ai provider settings screen displays all three providers, free mode dialog, and saves masked key`() {
        composeRule.waitForIdle()

        // Navigate to Settings -> AI Provider & API Keys screen
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_ai_provider_settings_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("provider_card_groq").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify Free Plan Protection & Confirmation Dialog on disabling Free Only Mode
        composeRule.onNodeWithTag("free_only_mode_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_disable_free_mode_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Free Mode ဆက်ထားမည်").performClick()
        composeRule.waitForIdle()

        // Verify Primary & Backup selection chips
        composeRule.onNodeWithTag("primary_story_chip_groq_api").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("backup_story_chip_gemini_free").performScrollTo().assertIsDisplayed()

        // Verify all 3 provider cards exist
        composeRule.onNodeWithTag("provider_card_groq").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("provider_card_gemini").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("provider_card_hugging_face").performScrollTo().assertIsDisplayed()

        // Save a Groq key and verify masked display updates cleanly
        composeRule.onNodeWithTag("api_key_input_groq").performScrollTo()
            .performTextReplacement("gsk_ui_test_key_99887766")
        composeRule.onNodeWithTag("save_key_button_groq").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodes(hasText("သိမ်းထားသော Key: gsk_••••7766"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("connection_status_groq").performScrollTo().assertIsDisplayed()

        // Navigate back cleanly
        composeRule.onNodeWithTag("ai_provider_settings_back").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("open_ai_provider_settings_button")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("open_ai_provider_settings_button").performScrollTo().assertIsDisplayed()
    }
}
