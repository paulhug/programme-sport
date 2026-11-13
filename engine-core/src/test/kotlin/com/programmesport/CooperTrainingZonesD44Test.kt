package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class CooperTrainingZonesD44Test {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private fun cooper(distance: Double = 2600.0, at: Long = now - day, id: String = "cooper") =
        TestResult(id, "cooper_720", distance, at, true, true, context = "standardized",
            version = pack.tests.single { it.id == "cooper_720" }.version, attempt = id,
            conditions = BenchmarkConditions("Piste mesurée", warmupDose = 2,
                course = BenchmarkCourse("track", true, true, 300, 420)), seconds = 720.0, distanceM = distance)
    private fun leger(at: Long) : TestResult {
        val score = ShuttleBenchmark.result(6, 9)
        return TestResult("leger", "leger_20m", score.total.toDouble(), at, true, true,
            context = "standardized", version = pack.tests.single { it.id == "leger_20m" }.version, attempt = "leger",
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true,
                audioVersion = ShuttleBenchmark.VERSION, course = BenchmarkCourse("road", true, true, 300, 420)),
            audio = ShuttleBenchmark.VERSION, seconds = ShuttleBenchmark.legs[score.total - 1].endMs / 1000.0,
            distanceM = score.total * 20.0, shuttle = score)
    }
    private fun tenKm(at: Long) = TestResult("ten-km", "run_10k", 3000.0, at, true, true,
        context = "standardized", version = pack.tests.single { it.id == "run_10k" }.version, attempt = "ten-km",
        conditions = BenchmarkConditions("Route plate mesurée", warmupDose = 2,
            course = BenchmarkCourse("road", true, true, 300, 420)), seconds = 3000.0, distanceM = 10_000.0, lowerIsBetter = true)
    private fun input(pain: List<Pain> = emptyList()) = Input(emptyList(), emptyList(), pain,
        pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390, coachMaxMinutes = 60, timeZoneId = "UTC"))
    private fun report(tests: List<TestResult>, pain: List<Pain> = emptyList(), kind: RunSessionsOnDemand.Kind = RunSessionsOnDemand.Kind.TEMPO) =
        RunSessionsOnDemand.explain(pack, input(pain), tests, now, kind, 60)

    @Test fun distanceDomainAndHalfKmhRoundingAreExact() {
        for ((distance, kmh) in listOf(1200.0 to 6.0, 1249.999 to 6.0, 1250.0 to 6.5,
            1299.0 to 6.5, 2600.0 to 13.0, 2650.0 to 13.5, 4000.0 to 20.0)) {
            assertEquals(kmh, CooperEstimate.trainingVmaKmh(distance)!!, 0.0)
            val ref = RunTrainingZones.fromCooper(distance, now)!!
            assertTrue(ref.estimated); assertEquals(kmh / 3.6, ref.vmaMs, 0.0)
            assertEquals(kmh, ref.vmaKmh, 1e-12)
        }
        for (distance in listOf(Double.NaN, Double.POSITIVE_INFINITY, -1.0, 1199.999, 4000.001)) {
            assertNull(CooperEstimate.trainingVmaKmh(distance)); assertNull(RunTrainingZones.fromCooper(distance, now))
        }
    }

    @Test fun allFourCooperZonesHaveTheExactD44PacesWhileLegerStaysUnchanged() {
        val ref = RunTrainingZones.fromCooper(2600.0, now)!!
        val expected = mapOf(RunTrainingZones.ZoneKind.ENDURANCE to (396 to 462),
            RunTrainingZones.ZoneKind.TEMPO to (346 to 369), RunTrainingZones.ZoneKind.SEUIL to (315 to 346),
            RunTrainingZones.ZoneKind.VMA to (277 to 291))
        for ((kind, bounds) in expected) {
            val zone = RunTrainingZones.paceWindow(ref, kind)!!
            assertEquals(bounds.first, zone.fastestSecondsPerKm); assertEquals(bounds.second, zone.slowestSecondsPerKm)
            assertTrue(zone.labelFr().contains("/km")); assertFalse(zone.labelFr().contains("/km/km"))
        }
        val stage = RunTrainingZones.fromShuttle(6, 9, now)!!
        assertEquals(399, RunTrainingZones.paceWindow(stage, RunTrainingZones.ZoneKind.TEMPO)!!.fastestSecondsPerKm)
        assertEquals(455, RunTrainingZones.paceWindow(stage, RunTrainingZones.ZoneKind.TEMPO)!!.slowestSecondsPerKm)
    }

    @Test fun onlyCompleteStandardizedFlatMeasuredTwelveMinuteCooperIsAdmitted() {
        val t = cooper()
        val c = t.conditions!!
        val course = c.course!!
        val invalid = listOf(t.copy(seconds = 719.0), t.copy(distanceM = 2601.0), t.copy(lowerIsBetter = true),
            t.copy(version = "future"), t.copy(attempt = null), t.copy(context = "free"), t.copy(warmupDone = false),
            t.copy(respected = false), t.copy(deviations = listOf("arrêt")), t.copy(conditions = null),
            t.copy(conditions = c.copy(course = course.copy(flat = false))),
            t.copy(conditions = c.copy(course = course.copy(measured = false))), t.copy(at = now + 1))
        assertNotNull(RunTrainingZones.select(pack, listOf(t), now).reference)
        for (row in invalid) assertNull(row.toString(), RunTrainingZones.select(pack, listOf(row), now).reference)
        val wrongProtocol = pack.copy(tests = pack.tests.map { if (it.id == "cooper_720")
            it.copy(guided = it.guided!!.copy(capSeconds = 600)) else it })
        assertNull(RunTrainingZones.select(wrongProtocol, listOf(t.copy(seconds = 600.0)), now).reference)
    }

    @Test fun eightWeekBoundaryDoesNotExtendTheLegerWindow() {
        assertNotNull(RunTrainingZones.select(pack, listOf(cooper(at = now - 56 * day)), now).reference)
        assertNull(RunTrainingZones.select(pack, listOf(cooper(at = now - 56 * day - 1)), now).reference)
        assertNull(RunTrainingZones.select(pack, listOf(leger(now - 29 * day)), now).reference)
        val c = cooper(at = now - 50 * day)
        assertEquals(c.id, RunTrainingZones.select(pack, listOf(c, leger(now - 40 * day)), now).test!!.id)
    }

    @Test fun newestAdmissibleSourceWinsAndDirectLegerWinsAnEqualDate() {
        val c = cooper(at = now - 3 * day)
        val newer = leger(now - day)
        assertEquals(newer.id, RunTrainingZones.select(pack, listOf(c, newer), now).test!!.id)
        assertFalse(RunTrainingZones.select(pack, listOf(c, newer), now).reference!!.estimated)
        assertEquals(c.id, RunTrainingZones.select(pack, listOf(c, leger(now - 4 * day)), now).test!!.id)
        assertFalse(RunTrainingZones.select(pack, listOf(c, leger(c.at)), now).reference!!.estimated)
    }

    @Test fun newerExactTimedTenKmRefusesCooperWithoutBeingRelabelledOrInventingZones() {
        val c = cooper(at = now - 3 * day)
        for (direct in listOf(tenKm(now - day), tenKm(c.at))) {
            val selected = RunTrainingZones.select(pack, listOf(c, direct), now)
            assertNull(selected.reference); assertEquals(direct, selected.preferredTenKm)
            val r = report(listOf(c, direct))
            assertNull(r.report.plan)
            val refusal = r.refusals.single { it.code == SportReasons.Code.RUN_REFERENCE_MISSING }
            assertEquals(SportReasons.ReferenceKind.TEN_KM_TEST, refusal.facts.reference!!.kind)
            assertEquals(direct.id, refusal.facts.reference!!.id); assertEquals(direct.at, refusal.facts.reference!!.at)
            assertFalse(r.refusals.any { it.code == SportReasons.Code.GUIDANCE_TAKE_RUN_TEST })
            assertTrue(r.prescriptions.isEmpty())
        }
        assertTrue(RunTrainingZones.select(pack, listOf(c, tenKm(c.at - 1)), now).reference!!.estimated)
        // D-44 constrains the Cooper conversion, without changing the measured Léger admission.
        val stage = leger(now - 2 * day)
        val newerTenKm = tenKm(now - day)
        val kept = RunTrainingZones.select(pack, listOf(stage, newerTenKm), now)
        assertFalse(kept.reference!!.estimated); assertEquals(stage, kept.test); assertNull(kept.preferredTenKm)
        val measured = report(listOf(stage, newerTenKm))
        assertNotNull(measured.report.plan)
        val stageNotice = measured.notices.single { it.code == SportReasons.Code.RUN_ZONES_FROM_LEGER }
        assertEquals(stage.id, stageNotice.facts.reference!!.id); assertEquals(stage.at, stageNotice.facts.reference!!.at)
    }

    @Test fun invalidOrApproximateTenKmCannotSuppressTheRealCooper() {
        val c = cooper(at = now - 3 * day); val direct = tenKm(now - day)
        for (invalid in listOf(direct.copy(distanceM = 9999.999), direct.copy(seconds = 3001.0),
            direct.copy(version = "future"), direct.copy(attempt = null), direct.copy(lowerIsBetter = false),
            direct.copy(conditions = direct.conditions!!.copy(course = direct.conditions!!.course!!.copy(flat = false))),
            direct.copy(conditions = direct.conditions!!.copy(course = direct.conditions!!.course!!.copy(measured = false))))) {
            assertEquals(c.id, RunTrainingZones.select(pack, listOf(c, invalid), now).test!!.id)
        }
        assertEquals(c.id, RunTrainingZones.select(pack, listOf(c, leger(now - day).copy(version = "future")), now).test!!.id)
        val wrongProtocol = pack.copy(tests = pack.tests.map { if (it.id == "run_10k")
            it.copy(guided = it.guided!!.copy(mode = BenchmarkMode.RUN_DISTANCE, capSeconds = 720)) else it })
        assertEquals(c.id, RunTrainingZones.select(wrongProtocol,
            listOf(c, direct.copy(value = 10_000.0, seconds = 720.0, lowerIsBetter = false)), now).test!!.id)
        val unusable = report(listOf(c.copy(at = now - 57 * day), direct.copy(distanceM = 9999.999)))
        assertNull(unusable.report.plan)
        assertFalse("An invalid 10km must never be announced as the preferred direct source",
            unusable.refusals.any { it.facts.reference?.kind == SportReasons.ReferenceKind.TEN_KM_TEST })
    }

    @Test fun anyActivePainStopsCooperAtTheRealPrescriptionCallerButResolvedAndExpiredPainDoNot() {
        val pain = Pain("shoulder", "epaule", "left", 3, now - day, "normal", emptySet())
        val active = report(listOf(cooper()), listOf(pain))
        assertNull(active.report.plan); assertTrue(active.prescriptions.isEmpty())
        assertTrue(active.refusals.any { it.facts.painIds == listOf(pain.id) })
        assertNotNull(report(listOf(cooper()), listOf(pain.copy(status = "resolved"))).report.plan)
        assertNotNull(report(listOf(cooper()), listOf(pain.copy(until = now))).report.plan)
    }

    @Test fun realPlansKeepExactD44FractionsAndTheActualSourceIdentityAndDate() {
        val c = cooper()
        for (kind in listOf(RunSessionsOnDemand.Kind.TEMPO, RunSessionsOnDemand.Kind.THRESHOLD,
            RunSessionsOnDemand.Kind.SHORT_INTERVALS, RunSessionsOnDemand.Kind.LONG_INTERVALS, RunSessionsOnDemand.Kind.VMA)) {
            val r = report(listOf(c), kind = kind)
            assertNotNull(r.report.blockers.toString(), r.report.plan)
            val notice = r.notices.single { it.code == SportReasons.Code.RUN_ZONES_FROM_COOPER_ESTIMATE }
            assertEquals(c.id, notice.facts.reference!!.id); assertEquals(c.at, notice.facts.reference!!.at)
            val prescribed = r.prescriptions.single { it.role == StepPrescriptions.Role.WORK }
            assertEquals(StepPrescriptions.PaceBasis.COOPER_ESTIMATE, prescribed.pace!!.basis)
            assertEquals(c.at, prescribed.pace!!.basisAt)
            val main = r.report.plan!!.steps.single { it.block == Block.MAIN }
            val window = RunTrainingZones.paceWindow(RunTrainingZones.fromCooper(c.value, c.at),
                when (kind) { RunSessionsOnDemand.Kind.TEMPO -> RunTrainingZones.ZoneKind.TEMPO
                    RunSessionsOnDemand.Kind.THRESHOLD -> RunTrainingZones.ZoneKind.SEUIL
                    else -> RunTrainingZones.ZoneKind.VMA })!!
            assertEquals(window.fastestSecondsPerKm, main.paceLow); assertEquals(window.slowestSecondsPerKm, main.paceHigh)
        }
    }

    @Test fun conflictingNewestSourcesNeverFallBackToAnOlderDose() {
        val c = cooper()
        assertNull(RunTrainingZones.select(pack, listOf(c, c.copy(value = 2700.0, distanceM = 2700.0)), now).reference)
        assertNull(RunTrainingZones.select(pack, listOf(c, cooper(2700.0, c.at, "other")), now).reference)
    }
}
