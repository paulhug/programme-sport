package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.experience.ambition.SessionScene
import com.programmesport.programme.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class FirstProgramMeasurementNeedsBindingTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("UTC")
    private val id = "ambition-123e4567-e89b-12d3-a456-426614174020"
    private val composite = "Programme de musculation : développé couché 140 kg ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; échéance le 20/03/2027"
    private fun goal(phrase: String, choices: List<AmbitionProtocolChoice>? = null) = Goal(id, phrase, null, "free", null, "", 1.0,
        null, GoalStatus.ACTIVE, now - 1000, now - 1000,
        ambitionConfiguration = choices?.let { AmbitionProtocols.configure(phrase, pack, it) })
    private fun entry(kind: String, id: String, text: String, revision: String = "head-$kind-$id") =
        Entry(revision, id, kind, now, now, zone.id, text)
    private fun facts(goal: Goal, tests: List<TestResult> = emptyList(), program: GoalProgram? = null): PathFacts {
        val heads = listOf(entry("goal", goal.id, Codec.json.encodeToString(goal)),
            entry("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id,
                coachMaxMinutes = 180, weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))))) +
            pack.equipment.map { entry("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) } +
            tests.map { entry("test", it.id, Codec.json.encodeToString(it)) } +
            listOfNotNull(program?.let { entry("goal_program", it.id, Codec.json.encodeToString(it)) })
        return AmbitionAdoption.facts(pack, heads, now)
    }
    private fun read(goal: Goal, facts: PathFacts): Pair<FirstProgramReferenceRead, PathProject> {
        val context = CanonicalProgramContext.read(goal.id, facts, zone)
        val project = CanonicalProgramContext.project(context, facts)
        val sessions = project.sessions.map { SessionScene(it, it.plan.name, emptyList(), "Enveloppe réelle : ${it.envelope?.civilDay}") }
        val references = ProgramReferences.read(context.view.sheet, facts.journal.input, facts.journal.tests, now, facts.journal.observations)
        return FirstProgramReferenceBinding.enrich(FirstProgramReferenceBinding.read(references, sessions), goal, facts, sessions) to project
    }
    @Test fun compositeKeepsEachNamedUnknownAndExposesTheActualGripProtocolWithoutAChoiceOrDose() {
        val goal = goal(composite)
        val facts = facts(goal)
        val (reading, project) = read(goal, facts)
        assertTrue(reading.needs.any { it.reference?.exercise == "bench" })
        assertTrue(reading.needs.any { it.reference?.exercise == "pullup" })
        val grip = reading.needs.flatMap { it.protocols }.single { it.option.protocol.id == "hang_max" }
        assertTrue("hang_max" in project.measurementProtocolIds)
        assertFalse(grip.selected)
        assertFalse(grip.canOpen)
        assertTrue(grip.conditionsFr.any { it.contains("à choisir") })
        assertTrue(grip.blockersFr.isNotEmpty())
        assertTrue(project.sessions.none { it.methodId == "grip-measurement-preparation" })
        assertTrue(facts.journal.tests.isEmpty())
        assertTrue(facts.journal.input.activities.isEmpty())
        reading.measurementSessions.forEach { assertTrue(it.candidate.plan.calibration) }
    }
    @Test fun explicitProtocolGripAndBodyweightKeepTheRealPrerequisitesRatherThanInventingAWarmup() {
        val phrase = "Améliorer mon grip"
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val protocol = pack.tests.single { it.id == "hang_max" }
        val choice = AmbitionProtocolChoice(requirement.id, protocol.id, protocol.version,
            mapOf("grip" to "pronation", "load" to "bodyweight"))
        val goal = goal(phrase, listOf(choice))
        val facts = facts(goal)
        val reading = read(goal, facts).first
        val grip = reading.needs.flatMap { it.protocols }.single { it.option.protocol.id == protocol.id }
        assertTrue(grip.selected)
        assertTrue(grip.canOpen) // Opens existing setup, never starts a blocked test.
        assertTrue(grip.conditionsFr.any { it.contains("pronation") })
        assertTrue(grip.conditionsFr.any { it.contains("Poids du corps") })
        assertEquals(BenchmarkPlanning(pack, now).errors(protocol, facts.journal.input, emptyList()), grip.blockersFr)
        assertTrue(grip.blockersFr.isNotEmpty())
        assertNull(BenchmarkPlanning(pack, now).suggestedDose(protocol, facts.journal.input))
        assertTrue(reading.measurementSessions.isEmpty())
    }
    @Test fun anExplicitUnknownGripStaysUnchosenAndCannotOpenAsAConfirmedTest() {
        val phrase = "Améliorer mon grip"
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val goal = goal(phrase, listOf(AmbitionProtocolChoice(requirement.id)))
        val reading = read(goal, facts(goal)).first
        val options = reading.needs.flatMap { it.protocols }.filter { it.option.protocol.id == "hang_max" }
        assertTrue(options.isNotEmpty())
        assertTrue(options.none { it.selected || it.canOpen })
        assertTrue(reading.measurementSessions.isEmpty())
    }
    @Test fun generalCardioOffersOnlyItsActualC4EasyCalibrationWithNoNumericFitnessLevel() {
        val goal = goal("Améliorer mon cardio")
        val (reading, project) = read(goal, facts(goal))
        assertTrue(reading.needs.any { it.reference?.kind == ProgramSheet.Kind.CARDIO })
        val preparation = reading.measurementSessions.first()
        assertSame(project.sessions.single { it.id == preparation.candidate.id }, preparation.candidate)
        assertTrue(preparation.candidate.plan.calibration)
        assertTrue(preparation.candidate.plan.steps.any { it.block != Block.WARMUP && it.exercise in setOf("easy_run", "run") })
        assertTrue(reading.needs.filter { it.reference?.kind == ProgramSheet.Kind.CARDIO }.all { it.reference?.start == null })
    }
    @Test fun aMissingWeightUsesItsExplicitMeasurementNeedRatherThanAWorkoutDerivedValue() {
        val goal = goal("Perdre du poids pour atteindre 72 kg")
        val reading = read(goal, facts(goal)).first
        val weight = reading.needs.single { it.reference?.kind == ProgramSheet.Kind.BODY_WEIGHT }
        assertNull(weight.reference!!.start)
        assertTrue(weight.protocols.isEmpty())
        assertTrue(weight.explanationFr!!.contains("mesure réellement saisie"))
    }
    @Test fun actualComparableGripTestRemovesTheQuestionAndSameEntityWithANewHeadInvalidatesOldActions() {
        val phrase = "Améliorer mon grip"
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val protocol = pack.tests.single { it.id == "hang_max" }
        val goal = goal(phrase, listOf(AmbitionProtocolChoice(requirement.id, protocol.id, protocol.version,
            mapOf("grip" to "pronation", "load" to "bodyweight"))))
        val initialFacts = facts(goal)
        val initial = read(goal, initialFacts).first
        assertTrue(initial.matches(Snapshot(initialFacts.journal.entries, true)))
        val changedGoal = goal.copy(notes = "Nouvelle source, même identité")
        val changedHead = initialFacts.journal.entries.map { entry ->
            if (entry.kind == "goal" && entry.entity == goal.id) entry.copy(id = "new-goal-head", payload = Codec.json.encodeToString(changedGoal)) else entry
        }
        assertFalse(initial.matches(Snapshot(changedHead, true)))
        val measuredAt = now - 86_400_000
        val test = TestResult("actual-grip", protocol.id, 44.0, measuredAt, true, true, context = "standardized",
            version = protocol.version, attempt = "actual-grip", seconds = 44.0,
            conditions = BenchmarkConditions("pronation", WeightContext(80.0, measuredAt - 1000, false, "declared-measurement"), 1))
        val currentFacts = facts(goal, listOf(test))
        val current = read(goal, currentFacts).first
        assertFalse(initial.matches(Snapshot(currentFacts.journal.entries, true)))
        assertTrue(current.needs.flatMap { it.protocols }.none { it.option.protocol.id == protocol.id })
        assertTrue(current.matches(Snapshot(currentFacts.journal.entries, true)))
    }
    @Test fun aPausedParentIsRespectedEvenWhenTheRawAmbitionAndItsHistoricalDateAreUnchanged() {
        val parent = GoalProgram("parent", "Pause déclarée", status = GoalProgramStatus.PAUSED, created = 10, modified = 20)
        val goal = goal("Améliorer mon grip, échéance le 20/03/2027").copy(programId = parent.id, inheritProgramDeadline = true)
        val facts = facts(goal, program = parent)
        val base = FirstProgramReferenceRead(listOf("Grip"), emptyList())
        val reading = FirstProgramReferenceBinding.enrich(base, goal, facts)
        assertTrue(reading.sourceCurrent)
        assertFalse(reading.actionable)
        assertEquals(parent, reading.programContext!!.program)
        assertTrue(reading.noticeFr!!.contains("en pause"))
        assertTrue(reading.needs.flatMap { it.protocols }.isEmpty())
    }
}
