package com.programmesport

import java.util.Locale

object PaceFormat {
    fun perKm(secondsPerKm: Double): String {
        if (!secondsPerKm.isFinite() || secondsPerKm < 0) return "—"
        val total = Math.round(secondsPerKm)
        return String.format(Locale.ROOT, "%d:%02d/km", total / 60, total % 60)
    }

    fun speedKmh(kmh: Double): String {
        if (!kmh.isFinite() || kmh < 0) return "—"
        return String.format(Locale.FRANCE, "%.1f km/h", kmh)
    }

    fun duration(totalSeconds: Long): String {
        if (totalSeconds < 0) return "—"
        val days = totalSeconds / 86400
        val hours = totalSeconds % 86400 / 3600
        val minutes = totalSeconds % 3600 / 60
        return when {
            days > 0 -> "$days j $hours h"
            hours > 0 -> String.format(Locale.ROOT, "%d h %02d", hours, minutes)
            else -> "$minutes min"
        }
    }
}
