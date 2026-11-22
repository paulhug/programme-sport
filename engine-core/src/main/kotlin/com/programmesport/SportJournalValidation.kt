package com.programmesport

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Contrats du stockage, distincts des calculs purs Mistral. Aucune nouvelle table. */
object SportJournalValidation {
    private fun id(value: String) = value.matches(Regex("[a-zA-Z0-9_-]{1,100}"))
    private fun at(value: Long) = value in 0L..253402300799999L

    fun engagement(value: SportEngagement): Boolean = runCatching {
        require(id(value.id) && value.label.isNotBlank() && value.label.length <= 200)
        require(value.sport.isNotBlank() && value.sport.length <= 100 && value.minutes in 1..1440)
        val zone = ZoneId.of(value.zoneId)
        fun day(ms: Long) = at(ms) && Instant.ofEpochMilli(ms).atZone(zone).toLocalTime() == LocalTime.MIDNIGHT
        val fromAt = value.fromAt
        val untilAt = value.untilAt
        require(fromAt?.let(::at) != false && untilAt?.let(::at) != false)
        require(fromAt == null || untilAt == null || untilAt >= fromAt)
        when (value.recurrence) {
            SportEngagement.Recurrence.RECURRENT -> require(value.dayIso?.let { it in 1..7 } == true && value.dayAt == null)
            SportEngagement.Recurrence.ONE_OFF -> require(value.dayAt?.let(::day) == true && value.dayIso == null)
        }
        require(value.exceptions.size <= 500 && value.exceptions.map { it.id }.distinct().size == value.exceptions.size)
        require(value.exceptions.map { it.day }.distinct().size == value.exceptions.size)
        value.exceptions.forEach {
            require(id(it.id) && day(it.day))
            when (it.kind) {
                EngagementException.Kind.CANCELLED -> require(it.movedDay == null && it.movedStartMinute == null)
                EngagementException.Kind.MOVED -> require(it.movedDay?.let(::day) == true && it.movedStartMinute?.let { minute -> minute in 0..1439 } == true)
            }
        }
    }.isSuccess

    fun battery(value: AssessmentBattery): Boolean = runCatching {
        require(id(value.id) && value.name.isNotBlank() && value.name.length <= 200 && at(value.createdAt))
        require(value.items.size in 1..100)
        require(value.items.map { it.id }.distinct().size == value.items.size)
        require(value.items.map { it.order }.sorted() == (1..value.items.size).toList())
        fun validTarget(value: BatteryTarget) = value.protocolId.isNotBlank() && value.value.isFinite() && value.value > 0
        value.items.forEach {
            require(id(it.id) && it.protocolId.isNotBlank() && it.restMinutesBefore in 0..10080)
            require(it.target?.let { target -> target.protocolId == it.protocolId && validTarget(target) } != false)
        }
        require(value.personalTargets.size <= 100 && value.personalTargets.all { (key, item) ->
            key == item.protocolId && validTarget(item) && value.items.any { it.protocolId == key }
        })
    }.isSuccess

    fun link(value: BatteryResultLink): Boolean = id(value.batteryId) && id(value.itemId) &&
        value.testId.isNotBlank() && value.testId.length <= 200 && at(value.attemptedAt)

    /** Références vérifiées avant restauration, sans imposer au validateur d'append un historique entier. */
    fun referenceIssues(entries: List<Entry>): List<String> {
        val current = Journal.visible(entries)
        val byKind = HashMap<String, MutableMap<String, Int>>()
        current.forEachIndexed { index, entry ->
            byKind.getOrPut(entry.kind) { HashMap() }[entry.entity] = index
        }
        val historicalTests = entries.asSequence().filter { it.kind == "test" }.map { it.entity }.toHashSet()
        val seenMeasures = HashSet<Pair<String, String>>()
        var duplicate = false
        val issues = mutableListOf<String>()
        byKind["battery_result_link"].orEmpty().values.forEach { index ->
            val entry = current[index]
            val link = Codec.json.decodeFromString<BatteryResultLink>(entry.payload)
            if (!seenMeasures.add(link.batteryId to link.testId)) duplicate = true
            val battery = byKind["assessment_battery"]?.get(link.batteryId)?.let {
                Codec.json.decodeFromString<AssessmentBattery>(current[it].payload)
            }
            val item = battery?.items?.singleOrNull { it.id == link.itemId }
            val test = byKind["test"]?.get(link.testId)?.let {
                Codec.json.decodeFromString<TestResult>(current[it].payload)
            }
            // A deleted test remains a missing reference, never a replacement measurement.
            if (battery == null || item == null || (test == null && link.testId !in historicalTests) ||
                (test != null && test.protocol != item.protocolId))
                issues += "Association batterie incompatible : ${entry.entity}"
        }
        if (duplicate) issues.add(0, "Une mesure remplit plusieurs épreuves d'une batterie.")
        return issues
    }
}
