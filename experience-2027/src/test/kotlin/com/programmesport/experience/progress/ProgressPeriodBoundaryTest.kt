package com.programmesport.experience.progress

import com.programmesport.Activity
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Origin
import com.programmesport.SetResult
import com.programmesport.Source
import com.programmesport.experience.training.TrainingDemo
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** Contre-épreuves de l'appel réel à home, pas seulement du calcul de LocalDate. */
class ProgressPeriodBoundaryTest {
    private val now = Instant.parse("2026-10-26T00:30:00Z")
    private val paris = ZoneId.of("Europe/Paris")

    private fun strength(id: String, at: Long) = Activity(
        id, "strength", at, "Europe/Paris",
        sources = listOf(Source(Origin.MANUAL, "Contre-épreuve synthétique", at = at)),
        sets = listOf(SetResult("$id-set", "m1", id, Block.MAIN, 1, at,
            Load(LoadKind.BAR_TOTAL, 40.0, "bar20", 20.0), reps = 5, techniqueOk = true)),
    )

    private fun home(activities: List<Activity>, zone: ZoneId = paris, period: ProgressPeriod = ProgressPeriod.WEEKS4) =
        ProgressUniverse.home(ProgressInputs(activities, emptyList(), TrainingDemo.pack.tests,
            emptyList(), emptyMap(), emptyMap(), period, now, zone))

    private fun exercises(scene: ProgressHomeScene) = scene.groups.flatMap { it.lines }
        .filter { it.domain == ProgressDomain.EXERCISE }.map { it.key }.toSet()

    @Test fun theFirstCivilMidnightIsIncludedButThePreviousMillisecondAndFutureAreExcluded() {
        // Paris : 29 septembre 00:00 = 28 septembre 22:00 UTC, 28 jours civils inclusifs.
        val boundary = Instant.parse("2026-09-28T22:00:00Z").toEpochMilli()
        assertEquals(setOf("exercise:boundary", "exercise:now"), exercises(home(listOf(
            strength("before", boundary - 1), strength("boundary", boundary),
            strength("now", now.toEpochMilli()), strength("future", now.toEpochMilli() + 1),
        ))))
    }

    @Test fun changingDisplayZoneRecomputesThePeriodWithoutChangingStoredFacts() {
        val at = Instant.parse("2026-09-28T12:00:00Z").toEpochMilli()
        val activity = strength("boundary-zone", at)
        // Même instant courant : le 26 à Paris, encore le 25 à Los Angeles.
        assertEquals(emptySet<String>(), exercises(home(listOf(activity))))
        assertEquals(setOf("exercise:boundary-zone"), exercises(home(listOf(activity), ZoneId.of("America/Los_Angeles"))))
        assertEquals(at, activity.at)
        assertEquals("Europe/Paris", activity.zone)
        assertEquals(Origin.MANUAL, activity.sources.single().origin)
    }

    @Test fun allRetainsTheFirstActivityNearMidnightAndDoesNotInventAnExercise() {
        val first = strength("first", Instant.parse("2020-01-01T23:30:00Z").toEpochMilli())
        assertEquals(setOf("exercise:first"), exercises(home(listOf(first), period = ProgressPeriod.ALL)))
        assertEquals(emptySet<String>(), exercises(home(emptyList(), period = ProgressPeriod.ALL)))
        assertEquals("1 activité réalisée", home(listOf(first), period = ProgressPeriod.ALL).facts.activitiesFr)
    }
}
