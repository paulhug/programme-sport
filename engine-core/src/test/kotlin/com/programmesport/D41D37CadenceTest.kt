package com.programmesport

import com.programmesport.chemin.c5.D37PracticeMarkers
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** D37 changes a machine step ID, never the ultra role or the dose already planned or completed. */
class D41D37CadenceTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val week = LocalDate.parse("2026-10-26")
    private val goal = Goal("SYNTHETIC-ultra", "Ultra", "run", pack.tests.single { it.id == "run_42k" }.metric,
        null, "s", 1.0, null, GoalStatus.ACTIVE, now - 100 * day, now - 100 * day)
    private fun run(id: String, days: Int, minutes: Int, rpe: Double? = 3.0) = Activity(id, "run", now - days * day,
        "UTC", duration = minutes * 60L, rpe = rpe, sources = emptyList())
    private fun step(id: String, minutes: Int) = Step(id, "run", Block.MAIN, 1, seconds = minutes * 60,
        rest = 0, instruction = "SYNTHETIC unchanged dose", purpose = "SYNTHETIC")
    private fun input(activities: List<Activity>) = Input(activities, listOf(goal), emptyList(), pack.equipment,
        Settings(easyPace = 390, timeZoneId = "UTC"))
    private fun report(activities: List<Activity>, deload: Boolean = false): UltraRunning.Report =
        RunningPrograms.buildUltra(pack, input(activities), emptyList(), now, goal.id,
            UltraRunning.Context(if (deload) week.minusWeeks(3) else week, week, false, false, 80_000.0, 12.0))
    private fun pairHistory() = listOf(run("prior-a", 7, 180), run("prior-b", 4, 180), run("actual-j1", 1, 180)) +
        (1..3).map { run("planned-support-$it", 0, 60).copy(state = ActivityState.PLANNED) }
    private fun wrappers(activity: Activity): List<Activity> = listOf(activity) + listOf(
        "d37-night-v1/2026-10-26/", "d37-technical-v1/dry_rolling/").map { prefix ->
        activity.copy(targets = activity.targets.map { target ->
            target.copy(id = prefix + target.id).also { assertNotNull(D37PracticeMarkers.read(it.id)) } }) }

    @Test fun anAlreadyPlannedSecondDayKeepsTheTwentyOneDayCadenceThroughBothD37Wrappers() {
        assertTrue(report(pairHistory()).backToBack)
        val planned = run("future-j2", -20, 99).copy(state = ActivityState.PLANNED,
            targets = listOf(step("ultra-j2-future", 99)))
        wrappers(planned).forEach { variant ->
            assertFalse(variant.targets.single().id, report(pairHistory() + variant).backToBack)
            assertTrue(variant.targets.single().id, report(pairHistory() + variant.copy(at = now + 21 * day)).backToBack)
        }
    }

    @Test fun aCompletedSecondDayWithoutRpeKeepsItsRoleAndTheCadenceWithoutInventingAnAdjacentFirstDay() {
        val completed = run("previous-j2", 20, 99, rpe = null).copy(targets = listOf(step("ultra-j2-completed", 99)))
        wrappers(completed).forEach { variant ->
            assertFalse(variant.targets.single().id, report(pairHistory() + variant).backToBack)
            assertTrue(variant.targets.single().id, report(pairHistory() + variant.copy(at = now - 21 * day)).backToBack)
        }
    }

    @Test fun wrappedDeloadLongRunsStillConsumeTheLongVolumeCeilingEvenBelowNinetyMinutes() {
        val history = listOf(run("long-mon", 7, 90), run("long-thu", 4, 90)) +
            listOf(6, 5, 3, 2, 1).map { run("easy-$it", it, 60) } +
            listOf(1, 2).map { run("support-$it", 0, 60).copy(state = ActivityState.PLANNED) }
        val one = run("deload-one", 0, 63).copy(at = now - 4 * 3_600_000L,
            targets = listOf(step("ultra-j1-deload-one", 63)))
        val two = run("deload-two", 0, 63).copy(at = now - 2 * 3_600_000L,
            targets = listOf(step("ultra-j1-deload-two", 63)))
        assertTrue(report(history + one + two, deload = true).running.plans.isEmpty())
        wrappers(one).zip(wrappers(two)).forEach { (a, b) ->
            val actual = report(history + a + b, deload = true)
            assertTrue(a.targets.single().id + " / " + actual.running.blockers, actual.running.plans.isEmpty())
        }
    }

    @Test fun freeNotesAndMalformedOrNestedMarkersDoNotBecomeSecondDayEvidence() {
        val planned = run("not-a-proven-j2", -20, 99).copy(state = ActivityState.PLANNED,
            notes = "Un texte libre cite ultra-j2-imaginary ; ce n'est pas une identité de séance.")
        for (id in listOf("plain-step", "d37-night-v1/2026-02-30/ultra-j2-invalid-date",
            "d37-technical-v1/unrecognized-stage/ultra-j2-invalid-stage",
            "d37-night-v1/2026-10-26/d37-night-v1/2026-10-26/ultra-j2-nested")) {
            assertNull(D37PracticeMarkers.read(id))
            assertTrue(id, report(pairHistory() + planned.copy(targets = listOf(step(id, 99)))).backToBack)
        }
    }
}
