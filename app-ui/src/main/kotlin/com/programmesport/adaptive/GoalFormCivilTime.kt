package com.programmesport.adaptive

import androidx.compose.runtime.staticCompositionLocalOf
import com.programmesport.GoalDates
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** A form retains the zone in which its date text was entered, including while travelling. */
internal val LocalGoalFormZone = staticCompositionLocalOf { ZoneId.systemDefault() }

internal class GoalFormCivilTime(val zone: ZoneId) {
    private val stamp = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT)
    fun deadline(at: Long): String = GoalDates.display(at, zone)
    fun parseDeadline(text: String): Long? = GoalDates.parse(text, zone)
    fun measuredAt(at: Long): String = Instant.ofEpochMilli(at).atZone(zone).format(stamp)
    fun parseMeasuredAt(text: String): Long {
        val local = LocalDateTime.parse(text, stamp)
        val offsets = zone.rules.getValidOffsets(local)
        require(offsets.size == 1) { "Cette heure est ambiguë ou inexistante dans ce fuseau. Choisis une autre heure." }
        return local.toInstant(offsets.single()).toEpochMilli()
    }
}
