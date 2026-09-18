package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SecurityAudit027Test {
    private val pack = ContentPack.load()
    private val now = 1800000000000L
    private val day = 86400000L
    private val protocol = pack.tests.first { it.id == "run_5k" }
    private val goal = Goal("audit", "5 km", "run", protocol.metric, 1200.0, "s", 1.0, null, GoalStatus.ACTIVE, now, now)
    private fun input(activities: List<Activity> = emptyList()) =
        Input(activities, listOf(goal), emptyList(), pack.equipment, Settings(easyPace = 390))
    private fun run(id: String, at: Long, duration: Long?) =
        Activity(id, "run", at, "UTC", duration = duration, rpe = 4.0, sources = emptyList())
    private fun result(at: Long) = TestResult("r", protocol.id, 1500.0, at, true, true,
        context = "standardized", version = protocol.version, attempt = "r",
        conditions = BenchmarkConditions("Piste", warmupDose = 1, course = BenchmarkCourse("track", true, true, 300, 390)),
        seconds = 1500.0, distanceM = 5000.0, lowerIsBetter = true)
    private fun easy(activities: List<Activity>) =
        RunningPrograms.build(pack, input(activities), emptyList(), now).plans.single { it.id.startsWith("custom-running-easy") }
    private fun runningSeconds(plan: Plan) = plan.steps.filter { it.exercise == "run" }.sumOf { it.seconds!!.toLong() * it.sets }

    @Test fun historicalScoreStaysVisibleButCannotPrescribeCurrentIntensity() {
        val old = result(now - 90 * day)
        assertEquals(old, RunningGoals.review(pack, goal, listOf(old), now).latest)
        val report = RunningPrograms.build(pack, input(), listOf(old), now)
        assertTrue(report.plans.none { it.id.startsWith("custom-running-specific") })
        assertTrue(report.blockers.any { it.contains("ancien", ignoreCase = true) })
    }

    @Test fun recencyBoundaryIsStrictAndRecentScoreStillSupportsSpecificWork() {
        for (age in listOf(1L, 28 * day - 1))
            assertTrue(RunningPrograms.build(pack, input(), listOf(result(now-age)), now).plans.any { it.id.startsWith("custom-running-specific") })
        assertTrue(RunningPrograms.build(pack, input(), listOf(result(now-28*day)), now).plans.none { it.id.startsWith("custom-running-specific") })
    }

    @Test fun easyVolumeIncludesWarmupAndCooldownAndNeverInflatesShortHistory() {
        for (duration in listOf(300L, 600L, 1200L, 2700L)) {
            val plan = easy(listOf(run("known", now-day, duration)))
            assertEquals("Total course pour $duration secondes", duration, runningSeconds(plan))
        }
    }

    @Test fun missingDurationAndLoadedRunsCannotReplaceKnownEasyDuration() {
        val known = run("known", now-2*day, 900)
        assertEquals(900L, runningSeconds(easy(listOf(known, run("unknown", now-day, null)))))
        assertEquals(900L, runningSeconds(easy(listOf(known, run("loaded", now-day, 3600).copy(carriedKg = 10.0)))))
    }

    @Test fun importedSettingsAndRevisionOverflowAreRejectedBeforeRestore() {
        fun entry(payload: String, recorded: Long = now) = Entry("event", "settings", "settings", now, recorded, "UTC", payload, null, false)
        val good = entry(Codec.json.encodeToString(Settings(easyPace = 390)))
        assertTrue(Journal.validate(listOf(good)).isEmpty())
        for (pace in listOf(0, -1, Int.MAX_VALUE)) {
            assertTrue("Allure invalide $pace", Journal.validate(listOf(entry(Codec.json.encodeToString(Settings(easyPace=pace))))).isNotEmpty())
        }
        assertTrue(Journal.validate(listOf(good.copy(recorded=Long.MAX_VALUE))).isNotEmpty())
    }

    @Test fun invalidPayloadTimezoneCannotReachTheJournal() {
        val a = run("invalid-zone", now, 600).copy(zone="not-a-time-zone")
        val e = Entry("event", a.id, "activity", now, now, "UTC", Codec.json.encodeToString(a), null, false)
        assertTrue(Journal.validate(listOf(e)).isNotEmpty())
    }

    @Test fun legacyUnknownRestrictedLocationCannotSilentlyPermitExercise() {
        for (zone in listOf("ancienne-zone", "other")) {
            val pain = Pain("pain", zone, "gauche", 3, now-1, "effort", setOf("zone"))
            assertTrue(BodyLocation.valid(pain))
            assertTrue(RunningPrograms.build(pack, input().copy(pain=listOf(pain)), emptyList(), now).plans.isEmpty())
        }
    }
}
