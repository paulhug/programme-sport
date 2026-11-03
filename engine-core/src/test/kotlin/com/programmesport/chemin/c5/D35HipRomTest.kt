package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class D35HipRomTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-04T10:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private fun request(axis: String = "flexion", side: String? = "left") = D35HipRom.Request(axis, side, "parquet")
    private fun result(axis: String, side: String?, at: Long = now - day, value: Double = 20.0, id: String = "$axis-$side-$at") =
        TestResult(id, D35HipRom.protocol(axis)!!, value, at, true, true, context = "standardized", version = D35HipRom.VERSION,
            conditions = D35ManualProtocols.benchmarkConditions(ManualProtocolConditions(D35HipRom.protocol(axis)!!, axis = axis, side = side, surface = "parquet")), lowerIsBetter = true)
    private fun tests() = listOf(result("flexion", "left"), result("flexion", "right"), result("abduction", null))
    private fun journal(tests: List<TestResult> = tests(), activities: List<Activity> = emptyList(), pain: List<Pain> = emptyList()) =
        SelfJournal(Input(activities, emptyList(), pain, pack.equipment, Settings(timeZoneId = "UTC",
            weeklyMinutes = (1..7).associateWith { 180 })), tests = tests)
    private fun selection(axis: String, side: String?) = CapacitySelection("mechanics.hip_mobility", mapOf("axis" to axis),
        D35Methods.hipScope(axis), D35HipRom.protocol(axis), mapOf("protocol" to D35HipRom.protocol(axis)!!,
            "protocol_version" to D35HipRom.VERSION, "surface" to "parquet", "measure_description" to D35HipRom.conditionsDescription(axis, side, "parquet")) +
            if (side == null) emptyMap() else mapOf("side" to side))
    private fun requirement(axis: String, side: String?) = PathRequirement("hip-$axis-$side", 0, selection(axis, side),
        null, RequirementImportance.DETERMINING, "Axe déclaré")

    @Test fun hipRomSplitDoseStaysBounded() {
        for ((axis, side) in listOf("flexion" to "left", "abduction" to null)) {
            val j = journal(); val before = j
            val direct = SessionOnDemand.hipRomSplit(pack, j, now, request(axis, side))
            assertEquals(emptyList<String>(), direct.blockers); assertNotNull(direct.plan)
            val offer = PathMethods.evaluate(listOf(requirement(axis, side)), PathFacts(pack, j, now, "r", true)).single()
            assertEquals(listOf(direct.plan), offer.plans)
            assertTrue(PathMethods.admits(offer.method!!)); assertEquals("d35-c5-v1", offer.method!!.version)
            assertEquals(listOf(D35Methods.TEST), offer.method!!.namedTests)
            assertEquals(emptyList<String>(), Validator(pack).errors(direct.plan!!, j.input.equipment))
            direct.plan!!.steps.filter { it.block == Block.MAIN }.forEach { s ->
                assertEquals(3, s.sets); assertEquals(30, s.seconds); assertTrue(s.sets * s.seconds!! <= 180)
                assertFalse(s.hard); assertEquals(LoadKind.BODYWEIGHT, s.load.kind)
            }
            assertEquals(before, j)
        }
    }

    @Test fun progressionRequiresFourWeeksAndEachComparableSideAndNeverExceedsTheCap() {
        val measurements = listOf("left", "right").flatMap { side ->
            (0..4).map { n -> result("flexion", side, now - (112 - 28 * n) * day, 40.0 - 5 * n) }
        }
        val progressed = SessionOnDemand.hipRomSplit(pack, journal(measurements), now, request()).plan!!
        assertTrue(progressed.steps.filter { it.block == Block.MAIN }.all { it.seconds == 60 && it.sets * it.seconds!! == 180 })
        val oneSided = measurements.filter { it.conditions!!.description.contains("gauche") } + result("flexion", "right", now - 112 * day)
        val conservative = SessionOnDemand.hipRomSplit(pack, journal(oneSided), now, request()).plan!!
        assertTrue(conservative.steps.filter { it.block == Block.MAIN }.all { it.seconds == 30 })
        val tooSoon = listOf("left", "right").flatMap { side -> listOf(result("flexion", side, now - 27 * day), result("flexion", side, now, 10.0)) }
        assertTrue(SessionOnDemand.hipRomSplit(pack, journal(tooSoon), now, request()).plan!!.steps.filter { it.block == Block.MAIN }.all { it.seconds == 30 })
    }

    @Test fun absenceWrongVersionWrongSurfaceAndContradictoryMeasurementsNeverInventAStartingPoint() {
        for (bad in listOf(emptyList(), listOf(result("flexion", "left")),
            tests().map { it.copy(version = "future") }, tests().map { it.copy(conditions = BenchmarkConditions("autre sol", warmupDose = 1)) },
            tests() + result("flexion", "left", value = 10.0, id = "other"))) {
            val report = SessionOnDemand.hipRomSplit(pack, journal(bad), now, request())
            assertNull(report.plan); assertTrue(report.blockers.isNotEmpty())
        }
        val one = result("flexion", "left")
        assertNull(SessionOnDemand.hipRomSplit(pack, journal(listOf(one, one.copy(value = 1.0), result("flexion", "right"))), now, request()).plan)
    }

    @Test fun activePainRestAndLiveSessionRemainActualStops() {
        val pain = Pain("pain", "ischios", "gauche", 4, now - 1, "effort", setOf("zone"))
        val j = journal()
        for (blocked in listOf(journal(pain = listOf(pain)), j.copy(input = j.input.copy(declined = true)), j.copy(input = j.input.copy(live = true)),
            j.copy(input = j.input.copy(settings = j.input.settings.copy(availability = mapOf("mobility" to "paused"))))))
            assertNull(SessionOnDemand.hipRomSplit(pack, blocked, now, request()).plan)
        assertNotNull(SessionOnDemand.hipRomSplit(pack, journal(pain = listOf(pain.copy(status = "resolved"))), now, request()).plan)
    }

    @Test fun actualAndPlannedExposureCapsAreNeverFilledWithExtraDose() {
        val set = SetResult("set", "stretch", "hamstring_stretch", Block.MAIN, 1, now - 1000, Load(LoadKind.BODYWEIGHT), seconds = 100, perSide = true)
        val done = Activity("done", "mobility", now - 1000, "UTC", sources = emptyList(), sets = listOf(set))
        assertNull(SessionOnDemand.hipRomSplit(pack, journal(activities = listOf(done)), now, request()).plan)
        val spanningMidnight = done.copy(at = now - day)
        assertNull(SessionOnDemand.hipRomSplit(pack, journal(activities = listOf(spanningMidnight)), now, request()).plan)
        val six = (1..6).map { n -> done.copy(id = "done-$n", sets = listOf(set.copy(id = "s$n", seconds = 1))) }
        assertTrue(SessionOnDemand.hipRomSplit(pack, journal(activities = six), now, request()).blockers.any { it.contains("Six") })
        val planned = done.copy(state = ActivityState.PLANNED, sets = emptyList(), targets = listOf(Step("planned", "hamstring_stretch", Block.MAIN, 3,
            seconds = 60, rest = 0, perSide = true, instruction = "Prévu", purpose = "Prévu")))
        val entry = Entry("e", planned.id, "activity", now - 1, now, "UTC", Codec.json.encodeToString(Activity.serializer(), planned))
        assertNull(SessionOnDemand.hipRomSplit(pack, journal().copy(entries = listOf(entry)), now, request()).plan)
    }

    @Test fun placementCapsUseTheActuallyChosenFutureDayAndCanonicalPlannedTargets() {
        val measurements = listOf("left", "right").flatMap { side ->
            (0..2).map { n -> result("flexion", side, now - (56 - 28 * n) * day, 30.0 - 5 * n) }
        }
        val j = journal(measurements)
        val f = PathFacts(pack, j, now, "r", true)
        val offer = PathMethods.evaluate(listOf(requirement("flexion", "left")), f).single()
        val plan = offer.plans.single()
        val candidate = PathSessionCandidate("future", offer.method!!.id, offer.method!!.version, offer.requirementIds,
            plan, null, offer.sources, emptyList(), emptyList())
        val tomorrow = now + day
        assertTrue(PathMethods.placementBlockers(candidate, f, tomorrow).isEmpty())
        val pending = Activity("pending", plan.sport, tomorrow - 3_600_000, "UTC", sources = emptyList(),
            targets = plan.steps, state = ActivityState.PLANNED)
        val entry = Entry("pending-revision", pending.id, "activity", now, now, "UTC", Codec.json.encodeToString(Activity.serializer(), pending))
        val next = f.copy(journal = j.copy(entries = listOf(entry)))
        assertNotNull(SessionOnDemand.hipRomSplit(pack, next.journal, now, request()).plan) // Today is still unoccupied.
        assertTrue(PathMethods.placementBlockers(candidate, next, tomorrow).any { it.contains("180") })
        assertTrue(PathMethods.placementBlockers(candidate, next, tomorrow + day).isEmpty())
        assertTrue(next.journal.input.activities.isEmpty()) // A planned activity never became a completed exposure.
    }

    @Test fun axesSidesDescriptionsAndOnlyCentimetresAreAdmitted() {
        val r = requirement("flexion", "left"); val f = PathFacts(pack, journal(), now, "r", true)
        val real = PathMethods.evaluate(listOf(r), f).single().method!!
        assertFalse(PathMethods.admits(real.copy(authority = "invented")))
        assertFalse(PathMethods.admits(real.copy(namedTests = listOf("invented"))))
        assertFalse(PathMethods.admits(real.copy(selection = r.selection.copy(conditions = r.selection.conditions + ("side" to "right")))))
        val angle = r.copy(target = Magnitude(Magnitude.Kind.GRADE, "180", "°", "180°"))
        assertEquals(PathSeal.OUT_OF_SCOPE, PathMethods.evaluate(listOf(angle), f).single().seal)
        for (id in listOf("side_plank_hold", "squat_bodyweight_max", "run_continuous_minutes", "ascent_rate_segment")) {
            val unsupported = r.copy(selection = CapacitySelection("mechanics.hip_mobility", scopeId = "other", metric = id))
            assertNull(PathMethods.evaluate(listOf(unsupported), f).single().method)
        }
    }

    @Test fun theRealSplitAmbitionKeepsOtherUnqualifiedRequirementsVisible() {
        val spec = AmbitionUnderstanding.understand("Réussir le grand écart")
        val overrides = mapOf("a0/mechanics.hip_mobility[axis=flexion]" to selection("flexion", "left"),
            "a0/mechanics.hip_mobility[axis=abduction]" to selection("abduction", null))
        val f = PathFacts(pack, journal(), now, "r", true)
        val project = CheminProjector.project(spec, f, overrides)
        assertTrue(project.sessions.isNotEmpty())
        assertEquals(2, project.coverage.count { it.requirement.selection.capacityId == "mechanics.hip_mobility" && it.seal == PathSeal.BUILT })
        assertEquals(2, project.capacities.states.count { it.selection.capacityId == "mechanics.hip_mobility" && it.nature == CapacityNature.MEASUREMENT && it.value != null })
        assertEquals(PathSeal.BUILT, project.seal)
        assertTrue(project.coverage.any { it.requirement.selection.capacityId == "mechanics.joint_stability" && it.seal == PathSeal.OUT_OF_SCOPE })
        assertEquals(emptyList<String>(), PathPrescriptionCritic.violations(project, f))
    }

    @Test fun allSixProtocolsAreRealVersionedManualMeasurementsAndTheCatalogHashMatches() {
        val units = mapOf("split_longitudinal_gap" to "cm", "split_straddle_gap" to "cm", "side_plank_hold" to "s",
            "squat_bodyweight_max" to "répétitions", "run_continuous_minutes" to "min", "ascent_rate_segment" to "m/h")
        assertTrue(ContentPack.evidence().valid)
        units.forEach { (id, unit) ->
            val p = pack.tests.single { it.id == id }
            assertEquals(D35HipRom.VERSION, p.version); assertEquals(id, p.metric); assertEquals(unit, p.unit)
            assertNull(p.guided); assertFalse(p.audioRequired); assertTrue(p.instruction.isNotBlank())
        }
        assertEquals(4, pack.exercises.count { it.id in setOf("hamstring_stretch", "adductor_straddle_stretch", "couch_stretch", "downhill_walk") && it.version == D35HipRom.VERSION })
    }

    @Test fun missingComparableHipMeasuresHaveTypedProtocolsButStopsAndReadyMeasuresDoNot() {
        val empty = PathFacts(pack, journal(emptyList()), now, "missing-hip", true)
        for ((axis, side) in listOf("flexion" to "left", "abduction" to null)) {
            val r = requirement(axis, side)
            val missing = PathMethods.evaluate(listOf(r), empty).single()
            assertEquals(setOf(D35HipRom.protocol(axis)), missing.measurementProtocolIds)
            assertTrue(missing.plans.isEmpty())
            assertTrue(PathMethods.admits(requireNotNull(missing.method)))
            val ready = PathMethods.evaluate(listOf(r), empty.copy(journal = journal())).single()
            assertTrue(ready.measurementProtocolIds.isEmpty())
            assertTrue(ready.plans.isNotEmpty())
            val paused = empty.copy(journal = empty.journal.copy(input = empty.journal.input.copy(declined = true)))
            assertTrue(PathMethods.evaluate(listOf(r), paused).single().measurementProtocolIds.isEmpty())
            assertTrue(PathMethods.evaluate(listOf(r.copy(selection = r.selection.copy(conditions =
                r.selection.conditions + ("protocol_version" to "unqualified")))), empty).single().measurementProtocolIds.isEmpty())
        }
        val leftOnly = empty.copy(journal = journal(listOf(result("flexion", "left"))))
        assertEquals(setOf("split_longitudinal_gap"), PathMethods.evaluate(listOf(requirement("flexion", "left")), leftOnly)
            .single().measurementProtocolIds)
        val spec = AmbitionUnderstanding.understand("Réussir le grand écart")
        val project = CheminProjector.project(spec, empty, mapOf(
            "a0/mechanics.hip_mobility[axis=flexion]" to selection("flexion", "left"),
            "a0/mechanics.hip_mobility[axis=abduction]" to selection("abduction", null)))
        assertEquals(setOf("split_longitudinal_gap", "split_straddle_gap"), project.measurementProtocolIds)
        assertTrue(project.sessions.isEmpty())
        val summary = CheminVoice.summary(project, { "Mobilité de hanche" }) { id -> pack.tests.singleOrNull { it.id == id }?.name }
        assertTrue(summary, "Mesure à faire d'abord : " + pack.tests.single { it.id == "split_longitudinal_gap" }.name in summary)
        assertFalse(summary, "split_longitudinal_gap" in summary)
    }
}
