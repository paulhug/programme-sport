package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class UltraRunningProgramsTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val week = LocalDate.parse("2026-10-26")
    private val p = pack.tests.single { it.id == "run_42k" }
    private val goal = Goal("synthetic-ultra", "Ultra", "run", p.metric, null, "s", 1.0, null,
        GoalStatus.ACTIVE, now - 100 * day, now - 100 * day)
    private fun context(start: LocalDate = week) = UltraRunning.Context(start, week, false, false, 80_000.0, 12.0,
        UltraRunning.WeeklyVolumeLimit(week, 360 * 60, SourceRef("SYNTHETIC-policy", "synthetic-limit", "synthetic-revision", now), "SYNTHETIC test boundary, not a production rule"))
    private fun run(id: String, days: Int, minutes: Int, rpe: Double = 2.0) = Activity(id, "run", now - days * day,
        "UTC", duration = minutes * 60L, rpe = rpe, sources = emptyList())
    private fun input(activities: List<Activity> = listOf(run("prior-a", 7, 90), run("prior-b", 4, 90), run("recent", 1, 30))) =
        Input(activities, listOf(goal), emptyList(), pack.equipment, Settings(easyPace = 390, timeZoneId = "UTC"))
    private fun report(i: Input = input(), c: UltraRunning.Context? = context()) = RunningPrograms.buildUltra(pack, i, emptyList(), now, goal.id, c)
    private fun seconds(p: Plan) = p.steps.filter { it.exercise == "run" }.sumOf { requireNotNull(it.seconds) * it.sets }

    @Test fun ultraLongRunGrowsAtMost15MinPerWeek() {
        val first = report()
        assertEquals(UltraRunning.Stage.PROGRESSION, first.stage)
        assertEquals(105 * 60, seconds(first.running.plans.single()))
        val done = run("new-real-long", 0, 105)
        val next = report(input(input().activities + done))
        val newlyAllowed = next.running.plans.sumOf(::seconds)
        assertTrue(105 * 60 + newlyAllowed <= requireNotNull(first.weeklyLongRunCeilingSeconds))
        assertEquals(195 * 60L, first.weeklyLongRunCeilingSeconds)
        assertTrue(first.running.plans.single().steps.filter { it.exercise == "run" }.all { !it.hard && it.paceLow != null })
        assertEquals(input().activities.size, 3)
    }

    @Test fun ultraBackToBackOnlyAfter3hAndEvery3Weeks() {
        val history = listOf(run("prior-a", 7, 180), run("prior-b", 4, 180), run("j1-real", 1, 180, rpe = 4.0))
        val pair = report(input(history))
        assertTrue(pair.backToBack)
        assertEquals(99 * 60, seconds(pair.running.plans.single()))
        assertTrue(seconds(pair.running.plans.single()) in 90 * 60..108 * 60)
        val intent = report(input(history.dropLast(1) + history.last().copy(state = ActivityState.PLANNED)))
        assertFalse(intent.backToBack)
        val previousPair = run("previous-j2", 20, 99).copy(targets = listOf(Step("ultra-j2-old", "run", Block.MAIN,
            1, seconds = 99 * 60, rest = 0, instruction = "", purpose = "")))
        assertFalse(report(input(history + previousPair)).backToBack)
        assertTrue(report(input(history + previousPair.copy(at = now - 21 * day))).backToBack)
        assertFalse(report(input(history + run("manual-j1", 11, 180) + run("manual-j2", 10, 99))).backToBack)
        assertFalse(report(input(history.dropLast(1) + run("j1-too-short", 1, 179))).backToBack)
    }

    @Test fun ultraOver100kmIsAccompanied() {
        assertEquals(UltraRunning.Ceiling.ADAPTED, report().ceiling)
        assertEquals(UltraRunning.Ceiling.ACCOMPANIED, report(c = context().copy(raceDistanceM = 100_001.0)).ceiling)
        assertEquals(UltraRunning.Ceiling.ACCOMPANIED, report(c = context().copy(raceDurationHours = 24.01)).ceiling)
        assertEquals(UltraRunning.Ceiling.ACCOMPANIED, report(c = context().copy(raceDistanceM = 165_000.0, raceDurationHours = null)).ceiling)
        assertEquals(UltraRunning.Ceiling.UNKNOWN, report(c = context().copy(raceDurationHours = null)).ceiling)
        assertTrue(report(c = context().copy(raceDurationHours = null)).running.plans.isEmpty())
    }

    @Test fun missingPrerequisiteUsesExactExistingAerobicBaseAndIntentIsNeverProof() {
        val noLong = input(listOf(run("short", 1, 45), run("intended", 2, 240).copy(state = ActivityState.PLANNED)))
        val base = RunningPrograms.build(pack, noLong, emptyList(), now, goal.id)
        val ultra = report(noLong)
        assertEquals(UltraRunning.Stage.BASE, ultra.stage)
        assertEquals(base.plans, ultra.running.plans)
        assertTrue(ultra.running.plans.filter { it.sport == "run" }.all { seconds(it) <= 45 * 60 })
        val oldLong = input(listOf(run("too-old", 43, 180), run("short", 1, 45)))
        assertEquals(UltraRunning.Stage.BASE, report(oldLong).stage)
    }

    @Test fun fourthWeekAndTwoStrongFatigueDeclarationsImposeThirtyPercentDeload() {
        val fourth = report(c = context(week.minusWeeks(3)))
        assertEquals(UltraRunning.Stage.DELOAD, fourth.stage)
        assertEquals(63 * 60, seconds(fourth.running.plans.single()))
        assertFalse(fourth.backToBack)
        val realizedDeload = run("realized-deload", 0, 63).copy(targets = fourth.running.plans.single().steps)
        val next = report(input(input().activities + realizedDeload), context(week.minusWeeks(3)))
        assertTrue(63 * 60 + next.running.plans.sumOf(::seconds) <= requireNotNull(fourth.weeklyLongRunCeilingSeconds))
        val fatigue = report(c = context().copy(strongFatiguePreviousWeek = true, strongFatigueCurrentWeek = true))
        assertEquals(UltraRunning.Stage.DELOAD, fatigue.stage)
        assertEquals(63 * 60, seconds(fatigue.running.plans.single()))
        assertEquals(UltraRunning.Stage.PROGRESSION, report(c = context().copy(strongFatigueCurrentWeek = true)).stage)
    }

    @Test fun missingPhaseOrFatigueStaysUnknownRatherThanFalseAndPainStopsProgression() {
        for (c in listOf(null, context().copy(cycleStart = null), context().copy(fatigueWeek = week.minusWeeks(1)),
            context().copy(strongFatigueCurrentWeek = null), context().copy(strongFatiguePreviousWeek = null), context().copy(weeklyTotalLimit = null))) {
            val result = report(c = c)
            assertEquals(UltraRunning.Stage.UNKNOWN, result.stage)
            assertTrue(result.running.plans.isEmpty())
        }
        val painful = input().copy(pain = listOf(Pain("pain", "genou", "gauche", 3, now - 1, "effort", setOf("zone"))))
        assertTrue(report(painful).running.plans.isEmpty())
        assertEquals(3, input().activities.size)
    }

    @Test fun fourHourCapAndPlannedVolumeAreBothRespected() {
        val history = listOf(run("prior-a", 7, 240), run("prior-b", 4, 240), run("recent", 1, 30))
        val c = context().copy(weeklyTotalLimit = context().weeklyTotalLimit!!.copy(maximumSeconds = 480 * 60))
        val result = report(input(history), c)
        assertEquals(240 * 60, seconds(result.running.plans.single()))
        val intent = run("planned", 0, 240).copy(state = ActivityState.PLANNED)
        val blocked = report(input(history + intent), c)
        assertTrue(blocked.running.plans.sumOf(::seconds).toLong() + 240 * 60 <= requireNotNull(blocked.weeklyTotalCeilingSeconds))
        assertTrue(report(input(history + intent.copy(duration = null))).running.plans.isEmpty())
    }

    @Test fun invalidUnreviewedAndConflictingFactsCannotOpenTheNinetyMinuteGate() {
        val long = run("long", 1, 180)
        for (bad in listOf(long.copy(state = ActivityState.CANCELLED), long.copy(reviewState = ReviewState.TO_REVIEW),
            long.copy(conflicts = mapOf("duration" to listOf(1.0, 2.0))), long.copy(effortContinuity = EffortContinuity.DATA_GAPS)))
            assertEquals(UltraRunning.Stage.BASE, report(input(listOf(bad))).stage)
        assertEquals(UltraRunning.Stage.BASE, report(input(listOf(long, long.copy(duration = 3600)))).stage)
        assertFalse(report().writes)
        assertEquals(week, UltraRunning.week(now, ZoneOffset.UTC))
    }
}
