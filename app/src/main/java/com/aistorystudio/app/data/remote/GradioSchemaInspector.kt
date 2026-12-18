package com.aistorystudio.app.data.remote

import com.aistorystudio.app.domain.provider.TtsSchemaCapabilities
import com.aistorystudio.app.domain.provider.TtsVoiceDescriptor
import org.json.JSONArray
import org.json.JSONObject

/**
 * Dynamically inspects Gradio API info schema (e.g. GET /gradio_api/info)
 * to discover endpoint names, parameter ordering, speed controls, and voice choices
 * instead of assuming fixed request shapes.
 */
class GradioSchemaInspector {

    fun parseSchema(rawJson: String): Result<TtsSchemaCapabilities> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Gradio API schema response is empty."))
        }
        return runCatching {
            val root = JSONObject(rawJson)
            val namedEndpoints = root.optJSONObject("named_endpoints") ?: JSONObject()
            val endpointKeys = namedEndpoints.keys().asSequence().toList()
            if (endpointKeys.isEmpty()) {
                throw IllegalStateException("No named_endpoints found in Gradio /gradio_api/info.")
            }

            // Prefer TTS-like endpoints if multiple exist
            val selectedEndpoint = endpointKeys.firstOrNull { key ->
                val lower = key.lowercase()
                lower.contains("tts") || lower.contains("synth") || lower.contains("generate") ||
                    lower.contains("speak") || lower.contains("predict")
            } ?: endpointKeys.first()

            val endpointObj = namedEndpoints.optJSONObject(selectedEndpoint) ?: JSONObject()
            val paramsArray = endpointObj.optJSONArray("parameters") ?: JSONArray()

            val parameterNames = mutableListOf<String>()
            val discoveredVoices = mutableListOf<TtsVoiceDescriptor>()
            var supportsSpeed = false
            var supportsPitch = false
            var minSpeed = 0.7f
            var maxSpeed = 1.4f

            for (i in 0 until paramsArray.length()) {
                val param = paramsArray.optJSONObject(i) ?: continue
                val paramName = param.optString("parameter_name")
                    .ifBlank { param.optString("label") }
                    .ifBlank { "param_$i" }
                parameterNames.add(paramName)

                val lowerName = paramName.lowercase()
                val labelLower = param.optString("label").lowercase()
                val typeObj = param.optJSONObject("type")

                if (lowerName.contains("speed") || lowerName.contains("rate") ||
                    labelLower.contains("speed") || labelLower.contains("rate")
                ) {
                    supportsSpeed = true
                    param.optDouble("minimum").takeIf { !it.isNaN() }?.let { minSpeed = it.toFloat().coerceAtLeast(0.5f) }
                    param.optDouble("maximum").takeIf { !it.isNaN() }?.let { maxSpeed = it.toFloat().coerceAtMost(2.0f) }
                }
                if (lowerName.contains("pitch") || labelLower.contains("pitch")) {
                    supportsPitch = true
                }

                if (lowerName.contains("voice") || lowerName.contains("speaker") ||
                    labelLower.contains("voice") || labelLower.contains("speaker")
                ) {
                    val enumArr = typeObj?.optJSONArray("enum")
                        ?: param.optJSONObject("python_type")?.optJSONArray("enum")
                        ?: param.optJSONArray("choices")
                    if (enumArr != null) {
                        for (j in 0 until enumArr.length()) {
                            val rawChoice = enumArr.opt(j)
                            val voiceId = when (rawChoice) {
                                is JSONArray -> rawChoice.optString(1).ifBlank { rawChoice.optString(0) }
                                else -> rawChoice?.toString().orEmpty()
                            }.trim()
                            val display = when (rawChoice) {
                                is JSONArray -> rawChoice.optString(0).ifBlank { voiceId }
                                else -> formatVoiceLabel(voiceId)
                            }.trim()
                            if (voiceId.isNotBlank() && discoveredVoices.none { it.voiceId == voiceId }) {
                                discoveredVoices.add(
                                    TtsVoiceDescriptor(
                                        voiceId = voiceId,
                                        displayName = display,
                                        descriptionMy = "Gradio Schema မှ အလိုအလျောက် စစ်ဆေးတွေ့ရှိသော အသံ",
                                        supportsSpeed = supportsSpeed,
                                        supportsPitch = supportsPitch
                                    )
                                )
                            }
                        }
                    }
                }
            }

            val finalVoices = if (discoveredVoices.isNotEmpty()) {
                discoveredVoices
            } else {
                DEFAULT_NARA_VOICES
            }

            val cleanedEndpoint = selectedEndpoint.removePrefix("/")
            TtsSchemaCapabilities(
                endpointName = cleanedEndpoint,
                voices = finalVoices,
                parameterNames = parameterNames,
                supportsSpeed = supportsSpeed,
                supportsPitch = supportsPitch,
                minSpeed = minSpeed,
                maxSpeed = maxSpeed,
                isSpaceHealthy = true,
                schemaSummary = "Endpoint: /$cleanedEndpoint • Params: ${parameterNames.joinToString(", ")} • Voices: ${finalVoices.size}"
            )
        }
    }

    private fun formatVoiceLabel(voiceId: String): String {
        return voiceId
            .replace("-", " ")
            .replace("_", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
    }

    companion object {
        val DEFAULT_NARA_VOICES: List<TtsVoiceDescriptor> = listOf(
            TtsVoiceDescriptor("shoon", "Shoon (ရွှန်း)", "Nara Mini V1 Preset Voice (အမျိုးသမီးအသံ)"),
            TtsVoiceDescriptor("thazin", "Thazin (သဇင်)", "Nara Mini V1 Preset Voice (အမျိုးသမီးအသံ)"),
            TtsVoiceDescriptor("ko-banyar", "Ko Banyar (ကိုဗညား)", "Nara Mini V1 Preset Voice (အမျိုးသားအသံ)"),
            TtsVoiceDescriptor("htet-myat", "Htet Myat (ထက်မြက်)", "Nara Mini V1 Preset Voice (အမျိုးသားအသံ)")
        )
    }
}
