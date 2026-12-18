package com.aistorystudio.app.data.remote

import com.aistorystudio.app.core.common.SecuritySanitizer
import com.aistorystudio.app.core.common.StudioError
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object HttpErrorMapper {

    fun mapHttpFailure(
        providerLabel: String,
        modelId: String,
        response: Response<*>,
        vararg secretsToRedact: String
    ): StudioError {
        val code = response.code()
        val retryAfter = response.headers()["Retry-After"]?.trim()?.toIntOrNull()
        val rawBody = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("")
        val safeDetail = SecuritySanitizer.sanitizeMessage(rawBody, *secretsToRedact).take(220)
        return when (code) {
            401 -> StudioError.Unauthorized(providerLabel, code)
            403 -> StudioError.Forbidden(providerLabel, modelId)
            429 -> StudioError.RateLimited(providerLabel, retryAfter)
            503 -> StudioError.ProviderUnavailable(
                providerLabel = providerLabel,
                reasonMy = "ဆာဗာ သို့မဟုတ် Model စတင်ပြင်ဆင်နေပါသည် (HTTP 503)။ ခေတ္တစောင့်ပြီး ပြန်ကြိုးစားပါ။"
            )
            in 500..599 -> StudioError.ServerFailure(providerLabel, code, safeDetail)
            else -> StudioError.ProviderUnavailable(
                providerLabel = providerLabel,
                reasonMy = if (safeDetail.isNotBlank()) "HTTP $code: $safeDetail" else "HTTP $code အမှားဖြစ်ပွားပါသည်။"
            )
        }
    }

    fun mapException(
        providerLabel: String,
        throwable: Throwable,
        vararg secretsToRedact: String
    ): StudioError {
        val safeMsg = SecuritySanitizer.sanitizeMessage(throwable.message, *secretsToRedact)
        return when (throwable) {
            is SocketTimeoutException -> StudioError.NetworkTimeout(providerLabel)
            is UnknownHostException -> StudioError.ProviderUnavailable(
                providerLabel = providerLabel,
                reasonMy = "အင်တာနက်ချိတ်ဆက်မှု သို့မဟုတ် DNS မတွေ့ရှိပါ။ လိုင်းအခြေအနေကို စစ်ဆေးပါ။"
            )
            is IOException -> StudioError.ProviderUnavailable(
                providerLabel = providerLabel,
                reasonMy = "ကွန်ရက်ချိတ်ဆက်မှု ပြတ်တောက်သွားပါသည် (${safeMsg.ifBlank { "IO Error" }})။"
            )
            else -> StudioError.Unknown(
                userMessageMy = "$providerLabel လုပ်ဆောင်ချက် မအောင်မြင်ပါ — ${safeMsg.ifBlank { "မမျှော်လင့်ထားသော အမှား" }}",
                technicalSummary = safeMsg
            )
        }
    }
}
