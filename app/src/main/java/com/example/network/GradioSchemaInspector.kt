package com.example.network

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.SocketTimeoutException

private const val TAG = "GradioNaraTts"

data class GradioParameterSpec(
    val name: String,
    val label: String,
    val type: String,
    val hasDefault: Boolean,
    val defaultValue: Any?,
    val choices: List<String>
)

data class GradioEndpointSchema(
    val apiName: String,
    val parameters: List<GradioParameterSpec>,
    val textParamIndex: Int,
    val voiceParamIndex: Int,
    val speedParamIndex: Int,
    val discoveredVoices: List<String>
) {
    val supportsServerSpeed: Boolean
        get() = speedParamIndex >= 0
}

sealed interface GradioCallOutcome {
    data class AudioBytes(
        val bytes: ByteArray,
        val fileExtension: String,
        val schema: GradioEndpointSchema
    ) : GradioCallOutcome

    data class RateLimited(
        val retryAfterSeconds: Int,
        val messageMy: String
    ) : GradioCallOutcome

    data class Failure(
        val messageMy: String
    ) : GradioCallOutcome
}

object GradioSchemaParser {

    private val preferredEndpointNames = listOf("synthesize", "tts", "generate", "speak", "predict")

    fun parseEndpointSchema(infoJson: String): GradioEndpointSchema? {
        val root = runCatching { JSONObject(infoJson) }.getOrNull() ?: return null
        val named = root.optJSONObject("named_endpoints")
        val unnamed = root.optJSONObject("unnamed_endpoints")

        val candidates = mutableListOf<Pair<String, JSONObject>>()
        if (named != null) {
            val keys = named.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = named.optJSONObject(key)
                if (obj != null) {
                    candidates += key to obj
                }
            }
        }
        if (candidates.isEmpty() && unnamed != null) {
            val keys = unnamed.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = unnamed.optJSONObject(key)
                if (obj != null) {
                    candidates += key to obj
                }
            }
        }
        if (candidates.isEmpty()) return null

        val chosen = candidates.sortedBy { (name, obj) ->
            val clean = name.trimStart('/').lowercase()
            val prefRank = preferredEndpointNames.indexOfFirst { clean.contains(it) }
                .let { if (it >= 0) it else 50 }
            val paramCount = obj.optJSONArray("parameters")?.length() ?: 99
            prefRank * 100 + paramCount
        }.first()

        val rawEndpointName = chosen.first.trimStart('/').ifBlank { "predict" }
        val paramArray = chosen.second.optJSONArray("parameters") ?: JSONArray()
        val params = buildList {
            for (i in 0 until paramArray.length()) {
                val item = paramArray.optJSONObject(i) ?: continue
                val paramName = item.optString("parameter_name")
                    .ifBlank { item.optString("label") }
                    .ifBlank { "param_$i" }
                val label = item.optString("label", paramName)
                val typeObj = item.optJSONObject("type")
                val pythonTypeObj = item.optJSONObject("python_type")
                val typeName = typeObj?.optString("type")
                    ?.ifBlank { pythonTypeObj?.optString("type").orEmpty() }
                    .orEmpty()
                    .lowercase()
                val hasDefault = item.optBoolean("parameter_has_default", false)
                val defaultVal = if (item.has("parameter_default") && !item.isNull("parameter_default")) {
                    item.get("parameter_default")
                } else {
                    null
                }
                val choices = extractChoices(item, typeObj)
                add(
                    GradioParameterSpec(
                        name = paramName,
                        label = label,
                        type = typeName,
                        hasDefault = hasDefault,
                        defaultValue = defaultVal,
                        choices = choices
                    )
                )
            }
        }

        if (params.isEmpty()) return null

        val voiceIdx = params.indexOfFirst { spec ->
            val key = "${spec.name} ${spec.label}".lowercase()
            key.contains("voice") ||
                key.contains("speaker") ||
                key.contains("preset") ||
                spec.choices.any { it.equals("shoon", ignoreCase = true) }
        }

        val speedIdx = params.indexOfFirst { spec ->
            val key = "${spec.name} ${spec.label}".lowercase()
            (key.contains("speed") || key.contains("rate") || key.contains("pace") || key.contains("tempo")) &&
                (spec.type.contains("number") || spec.type.contains("float") || spec.type.contains("int") || spec.defaultValue is Number)
        }

        val textIdx = params.indexOfFirst { spec ->
            val key = "${spec.name} ${spec.label}".lowercase()
            (key.contains("text") || key.contains("input") || key.contains("script") || key.contains("prompt")) &&
                params.indexOf(spec) != voiceIdx &&
                params.indexOf(spec) != speedIdx
        }.let { idx ->
            if (idx >= 0) idx else params.indexOfFirst {
                val i = params.indexOf(it)
                i != voiceIdx && i != speedIdx
            }.coerceAtLeast(0)
        }

        val discoveredVoices = if (voiceIdx >= 0) params[voiceIdx].choices else emptyList()

        return GradioEndpointSchema(
            apiName = rawEndpointName,
            parameters = params,
            textParamIndex = textIdx,
            voiceParamIndex = voiceIdx,
            speedParamIndex = speedIdx,
            discoveredVoices = discoveredVoices
        )
    }

    private fun extractChoices(paramObj: JSONObject, typeObj: JSONObject?): List<String> {
        val result = mutableListOf<String>()
        val enumArr = typeObj?.optJSONArray("enum") ?: paramObj.optJSONArray("choices")
        if (enumArr != null) {
            for (i in 0 until enumArr.length()) {
                val entry = enumArr.opt(i)
                when (entry) {
                    is String -> if (entry.isNotBlank()) result += entry
                    is JSONArray -> if (entry.length() > 0) {
                        val value = entry.optString(entry.length() - 1).ifBlank { entry.optString(0) }
                        if (value.isNotBlank()) result += value
                    }
                }
            }
        }
        return result.distinct()
    }

    fun buildPayloadData(
        schema: GradioEndpointSchema,
        text: String,
        voiceId: String,
        speakingSpeed: Float
    ): JSONArray {
        val data = JSONArray()
        schema.parameters.forEachIndexed { index, spec ->
            val value: Any = when (index) {
                schema.textParamIndex -> text
                schema.voiceParamIndex -> {
                    if (spec.choices.isNotEmpty()) {
                        spec.choices.firstOrNull { it.equals(voiceId, ignoreCase = true) }
                            ?: spec.defaultValue
                            ?: spec.choices.first()
                    } else {
                        voiceId
                    }
                }
                schema.speedParamIndex -> speakingSpeed.toDouble()
                else -> {
                    when {
                        spec.hasDefault && spec.defaultValue != null -> spec.defaultValue
                        spec.type.contains("bool") -> false
                        spec.type.contains("number") || spec.type.contains("float") -> 1.0
                        spec.type.contains("int") -> 0
                        spec.choices.isNotEmpty() -> spec.choices.first()
                        else -> JSONObject.NULL
                    }
                }
            }
            data.put(value)
        }
        return data
    }

    fun extractAudioUrlFromSseData(sseDataJson: String, baseUrl: String): String? {
        val trimmed = sseDataJson.trim()
        if (trimmed.isBlank()) return null
        val cleanBase = baseUrl.trimEnd('/')

        val arr = runCatching { JSONArray(trimmed) }.getOrNull() ?: return null
        for (i in 0 until arr.length()) {
            val elem = arr.opt(i) ?: continue
            when (elem) {
                is JSONObject -> {
                    val directUrl = elem.optString("url")
                    if (directUrl.isNotBlank()) {
                        return resolveUrl(directUrl, cleanBase)
                    }
                    val path = elem.optString("path")
                    if (path.isNotBlank()) {
                        return "$cleanBase/gradio_api/file=$path"
                    }
                }
                is String -> {
                    if (elem.startsWith("http://") || elem.startsWith("https://") || elem.startsWith("/")) {
                        return resolveUrl(elem, cleanBase)
                    }
                }
            }
        }
        return null
    }

    private fun resolveUrl(rawUrl: String, cleanBase: String): String {
        return when {
            rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
            rawUrl.startsWith("/") -> "$cleanBase$rawUrl"
            else -> "$cleanBase/$rawUrl"
        }
    }

    fun detectAudioExtension(bytes: ByteArray, url: String?, contentType: String?): String {
        if (bytes.size >= 4) {
            // RIFF....WAVE
            if (bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()
            ) {
                return "wav"
            }
            // OggS
            if (bytes[0] == 'O'.code.toByte() &&
                bytes[1] == 'g'.code.toByte() &&
                bytes[2] == 'g'.code.toByte() &&
                bytes[3] == 'S'.code.toByte()
            ) {
                return "ogg"
            }
            // fLaC
            if (bytes[0] == 'f'.code.toByte() &&
                bytes[1] == 'L'.code.toByte() &&
                bytes[2] == 'a'.code.toByte() &&
                bytes[3] == 'C'.code.toByte()
            ) {
                return "flac"
            }
            // ID3 or MPEG sync
            if ((bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) ||
                (bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE0) == 0xE0)
            ) {
                return "mp3"
            }
        }

        val lowerUrl = url.orEmpty().lowercase()
        val lowerCt = contentType.orEmpty().lowercase()
        return when {
            lowerUrl.endsWith(".wav") || "wav" in lowerCt -> "wav"
            lowerUrl.endsWith(".ogg") || "ogg" in lowerCt -> "ogg"
            lowerUrl.endsWith(".mp3") || "mpeg" in lowerCt || "mp3" in lowerCt -> "mp3"
            else -> "wav"
        }
    }
}

class GradioNaraTtsClient(
    private val httpClient: OkHttpClient,
    private val baseUrl: String = DEFAULT_SPACE_BASE_URL,
    private val tokenProvider: () -> String = { "" }
) {
    @Volatile
    private var cachedSchema: GradioEndpointSchema? = null

    @Volatile
    private var rateLimitUntilMillis: Long = 0L

    private fun Request.Builder.withOptionalHfAuth(overrideToken: String? = null): Request.Builder {
        val token = (overrideToken ?: tokenProvider()).trim()
        if (token.isNotBlank()) {
            header("Authorization", "Bearer $token")
        }
        return this
    }

    suspend fun verifyHfTokenIfPresent(overrideToken: String? = null): Result<String?> =
        withContext(Dispatchers.IO) {
            val token = (overrideToken ?: tokenProvider()).trim()
            if (token.isBlank()) {
                return@withContext Result.success(null)
            }
            val request = Request.Builder()
                .url(com.example.domain.AiProviderConfig.HF_WHOAMI_URL)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            try {
                httpClient.newCall(request).execute().use { resp ->
                    when (resp.code) {
                        200 -> {
                            val name = runCatching {
                                JSONObject(resp.body?.string().orEmpty()).optString("name")
                            }.getOrNull().orEmpty().ifBlank { "Hugging Face User" }
                            Result.success(name)
                        }
                        401, 403 -> Result.failure(
                            IllegalStateException("HF_TOKEN မှားယွင်းနေပါသည် သို့မဟုတ် ခွင့်ပြုချက်မရှိပါ (HTTP ${resp.code})။")
                        )
                        429 -> Result.failure(
                            IllegalStateException("Hugging Face Rate Limit (429) ပြည့်နေပါသည်။ ခဏစောင့်ပြီး ထပ်မံစမ်းသပ်ပါ။")
                        )
                        else -> Result.failure(
                            IllegalStateException("HF_TOKEN စစ်ဆေးမှု မအောင်မြင်ပါ (HTTP ${resp.code})။")
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Result.failure(IllegalStateException("အင်တာနက်ချိတ်ဆက်မှု မရရှိပါ။"))
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(
                        com.example.utils.SecuritySanitizer.sanitizeErrorMessage(
                            "HF_TOKEN စစ်ဆေးရာတွင် အမှားဖြစ်ပွားပါသည် (${e.localizedMessage ?: "Unknown"})။",
                            token
                        )
                    )
                )
            }
        }

    suspend fun getOrFetchSchema(overrideToken: String? = null): Result<GradioEndpointSchema> = withContext(Dispatchers.IO) {
        if (overrideToken == null) {
            cachedSchema?.let { return@withContext Result.success(it) }
        }
        val cleanBase = baseUrl.trimEnd('/')
        val request = Request.Builder()
            .url("$cleanBase/gradio_api/info")
            .withOptionalHfAuth(overrideToken)
            .get()
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val code = response.code
                    val msg = when (code) {
                        401, 403 -> "Nara Mini V1 Space အတွက် HF_TOKEN လိုအပ်နေပါသည် သို့မဟုတ် Token မှားနေပါသည် (HTTP $code)။"
                        503 -> "Nara Mini V1 TTS Space ယာယီနားနေပါသည် (HTTP 503)။ ခေတ္တစောင့်ပြီး ထပ်မံကြိုးစားပါ။"
                        429 -> "TTS Server Rate Limit (429) ပြည့်နေပါသည်။ ခဏစောင့်ပြီး ထပ်မံစမ်းသပ်ပါ။"
                        else -> "Nara Mini V1 TTS Schema ကို စစ်ဆေး၍မရပါ (HTTP $code)။"
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val body = response.body?.string().orEmpty()
                val schema = GradioSchemaParser.parseEndpointSchema(body)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Nara Mini V1 TTS endpoint schema ကို ဖတ်ရှု၍မရပါ။")
                    )
                cachedSchema = schema
                Result.success(schema)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Result.failure(IllegalStateException("TTS Server ချိတ်ဆက်ချိန် ကြာမြင့်သွားပါသည်။"))
        } catch (e: IOException) {
            Result.failure(IllegalStateException("အင်တာနက်ချိတ်ဆက်မှု မရရှိပါ။ လိုင်းစစ်ဆေးပြီး Retry နှိပ်ပါ။"))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("TTS Server စစ်ဆေးရာတွင် အမှားဖြစ်ပွားပါသည် (${e.localizedMessage ?: "Unknown"})။"))
        }
    }

    suspend fun synthesizeSpeech(
        text: String,
        voiceId: String,
        speakingSpeed: Float,
        overrideToken: String? = null
    ): GradioCallOutcome = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (now < rateLimitUntilMillis) {
            val remaining = ((rateLimitUntilMillis - now) / 1000L).toInt().coerceAtLeast(1)
            return@withContext GradioCallOutcome.RateLimited(
                retryAfterSeconds = remaining,
                messageMy = "Nara TTS Rate Limit (429) ကြောင့် $remaining စက္ကန့် စောင့်ဆိုင်းပြီးမှ ပြန်လည်ကြိုးစားပါ။"
            )
        }

        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return@withContext GradioCallOutcome.Failure("အသံသွင်းရန် စာသား အလွတ်ဖြစ်နေပါသည်။")
        }

        val schema = getOrFetchSchema(overrideToken).getOrElse { error ->
            return@withContext GradioCallOutcome.Failure(
                error.message ?: "Nara Mini V1 TTS Server ကို ချိတ်ဆက်၍မရပါ။"
            )
        }

        val cleanBase = baseUrl.trimEnd('/')
        val payloadJson = JSONObject().apply {
            put(
                "data",
                GradioSchemaParser.buildPayloadData(
                    schema = schema,
                    text = cleanText,
                    voiceId = voiceId,
                    speakingSpeed = speakingSpeed
                )
            )
        }.toString()

        try {
            // Step 1: POST /gradio_api/call/{apiName}
            val callRequest = Request.Builder()
                .url("$cleanBase/gradio_api/call/${schema.apiName}")
                .withOptionalHfAuth(overrideToken)
                .post(payloadJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val eventId: String = httpClient.newCall(callRequest).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    return@withContext GradioCallOutcome.Failure(
                        "HF_TOKEN ခွင့်ပြုချက်မရှိပါ (HTTP ${response.code})။ AI Provider Settings တွင် HF_TOKEN ကို စစ်ဆေးပါ။"
                    )
                }
                if (response.code == 429) {
                    val retryAfter = response.header("Retry-After")
                        ?.trim()?.toIntOrNull()?.coerceIn(1, 180) ?: 15
                    rateLimitUntilMillis = System.currentTimeMillis() + retryAfter * 1000L
                    return@withContext GradioCallOutcome.RateLimited(
                        retryAfterSeconds = retryAfter,
                        messageMy = "Nara TTS Rate Limit (429) ပြည့်သွားပါသည်။ $retryAfter စက္ကန့်အကြာတွင် ပြန်လည်ကြိုးစားပါ။"
                    )
                }
                if (response.code == 503) {
                    return@withContext GradioCallOutcome.Failure(
                        "Nara Mini V1 TTS Space ယာယီနားနေပါသည် (503)။ ခေတ္တစောင့်ပြီး Retry နှိပ်ပါ။"
                    )
                }
                if (!response.isSuccessful) {
                    Log.e(TAG, "Gradio POST failed HTTP ${response.code}")
                    return@withContext GradioCallOutcome.Failure(
                        "TTS အသံသွင်းရန် တောင်းဆိုမှု မအောင်မြင်ပါ (HTTP ${response.code})။"
                    )
                }
                val bodyStr = response.body?.string().orEmpty()
                val parsedId = runCatching { JSONObject(bodyStr).optString("event_id") }.getOrNull().orEmpty()
                if (parsedId.isBlank()) {
                    return@withContext GradioCallOutcome.Failure("TTS Server မှ event_id မရရှိပါ။")
                }
                parsedId
            }

            // Step 2: Stream SSE GET /gradio_api/call/{apiName}/{eventId}
            val sseRequest = Request.Builder()
                .url("$cleanBase/gradio_api/call/${schema.apiName}/$eventId")
                .withOptionalHfAuth(overrideToken)
                .header("Accept", "text/event-stream")
                .get()
                .build()

            var audioUrl: String? = null
            var sseError: String? = null

            httpClient.newCall(sseRequest).execute().use { sseResponse ->
                if (!sseResponse.isSuccessful) {
                    return@withContext GradioCallOutcome.Failure(
                        "TTS အသံဖိုင်ရယူမှု မအောင်မြင်ပါ (HTTP ${sseResponse.code})။"
                    )
                }

                val stream = sseResponse.body?.byteStream()
                    ?: return@withContext GradioCallOutcome.Failure("TTS Stream ဒေတာ မရရှိပါ။")

                BufferedReader(InputStreamReader(stream)).use { reader ->
                    var currentEvent = ""
                    var line = reader.readLine()
                    while (line != null) {
                        when {
                            line.startsWith("event:") -> {
                                currentEvent = line.removePrefix("event:").trim().lowercase()
                            }
                            line.startsWith("data:") -> {
                                val dataPayload = line.removePrefix("data:").trim()
                                if (currentEvent == "error") {
                                    sseError = dataPayload.ifBlank { "TTS Server အမှားဖြစ်ပွားပါသည်။" }
                                    break
                                } else if (currentEvent == "complete") {
                                    audioUrl = GradioSchemaParser.extractAudioUrlFromSseData(
                                        sseDataJson = dataPayload,
                                        baseUrl = cleanBase
                                    )
                                    break
                                }
                            }
                        }
                        line = reader.readLine()
                    }
                }
            }

            if (sseError != null) {
                return@withContext GradioCallOutcome.Failure(
                    "Nara TTS Server မှ အသံမထုတ်နိုင်ပါ ($sseError)။"
                )
            }

            val resolvedAudioUrl = audioUrl
                ?: return@withContext GradioCallOutcome.Failure("Nara TTS မှ အသံဖိုင် URL ပြန်မရရှိပါ။")

            // Step 3: Download actual audio file bytes
            val audioRequest = Request.Builder()
                .url(resolvedAudioUrl)
                .withOptionalHfAuth(overrideToken)
                .get()
                .build()

            httpClient.newCall(audioRequest).execute().use { fileResp ->
                if (!fileResp.isSuccessful) {
                    return@withContext GradioCallOutcome.Failure(
                        "ထုတ်လုပ်ပြီးသော အသံဖိုင်ကို ဒေါင်းလုဒ်မရပါ (HTTP ${fileResp.code})။"
                    )
                }
                val bytes = fileResp.body?.bytes() ?: ByteArray(0)
                if (bytes.isEmpty()) {
                    return@withContext GradioCallOutcome.Failure("ရရှိလာသော အသံဖိုင်သည် အလွတ်ဖြစ်နေပါသည်။")
                }
                val ext = GradioSchemaParser.detectAudioExtension(
                    bytes = bytes,
                    url = resolvedAudioUrl,
                    contentType = fileResp.header("Content-Type")
                )
                GradioCallOutcome.AudioBytes(
                    bytes = bytes,
                    fileExtension = ext,
                    schema = schema
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            Log.e(TAG, "Nara TTS timed out", e)
            GradioCallOutcome.Failure("Nara TTS အသံထုတ်လုပ်ချိန် ကြာမြင့်သွားပါသည်။ Retry နှိပ်၍ ထပ်မံကြိုးစားပါ။")
        } catch (e: IOException) {
            Log.e(TAG, "Nara TTS network error", e)
            GradioCallOutcome.Failure("အင်တာနက်ချိတ်ဆက်မှု မရရှိပါ။ လိုင်းစစ်ဆေးပြီး Retry နှိပ်ပါ။")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Nara TTS error", e)
            GradioCallOutcome.Failure("အသံသွင်းရာတွင် အမှားဖြစ်ပွားပါသည် (${e.localizedMessage ?: "Unknown"})။")
        }
    }

    companion object {
        const val DEFAULT_SPACE_BASE_URL = "https://hugging-apps-nara-mini-v1-tts.hf.space"
    }
}
