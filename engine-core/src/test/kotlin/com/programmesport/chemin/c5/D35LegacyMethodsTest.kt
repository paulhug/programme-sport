package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.Magnitude
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import com.programmesport.chemin.c4.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class D35LegacyMethodsTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    @Test fun missingLegacyReferenceUsesTheAdmittedProtocolOnlyAndNeverAProseSuggestion() {
        for (id in listOf("plank_120", "pushup_max", "pushup_120", "pullup_max", "dips_max", "leger_20m")) {
            val f = facts(id)
            val missing = f.copy(journal = f.journal.copy(tests = emptyList()))
            val o = offer(id, missing)
            assertEquals(id, setOf(id), o.measurementProtocolIds)
            assertTrue(o.plans.isEmpty())
            assertTrue(offer(id, f).measurementProtocolIds.isEmpty())
            assertTrue(offer(id, missing.copy(journal = missing.journal.copy(input =
                missing.journal.input.copy(declined = true)))).measurementProtocolIds.isEmpty())
            assertTrue(offer(id, missing, requirement(id).let { it.copy(selection = it.selection.copy(conditions =
                it.selection.conditions + ("protocol_version" to "future"))) }).measurementProtocolIds.isEmpty())
        }
        val first = offer("pullup_max", facts("pullup_max").let { it.copy(journal = it.journal.copy(tests = emptyList())) },
            requirement("pullup_max", first = true))
        assertTrue(first.measurementProtocolIds.isEmpty()) // A submaximal assessment is not a prescribed maximum test.
    }
    private fun binding(id: String, first: Boolean = false) = D35LegacyMethods.bindings.single {
        it.id == id && (it.scope == D35LegacyMethods.FIRST_SCOPE) == first }
    private fun requirement(id: String, first: Boolean = false): PathRequirement {
        val b = binding(id, first)
        val extra = when {
            first -> mapOf("grip_category" to "shoulder", "strict" to "true", "kipping" to "false")
            b.exercise == null -> mapOf("terrain" to "road")
            else -> mapOf("description" to "Conditions réelles A")
        }
        return PathRequirement("r-$id-$first", 0, CapacitySelection(b.capacity, b.facets, b.scope, b.metric,
            mapOf("protocol" to b.id, "protocol_version" to b.version) + extra), null,
            RequirementImportance.DETERMINING, "Exigence explicite D35")
    }
    private fun reference(id: String): TestResult {
        val p = pack.tests.single { it.id == id }
        if (id == "leger_20m") {
            val score = ShuttleBenchmark.result(6, 9)
            return TestResult("ref-$id", id, score.total.toDouble(), now - day, true, true,
                audio = ShuttleBenchmark.VERSION, context = "standardized", version = p.version, attempt = "ref-$id",
                conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true,
                    audioVersion = ShuttleBenchmark.VERSION, course = BenchmarkCourse("road", true, true, 300, 390)),
                seconds = ShuttleBenchmark.legs[score.total - 1].endMs / 1000.0,
                distanceM = score.total * 20.0, shuttle = score)
        }
        if (id == "cooper_720") return TestResult("ref-$id", id, 2600.0, now - day, true, true,
            context = "standardized", version = p.version, attempt = "ref-$id", seconds = 720.0, distanceM = 2600.0,
            conditions = BenchmarkConditions("Piste mesurée", warmupDose = 2,
                course = BenchmarkCourse("road", true, true, 300, 390)))
        return TestResult("ref-$id", id, if (id == "plank_120") 60.0 else 20.0, now - day, true, true,
            context = "standardized", version = p.version, attempt = "ref-$id",
            conditions = BenchmarkConditions("Conditions réelles A", warmupDose = 2),
            seconds = if (id == "plank_120") 60.0 else if (id == "pushup_120") 120.0 else null)
    }
    private fun facts(id: String, history: Boolean = true): PathFacts {
        val b = binding(id)
        val work = b.exercise?.let { Step("recorded-work", it, Block.MAIN, 2, reps = if (id == "plank_120") null else 3,
            seconds = if (id == "plank_120") 30 else null, rest = 90, rir = if (id == "plank_120") null else 3,
            instruction = "Prescription réellement enregistrée", purpose = "Travail enregistré") }
        // A real journal session fixture; production code never adds this template to the catalogue.
        val plan = pack.templates.first { it.id == "foundation" }.copy(id = "recorded-$id", sport = "strength",
            steps = pack.templates.first { it.id == "foundation" }.steps.filter { it.block != Block.MAIN } + listOfNotNull(work))
        val at = now - 4 * day
        val activity = Activity("recorded-$id", "strength", at, "UTC", duration = 1200,
            sources = listOf(Source(Origin.MANUAL, "Séance effectuée", at = at)), targets = plan.steps,
            sets = listOfNotNull(work).flatMap { s -> (1..s.sets).map { n -> SetResult("set-$n", s.id, s.exercise,
                Block.MAIN, n, at + n * 1000, s.load, reps = s.reps, seconds = s.seconds, rir = s.rir,
                rpe = 4.0, techniqueOk = true) } })
        val session = Session(activity.id, plan, at, null, stage = Stage.COMPLETE,
            actual = activity.sets, done = plan.steps.map { it.id }.toSet(), finished = at + 1_200_000)
        val input = Input(if (history && work != null) listOf(activity) else emptyList(), emptyList(), emptyList(),
            pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390, coachMaxMinutes = 60,
                timeZoneId = "UTC"), sessions = if (history && work != null) listOf(session) else emptyList())
        return PathFacts(pack, SelfJournal(input, tests = listOf(reference(id))), now, "revision", true)
    }
    private fun offer(id: String, f: PathFacts = facts(id), r: PathRequirement = requirement(id)) =
        PathMethods.evaluate(listOf(r), f).single()
    private fun coachEquality(id: String) {
        val f = facts(id); val o = offer(id, f)
        assertEquals(o.blockersFr.toString(), PathSeal.BUILT, o.seal)
        assertTrue(o.blockersFr.toString(), o.plans.isNotEmpty())
        assertTrue(PathMethods.admits(o.method!!))
        val g = o.goal!!
        assertNull(g.quality); assertEquals(id, g.metric)
        val input = f.journal.input.copy(goals = listOf(g), settings = f.journal.input.settings.copy(coachGoalIds = setOf(g.id)))
        val direct = Coach.build(pack, input, f.journal.tests, now, zone = ZoneId.of("UTC"))
        assertTrue(o.plans.all { it in direct.candidates && Coach.serves(pack, it, g) })
        assertTrue(o.sources.any { it.kind == "test" && it.id == "ref-$id" && it.revision == null })
        assertTrue(o.sources.any { it.kind == "activity" && it.id == "recorded-$id" })
        assertTrue(o.sources.any { it.kind == "set" && it.id == "set-1" })
        if (id in setOf("dips_max", "plank_120")) {
            assertTrue(o.plans.any { it.id == "repeat-recorded-$id" })
            assertTrue(o.sources.any { it.kind == "session" && it.id == "recorded-$id" })
            assertTrue(offer(id, facts(id, history = false)).plans.isEmpty())
        }
    }

    @Test fun plankGoalProducesCoachSessions() = coachEquality("plank_120")
    @Test fun pushupGoalProducesCoachSessions() { coachEquality("pushup_max"); coachEquality("pushup_120") }
    @Test fun pullupRepetitionsGoalProducesCoachSessions() = coachEquality("pullup_max")
    @Test fun dipsGoalProducesCoachSessions() = coachEquality("dips_max")

    @Test fun fieldProxyFeedsRunZonesExactly() {
        val f = facts("leger_20m"); val o = offer("leger_20m", f)
        val direct = listOf(RunSessionsOnDemand.Kind.TEMPO, RunSessionsOnDemand.Kind.THRESHOLD,
            RunSessionsOnDemand.Kind.SHORT_INTERVALS, RunSessionsOnDemand.Kind.LONG_INTERVALS, RunSessionsOnDemand.Kind.VMA)
            .mapNotNull { RunSessionsOnDemand.build(pack, f.journal.input, f.journal.tests, now, it, 60).plan }
        assertEquals(5, o.plans.size); assertEquals(direct, o.plans)
        assertTrue(PathMethods.admits(o.method!!)); assertNull(o.goal)
        assertTrue(o.method!!.limitsFr.any { "zones dérivées estimées" in it })
        val absent = f.copy(journal = f.journal.copy(input = f.journal.input.copy(settings = f.journal.input.settings.copy(coachMaxMinutes = null))))
        assertTrue(offer("leger_20m", absent).plans.isEmpty())
        val cf = facts("cooper_720")
        val ct = cf.journal.tests.single()
        val co = offer("cooper_720", cf)
        assertEquals(PathSeal.BUILT, co.seal); assertEquals(5, co.plans.size)
        assertTrue(PathMethods.admits(co.method!!))
        assertEquals(listOf(RunSessionsOnDemand.Kind.TEMPO, RunSessionsOnDemand.Kind.THRESHOLD,
            RunSessionsOnDemand.Kind.SHORT_INTERVALS, RunSessionsOnDemand.Kind.LONG_INTERVALS, RunSessionsOnDemand.Kind.VMA)
            .mapNotNull { RunSessionsOnDemand.build(pack, cf.journal.input, cf.journal.tests, now, it, 60).plan }, co.plans)
        assertEquals(listOf(SourceRef("test", ct.id, null, ct.at)), co.sources)
        for ((distance, expected) in listOf(1200.0 to 6.0, 1250.0 to 6.5, 2800.0 to 14.0, 4000.0 to 20.0))
            assertEquals(expected, RunTrainingZones.fromCooper(distance, now)!!.vmaKmh, 1e-12)
        for (distance in listOf(1199.0, 4001.0)) {
            assertNull(RunTrainingZones.fromCooper(distance, now))
            assertTrue(offer("cooper_720", cf.copy(journal = cf.journal.copy(tests =
                listOf(ct.copy(value = distance, distanceM = distance))))).plans.isEmpty())
        }
        val old = ct.copy(at = now - 56 * day - 1)
        assertTrue(offer("cooper_720", cf.copy(journal = cf.journal.copy(tests = listOf(old)))).plans.isEmpty())
        assertEquals(5, offer("cooper_720", cf.copy(journal = cf.journal.copy(tests = listOf(ct.copy(at = now - 56 * day))))).plans.size)
        val recentLeger = f.journal.tests.single().copy(at = ct.at + 1)
        val preferred = cf.copy(journal = cf.journal.copy(tests = listOf(ct, recentLeger)))
        assertTrue(offer("cooper_720", preferred).plans.isEmpty())
        assertEquals(recentLeger.id, RunTrainingZones.select(pack, preferred.journal.tests, now).test!!.id)
        val timed = ct.copy(id = "ref-10km", attempt = "ref-10km", protocol = "run_10k", at = ct.at + 1,
            version = pack.tests.single { it.id == "run_10k" }.version,
            value = 3000.0, seconds = 3000.0, distanceM = 10_000.0, lowerIsBetter = true)
        val directPreferred = cf.copy(journal = cf.journal.copy(tests = listOf(ct, timed)))
        val withheld = offer("cooper_720", directPreferred)
        assertTrue(withheld.plans.isEmpty())
        assertEquals(listOf(SourceRef("test", timed.id, null, timed.at)), withheld.sources)
        assertEquals(timed, RunTrainingZones.select(pack, directPreferred.journal.tests, now).preferredTenKm)
    }

    @Test fun firstPullupAssessmentRunsOnPullupMax() {
        val f = facts("pullup_max", history = false).let { it.copy(journal = it.journal.copy(tests = emptyList())) }
        val r = requirement("pullup_max", first = true)
        val o = offer("pullup_max", f, r)
        val direct = FirstAssessment.build(pack, f.journal.input, now,
            FirstAssessment.GripWidth(FirstAssessment.GripCategory.SHOULDER), FirstAssessment.DeclaredTechnique(true))
        assertEquals(listOf(direct.plan), o.plans); assertEquals(1, o.plans.size)
        assertTrue(PathMethods.admits(o.method!!)); assertTrue(o.sources.none { it.kind == "test" })
        assertTrue(o.measurementsFr.isNotEmpty())
        val fifteen = r.copy(target = Magnitude(Magnitude.Kind.REPS, "15", "répétitions", "15 tractions"))
        assertTrue(offer("pullup_max", f, fifteen).plans.isEmpty())
        assertEquals(PathSeal.OUT_OF_SCOPE, offer("pullup_max", f, fifteen).seal)
        for (conditions in listOf(r.selection.conditions - "grip_category", r.selection.conditions + ("kipping" to "true"))) {
            assertEquals(PathSeal.OUT_OF_SCOPE, offer("pullup_max", f, r.copy(selection = r.selection.copy(conditions = conditions))).seal)
        }
    }

    @Test fun currentC2RepsDipsTargetBuildsARealProjectFromExplicitCanonicalMeasurement() {
        val spec = AmbitionUnderstanding.understand("Je veux faire 12 dips.")
        assertEquals(Magnitude.Kind.REPS, spec.target!!.kind)
        assertEquals("12", spec.target!!.value)
        assertEquals("reps", spec.target!!.unit)
        val fixture = facts("dips_max")
        val input = fixture.journal.input
        fun row(kind: String, id: String, payload: String, at: Long = now - day) =
            Entry("canonical-$kind-$id", id, kind, at, at, "UTC", payload)
        val entries = input.activities.map { row("activity", it.id, Codec.json.encodeToString(it), it.at) } +
            input.sessions.map { row("session", it.id, Codec.json.encodeToString(it), it.started) } +
            fixture.journal.tests.map { row("test", it.id, Codec.json.encodeToString(it), it.at) } +
            input.equipment.map { row("equipment", it.id, Codec.json.encodeToString(it)) } +
            row("settings", "preferences", Codec.json.encodeToString(input.settings))
        val canonical = AmbitionAdoption.facts(pack, entries, now).copy(understandingConfirmed = true)
        assertTrue(canonical.journal.entries.any { it.kind == "test" && it.entity == "ref-dips_max" })
        val r = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == "muscle.strength_endurance" }
        val selected = requirement("dips_max").selection
        val project = CheminProjector.project(spec, canonical, mapOf(r.id to selected))
        assertTrue(project.unknownsFr.toString(), project.sessions.isNotEmpty())
        val dose = project.sessions.first { it.methodId == D35LegacyMethods.descriptor(selected)!!.id }
        assertTrue(dose.plan.steps.any { it.block == Block.MAIN && it.exercise == "dips" })
        assertEquals("12", project.requirements.single { it.id == r.id }.target!!.value)
    }

    @Test fun repetitionUnitAliasDoesNotAdmitLoadsOrMultipleFirstPullups() {
        val f = facts("dips_max")
        for (unit in listOf("reps", "répétitions")) {
            val accepted = offer("dips_max", f, requirement("dips_max").copy(target = Magnitude(Magnitude.Kind.REPS, "12", unit, "12 dips")))
            assertTrue(accepted.blockersFr.toString(), accepted.plans.isNotEmpty())
        }
        assertTrue(offer("dips_max", f, requirement("dips_max").copy(target =
            Magnitude(Magnitude.Kind.REPS, "12", "kg", "12 kg"))).plans.isEmpty())
        val firstFacts = facts("pullup_max", history = false).let { it.copy(journal = it.journal.copy(tests = emptyList())) }
        val first = requirement("pullup_max", first = true)
        for (unit in listOf("reps", "répétitions")) {
            assertTrue(offer("pullup_max", firstFacts, first.copy(target = Magnitude(Magnitude.Kind.REPS, "1", unit, "1 traction"))).plans.isNotEmpty())
            assertEquals(PathSeal.OUT_OF_SCOPE, offer("pullup_max", firstFacts, first.copy(target =
                Magnitude(Magnitude.Kind.REPS, "15", unit, "15 tractions"))).seal)
        }
        assertEquals(PathSeal.OUT_OF_SCOPE, offer("pullup_max", firstFacts, first.copy(target =
            Magnitude(Magnitude.Kind.REPS, "1", "kg", "1 kg"))).seal)
    }

    @Test fun wrongStaleAmbiguousAndUnmeasuredReferencesNeverSupplyDoses() {
        for (id in listOf("leger_20m", "plank_120", "pushup_max", "pushup_120", "pullup_max", "dips_max")) {
            val f = facts(id); val t = f.journal.tests.single()
            val conflict = if (id == "leger_20m") {
                val score = ShuttleBenchmark.result(7, 9)
                t.copy(id = "other", attempt = "other", value = score.total.toDouble(), shuttle = score,
                    distanceM = score.total * 20.0, seconds = ShuttleBenchmark.legs[score.total - 1].endMs / 1000.0)
            } else t.copy(id = "other", attempt = "other", value = t.value + 1,
                seconds = if (id == "plank_120") t.value + 1 else t.seconds)
            for (tests in listOf(emptyList(), listOf(t.copy(version = "future")), listOf(t.copy(at = now - 28 * day)),
                listOf(t.copy(context = "free")), listOf(t.copy(at = now + 1)), listOf(t.copy(respected = false)),
                listOf(t, t.copy(value = t.value + 1)), listOf(t, conflict)))
                assertTrue("$id $tests", offer(id, f.copy(journal = f.journal.copy(tests = tests))).plans.isEmpty())
            if (id == "leger_20m") {
                val noCourse = t.copy(conditions = t.conditions!!.copy(course = null))
                assertTrue(offer(id, f.copy(journal = f.journal.copy(tests = listOf(noCourse)))).plans.isEmpty())
            }
            val m = offer(id, f).method!!
            assertFalse(PathMethods.admits(m.copy(solverId = "invented")))
            assertFalse(PathMethods.admits(m.copy(namedTests = listOf("invented"))))
            assertFalse(PathMethods.admits(m.copy(selection = m.selection.copy(conditions = m.selection.conditions + ("protocol_version" to "future")))))
        }
    }

    @Test fun restrictionsAndMeasuredMaximumFilterWholeUnchangedPlans() {
        for (id in listOf("plank_120", "pushup_max", "pullup_max", "dips_max", "leger_20m")) {
            val f = facts(id)
            val pain = Pain("p", "epaule", "gauche", 2, now - 1000, "effort", emptySet(), redFlag = true)
            for (input in listOf(f.journal.input.copy(live = true), f.journal.input.copy(declined = true),
                f.journal.input.copy(pain = listOf(pain))))
                assertTrue(offer(id, f.copy(journal = f.journal.copy(input = input))).plans.isEmpty())
            assertTrue(offer(id, f.copy(understandingConfirmed = false)).plans.isEmpty())
            if (id != "leger_20m") {
                val t = f.journal.tests.single().copy(value = 1.0, seconds = if (id == "plank_120") 1.0 else null)
                assertTrue(offer(id, f.copy(journal = f.journal.copy(tests = listOf(t)))).plans.isEmpty())
            }
        }
        val f = facts("dips_max")
        val pain = Pain("p", "epaule", "gauche", 1, now - 1, "effort", emptySet())
        assertTrue(offer("dips_max", f.copy(journal = f.journal.copy(input = f.journal.input.copy(pain = listOf(pain))))).plans.isEmpty())
    }

    @Test fun c3ReadsExactGuidedSourcesAndVerticalPullupWithoutPromotingOtherScopes() {
        val registry = PathEvidenceRegistry.read()
        for (id in listOf("plank_120", "pushup_max", "pushup_120", "pullup_max", "dips_max", "leger_20m")) {
            val f = facts(id)
            fun read(t: TestResult) = SelfModel.readCandidateCapacities(pack, f.journal.copy(tests = listOf(t)), registry,
                listOf(requirement(id).selection), CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(now), ZoneId.of("UTC")),
                    ZoneId.of("UTC"), CapacityReadWindow(0, now + 1), "revision")).states.single()
            val t = f.journal.tests.single()
            assertEquals("$id ${read(t).absentReasons}", CapacityNature.MEASUREMENT, read(t).nature)
            assertEquals(CapacityComparison.EXACT, read(t).comparison)
            assertNull(read(t.copy(version = "future")).value)
            if (id == "leger_20m") assertNull(read(t.copy(audio = "unknown")).value)
        }
        assertEquals("QUALIFIED_PROTOCOL", registry.tests.getValue("pushup_submax").links.single().assessment)
        assertEquals(D35PushupSubmax.VERSION, registry.tests.getValue("pushup_submax").version)
        val pull = requirement("pullup_max").selection
        assertEquals(mapOf("pattern" to "vertical"), registry.scopes.getValue(pull.scopeId!!).facets)
        assertNull(D35LegacyMethods.descriptor(pull.copy(scopeId = "muscle.pull_strength:relative_strength")))
    }
}
