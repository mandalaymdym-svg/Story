package com.aistorystudio.app.core.common

sealed class StudioError(
    open val userMessageMy: String,
    open val technicalSummary: String = ""
) {
    data class Unauthorized(
        val providerLabel: String,
        val httpCode: Int = 401
    ) : StudioError(
        userMessageMy = "$providerLabel API Key သို့မဟုတ် Access Token မှားယွင်းနေပါသည် (HTTP $httpCode)။ ဆက်တင်တွင် ပြန်လည်စစ်ဆေးပါ။",
        technicalSummary = "HTTP $httpCode"
    )

    data class Forbidden(
        val providerLabel: String,
        val modelId: String = ""
    ) : StudioError(
        userMessageMy = "$providerLabel တွင် ဤလုပ်ဆောင်ချက် သို့မဟုတ် Model ($modelId) အသုံးပြုခွင့် မရှိပါ (HTTP 403)။",
        technicalSummary = "HTTP 403"
    )

    data class RateLimited(
        val providerLabel: String,
        val retryAfterSeconds: Int? = null
    ) : StudioError(
        userMessageMy = if (retryAfterSeconds != null && retryAfterSeconds > 0) {
            "$providerLabel Free Quota / Rate Limit ပြည့်သွားပါသည် (HTTP 429)။ $retryAfterSeconds စက္ကန့်အကြာတွင် ပြန်လည်ကြိုးစားပါ။"
        } else {
            "$providerLabel Free Quota / Rate Limit ပြည့်သွားပါသည် (HTTP 429)။ ခေတ္တစောင့်ပြီး ပြန်လည်ကြိုးစားပါ။"
        },
        technicalSummary = "HTTP 429"
    )

    data class ServerFailure(
        val providerLabel: String,
        val httpCode: Int = 500,
        val sanitizedDetail: String = ""
    ) : StudioError(
        userMessageMy = "$providerLabel ဆာဗာတွင် ယာယီအမှားဖြစ်ပွားနေပါသည် (HTTP $httpCode)။ ခေတ္တစောင့်ပြီး ပြန်လည်ကြိုးစားပါ။",
        technicalSummary = "HTTP $httpCode $sanitizedDetail"
    )

    data class NetworkTimeout(
        val providerLabel: String
    ) : StudioError(
        userMessageMy = "$providerLabel နှင့် ချိတ်ဆက်မှု အချိန်ကုန်သွားပါသည် (Timeout)။ အင်တာနက်လိုင်းကို စစ်ဆေးပြီး ပြန်ကြိုးစားပါ။",
        technicalSummary = "Timeout"
    )

    data class ProviderUnavailable(
        val providerLabel: String,
        val reasonMy: String
    ) : StudioError(
        userMessageMy = "$providerLabel ကို လက်ရှိအသုံးမပြုနိုင်သေးပါ — $reasonMy",
        technicalSummary = reasonMy
    )

    data class FreePolicyBlocked(
        val providerLabel: String,
        val modelId: String
    ) : StudioError(
        userMessageMy = "Free Only Mode ဖွင့်ထားသောကြောင့် $modelId ကို အခပေးအဖြစ် အလိုအလျောက် ပြောင်းလဲသုံးစွဲမည်မဟုတ်ပါ။",
        technicalSummary = "Blocked by Free Only Mode"
    )

    data class ValidationFailed(
        val issues: List<String>
    ) : StudioError(
        userMessageMy = issues.firstOrNull()
            ?: "AI မှ ရရှိလာသော ပုံပြင်ဒေတာ မပြည့်စုံပါ။ ထပ်မံကြိုးစားပါ။",
        technicalSummary = issues.joinToString("; ")
    )

    data class Unknown(
        override val userMessageMy: String,
        override val technicalSummary: String = ""
    ) : StudioError(userMessageMy, technicalSummary)
}
