package com.programmesport

import java.time.*
import kotlinx.serialization.encodeToString

internal class LoadedCarryFixture(val now: Long = Instant.parse("2026-11-16T12:00:00Z").toEpochMilli()) {
    val pack = ContentPack.load()
    val day = 86_400_000L
    val settings = Settings(timeZoneId = "UTC", easyPace = 390, coachMaxMinutes = 180)
    fun heat(at: Long = now) = LoadedHeatSignal(Instant.ofEpochMilli(at).atZone(ZoneOffset.UTC).toLocalDate(), LoadedHeat.NOT_STRONG)
    fun walk(id: String = "SYNTHETIC-walk", seconds: Long = 3600, kg: Double? = null, at: Long = now - 8 * day,
        sport: String = "walk", state: ActivityState = ActivityState.COMPLETED) = Activity(id, sport, at, "UTC",
        duration = seconds, carriedKg = kg, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC actual outing", at = at,
            dataDomain = SourceDataDomain.USER_FILE)), state = state)
    fun weight(kg: Double, health: Boolean = false, id: String = "SYNTHETIC-weight", at: Long = now - day) = Observation(id,
        "weight", kg, "kg", at, "UTC", Source(Origin.MANUAL, "SYNTHETIC actual weight", at = at,
            dataDomain = if (health) SourceDataDomain.HEALTH else SourceDataDomain.USER_FILE))
    fun row(kind: String, id: String, at: Long, payload: String) = Entry("revision-$kind-$id", id, kind, at, now, "UTC", payload)
    fun journal(activities: List<Activity> = listOf(walk()), observations: List<Observation> = emptyList(),
        goals: List<Goal> = emptyList(), access: Boolean = false, grant: HealthReadGrant = HealthReadGrant.absent(),
        pain: List<Pain> = emptyList()): SelfJournal {
        val configured = settings.copy(assistantHealthAccess = access)
        val equipment = pack.equipment.map { it.copy(confirmed = true) }
        val rows = activities.map { row("activity", it.id, it.at, Codec.json.encodeToString(it)) } +
            observations.map { row("observation", it.id, it.at, Codec.json.encodeToString(it)) } +
            goals.map { row("goal", it.id, it.modified, Codec.json.encodeToString(it)) } +
            row("settings", "preferences", now, Codec.json.encodeToString(configured)) +
            equipment.map { row("equipment", it.id, now, Codec.json.encodeToString(it)) }
        return SelfJournal(Input(activities.filter(ActivityFacts::isTrainingInput), goals, pain, equipment, configured),
            observations = observations, entries = rows, health = grant)
    }
    fun flatClaims(a: Activity, painless: Boolean = true): List<Observation> {
        val at = a.at + 2 * 3_600_000L
        fun claim(metric: String, value: Double, domain: SourceDataDomain) = Observation("$metric-${a.id}", metric, value,
            LoadedWalkPrograms.BOOLEAN_UNIT, at, a.zone, Source(Origin.MANUAL, "SYNTHETIC voluntary declaration",
                "revision-activity-${a.id}", at, domain))
        return listOf(claim(LoadedWalkPrograms.FLAT_METRIC, 1.0, SourceDataDomain.USER_FILE),
            claim(LoadedWalkPrograms.PAIN_FREE_METRIC, if (painless) 1.0 else 0.0, SourceDataDomain.HEALTH))
    }
}
