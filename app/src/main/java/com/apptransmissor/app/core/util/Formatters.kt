package com.apptransmissor.app.core.util

import java.util.Locale

object Formatters {

    /** 10000L -> "0:10"; 3671000L -> "1:01:11". */
    fun msToTime(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0)) / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    /** 1536L -> "1.5 KB"; 5368709120L -> "5.0 GB". */
    fun bytes(value: Long): String {
        if (value < 1024L) return "$value B"
        val kb = value / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.1f GB", mb / 1024.0)
    }

    fun qualityLabel(height: Int?): String = when (height) {
        null -> "Auto"
        2160 -> "4K"
        1080 -> "1080p"
        720 -> "720p"
        480 -> "480p"
        else -> "${height}p"
    }
}
