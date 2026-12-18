package com.example.utils

object SecuritySanitizer {

    private val knownKeyPatterns = listOf(
        Regex("""gsk_[A-Za-z0-9_\-]{10,}"""),
        Regex("""AIza[0-9A-Za-z\-_]{15,}"""),
        Regex("""hf_[A-Za-z0-9]{10,}"""),
        Regex("""Bearer\s+[A-Za-z0-9\-_.=]{10,}""", RegexOption.IGNORE_CASE)
    )

    fun maskApiKey(key: String): String {
        val trimmed = key.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.length <= 8) return "••••"
        val prefix = trimmed.take(4)
        val suffix = trimmed.takeLast(4)
        return "$prefix••••$suffix"
    }

    fun sanitizeErrorMessage(rawMessage: String?, vararg sensitiveKeys: String): String {
        val nonNull = rawMessage?.takeIf { it.isNotBlank() } ?: return ""
        var cleaned: String = nonNull
        sensitiveKeys.forEach { secret ->
            val trimmed = secret.trim()
            if (trimmed.length >= 6) {
                cleaned = cleaned.replace(trimmed, "[REDACTED_KEY]")
            }
        }
        knownKeyPatterns.forEach { pattern ->
            cleaned = pattern.replace(cleaned, "[REDACTED_KEY]")
        }
        return cleaned
    }
}
