package com.example.ai

import com.example.domain.AiProviderType
import com.example.domain.GeneratedScenePayload
import com.example.domain.GeneratedStoryPayload
import com.example.domain.StoryGenerationRequest
import kotlinx.coroutines.delay

/**
 * Local Mock / Demo Story Writer used explicitly in Demo Mode or Automated Testing.
 * Always emits isDemoResult = true so UI never presents Demo output as live AI output.
 */
class LocalMockStoryProvider : StoryWriterProvider {
    override val providerType: AiProviderType = AiProviderType.LOCAL_DEMO

    override suspend fun generateStory(
        request: StoryGenerationRequest,
        onStreamingProgress: (String) -> Unit
    ): StoryGenerationResult {
        delay(650)

        val idea = request.promptInput.trim()
        val isMouseMerchantIdea = idea.contains("ကြွက်") || idea.contains("ဆင်းရဲသား")

        val payload = if (isMouseMerchantIdea) {
            buildMouseMerchantDemoStory(request.targetDurationSeconds)
        } else {
            buildAdaptiveDemoStory(idea, request.targetDurationSeconds)
        }

        return StoryGenerationResult.Success(
            payload = payload,
            providerUsed = AiProviderType.LOCAL_DEMO,
            isDemoResult = true
        )
    }

    private fun buildMouseMerchantDemoStory(targetSeconds: Int): GeneratedStoryPayload {
        val masterChar =
            "A 19-year-old Burmese young man with warm tan skin, gentle determined dark eyes, short neat black hair, wearing a clean cream cotton short-sleeve shirt and a faded navy checkered cotton longyi, barefoot or simple leather sandals, slender agile build."

        val perScene = (targetSeconds / 7).coerceIn(5, 16)

        val scenes = listOf(
            GeneratedScenePayload(
                sceneNumber = 1,
                sceneTitle = "ဆင်းရဲနွမ်းပါးသော မနက်ခင်း",
                sceneDescription = "ရွာစွန်တဲငယ်လေးရှေ့တွင် ဆင်းရဲသားကောင်လေး မောင်သုခသည် ဘဝတိုးတက်ရန် စိတ်ကူးယဉ်နေပုံ။",
                narrationText = "ဟိုးရှေးရှေးတုန်းက မြို့ငယ်လေးတစ်မြို့ရဲ့ အစွန်အဖျားမှာ ရိုးသားကြိုးစားတဲ့ မောင်သုခဆိုတဲ့ ဆင်းရဲသားကောင်လေးတစ်ယောက် နေထိုင်ခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] sitting outside a modest bamboo hut at golden sunrise in a peaceful Burmese village, hopeful expression, warm storybook illustration style, soft morning mist",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Looking thoughtfully toward the village market road.",
                environmentDescription = "Humble bamboo cottage, earthen yard, soft morning sunlight, distant market roofs.",
                cameraDirection = "Wide establishing shot at eye level",
                moodAndEmotion = "Humble yet hopeful"
            ),
            GeneratedScenePayload(
                sceneNumber = 2,
                sceneTitle = "လမ်းပေါ်မှ ကြွက်သေတစ်ကောင်",
                sceneDescription = "ဈေးသွားရာလမ်းဘေးတွင် ကြွက်သေတစ်ကောင်ကို တွေ့ရှိပြီး ကောက်ယူလိုက်ပုံ။",
                narrationText = "တစ်နေ့တော့ မောင်သုခဟာ အလုပ်ရှာဖို့ ထွက်လာရင်း လမ်းဘေးတစ်နေရာမှာ ကြွက်သေတစ်ကောင်ကို တွေ့လိုက်ရပါတယ်။",
                imagePrompt = "[$masterChar] crouching gently on a sunlit dusty village path, looking attentively at a tiny dead mouse beside a stone, soft painterly storybook art",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Kneeling cautiously with curious bright eyes.",
                environmentDescription = "Dusty sunlit lane lined with tamarind trees and wooden fences.",
                cameraDirection = "Medium shot angled slightly downward",
                moodAndEmotion = "Curious and observant"
            ),
            GeneratedScenePayload(
                sceneNumber = 3,
                sceneTitle = "ကြောင်ပိုင်ရှင်နှင့် ပထမဆုံး အရောင်းအဝယ်",
                sceneDescription = "လက်ဖက်ရည်ဆိုင်နားတွင် ကြောင်အစာရှာနေသော ဆိုင်ရှင်အား ကြွက်သေကို ပေး၍ ပဲတစ်ဆုပ် လဲလှယ်ရရှိပုံ။",
                narrationText = "သူဟာ ဉာဏ်ကူပြီး ဈေးထဲက ကြောင်မွေးထားတဲ့ ဆိုင်ရှင်ကို ကြွက်သေပေးလိုက်ရာ ကျေးဇူးတင်တဲ့အနေနဲ့ ပဲလှော်တစ်ဆုပ် ပြန်ရခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] smiling politely at an open-air traditional tea shop wooden counter, receiving a small woven pouch of roasted chickpeas from a cheerful shopkeeper while a tabby cat sits nearby",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Holding a small cloth pouch with grateful posture.",
                environmentDescription = "Warm wooden traditional tea stall with clay teapots and a curious cat.",
                cameraDirection = "Medium two-shot capturing both characters",
                moodAndEmotion = "Clever and cheerful"
            ),
            GeneratedScenePayload(
                sceneNumber = 4,
                sceneTitle = "ထင်းခုတ်သမားများနှင့် ရေအိုးတစ်လုံး",
                sceneDescription = "ပဲလှော်နှင့် ရေအေးကို တောထဲမှ ပြန်လာသော ထင်းခုတ်သမားများအား ဝေမျှပေးရာ ထင်းစည်းများ ပြန်လည်ရရှိပုံ။",
                narrationText = "အဲဒီပဲလှော်နဲ့ ရေအေးတစ်အိုးကို တောထဲက ပင်ပန်းလာတဲ့ ထင်းခုတ်သမားတွေကို ကျွေးမွေးလိုက်တဲ့အခါ ထင်းတစ်စည်းစီ လက်ဆောင်ပြန်ရခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] offering cool clay-pot drinking water and roasted chickpeas to weary friendly woodcutters resting under a large banyan tree, warm afternoon sunbeams",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Pouring cool water generously with a warm smile.",
                environmentDescription = "Shady giant banyan tree near forest edge, neatly stacked firewood bundles.",
                cameraDirection = "Wide warm cinematic shot",
                moodAndEmotion = "Generous and heartwarming"
            ),
            GeneratedScenePayload(
                sceneNumber = 5,
                sceneTitle = "အိုးထိန်းသည်ထံမှ ရွှေရောင်အခွင့်အလမ်း",
                sceneDescription = "မိုးရွာ၍ ထင်းပြတ်နေသော အိုးဖုတ်သမားအား ထင်းစည်းများ ရောင်းချပြီး ရွှေဒင်္ဂါးစုဆောင်းမိပုံ။",
                narrationText = "မိုးတွင်းကာလ ထင်းရှားနေချိန်မှာ ထင်းတွေကို အိုးဖုတ်သမားထံ ရောင်းချနိုင်ခဲ့လို့ ပထမဆုံး ငွေစအရင်းအနှီး စတင်စုမိလာပါတယ်။",
                imagePrompt = "[$masterChar] delivering tidy bundles of dry firewood to a grateful artisan potter outside a glowing clay kiln during light drizzle, warm amber kiln glow contrasting soft blue rain",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Carrying firewood neatly with steady determination.",
                environmentDescription = "Artisan pottery workshop with glowing earthen kiln and clay pots under wooden eaves.",
                cameraDirection = "Medium wide shot with warm-cool lighting contrast",
                moodAndEmotion = "Diligent and rewarding"
            ),
            GeneratedScenePayload(
                sceneNumber = 6,
                sceneTitle = "ဉာဏ်ပညာနှင့် ကုန်သွယ်မှု အောင်မြင်ခြင်း",
                sceneDescription = "ရရှိလာသော အရင်းအနှီးဖြင့် မြက်ရိတ်သမားများနှင့် ပန်းပဲဆရာများကို ချိတ်ဆက်ပေးကာ သူဌေးကလေး ဖြစ်လာပုံ။",
                narrationText = "မောင်သုခဟာ ရလာတဲ့ငွေကို အလဟဿ မသုံးဘဲ ဉာဏ်ပညာနဲ့ ဆက်လက်ရင်းနှီးမြှုပ်နှံရင်း မြို့မျက်နှာဖုံး ကုန်သည်ကြီးတစ်ဦး ဖြစ်လာခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] now dressed cleanly with confident posture standing at a bustling sunlit wooden trading pier, inspecting sacks of rice and spices alongside happy merchants, prosperous golden sky",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Standing confidently yet humbly while checking ledger and trade goods.",
                environmentDescription = "Vibrant riverside trading market with wooden boats, woven baskets, and golden sunshine.",
                cameraDirection = "Slow heroic medium-wide tracking shot",
                moodAndEmotion = "Triumphant and inspiring"
            ),
            GeneratedScenePayload(
                sceneNumber = 7,
                sceneTitle = "သင်ခန်းစာနှင့် နိဂုံး",
                sceneDescription = "ချမ်းသာကြွယ်ဝလာသော်လည်း ဆင်းရဲသားများကို ပြန်လည်ကူညီနေပုံ။",
                narrationText = "ဘယ်လောက်ပဲ သေးငယ်တဲ့ အရာပဲဖြစ်ဖြစ် ဉာဏ်ပညာနဲ့ ဝီရိယပေါင်းစပ်လိုက်ရင် ကြီးမားတဲ့ အောင်မြင်မှုဆီ ရောက်နိုင်တယ်ဆိုတာ မောင်သုခက သက်သေပြသွားခဲ့ပါတော့တယ်။",
                imagePrompt = "[$masterChar] warmly sharing baskets of food and smiles with villagers outside a bright community pavilion at sunset, glowing lanterns, peaceful uplifting finale",
                estimatedDurationSeconds = targetSeconds - (perScene * 6),
                characterDescription = "$masterChar Smiling kindly while welcoming villagers.",
                environmentDescription = "Bright peaceful village courtyard at sunset with warm paper lanterns.",
                cameraDirection = "Gentle pull-back wide shot",
                moodAndEmotion = "Peaceful, wise, and uplifting"
            )
        )

        val fullStory = scenes.joinToString("\n\n") { it.narrationText }

        return GeneratedStoryPayload(
            title = "ကြွက်သေတစ်ကောင်မှ သူဌေးကြီး မောင်သုခ",
            fullStory = fullStory,
            masterCharacterDescription = masterChar,
            scenes = scenes
        )
    }

    private fun buildAdaptiveDemoStory(idea: String, targetSeconds: Int): GeneratedStoryPayload {
        val cleanIdea = idea.ifBlank { "စိတ်ကူးယဉ် မြန်မာပုံပြင်" }
        val masterChar =
            "A kind-hearted Burmese protagonist in their early twenties, expressive warm dark eyes, neat traditional cotton attire in soft sky blue and ivory, gentle confident smile, consistent facial features."
        val perScene = (targetSeconds / 6).coerceIn(5, 18)

        val scenes = listOf(
            GeneratedScenePayload(
                sceneNumber = 1,
                sceneTitle = "ပုံပြင်၏ အစ — စိတ်ကူးသစ်",
                sceneDescription = "“$cleanIdea” ဇာတ်လမ်း၏ အဓိက ဇာတ်ကောင်နှင့် ပတ်ဝန်းကျင်ကို မိတ်ဆက်ပေးသည့် အခန်း။",
                narrationText = "တစ်ခါတုန်းက အေးချမ်းလှပတဲ့ မြို့ငယ်လေးတစ်ခုမှာ “$cleanIdea” နဲ့ ဆက်နွှယ်တဲ့ ထူးခြားတဲ့ ခရီးစဉ်တစ်ခု စတင်ခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] standing in a serene sunlit Myanmar countryside setting introducing the theme: $cleanIdea, clean storybook illustration, soft sky blue morning light",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Looking ahead with curiosity and warmth.",
                environmentDescription = "Peaceful morning village surrounded by soft trees and gentle sunlight.",
                cameraDirection = "Wide establishing shot",
                moodAndEmotion = "Inviting and serene"
            ),
            GeneratedScenePayload(
                sceneNumber = 2,
                sceneTitle = "မျှော်လင့်ချက် ခြေလှမ်း",
                sceneDescription = "အဓိကဇာတ်ကောင်သည် ရည်မှန်းချက်ကို စတင်အကောင်အထည်ဖော်ရန် ပြင်ဆင်နေပုံ။",
                narrationText = "သူဟာ မိမိစိတ်ကူးထားတဲ့ အိပ်မက်ကို လက်တွေ့ဖြစ်လာဖို့ သတ္တိရှိရှိနဲ့ ပထမဆုံး ခြေလှမ်းကို စတင်လှမ်းခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] packing a small woven satchel and stepping onto a winding sunlit path with determined gentle smile, soft storybook painting",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Carrying a small satchel, eyes bright with resolve.",
                environmentDescription = "Winding dirt trail under soft morning sky.",
                cameraDirection = "Medium shot following forward motion",
                moodAndEmotion = "Determined and hopeful"
            ),
            GeneratedScenePayload(
                sceneNumber = 3,
                sceneTitle = "စိန်ခေါ်မှုနှင့် တွေ့ဆုံခြင်း",
                sceneDescription = "ခရီးလမ်းတစ်ဝက်တွင် မမျှော်လင့်ထားသော အခက်အခဲနှင့် ရင်ဆိုင်ရပုံ။",
                narrationText = "ဒါပေမယ့် လမ်းခရီးတစ်ဝက်မှာ မမျှော်လင့်ထားတဲ့ အခက်အခဲတစ်ခုနဲ့ ကြုံတွေ့ရတဲ့အခါ စိတ်ဓာတ်မကျဘဲ နည်းလမ်းရှာဖွေခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] pausing thoughtfully before a misty fork in the road under dramatic soft clouds, pondering deeply, expressive painterly lighting",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Standing thoughtfully with hand near chin.",
                environmentDescription = "Crossroads surrounded by gentle mist and tall trees.",
                cameraDirection = "Medium close-up focusing on thoughtful expression",
                moodAndEmotion = "Reflective and suspenseful"
            ),
            GeneratedScenePayload(
                sceneNumber = 4,
                sceneTitle = "ဉာဏ်ပညာနှင့် ဖြေရှင်းခြင်း",
                sceneDescription = "စိတ်ရှည်သည်းခံမှုနှင့် စေတနာကောင်းဖြင့် အခက်အခဲကို ကျော်လွှားနိုင်ပုံ။",
                narrationText = "စိတ်ရှည်မှုနဲ့ ရိုးသားတဲ့ စေတနာကို အသုံးချပြီး အခက်အခဲကို တစ်ဆင့်ချင်း ကျော်ဖြတ်နိုင်ခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] collaborating warmly with friendly townsfolk to solve a task together, bright sunlight breaking through clouds, uplifting storybook art",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Working warmly alongside friendly neighbors.",
                environmentDescription = "Lively open courtyard bathed in breaking sunbeams.",
                cameraDirection = "Medium wide dynamic shot",
                moodAndEmotion = "Collaborative and encouraging"
            ),
            GeneratedScenePayload(
                sceneNumber = 5,
                sceneTitle = "အောင်မြင်မှု အလင်းတန်း",
                sceneDescription = "ကြိုးစားအားထုတ်မှု၏ အသီးအပွင့်ကို မြင်တွေ့ရသော အမြင့်ဆုံးအခန်း။",
                narrationText = "နောက်ဆုံးမှာတော့ သူ့ရဲ့ မဆုတ်မနစ် ကြိုးစားမှုကြောင့် အားလုံးက လေးစားချီးကျူးရတဲ့ အောင်မြင်မှုကို ရရှိခဲ့ပါတယ်။",
                imagePrompt = "[$masterChar] smiling joyfully in golden hour glow as lantern lights illuminate a celebratory gathering, vibrant sky blue and gold palette",
                estimatedDurationSeconds = perScene,
                characterDescription = "$masterChar Beaming with humble pride and joy.",
                environmentDescription = "Festive town square at golden sunset.",
                cameraDirection = "Low-angle warm celebratory shot",
                moodAndEmotion = "Joyful and triumphant"
            ),
            GeneratedScenePayload(
                sceneNumber = 6,
                sceneTitle = "ပုံပြင်နိဂုံးနှင့် အတွေးအမြင်",
                sceneDescription = "အေးချမ်းပျော်ရွှင်စွာ နိဂုံးချုပ်ပြီး ပရိသတ်အတွက် အသိပညာပေးသည့် အခန်း။",
                narrationText = "ဒီပုံပြင်လေးက ကြိုးစားမှု၊ ရိုးသားမှုနဲ့ စိတ်ကူးကောင်းတစ်ခုဟာ ဘဝကို လှပစွာ ပြောင်းလဲပေးနိုင်ကြောင်း ကျွန်တော်တို့ကို သတိပေးနေပါတော့တယ်။",
                imagePrompt = "[$masterChar] looking peacefully at a calm twilight sky filled with soft stars and glowing lanterns, tranquil inspiring storybook ending",
                estimatedDurationSeconds = targetSeconds - (perScene * 5),
                characterDescription = "$masterChar Calm and content at twilight.",
                environmentDescription = "Quiet scenic overlook under clear twilight stars.",
                cameraDirection = "Slow pull-back wide shot",
                moodAndEmotion = "Peaceful and inspiring"
            )
        )

        return GeneratedStoryPayload(
            title = cleanIdea.take(38),
            fullStory = scenes.joinToString("\n\n") { it.narrationText },
            masterCharacterDescription = masterChar,
            scenes = scenes
        )
    }
}
