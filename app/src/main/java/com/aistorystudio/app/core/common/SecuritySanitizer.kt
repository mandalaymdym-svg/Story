package com.aistorystudio.app.core.common

object SecuritySanitizer {

    private val bearerRegex = Regex("(?i)(Bearer\\s+)[A-Za-z0-9._\\-]{8,}")
    private val queryKeyRegex = Regex("(?i)([?&]key=)[^&\\s]+")
    private val groqKeyRegex = Regex("gsk_[A-Za-z0-9_]{12,}")
    private val geminiKeyRegex = Regex("AIza[A-Za-z0-9_\\-]{16,}")
    private val hfTokenRegex = Regex("hf_[A-Za-z0-9_]{12,}")
    private val genericSkRegex = Regex("sk-[A-Za-z0-9_\\-]{12,}")

    fun maskSecret(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length <= 6) return "••••••"
        val prefixLen = if (trimmed.length >= 12) 4 else 2
        val suffixLen = 4
        return "${trimmed.take(prefixLen)}••••${trimmed.takeLast(suffixLen)}"
    }

    fun sanitizeMessage(raw: String?, vararg knownSecrets: String): String {
        if (raw.isNullOrBlank()) return ""
        var cleaned: String = raw
        knownSecrets
            .map { it.trim() }
            .filter { it.length >= 6 }
            .forEach { secret ->
                cleaned = cleaned.replace(secret, "[REDACTED_KEY]")
            }
        cleaned = bearerRegex.replace(cleaned, "$1[REDACTED_KEY]")
        cleaned = queryKeyRegex.replace(cleaned, "$1[REDACTED_KEY]")
        cleaned = groqKeyRegex.replace(cleaned, "[REDACTED_KEY]")
        cleaned = geminiKeyRegex.replace(cleaned, "[REDACTED_KEY]")
        cleaned = hfTokenRegex.replace(cleaned, "[REDACTED_KEY]")
        cleaned = genericSkRegex.replace(cleaned, "[REDACTED_KEY]")
        return cleaned.trim()
    }
}
