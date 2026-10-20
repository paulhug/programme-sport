package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.training.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

/** Moteur réel → proposition → acceptation → format durable → aperçu, séance et bilan. */
class SessionPresentationContinuityTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val exercises = pack.exercises.associateBy { it.id }
    private val zone = ZoneId.of("Europe/Paris")
    private fun facts(): OnDemandLocalFacts {
        val protocol = pack.tests.single { it.id == "leger_20m" }
        val shuttle = ShuttleBenchmark.result(6, 9)
        val at = now - 3 * 86_400_000L
        val test = TestResult("SYNTHETIC-leger", protocol.id, shuttle.total.toDouble(), at, true, true,
            attempt = "SYNTHETIC-leger", context = "standardized", version = protocol.version,
            seconds = ShuttleBenchmark.legs[shuttle.total - 1].endMs / 1000.0, distanceM = shuttle.total * 20.0,
            lowerIsBetter = false, shuttle = shuttle, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("SYNTHETIC", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION))
        return OnDemandLocalFacts(settings = Settings(easyPace = 390, coachMaxMinutes = null), tests = listOf(test),
            storedEquipment = pack.equipment.map { it.copy(confirmed = true) })
    }
    @Test fun vmaKeepsItsNameAndExactDoseThroughAcceptanceSerializationAndEveryTrainingScene() {
        val facts = facts()
        val view = SessionChange.consult(pack, facts, now, SessionKind.RUN, 45, false, runKind = RunSessionsOnDemand.Kind.VMA)
        assertTrue(view.blockers.toString(), view.canAccept)
        val proposed = view.consultation.proposal.plan!!.plan
        val accepted = SessionChange.accept(view, now)
        val session = requireNotNull(SessionChange.sessionToStart(accepted))
        assertNull(SessionChange.startRefusal(pack, facts, accepted, session, false))
        assertEquals(proposed.steps, session.plan.steps)
        val restored = Codec.json.decodeFromString<Session>(Codec.json.encodeToString(session))
        assertEquals(session, restored)
        val main = restored.plan.steps.single { it.exercise == "run" && it.block == Block.MAIN }
        assertEquals(6, main.sets); assertEquals(60, main.seconds); assertEquals(90, main.rest)
        assertNotNull(main.paceLow); assertNotNull(main.paceHigh)
        val preview = PlanPreviews.of(restored.plan, exercises, zone).blocks.flatMap { it.steps }.single { it.id == main.id }
        val live = LiveSessions.scene(LiveInputs(restored, exercises, ProbeClock(now, 0, "test"))).rail.single { it.id == main.id }
        val report = TrainingReports.of(restored, exercises, DurationView.Unknown("sans mesure"), zone).lines.single { it.stepId == main.id }
        assertEquals("Course · VMA", preview.nameFr); assertEquals(preview.nameFr, live.nameFr); assertEquals(live.nameFr, report.nameFr)
        assertEquals(preview.prescription, live.prescription)
        assertTrue(restored.actual.isEmpty()); assertTrue(restored.done.isEmpty()); assertNull(restored.finished)
        assertEquals("Course facile", exercises.getValue("run").fr) // La fiche n'est pas renommée.
    }
    @Test fun oldPlansStayReadableAndAReplacedExerciseDoesNotInheritThePreviousLabel() {
        val old = """{"id":"old","exercise":"run","block":"MAIN","sets":1,"seconds":600,"rest":0,"instruction":"","purpose":""}"""
        val step = Codec.json.decodeFromString<Step>(old)
        assertNull(step.presentation)
        assertEquals("Course", OnDemandWords.savedStepTitleFr(step, "Course facile"))
        val named = step.copy(presentation = StepPresentation("run", Block.MAIN, "Course · VMA"))
        assertEquals("Marche", OnDemandWords.savedStepTitleFr(named.copy(exercise = "walk"), "Marche"))
        assertEquals("Course · retour au calme", OnDemandWords.savedStepTitleFr(named.copy(block = Block.COOLDOWN), "Course facile"))
    }
    @Test fun continuousCardioKeepsBodyweightPaceAndRecoveryAlongsideItsDuration() {
        val step = Step("SYNTHETIC", "run", Block.MAIN, 1, seconds = 600, rest = 90,
            paceLow = 390, paceHigh = 410, instruction = "Fixture", purpose = "Fixture")
        val p = Prescriptions.of(step, exercises["run"])
        assertEquals("10 min d'affilée", p.doseFr)
        assertEquals("Poids du corps", p.loadFr)
        assertNotNull(p.paceFr); assertNotNull(p.restFr)
        assertEquals(390, step.paceLow); assertEquals(410, step.paceHigh)
    }
}
