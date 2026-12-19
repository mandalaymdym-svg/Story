package com.aistorystudio.app

import com.aistorystudio.app.core.common.SecuritySanitizer
import com.aistorystudio.app.domain.model.AiProviderId
import com.aistorystudio.app.domain.model.StoryLanguage
import com.aistorystudio.app.domain.model.StoryStyle
import com.aistorystudio.app.domain.model.SupportedModelsConfig
import com.aistorystudio.app.domain.model.VisualStyleOption
import com.aistorystudio.app.domain.usecase.StoryPromptEngine
import com.aistorystudio.app.domain.usecase.StoryQualityValidator
import com.aistorystudio.app.domain.usecase.StoryResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoryEngineAndValidationTest {

    private val parser = StoryResponseParser()
    private val validator = StoryQualityValidator()

    private fun sampleValidJson(): String = """
        ```json
        {
          "title": "ပုဂံညနေခင်းက လျှို့ဝှက်စာလိပ်",
          "storySummary": "ပုဂံဘုရားဟောင်းတစ်ဆူတွင် စာလိပ်တစ်ခုတွေ့ရှိပြီး စွန့်စားခန်းစတင်သည်။",
          "fullStory": "မိုးမလင်းမီ ပုဂံမြေပေါ်တွင် မြူခိုးများ ဝေနေသည်။ အာကာနှင့် မေသဉ္ဇာတို့သည် ရှေးဟောင်းစာလိပ်ကို တွေ့ရှိကြပြီး လျှို့ဝှက်ချက်ကို ရှာဖွေရန် စွန့်စားကြသည်။",
          "characters": [
            {
              "characterKey": "char_aung",
              "name": "အာကာ",
              "role": "Protagonist",
              "ageDescription": "22 years old Burmese man",
              "clothing": "navy linen shirt",
              "clothingColors": "navy and cream"
            }
          ],
          "scenes": [
            {
              "sceneNumber": 1,
              "title": "မနက်ခင်း ပုဂံ",
              "description": "Misty sunrise over Bagan pagodas",
              "narration": "မနက်ခင်း မြူခိုးတွေကြား ပုဂံမြေဟာ တိတ်ဆိတ်နေပါတယ်။",
              "characterIds": ["char_aung"],
              "imagePrompt": "Wide shot of misty Bagan sunrise, young Burmese man holding lantern",
              "estimatedDurationSeconds": 10
            },
            {
              "sceneNumber": 2,
              "title": "စာလိပ်ရှာတွေ့ခြင်း",
              "description": "Finding the scroll inside temple niche",
              "narration": "ဘုရားနံရံ အချိုင့်ထဲမှာ စာလိပ်ဟောင်းတစ်ခုကို အာကာ တွေ့လိုက်ရပါတယ်။",
              "characterIds": ["char_aung"],
              "imagePrompt": "Close up of ancient palm-leaf scroll illuminated by warm lantern light",
              "estimatedDurationSeconds": 10
            },
            {
              "sceneNumber": 3,
              "title": "လျှို့ဝှက်သင်္ကေတ",
              "description": "Tracing symbols on stone wall",
              "narration": "စာလိပ်ပေါ်က သင်္ကေတတွေဟာ နံရံပေါ်က ပန်းချီနဲ့ တူညီနေပါတယ်။",
              "characterIds": ["char_aung"],
              "imagePrompt": "Young man inspecting ancient mural symbols with warm rim lighting",
              "estimatedDurationSeconds": 10
            },
            {
              "sceneNumber": 4,
              "title": "မိုးကြိုးမုန်တိုင်း",
              "description": "Storm approaches the old pagoda",
              "narration": "ရုတ်တရက် မိုးတိမ်တွေ အုံ့ဆိုင်းလာပြီး လေပြင်းတွေ တိုက်ခတ်လာပါတယ်။",
              "characterIds": ["char_aung"],
              "imagePrompt": "Dramatic clouds over ancient brick pagoda, swirling dust",
              "estimatedDurationSeconds": 10
            },
            {
              "sceneNumber": 5,
              "title": "လျှို့ဝှက်တံခါးပွင့်ခြင်း",
              "description": "Hidden stone doorway slides open",
              "narration": "ကျောက်တံခါးဟောင်းကြီး ဖြည်းဖြည်းချင်း ပွင့်သွားတဲ့အခါ ရွှေရောင်အလင်းတွေ ဖြာထွက်လာပါတယ်။",
              "characterIds": ["char_aung"],
              "imagePrompt": "Golden rays pouring through hidden stone doorway in Bagan temple",
              "estimatedDurationSeconds": 10
            },
            {
              "sceneNumber": 6,
              "title": "အမှန်တရားနှင့် ညနေခင်း",
              "description": "Peaceful sunset reflection",
              "narration": "အတိတ်က ကတိသစ္စာကို နားလည်သွားချိန်မှာ ပုဂံနေဝင်ဆည်းဆာက လှပစွာ ကွယ်ပျောက်နေပါပြီ။",
              "characterIds": ["char_aung"],
              "imagePrompt": "Warm golden sunset over Bagan plains, silhouette of young man",
              "estimatedDurationSeconds": 10
            }
          ]
        }
        ```
    """.trimIndent()

    @Test
    fun parseStoryBundle_stripsMarkdownFencesAndParsesMyanmarUnicode() {
        val result = parser.parseStoryBundle(
            rawText = sampleValidJson(),
            providerUsed = AiProviderId.GROQ,
            modelUsed = "llama-3.3-70b-versatile",
            isMockOutput = false
        )
        assertTrue(result.isSuccess)
        val bundle = result.getOrThrow()
        assertEquals("ပုဂံညနေခင်းက လျှို့ဝှက်စာလိပ်", bundle.title)
        assertEquals(1, bundle.characters.size)
        assertEquals(6, bundle.scenes.size)
        assertEquals("char_aung", bundle.scenes.first().characterIds.first())
    }

    @Test
    fun validator_acceptsWellFormedSixSceneStory() {
        val bundle = parser.parseStoryBundle(
            rawText = sampleValidJson(),
            providerUsed = AiProviderId.GROQ,
            modelUsed = "llama-3.3-70b-versatile",
            isMockOutput = false
        ).getOrThrow()

        val report = validator.validate(
            bundle = bundle,
            originalIdea = "Bagan mystery scroll adventure",
            targetDurationSeconds = 60
        )
        assertTrue("Expected valid story, errors=${report.errorsMy}", report.isValid)
        assertTrue(report.errorsMy.isEmpty())
    }

    @Test
    fun validator_flagsBrokenCharacterReferencesAndBadDuration() {
        val base = parser.parseStoryBundle(
            rawText = sampleValidJson(),
            providerUsed = AiProviderId.GEMINI,
            modelUsed = "gemini-2.0-flash",
            isMockOutput = false
        ).getOrThrow()
        val broken = base.copy(
            scenes = base.scenes.mapIndexed { idx, s ->
                if (idx == 0) s.copy(characterIds = listOf("unknown_key"), estimatedDurationSeconds = 999)
                else s
            }
        )
        val report = validator.validate(broken, "Bagan", 60)
        assertFalse(report.isValid)
        assertTrue(report.errorsMy.size >= 2)
    }

    @Test
    fun securitySanitizer_masksAndRedactsAllProviderSecrets() {
        val groq = "gsk_1234567890abcdef1234"
        val gemini = "AIzaSyD1234567890abcdefghij"
        val hf = "hf_abcdef1234567890"
        val masked = SecuritySanitizer.maskSecret(groq)
        assertFalse(masked.contains("1234567890"))
        assertTrue(masked.contains("••••"))

        val dirty = "Auth failed: Bearer $groq ?key=$gemini token=$hf"
        val clean = SecuritySanitizer.sanitizeMessage(dirty, groq, gemini, hf)
        assertFalse(clean.contains(groq))
        assertFalse(clean.contains(gemini))
        assertFalse(clean.contains(hf))
        assertTrue(clean.contains("[REDACTED_KEY]"))
    }

    @Test
    fun storyPromptEngine_includesJatakaMoralLessonAndTraditionalArt() {
        val sys = StoryPromptEngine.buildSystemPrompt(StoryLanguage.MYANMAR)
        assertTrue(sys.contains("550 Jataka"))
        assertTrue(sys.contains("သင်ခန်းစာ"))
        assertTrue(sys.contains("traditional Myanmar storybook"))
        assertEquals(StoryStyle.JATAKA_TALE, StoryStyle.fromName("UNKNOWN_STYLE"))
        assertEquals(VisualStyleOption.MYANMAR_STORYBOOK, VisualStyleOption.fromName("UNKNOWN_STYLE"))
    }

    @Test
    fun supportedModelsConfig_normalizesRetiredGroqModels() {
        assertEquals(
            "openai/gpt-oss-120b",
            SupportedModelsConfig.normalizeLegacyModelId(AiProviderId.GROQ, "llama-3.3-70b-versatile")
        )
        assertEquals(
            "openai/gpt-oss-20b",
            SupportedModelsConfig.normalizeLegacyModelId(AiProviderId.GROQ, "llama-3.1-8b-instant")
        )
        assertEquals(
            "meta-llama/llama-4-scout-17b-16e-instruct",
            SupportedModelsConfig.normalizeLegacyModelId(AiProviderId.GROQ, "meta-llama/llama-4-scout-17b-16e-instruct")
        )
    }
}
