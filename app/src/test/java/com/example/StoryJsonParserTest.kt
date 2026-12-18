package com.example

import com.example.utils.StoryJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoryJsonParserTest {

    @Test
    fun `parses valid story json and enforces master character consistency`() {
        val rawJson = """
            {
              "title": "ဉာဏ်ပညာရှင် လူငယ်လေး",
              "fullStory": "ဟိုးရှေးရှေးတုန်းက ရွာလေးတစ်ရွာမှာ...",
              "masterCharacterDescription": "A 18-year-old Burmese boy in ivory shirt and blue longyi",
              "scenes": [
                {
                  "sceneNumber": 1,
                  "sceneTitle": "အစပိုင်း",
                  "sceneDescription": "ရွာလမ်းပေါ်တွင် လမ်းလျှောက်နေပုံ",
                  "narrationText": "မနက်ခင်းနေရောင်အောက်မှာ သူလမ်းလျှောက်လာခဲ့ပါတယ်။",
                  "imageGenerationPrompt": "Walking along a sunlit dusty village road",
                  "estimatedDurationSeconds": 10,
                  "characterDescription": "Young boy walking",
                  "environmentDescription": "Village road",
                  "cameraDirection": "Wide shot",
                  "moodAndEmotion": "Hopeful"
                },
                {
                  "sceneNumber": 2,
                  "sceneTitle": "အခန်း ၂",
                  "sceneDescription": "ဈေးထဲရောက်ပုံ",
                  "narrationText": "ဈေးထဲမှာ လူတွေစည်ကားနေပါတယ်။",
                  "imageGenerationPrompt": "Busy market stall",
                  "estimatedDurationSeconds": 10,
                  "characterDescription": "Young boy looking around",
                  "environmentDescription": "Morning market",
                  "cameraDirection": "Medium shot",
                  "moodAndEmotion": "Curious"
                },
                {
                  "sceneNumber": 3,
                  "sceneTitle": "အခန်း ၃",
                  "sceneDescription": "တွေ့ဆုံပုံ",
                  "narrationText": "သူငယ်ချင်းတစ်ယောက်နဲ့ တွေ့ဆုံခဲ့ပါတယ်။",
                  "imageGenerationPrompt": "Talking with a friend",
                  "estimatedDurationSeconds": 10,
                  "characterDescription": "Smiling young boy",
                  "environmentDescription": "Tea stall",
                  "cameraDirection": "Two shot",
                  "moodAndEmotion": "Friendly"
                },
                {
                  "sceneNumber": 4,
                  "sceneTitle": "အခန်း ၄",
                  "sceneDescription": "ကြိုးစားပုံ",
                  "narrationText": "အလုပ်ကို ကြိုးစားလုပ်ကိုင်ခဲ့ပါတယ်။",
                  "imageGenerationPrompt": "Working diligently",
                  "estimatedDurationSeconds": 10,
                  "characterDescription": "Focused boy",
                  "environmentDescription": "Workshop",
                  "cameraDirection": "Medium shot",
                  "moodAndEmotion": "Diligent"
                },
                {
                  "sceneNumber": 5,
                  "sceneTitle": "အခန်း ၅",
                  "sceneDescription": "အောင်မြင်ပုံ",
                  "narrationText": "အောင်မြင်မှုရရှိခဲ့ပါတယ်။",
                  "imageGenerationPrompt": "Smiling with success",
                  "estimatedDurationSeconds": 10,
                  "characterDescription": "Proud young boy",
                  "environmentDescription": "Courtyard",
                  "cameraDirection": "Low angle",
                  "moodAndEmotion": "Joyful"
                },
                {
                  "sceneNumber": 6,
                  "sceneTitle": "နိဂုံး",
                  "sceneDescription": "ပျော်ရွှင်စွာ နိဂုံးချုပ်ပုံ",
                  "narrationText": "အားလုံးပျော်ရွှင်စွာ နေထိုင်သွားကြပါတော့တယ်။",
                  "imageGenerationPrompt": "Sunset celebration",
                  "estimatedDurationSeconds": 10,
                  "characterDescription": "Happy boy",
                  "environmentDescription": "Village sunset",
                  "cameraDirection": "Pull-back wide shot",
                  "moodAndEmotion": "Peaceful"
                }
              ]
            }
        """.trimIndent()

        val payload = StoryJsonParser.parse(rawJson, targetDurationSeconds = 60)
        assertEquals("ဉာဏ်ပညာရှင် လူငယ်လေး", payload.title)
        assertEquals(6, payload.scenes.size)
        assertTrue(payload.scenes.all { it.imagePrompt.contains("18-year-old Burmese boy") })
    }
}
