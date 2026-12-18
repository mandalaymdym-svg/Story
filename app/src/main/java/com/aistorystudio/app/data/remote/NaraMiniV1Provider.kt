package com.aistorystudio.app.data.remote

import com.aistorystudio.app.core.common.SecuritySanitizer
import com.aistorystudio.app.core.common.StudioError
import com.aistorystudio.app.domain.model.SupportedModelsConfig
import com.aistorystudio.app.domain.provider.TextToSpeechProvider
import com.aistorystudio.app.domain.provider.TtsAvailabilityResult
import com.aistorystudio.app.domain.provider.TtsGenerationRequest
import com.aistorystudio.app.domain.provider.TtsGenerationResult
import com.aistorystudio.app.domain.provider.TtsSchemaCapabilities
import com.aistorystudio.app.domain.provider.TtsVoiceDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

/**
 * Myanmar TTS provider targeting the official Hugging Face Space:
 * https://hugging-apps-nara-mini-v1-tts.hf.space/ (model: YeeNyunn/nara-mini-v1)
 *
 * Uses dynamic Gradio API discovery (/gradio_api/info) before posting to
 * /gradio_api/call/{endpoint} and streaming the SSE result. Never assumes
 * undocumented endpoints or claims success without valid audio bytes.
 */
class NaraMiniV1Provider(
    private val okHttpClient: OkHttpClient,
    private val schemaInspector: GradioSchemaInspector = GradioSchemaInspector(),
    private val baseUrl: String = SupportedModelsConfig.NARA_MINI_SPACE_URL
) : TextToSpeechProvider {

    override val providerName: String = "Nara Mini V1 (Hugging Face Space)"

    private val activeCalls = ConcurrentHashMap<String, Call>()

    @Volatile
    private var cachedCapabilities: TtsSchemaCapabilities? = null

    private fun normalizedBaseUrl(): String =
        if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"

    override suspend fun checkAvailability(secret: String): TtsAvailabilityResult = withContext(Dispatchers.IO) {
        val cleanSecret = secret.trim()
        val infoUrl = "${normalizedBaseUrl()}gradio_api/info"
        val reqBuilder = Request.Builder()
            .url(infoUrl)
            .get()
        if (cleanSecret.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $cleanSecret")
        }

        val call = okHttpClient.newCall(reqBuilder.build())
        try {
            call.execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val error = mapHttpCode(response.code, response.header("Retry-After"), bodyStr, cleanSecret)
                    return@withContext TtsAvailabilityResult(
                        isAvailable = false,
                        capabilities = null,
                        statusMessageMy = error.userMessageMy,
                        error = error
                    )
                }

                schemaInspector.parseSchema(bodyStr).fold(
                    onSuccess = { caps ->
                        cachedCapabilities = caps
                        TtsAvailabilityResult(
                            isAvailable = true,
                            capabilities = caps,
                            statusMessageMy = "Nara Mini V1 Space ချိတ်ဆက်နိုင်ပါပြီ (${caps.schemaSummary})"
                        )
                    },
                    onFailure = { parseErr ->
                        val msg = "Gradio API schema ဖတ်ရှု၍မရပါ — ${SecuritySanitizer.sanitizeMessage(parseErr.message, cleanSecret)}"
                        TtsAvailabilityResult(
                            isAvailable = false,
                            capabilities = null,
                            statusMessageMy = msg,
                            error = StudioError.ProviderUnavailable(providerName, msg)
                        )
                    }
                )
            }
        } catch (t: Throwable) {
            val error = mapThrowable(t, cleanSecret)
            TtsAvailabilityResult(
                isAvailable = false,
                capabilities = null,
                statusMessageMy = error.userMessageMy,
                error = error
            )
        }
    }

    override suspend fun getSupportedVoices(secret: String): Result<List<TtsVoiceDescriptor>> {
        cachedCapabilities?.let { return Result.success(it.voices) }
        val availability = checkAvailability(secret)
        return if (availability.isAvailable && availability.capabilities != null) {
            Result.success(availability.capabilities.voices)
        } else {
            Result.failure(
                StudioErrorException(
                    availability.error ?: StudioError.ProviderUnavailable(providerName, availability.statusMessageMy)
                )
            )
        }
    }

    override suspend fun generateSpeech(
        request: TtsGenerationRequest,
        secret: String
    ): TtsGenerationResult = withContext(Dispatchers.IO) {
        val cleanText = request.text.trim()
        if (cleanText.isEmpty()) {
            return@withContext TtsGenerationResult.Failure(
                StudioError.ValidationFailed(listOf("Narration စာသား ဗလာဖြစ်နေပါသည်။"))
            )
        }
        val cleanSecret = secret.trim()
        val caps = cachedCapabilities ?: run {
            val check = checkAvailability(cleanSecret)
            if (!check.isAvailable || check.capabilities == null) {
                return@withContext TtsGenerationResult.Failure(
                    check.error ?: StudioError.ProviderUnavailable(providerName, check.statusMessageMy)
                )
            }
            check.capabilities
        }

        val tag = request.requestTag.ifBlank { "tts_${System.currentTimeMillis()}" }
        val dataArray = buildGradioDataArray(caps, cleanText, request.voiceId, request.speakingRate, request.pitch)
        val payloadJson = JSONObject().put("data", dataArray).toString()
        val callUrl = "${normalizedBaseUrl()}gradio_api/call/${caps.endpointName}"

        val postBuilder = Request.Builder()
            .url(callUrl)
            .post(payloadJson.toRequestBody(JSON_MEDIA_TYPE))
            .addHeader("Content-Type", "application/json")
        if (cleanSecret.isNotBlank()) {
            postBuilder.addHeader("Authorization", "Bearer $cleanSecret")
        }

        try {
            val eventId = executeTracked(tag, postBuilder.build()) { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@executeTracked Result.failure<String>(
                        StudioErrorException(mapHttpCode(response.code, response.header("Retry-After"), bodyStr, cleanSecret))
                    )
                }
                val id = runCatching { JSONObject(bodyStr).optString("event_id") }.getOrDefault("")
                if (id.isBlank()) {
                    Result.failure(
                        StudioErrorException(
                            StudioError.ProviderUnavailable(providerName, "Gradio event_id မရရှိပါ။")
                        )
                    )
                } else {
                    Result.success(id)
                }
            }.getOrElse { err ->
                return@withContext TtsGenerationResult.Failure(
                    (err as? StudioErrorException)?.studioError ?: mapThrowable(err, cleanSecret)
                )
            }

            // Stream SSE result from /gradio_api/call/{endpoint}/{event_id}
            val sseUrl = "$callUrl/$eventId"
            val sseBuilder = Request.Builder().url(sseUrl).get()
            if (cleanSecret.isNotBlank()) {
                sseBuilder.addHeader("Authorization", "Bearer $cleanSecret")
            }

            val audioUrlOrPath = executeTracked(tag, sseBuilder.build()) { response ->
                if (!response.isSuccessful) {
                    val bodyStr = response.body?.string().orEmpty()
                    return@executeTracked Result.failure<String>(
                        StudioErrorException(mapHttpCode(response.code, response.header("Retry-After"), bodyStr, cleanSecret))
                    )
                }
                parseSseAudioUrl(response.body?.string().orEmpty(), cleanSecret)
            }.getOrElse { err ->
                return@withContext TtsGenerationResult.Failure(
                    (err as? StudioErrorException)?.studioError ?: mapThrowable(err, cleanSecret)
                )
            }

            val finalAudioUrl = resolveAbsoluteFileUrl(audioUrlOrPath)
            val audioReqBuilder = Request.Builder().url(finalAudioUrl).get()
            if (cleanSecret.isNotBlank()) {
                audioReqBuilder.addHeader("Authorization", "Bearer $cleanSecret")
            }

            executeTracked(tag, audioReqBuilder.build()) { audioResp ->
                if (!audioResp.isSuccessful) {
                    return@executeTracked TtsGenerationResult.Failure(
                        mapHttpCode(audioResp.code, audioResp.header("Retry-After"), "", cleanSecret)
                    )
                }
                val bytes = audioResp.body?.bytes() ?: ByteArray(0)
                if (bytes.size < 44) {
                    return@executeTracked TtsGenerationResult.Failure(
                        StudioError.ProviderUnavailable(providerName, "ရရှိလာသော အသံဖိုင်သည် အရွယ်အစားမပြည့်စုံပါ။")
                    )
                }
                val mime = audioResp.header("Content-Type")?.substringBefore(";")?.trim()
                    ?.takeIf { it.startsWith("audio/") } ?: "audio/wav"
                TtsGenerationResult.Success(
                    audioBytes = bytes,
                    providerName = providerName,
                    voiceId = request.voiceId,
                    detectedMimeType = mime,
                    isMock = false
                )
            }
        } catch (t: Throwable) {
            TtsGenerationResult.Failure(mapThrowable(t, cleanSecret))
        } finally {
            activeCalls.remove(tag)
        }
    }

    override suspend fun regenerateSpeech(
        request: TtsGenerationRequest,
        secret: String
    ): TtsGenerationResult = generateSpeech(request, secret)

    override fun cancelGeneration(requestTag: String) {
        activeCalls.remove(requestTag)?.cancel()
    }

    private fun buildGradioDataArray(
        caps: TtsSchemaCapabilities,
        text: String,
        voiceId: String,
        speakingRate: Float,
        pitch: Float?
    ): JSONArray {
        val arr = JSONArray()
        if (caps.parameterNames.isEmpty()) {
            arr.put(text)
            arr.put(voiceId)
            return arr
        }
        caps.parameterNames.forEach { rawName ->
            val lower = rawName.lowercase()
            when {
                lower.contains("text") || lower.contains("prompt") || lower.contains("input") || lower.contains("script") ->
                    arr.put(text)
                lower.contains("voice") || lower.contains("speaker") ->
                    arr.put(voiceId)
                lower.contains("speed") || lower.contains("rate") ->
                    arr.put(speakingRate.coerceIn(caps.minSpeed, caps.maxSpeed).toDouble())
                lower.contains("pitch") ->
                    arr.put((pitch ?: 0f).toDouble())
                else -> arr.put(text)
            }
        }
        return arr
    }

    private fun parseSseAudioUrl(sseBody: String, secret: String): Result<String> {
        var lastEvent = ""
        val lines = sseBody.lines()
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("event:")) {
                lastEvent = trimmed.removePrefix("event:").trim()
            } else if (trimmed.startsWith("data:")) {
                val payload = trimmed.removePrefix("data:").trim()
                if (lastEvent == "error") {
                    val safe = SecuritySanitizer.sanitizeMessage(payload, secret)
                    return Result.failure(
                        StudioErrorException(
                            StudioError.ProviderUnavailable(
                                providerName,
                                "Nara Mini V1 Space Error: ${safe.ifBlank { "အသံထုတ်လုပ်မှု မအောင်မြင်ပါ" }}"
                            )
                        )
                    )
                }
                if (lastEvent == "complete") {
                    val url = extractUrlFromGradioData(payload)
                    if (!url.isNullOrBlank()) return Result.success(url)
                }
            }
        }
        return Result.failure(
            StudioErrorException(
                StudioError.ProviderUnavailable(
                    providerName,
                    "Gradio SSE stream မှ အသံဖိုင်လင့်ခ် မရရှိပါ (Space Sleep သို့မဟုတ် Queue ပြည့်နေနိုင်ပါသည်)။"
                )
            )
        )
    }

    private fun extractUrlFromGradioData(dataJson: String): String? {
        return runCatching {
            val arr = JSONArray(dataJson)
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                when (item) {
                    is JSONObject -> {
                        val directUrl = item.optString("url")
                        if (directUrl.isNotBlank()) return@runCatching directUrl
                        val path = item.optString("path")
                        if (path.isNotBlank()) return@runCatching path
                    }
                    is String -> {
                        if (item.startsWith("http") || item.contains(".wav") || item.contains(".mp3")) {
                            return@runCatching item
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun resolveAbsoluteFileUrl(urlOrPath: String): String {
        return when {
            urlOrPath.startsWith("http://") || urlOrPath.startsWith("https://") -> urlOrPath
            urlOrPath.startsWith("/") -> "${normalizedBaseUrl()}gradio_api/file=$urlOrPath"
            else -> "${normalizedBaseUrl()}gradio_api/file=/$urlOrPath"
        }
    }

    private fun <T> executeTracked(
        tag: String,
        request: Request,
        block: (okhttp3.Response) -> T
    ): T {
        val call = okHttpClient.newCall(request)
        activeCalls[tag] = call
        return call.execute().use(block)
    }

    private fun mapHttpCode(code: Int, retryAfterHeader: String?, body: String, secret: String): StudioError {
        val safeDetail = SecuritySanitizer.sanitizeMessage(body, secret).take(180)
        val retrySec = retryAfterHeader?.trim()?.toIntOrNull()
        return when (code) {
            401 -> StudioError.Unauthorized(providerName, code)
            403 -> StudioError.Forbidden(providerName, SupportedModelsConfig.NARA_MINI_MODEL_ID)
            429 -> StudioError.RateLimited(providerName, retrySec)
            503 -> StudioError.ProviderUnavailable(
                providerName,
                "Hugging Face Space ခေတ္တအိပ်နေပါသည် သို့မဟုတ် Queue ပြည့်နေပါသည် (HTTP 503)။ ခေတ္တစောင့်ပြီး ပြန်စမ်းပါ။"
            )
            in 500..599 -> StudioError.ServerFailure(providerName, code, safeDetail)
            else -> StudioError.ProviderUnavailable(
                providerName,
                if (safeDetail.isNotBlank()) "HTTP $code: $safeDetail" else "HTTP $code အမှားဖြစ်ပွားပါသည်။"
            )
        }
    }

    private fun mapThrowable(t: Throwable, secret: String): StudioError {
        val safe = SecuritySanitizer.sanitizeMessage(t.message, secret)
        return when (t) {
            is SocketTimeoutException -> StudioError.NetworkTimeout(providerName)
            is UnknownHostException -> StudioError.ProviderUnavailable(
                providerName,
                "အင်တာနက်ချိတ်ဆက်မှု မတွေ့ရှိပါ သို့မဟုတ် Space Domain ကို ချိတ်ဆက်၍မရပါ။"
            )
            is IOException -> StudioError.ProviderUnavailable(
                providerName,
                if (safe.contains("Canceled", ignoreCase = true)) "အသံထုတ်လုပ်မှုကို ရပ်တန့်လိုက်ပါပြီ။"
                else "ကွန်ရက်ပြတ်တောက်မှု (${safe.ifBlank { "IO" }})"
            )
            else -> StudioError.Unknown(
                userMessageMy = "$providerName အမှား — ${safe.ifBlank { "မမျှော်လင့်ထားသော အမှား" }}",
                technicalSummary = safe
            )
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
