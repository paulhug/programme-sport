package com.programmesport.physiology

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Codec
import com.programmesport.Entry
import com.programmesport.Observation
import com.programmesport.Origin
import com.programmesport.Source
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Adaptateur du journal réel, lecture seule (PROMPT-GLM-2 §3). Chaque traduction
 * est vérifiée sur les types réels de `domain-model`/`engine-core`, avec les
 * conventions réelles des writers (métriques V1 `sleep`/`rhr`/`hrv`, séance
 * guidée, sortie Outdoor confirmée, import Health Connect).
 */
class JournalAdapterTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val day = LocalDate.of(2026, 11, 7)

    private fun at(day: LocalDate, hour: Int = 12, minute: Int = 0) =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun activity(
        state: ActivityState = ActivityState.COMPLETED,
        durationMinutes: Long? = 60,
        activeMinutes: Long? = null,
        rpe: Double? = 6.0,
        atDay: LocalDate = day.minusDays(1),
        atHour: Int = 18,
        id: String = "a-$state",
        zoneId: String = zone.id,
    ) = Activity(
        id = id,
        sport = "musculation",
        at = at(atDay, atHour),
        zone = zoneId,
        duration = durationMinutes?.let { it * 60L },
        rpe = rpe,
        sources = listOf(Source(Origin.MEASURED, "app", at = 0L)),
        activeDuration = activeMinutes?.let { it * 60L },
        state = state,
    )

    private fun observation(metric: String, value: Double, unit: String, atDay: LocalDate, hour: Int = 7, source: String = "samsung") =
        Observation(
            id = "o-$metric-$atDay-$hour-$source",
            metric = metric,
            value = value,
            unit = unit,
            at = at(atDay, hour),
            zone = zone.id,
            source = Source(Origin.IMPORTED, "Health Connect · $source", at = 0L),
        )

    private fun entry(kind: String, entity: String, at: Long, payload: String, recorded: Long = at, deleted: Boolean = false, supersedes: String? = null) =
        Entry(id = "e-$kind-$entity-$recorded", entity = entity, kind = kind, at = at, recorded = recorded, zone = zone.id, payload = payload, deleted = deleted, supersedes = supersedes)

    // — Séances et sorties —

    @Test
    fun completedActivityIsTranslatedWithDeclaredDuration() {
        val sessions = JournalAdapter.fromActivities(listOf(activity()), zone)
        val s = sessions.single()
        assertEquals(day.minusDays(1), s.day)
        assertEquals(3600L, s.durationSeconds)
        assertEquals(6.0, s.rpe!!, 1e-9)
        assertEquals(ActivityState.COMPLETED, s.status)
    }

    @Test
    fun measuredActiveDurationWinsOverDeclaredDuration() {
        val sessions = JournalAdapter.fromActivities(listOf(activity(activeMinutes = 45)), zone)
        assertEquals(45L * 60L, sessions.single().durationSeconds)
    }

    @Test
    fun civilDayFollowsTheActivityZone() {
        val lateParis = activity(atDay = day.minusDays(1), atHour = 23)
        assertEquals(day.minusDays(1), JournalAdapter.fromActivities(listOf(lateParis), zone).single().day)
    }

    @Test
    fun historicalOutdoorDayUsesTheDisplayZone() {
        // Sortie Outdoor historique : id « outdoor- », zone UTC inconnue au départ
        // (ActivityCivilTime.historicalOutdoor). À 23 h 30 UTC le 6 novembre, le
        // jour civil tombe le 7 novembre à l'heure de Paris.
        val utcMillis = day.minusDays(1).atTime(23, 30).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val outing = activity(id = "outdoor-r1", zoneId = "UTC", atDay = day, atHour = 12)
            .copy(at = utcMillis, rawObservationIds = setOf("outdoor:r1"))
        assertEquals(day, JournalAdapter.fromActivities(listOf(outing), zone).single().day)
        // La même sortie vue depuis Tokyo change de jour : c'est bien le fuseau
        // d'affichage fourni qui décide.
        assertEquals(day, JournalAdapter.fromActivities(listOf(outing), ZoneId.of("Asia/Tokyo")).single().day)
    }

    @Test
    fun outdoorWithKnownZoneUsesItsOwnZone() {
        // Sortie confirmée récente : zone réelle connue (OutdoorJournal écrit la
        // zone de départ) — pas le fuseau d'affichage.
        val utcMillis = day.minusDays(1).atTime(23, 30).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val outing = activity(id = "outdoor-r2", zoneId = "UTC", atDay = day, atHour = 12)
            .copy(at = utcMillis, fieldSources = mapOf("zone" to Source(Origin.MANUAL, "saisie", at = 0L)))
        assertEquals(day.minusDays(1), JournalAdapter.fromActivities(listOf(outing), zone).single().day)
    }

    @Test
    fun onlyRealizedSessionsCarryLoadThroughTheEngine() {
        val states = listOf(
            ActivityState.COMPLETED, ActivityState.PARTIAL, ActivityState.PLANNED,
            ActivityState.PROPOSED, ActivityState.STARTED, ActivityState.ABANDONED, ActivityState.CANCELLED,
        )
        val sessions = JournalAdapter.fromActivities(states.map { activity(state = it) }, zone)
        assertEquals(7, sessions.size)
        val loads = TrainingLoad.dailyLoads(sessions)
        assertEquals(2, loads.values.sumOf { it.countedSessions })
    }

    // — Mesures Santé (journal V1 : rhr, hrv, sleep) —

    @Test
    fun healthObservationsAreTranslatedByV1Metric() {
        val health = JournalAdapter.fromObservations(
            listOf(
                observation("rhr", 54.0, "bpm", day, 6),
                observation("hrv", 48.0, "ms", day, 6),
            ),
        )
        assertEquals(1, health.restingHeartRates.size)
        assertEquals(54.0, health.restingHeartRates.single().bpm, 1e-9)
        assertEquals(day, health.restingHeartRates.single().day)
        assertEquals(48.0, health.hrv.single().rmssdMs, 1e-9)
        assertEquals(0, health.ignoredSleepAggregates)
    }

    @Test
    fun severalSourcesSameMorningAreAllKeptForTheEngineAverage() {
        val health = JournalAdapter.fromObservations(
            listOf(
                observation("rhr", 52.0, "bpm", day, 6, "montre"),
                observation("rhr", 56.0, "bpm", day, 7, "telephone"),
            ),
        )
        assertEquals(2, health.restingHeartRates.size)
        assertEquals(54.0, health.restingHeartRates.map { it.bpm }.average(), 1e-9)
    }

    @Test
    fun sleepAggregatesAreIgnoredAndCounted() {
        // Le sommeil du journal V1 est un agrégat journalier découpé à minuit :
        // pas de nuit complète reconstruisible — ignoré et listé, jamais deviné.
        val health = JournalAdapter.fromObservations(
            listOf(
                observation("sleep", 7.5, "h", day, 0),
                observation("sleep", 1.0, "h", day.minusDays(1), 0),
            ),
        )
        assertTrue(health.restingHeartRates.isEmpty())
        assertTrue(health.hrv.isEmpty())
        assertEquals(2, health.ignoredSleepAggregates)
    }

    @Test
    fun unexpectedUnitIsIgnoredNotGuessed() {
        val health = JournalAdapter.fromObservations(listOf(observation("rhr", 54.0, "kHz", day)))
        assertTrue(health.restingHeartRates.isEmpty())
    }

    @Test
    fun outOfScopeMetricsAreSilentlySkipped() {
        val health = JournalAdapter.fromObservations(
            listOf(
                observation("steps", 9000.0, "count", day),
                observation("weight", 74.5, "kg", day),
                observation("heart_rate", 120.0, "bpm", day, 12),
            ),
        )
        assertTrue(health.restingHeartRates.isEmpty() && health.hrv.isEmpty())
        assertEquals(0, health.ignoredSleepAggregates)
    }

    // — Journal brut (entrées) —

    @Test
    fun journalEntriesAreTranslatedWithIgnoredFamilies() {
        val activityJson = Codec.json.encodeToString(activity())
        val rhrJson = Codec.json.encodeToString(observation("rhr", 54.0, "bpm", day, 6))
        val hrvJson = Codec.json.encodeToString(observation("hrv", 48.0, "ms", day, 6))
        val sleepJson = Codec.json.encodeToString(observation("sleep", 7.5, "h", day, 0))
        val testJson = Codec.json.encodeToString(
            com.programmesport.TestResult(
                id = "t1", protocol = "cooper", value = 2800.0, at = at(day.minusDays(1)),
                warmupDone = true, respected = true,
            ),
        )
        val translation = JournalAdapter.fromJournal(
            listOf(
                entry("activity", "a1", at(day.minusDays(1)), activityJson),
                entry("observation", "o1", at(day), rhrJson),
                entry("observation", "o2", at(day), hrvJson),
                entry("observation", "o3", at(day), sleepJson),
                entry("test", "t1", at(day.minusDays(1)), testJson),
                entry("session", "a1", at(day.minusDays(1)), "{}"), // journal d'exécution : hors périmètre
                entry("goal", "g1", at(day), "{}"),
            ),
            zone,
        )
        assertEquals(1, translation.inputs.sessions.size)
        assertEquals(1, translation.inputs.restingHeartRates.size)
        assertEquals(1, translation.inputs.hrv.size)
        assertTrue(translation.inputs.nights.isEmpty())
        assertTrue(translation.ignored.any { it.startsWith("Sommeil du journal : 1 agrégat quotidien découpé à minuit") })
        assertTrue(translation.ignored.any { it.startsWith("1 résultat de test : le score ne se traduit pas") })
    }

    @Test
    fun deletedAndSupersededEntriesDoNotCount() {
        val first = Codec.json.encodeToString(activity(rpe = 6.0, id = "a1"))
        val revised = Codec.json.encodeToString(activity(rpe = 8.0, id = "a1"))
        val other = Codec.json.encodeToString(activity(rpe = 5.0, id = "a2"))
        val translation = JournalAdapter.fromJournal(
            listOf(
                entry("activity", "a1", at(day.minusDays(1), 18), first, recorded = 1),
                entry("activity", "a1", at(day.minusDays(1), 18), revised, recorded = 2, supersedes = "e-activity-a1-1"),
                entry("activity", "a2", at(day.minusDays(2), 18), other, recorded = 3),
                entry("activity", "a3", at(day.minusDays(3), 18), first, recorded = 4, deleted = true),
            ),
            zone,
        )
        // Le head courant de a1 (rpe 8) et a2 ; la suppression de a3 ne compte pas.
        assertEquals(listOf(8.0, 5.0), translation.inputs.sessions.map { it.rpe })
    }

    @Test
    fun unreadableEntryIsIgnoredAndListed() {
        val fine = Codec.json.encodeToString(activity())
        val translation = JournalAdapter.fromJournal(
            listOf(
                entry("activity", "a1", at(day.minusDays(1)), fine),
                entry("activity", "a2", at(day.minusDays(2)), "{ pas du json"),
            ),
            zone,
        )
        assertEquals(1, translation.inputs.sessions.size)
        assertTrue(translation.ignored.any { it.startsWith("Entrée activity « a2 » : illisible") })
    }
}
