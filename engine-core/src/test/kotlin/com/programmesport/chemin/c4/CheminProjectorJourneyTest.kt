package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

/** Real C2 -> admitted C3 -> qualified legacy adapters -> one C4 project, synthetic facts only. */
class CheminProjectorJourneyTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val ambitions = listOf(AmbitionUnderstanding.understand("Je veux courir 10 km en moins de 50 minutes."),
        AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation."))
    private fun reference(id: String): TestResult {
        val p = pack.tests.single { it.id == id }
        val hang = id == "hang_max"
        val key = "SYNTHETIC-$id"
        val value = if (hang) 40.0 else 3600.0
        return TestResult(key, id, value, now - 2 * 86_400_000L, true, true, context = "standardized", version = p.version,
            attempt = key, conditions = BenchmarkConditions("pronation", warmupDose = 1,
                course = if (hang) null else BenchmarkCourse("road", true, true, 300, 390)),
            seconds = value, distanceM = p.guided!!.distanceM, lowerIsBetter = !hang)
    }
    private fun facts(tests: List<TestResult> = listOf(reference("run_10k"), reference("hang_max"))) =
        PathFacts(pack, SelfJournal(Input(listOf(Activity("SYNTHETIC-easy", "run", now - 4 * 86_400_000L, "UTC", duration = 2700, distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "synthetic", at = now - 4 * 86_400_000L)))), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390, timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })), tests = tests), now, "synthetic-canonical-1", true)
    private fun selections(): Map<String, CapacitySelection> {
        val p = pack.tests.single { it.id == "hang_max" }
        return mapOf("a1/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
            metric = p.metric, conditions = mapOf("protocol" to p.id, "protocol_version" to p.version, "load" to "bodyweight", "grip" to "pronation")))
    }

    @Test fun oneProjectCombinesRunningAndStrengthWithRealReferencesAndUnchangedPrescriptions() {
        val f = facts()
        val before = f.journal
        val project = CheminProjector.project(ambitions, f, selections())
        record("course-force", project)
        assertEquals(before, f.journal); assertFalse(project.writes)
        assertTrue(project.reasonsFr.joinToString(" | ") + project.limitsFr.joinToString(" | "), project.sessions.size in 4..5)
        assertTrue(project.sessions.any { it.methodId == "running-flat" })
        assertTrue(project.sessions.any { it.methodId == "grip-dead-hang" })
        assertEquals(project.sessions.size, project.sessions.map { it.envelope!!.civilDay }.distinct().size)
        assertTrue(project.sessions.all { it.startAt == null && it.sources.isNotEmpty() })
        assertEquals(emptyList<String>(), PathPrescriptionCritic.violations(project, f))
        assertTrue(project.capacities.states.any { it.nature == CapacityNature.MEASUREMENT && it.value?.value == 40.0 })
        assertTrue(project.chapters.all { it.conditional })
        assertTrue(project.milestones.any { it.criterionFr.contains("60") })
        // Supported components do not manufacture full coverage for the remaining requirements.
        assertTrue(project.coverage.any { it.seal == PathSeal.BUILT })
        assertTrue(project.coverage.any { it.seal == PathSeal.OUT_OF_SCOPE })
        assertEquals(PathSeal.OUT_OF_SCOPE, project.seal)
    }

    @Test fun missingFactsProposeMeasurementNotAnInventedProgramme() {
        val project = CheminProjector.project(ambitions, facts(emptyList()), selections())
        record("sans-reference", project)
        assertTrue(project.sessions.isEmpty())
        assertTrue(project.capacities.states.all { it.nature == CapacityNature.UNKNOWN })
        assertTrue(project.capacities.measurements.isNotEmpty())
        assertTrue(project.unknownsFr.isNotEmpty())
        assertTrue(project.coverage.any { it.seal == PathSeal.BUILT })
    }

    @Test fun marathonAndFifteenPullupsDoNotBecomeFortyTwoKilometresAndDeadHang() {
        val spec = AmbitionUnderstanding.understand("Je veux préparer un marathon en moins de 3 h 30 et réussir 15 tractions strictes.")
        val project = CheminProjector.project(spec, facts())
        record("marathon-tractions", project)
        // D49 opens only the existing marathon base, never pullups or specific marathon work.
        assertTrue(project.sessions.any { it.plan.id.startsWith("custom-running-easy-") })
        assertTrue(project.sessions.all { it.methodId == "running-flat" &&
            (it.plan.id.startsWith("custom-running-easy-") || it.plan.id.startsWith("custom-running-support-")) })
        assertTrue(project.sessions.none { it.plan.id.startsWith("custom-running-specific-") })
        val marathonState = project.capacities.states.single { it.selection.capacityId == "energy.aerobic_base" }
        assertEquals(CapacityNature.UNKNOWN, marathonState.nature)
        assertNull(marathonState.value)
        assertEquals(PathSeal.OUT_OF_SCOPE, project.seal)
        assertTrue(project.requirements.any { it.target?.kind == Magnitude.Kind.REPS && it.target?.value == "15" })
        assertTrue(project.limitsFr.any { it.contains("42 000") })
        val pullups = project.requirements.single { it.selection.capacityId == "muscle.strength_endurance" &&
            it.selection.facets["pattern"] == "vertical" }
        assertEquals(Magnitude.Kind.REPS, pullups.target!!.kind)
        assertEquals("15", pullups.target!!.value)
        assertTrue(project.coverage.any { it.requirement == pullups && it.seal == PathSeal.OUT_OF_SCOPE })
        assertTrue(project.coverage.filter { it.requirement == pullups }.all { "grip-dead-hang" !in it.methodIds })
        val marathon = project.requirements.single { it.selection.capacityId == "energy.aerobic_base" }
        assertEquals("run_marathon_42195", marathon.selection.conditions["protocol"])
        assertEquals(42195.0, pack.tests.single { it.id == "run_marathon_42195" }.guided!!.distanceM!!, 0.0)
        assertEquals(42000.0, pack.tests.single { it.id == "run_42k" }.guided!!.distanceM!!, 0.0)
    }

    @Test fun aDeletedReferenceNeverReachesALegacySolver() {
        val f = facts()
        val removed = f.journal.tests.map { t -> Entry("delete-${t.id}", t.id, "test", now - 1, now, "UTC", "", deleted = true) }
        val project = CheminProjector.project(ambitions, f.copy(journal = f.journal.copy(entries = removed)), selections())
        assertTrue(project.sessions.isEmpty())
    }

    @Test fun dangerousOrUnconfirmedOrInventedSpecCannotPrescribe() {
        val f = facts()
        assertTrue(CheminProjector.project(ambitions, f.copy(understandingConfirmed = false), selections()).sessions.isEmpty())
        val unsafe = ambitions.first().copy(phrase = "Je veux faire de l'apnée seul dans l'eau", qualification = Qualification.OK)
        val project = CheminProjector.project(unsafe, f)
        assertEquals(PathSeal.REFUSED, project.seal); assertTrue(project.sessions.isEmpty())
        val forged = ambitions.first().copy(magnitudes = listOf(Magnitude(Magnitude.Kind.TIME, "1", "h", "99 h")))
        assertEquals(PathSeal.REFUSED, CheminProjector.project(forged, f).seal)
    }

    @Test fun aKnownInsufficientCommonBudgetNeverBecomesTwoConcurrentProgrammes() {
        val f = facts()
        val project = CheminProjector.project(ambitions, f.copy(journal = f.journal.copy(input = f.journal.input.copy(
            settings = f.journal.input.settings.copy(weeklyMinutes = (1..7).associateWith { 10 })))), selections())
        assertTrue(project.sessions.isEmpty())
        assertTrue(project.reasonsFr.any { it.contains("enveloppe") })
    }
    private fun record(name: String, project: PathProject) {
        val report = buildJsonObject {
            put("fixture", "SYNTHETIC, no personal data or physical qualification")
            put("canonicalRevision", project.canonicalRevision); put("seal", project.seal.name)
            put("ambitions", buildJsonArray { project.ambitions.forEach { add(it.phrase) } })
            put("states", buildJsonArray { project.capacities.states.forEach { state -> add(buildJsonObject {
                put("capacity", state.selection.capacityId); put("nature", state.nature.name)
                state.value?.let { put("value", it.value); put("unit", it.unit); put("metric", it.metric) }
                put("sources", buildJsonArray { state.sources.forEach { add(it.id) } })
            }) } })
            put("coverage", buildJsonArray { project.coverage.forEach { row -> add(buildJsonObject {
                put("requirement", row.requirement.id); put("seal", row.seal.name)
                put("methods", buildJsonArray { row.methodIds.forEach { add(it) } })
            }) } })
            put("chapters", buildJsonArray { project.chapters.forEach { chapter -> add(buildJsonObject {
                put("id", chapter.id); put("title", chapter.titleFr); put("conditional", chapter.conditional)
                put("entry", buildJsonArray { chapter.entryCriteriaFr.forEach { add(it) } })
                put("exit", buildJsonArray { chapter.exitCriteriaFr.forEach { add(it) } })
            }) } })
            put("sessions", buildJsonArray { project.sessions.forEach { session -> add(buildJsonObject {
                put("method", session.methodId); put("version", session.methodVersion)
                put("sourceIds", buildJsonArray { session.sources.forEach { add(it.id) } })
                put("dayEnvelope", session.envelope?.civilDay); put("estimatedMinutes", session.envelope?.estimatedMinutes)
                put("confirmedAppointment", false)
                put("plan", Codec.json.encodeToJsonElement(session.plan))
            }) } })
            put("unknowns", buildJsonArray { project.unknownsFr.forEach { add(it) } })
            put("limits", buildJsonArray { project.limitsFr.forEach { add(it) } })
        }
        val folder = java.io.File("build/reports/chemin-c4").apply { mkdirs() }
        folder.resolve("$name.json").writeText(report.toString())
    }

}
