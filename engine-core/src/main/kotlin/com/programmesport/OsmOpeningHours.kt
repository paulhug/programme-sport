package com.programmesport

import java.time.DayOfWeek
import java.time.LocalDateTime

object OsmOpeningHours {
    private val dayNames =
        mapOf(
            "Mo" to DayOfWeek.MONDAY,
            "Tu" to DayOfWeek.TUESDAY,
            "We" to DayOfWeek.WEDNESDAY,
            "Th" to DayOfWeek.THURSDAY,
            "Fr" to DayOfWeek.FRIDAY,
            "Sa" to DayOfWeek.SATURDAY,
            "Su" to DayOfWeek.SUNDAY,
        )

    fun isOpen(spec: String, at: LocalDateTime): Boolean? {
        val trimmed = spec.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed == "24/7") return true
        val rules = trimmed.split(";").map { it.trim() }
        if (rules.any { it.isEmpty() }) return null
        val parsed = rules.map { parseRule(it) ?: return null }
        return parsed.any { it.applies(at) && !it.off }
    }

    private data class Rule(val days: Set<DayOfWeek>?, val ranges: List<Pair<Int, Int>>?, val off: Boolean) {
        fun applies(at: LocalDateTime): Boolean {
            if (days != null && at.dayOfWeek !in days) return false
            if (off) return true
            val minutes = at.hour * 60 + at.minute
            return ranges!!.any { (start, end) ->
                if (start <= end) minutes >= start && minutes < end
                else minutes >= start || minutes < end
            }
        }
    }

    private fun parseRule(rule: String): Rule? {
        val tokens = rule.split(Regex("\\s+"))
        if (tokens.size == 1) {
            if (tokens[0] == "off") return Rule(null, null, true)
            val ranges = parseRanges(tokens[0]) ?: return null
            return Rule(null, ranges, false)
        }
        if (tokens.size == 2) {
            val days = parseDays(tokens[0]) ?: return null
            if (tokens[1] == "off") return Rule(days, null, true)
            val ranges = parseRanges(tokens[1]) ?: return null
            return Rule(days, ranges, false)
        }
        return null
    }

    private fun parseDays(part: String): Set<DayOfWeek>? {
        val days = mutableSetOf<DayOfWeek>()
        for (item in part.split(",")) {
            val trimmed = item.trim()
            if ("-" in trimmed) {
                val bounds = trimmed.split("-")
                if (bounds.size != 2) return null
                val from = dayNames[bounds[0].trim()] ?: return null
                val to = dayNames[bounds[1].trim()] ?: return null
                var d = from.value
                while (true) {
                    days.add(DayOfWeek.of(d))
                    if (d == to.value) break
                    d = if (d == 7) 1 else d + 1
                }
            } else {
                days.add(dayNames[trimmed] ?: return null)
            }
        }
        return days
    }

    private fun parseRanges(part: String): List<Pair<Int, Int>>? {
        val ranges = mutableListOf<Pair<Int, Int>>()
        for (item in part.split(",")) {
            val bounds = item.trim().split("-")
            if (bounds.size != 2) return null
            val start = parseHHMM(bounds[0]) ?: return null
            val end = parseHHMM(bounds[1]) ?: return null
            ranges.add(start to end)
        }
        return ranges
    }

    private fun parseHHMM(token: String): Int? {
        val t = token.trim()
        if (!Regex("^([01][0-9]|2[0-3]):([0-5][0-9])$").matches(t)) return null
        val parts = t.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }
}
