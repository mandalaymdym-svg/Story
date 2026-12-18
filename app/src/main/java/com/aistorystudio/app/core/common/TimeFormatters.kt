package com.aistorystudio.app.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatters {
    private val dateTimePattern = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.ENGLISH)
    private val dateOnlyPattern = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "မစမ်းသပ်ရသေးပါ"
        return dateTimePattern.format(Date(epochMs))
    }

    fun formatShortDate(epochMs: Long): String {
        if (epochMs <= 0L) return "-"
        return dateOnlyPattern.format(Date(epochMs))
    }

    fun formatDurationSeconds(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        return if (safe >= 60 && safe % 60 == 0) {
            "${safe}s (${safe / 60} မိနစ်)"
        } else {
            "${safe}s"
        }
    }
}
