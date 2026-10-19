package com.programmesport.adaptive

import com.programmesport.Activity
import com.programmesport.Block
import com.programmesport.ContentPack
import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.OnDemandLocalFacts
import com.programmesport.Origin
import com.programmesport.Pain
import com.programmesport.Session
import com.programmesport.SessionKind
import com.programmesport.SetResult
import com.programmesport.Settings
import com.programmesport.Source
import com.programmesport.Step
import com.programmesport.pace
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Aperçu, générations de consultation et départ protégé.
 * JVM : le moteur n'est pas modifié, les charges et les allures viennent de sa proposition.
 */
class SessionChangeGuardTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal() = Goal(
        "run", "Course", "run", "run_5k_seconds",
        null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now,
    )

    private fun facts() = OnDemandLocalFacts(goals = listOf(goal()), settings = Settings(easyPace = 390))

    private fun goalFacts(source: OnDemandLocalFacts) =
        source.goals.map { listOf(it.id, it.priority, it.status, it.deadline) }

    @Test fun bodyweightStrengthPreviewNamesRealStepsLoadsAndBookends() {
        val source = facts()
        val before = goalFacts(source)
        val view = SessionChange.consult(pack, source, now, SessionKind.STRENGTH, 45, true)
        val preview = SessionChange.preview(pack, view)
        assertNotNull(view.blockers.joinToString(), preview)
        val shown = preview!!
        assertEquals("Musculation · Full Body", shown.title)
        assertTrue(shown.typeFr.contains("Musculation"))
        assertTrue(shown.sections.isNotEmpty())
        val blocks = shown.sections.map { it.block }
        assertEquals(Block.WARMUP, blocks.first())
        assertEquals(Block.COOLDOWN, blocks.last())
        assertEquals("Échauffement", shown.sections.first().labelFr)
        assertEquals("Retour au calme", shown.sections.last().labelFr)
        shown.sections.first().steps.forEach { step ->
            assertFalse(step.nameMissing)
            assertTrue(step.nameFr.isNotBlank())
            assertFalse(step.nameFr.equals("Échauffement", ignoreCase = true))
        }
        shown.sections.last().steps.forEach { step ->
            assertFalse(step.nameMissing)
            assertFalse(step.nameFr.equals("Retour au calme", ignoreCase = true))
        }
        val mains = shown.sections.filter { it.block == Block.MAIN }.flatMap { it.steps }
        assertTrue(mains.isNotEmpty())
        mains.forEach { step ->
            val french = pack.exercises.first { it.id == step.exerciseId }.fr
            assertEquals(french, step.nameFr)
            assertTrue(step.lines.any { it == "Charge : poids du corps" })
            assertFalse(step.purposeFr.isBlank())
            assertFalse(step.instructionFr.isBlank())
        }
        assertTrue(shown.equipment.isEmpty())
        assertEquals(before, goalFacts(source))
        assertTrue(source.decisions.isEmpty() && source.sessions.isEmpty())
    }

    @Test fun aDemonstratedMachineLoadIsShownWithItsUnitAndConvention() {
        val source = loadedFacts()
        val view = SessionChange.consult(pack, source, now, SessionKind.STRENGTH, 45, false)
        assertTrue(view.blockers.joinToString(), view.canAccept)
        val plan = view.consultation.proposal.plan!!.plan
        val prescribed = plan.steps.first { it.block == Block.MAIN && it.exercise == "squat" }
        assertEquals(80.0, prescribed.load.kg!!, 0.0)
        assertEquals(LoadKind.MACHINE, prescribed.load.kind)
        val preview = SessionChange.preview(pack, view)!!
        val shown = preview.sections.flatMap { it.steps }.first { it.exerciseId == "squat" && it.id == prescribed.id }
        assertEquals(pack.exercises.first { it.id == "squat" }.fr, shown.nameFr)
        assertTrue(shown.lines.any { it == "Charge : ${prescribed.load.label()}" })
        assertTrue(shown.lines.any { it == "Charge : 80 kg affichés sur la machine" })
        if (prescribed.reps != null) assertTrue(shown.lines.any { it.contains("${prescribed.reps} répétitions") })
        assertTrue(shown.lines.any { it.startsWith("${prescribed.sets} ") })
        assertTrue(shown.instructionFr.contains("reprise de votre dernière exposition"))
    }

    @Test fun aRunPreviewShowsEachPrescribedPaceInMinutesPerKmAndKmPerHour() {
        val view = SessionChange.consult(pack, facts(), now, SessionKind.RUN, 30, false)
        assertTrue(view.blockers.joinToString(), view.canAccept)
        val plan = view.consultation.proposal.plan!!.plan
        val paced = plan.steps.filter { it.paceLow != null }
        assertTrue(paced.isNotEmpty())
        val preview = SessionChange.preview(pack, view)!!
        paced.forEach { step ->
            val shown = preview.sections.flatMap { it.steps }.first { it.id == step.id }
            val text = shown.paceFr
            assertNotNull(step.id, text)
            assertTrue(text!!.contains(pace(step.paceLow!!)))
            assertTrue(text.contains(kmh(step.paceLow!!)))
            assertTrue(text.contains("km/h"))
            if (step.paceHigh != null && step.paceHigh != step.paceLow) {
                assertTrue(text.contains(pace(step.paceHigh!!)))
                assertTrue(text.contains(kmh(step.paceHigh!!)))
            }
            assertTrue(shown.lines.any { it == text })
        }
    }

    @Test fun aShorterHonestSessionNamesBothTheEstimateAndTheRequestedBudget() {
        val view = SessionChange.consult(pack, facts(), now, SessionKind.STRENGTH, 45, false)
        val preview = SessionChange.preview(pack, view)!!
        assertTrue(preview.estimatedMinutes < preview.requestedMinutes)
        assertEquals(45, preview.requestedMinutes)
        assertEquals(view.estimatedMinutes, preview.estimatedMinutes)
        assertTrue(preview.notices.any {
            it.contains("${preview.estimatedMinutes}") && it.contains("45")
        })
    }

    @Test fun anAbsentDosePaceOrInstructionStaysNamedInsteadOfBeingFilledIn() {
        val view = SessionChange.consult(pack, facts(), now, SessionKind.RUN, 30, false)
        val plan = view.consultation.proposal.plan!!.plan
        val run = plan.steps.first { it.exercise == "run" }
        val blank = run.copy(
            purpose = "",
            instruction = "",
            reps = null,
            seconds = null,
            distanceM = null,
            paceLow = null,
            paceHigh = null,
        )
        val altered = withSteps(view, listOf(blank))
        val shown = SessionChange.preview(pack, altered)!!.sections.single().steps.single()
        assertEquals("Objectif non indiqué", shown.purposeFr)
        assertEquals("Consigne non indiquée", shown.instructionFr)
        assertEquals("Allure : non indiquée", shown.paceFr)
        assertTrue(shown.lines.any { it.contains("répétitions, durée et distance non indiquées") })
        assertTrue(shown.lines.any { it == "Charge : ${blank.load.label()}" })
    }

    @Test fun anOlderConsultationCannotReplaceTheDemandNowSelected() {
        val longer = SessionDemand(SessionKind.STRENGTH, 45, false)
        val shorter = SessionDemand(SessionKind.STRENGTH, 20, false)
        val viewLong = SessionChange.consult(pack, facts(), now, longer.kind, longer.minutes, false)
        val viewShort = SessionChange.consult(pack, facts(), now, shorter.kind, shorter.minutes, false)
        val controller = SessionChangeController()
        val first = controller.begin(longer)
        assertTrue(controller.preparing)
        assertNull(controller.displayed)
        val second = controller.begin(shorter)
        controller.receive(second, shorter, Result.success(viewShort))
        controller.receive(first, longer, Result.success(viewLong))
        assertTrue(controller.displayed!!.matchesDemand(shorter))
        assertTrue(controller.canStart(shorter))
        assertFalse(controller.canStart(longer))
        controller.receive(first, longer, Result.failure(IllegalStateException("ancien échec")))
        assertNull(controller.error)
        assertTrue(controller.displayed!!.matchesDemand(shorter))
    }

    @Test fun closingOrChangingTheDemandDropsALateResultAndAnErrorCanBeRetried() {
        val demand = SessionDemand(SessionKind.STRENGTH, 45, false)
        val view = SessionChange.consult(pack, facts(), now, demand.kind, demand.minutes, false)
        val controller = SessionChangeController()
        val token = controller.begin(demand)
        controller.invalidate()
        controller.receive(token, demand, Result.success(view))
        assertNull(controller.displayed)
        assertFalse(controller.preparing)
        assertFalse(controller.canStart(demand))

        val failed = controller.begin(demand)
        controller.receive(failed, demand, Result.failure(IllegalStateException("calcul interrompu")))
        assertEquals("calcul interrompu", controller.error)
        assertFalse(controller.preparing)
        assertNull(controller.displayed)
        assertFalse(controller.canStart(demand))

        val again = controller.begin(demand)
        assertNull(controller.error)
        assertTrue(controller.preparing)
        controller.receive(again, demand, Result.success(view))
        assertTrue(controller.canStart(demand))
    }

    @Test fun aResultForAnotherDemandIsRejected() {
        val asked = SessionDemand(SessionKind.STRENGTH, 20, false)
        val other = SessionChange.consult(pack, facts(), now, SessionKind.STRENGTH, 45, false)
        val controller = SessionChangeController()
        val token = controller.begin(asked)
        controller.receive(token, asked, Result.success(other))
        assertNull(controller.displayed)
        assertFalse(controller.preparing)
        assertTrue(controller.error!!.contains("ne correspond pas"))
        assertFalse(controller.canStart(asked))
    }

    @Test fun aRapidSecondStartWritesOnceAndAConsumedProposalCannotStartAgain() {
        val source = facts()
        val view = SessionChange.consult(pack, source, now, SessionKind.STRENGTH, 45, false)
        val session = SessionChange.sessionToStart(SessionChange.accept(view, now + 1))!!
        val gate = OnDemandStartGate()
        val writes = AtomicInteger()
        val results = java.util.Collections.synchronizedList(mutableListOf<String?>())
        val ready = CountDownLatch(2)
        val go = CountDownLatch(1)
        val done = CountDownLatch(2)
        repeat(2) {
            Thread {
                ready.countDown()
                go.await()
                try {
                    results += write(gate, source, view, session, false) {
                        writes.incrementAndGet()
                    }
                } finally {
                    done.countDown()
                }
            }.start()
        }
        assertTrue(ready.await(5, TimeUnit.SECONDS))
        go.countDown()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals(1, writes.get())
        assertEquals(listOf<String?>(null), results.filter { it == null })
        assertTrue(results.any { it != null && it.contains("déjà engagée") })
        assertTrue(gate.isHeld(session.id))
        var extra = 0
        val again = write(gate, source, view, session, false) { extra++ }
        assertTrue(again!!.contains("déjà engagée"))
        assertEquals(0, extra)
        assertEquals(goalFacts(source), goalFacts(source))
        assertTrue(source.decisions.isEmpty() && source.programs.isEmpty())
    }

    @Test fun aFailedWriteReleasesTheClaimAndARefusalWritesNothing() {
        val source = facts()
        val before = goalFacts(source)
        val view = SessionChange.consult(pack, source, now, SessionKind.STRENGTH, 45, false)
        val session = SessionChange.sessionToStart(SessionChange.accept(view, now + 2))!!
        val gate = OnDemandStartGate()
        var thrown: Throwable? = null
        try {
            write(gate, source, view, session, false) {
                throw IllegalStateException("transaction refusée")
            }
        } catch (caught: Throwable) {
            thrown = caught
        }
        assertTrue(thrown is IllegalStateException)
        assertFalse(gate.isHeld(session.id))
        var writes = 0
        assertNull(write(gate, source, view, session, false) { writes++ })
        assertEquals(1, writes)
        assertTrue(gate.isHeld(session.id))

        val fresh = OnDemandStartGate()
        var refusedWrites = 0
        val pain = source.copy(pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone"))))
        val painReason = write(fresh, pain, view, session, false) { refusedWrites++ }
        assertNotNull(painReason)
        assertTrue(painReason!!.contains("Rien n'est écrit"))
        assertEquals(0, refusedWrites)
        assertFalse(fresh.isHeld(session.id))

        var equipmentWrites = 0
        val stripped = loadedFacts().let { loaded ->
            val loadedView = SessionChange.consult(pack, loaded, now, SessionKind.STRENGTH, 45, false)
            val loadedSession = SessionChange.sessionToStart(SessionChange.accept(loadedView, now + 3))!!
            val reason = write(
                OnDemandStartGate(), loaded.copy(storedEquipment = emptyList()), loadedView, loadedSession, false,
            ) { equipmentWrites++ }
            assertNotNull(reason)
            assertTrue(reason!!.contains("Rien n'est écrit"))
            loaded
        }
        assertEquals(0, equipmentWrites)

        var liveWrites = 0
        val live = write(
            OnDemandStartGate(), source.copy(liveBenchmark = true), view, session, false,
        ) { liveWrites++ }
        assertTrue(live!!.contains("en cours"))
        assertEquals(0, liveWrites)

        var openWrites = 0
        val open = write(
            OnDemandStartGate(), source.copy(sessions = listOf(session.copy(id = "seance-deja-ouverte"))), view, session, false,
        ) { openWrites++ }
        assertTrue(open!!.contains("en cours"))
        assertEquals(0, openWrites)

        var gearWrites = 0
        val gear = write(OnDemandStartGate(), source, view, session, true) { gearWrites++ }
        assertTrue(gear!!.contains("sans matériel"))
        assertEquals(0, gearWrites)
        assertEquals(before, goalFacts(source))
        assertEquals(before, goalFacts(stripped))
        assertTrue(source.decisions.isEmpty() && source.sessions.isEmpty() && source.programs.isEmpty())
    }

    @Test fun consultingAcceptingOrRefusingWritesNothingUntilStartIsAsked() {
        val source = facts()
        val before = goalFacts(source)
        var writes = 0
        val view = SessionChange.consult(pack, source, now, SessionKind.STRENGTH, 45, false)
        assertNull(SessionChange.sessionToStart(view))
        val accepted = SessionChange.accept(view, now + 4)
        assertNotNull(SessionChange.sessionToStart(accepted))
        val refused = SessionChange.refuse(view)
        assertNull(SessionChange.sessionToStart(refused))
        assertEquals(0, writes)
        assertEquals(before, goalFacts(source))
        assertTrue(source.activities.isEmpty() && source.decisions.isEmpty() && source.sessions.isEmpty())
    }

    @Test fun theVisiblePreviewMatchesTheAcceptedPlan() {
        listOf(
            SessionChange.consult(pack, facts(), now, SessionKind.STRENGTH, 45, true),
            SessionChange.consult(pack, loadedFacts(), now, SessionKind.STRENGTH, 45, false),
            SessionChange.consult(pack, facts(), now, SessionKind.RUN, 30, false),
        ).forEach { view ->
            val preview = SessionChange.preview(pack, view)!!
            val session = SessionChange.sessionToStart(SessionChange.accept(view, now + 1))!!
            val offered = view.consultation.proposal.plan!!.plan.steps
            assertEquals(offered, session.plan.steps)
            assertEquals(preview.title, session.plan.name)
            val shown = preview.sections.flatMap { it.steps }
            assertEquals(offered.map { it.id }, shown.map { it.id })
            offered.zip(shown).forEach { (step, row) ->
                assertEquals(step.exercise, row.exerciseId)
                assertEquals(step.block, preview.sections.first { section -> section.steps.any { it.id == step.id } }.block)
                assertEquals(step.purpose.ifBlank { "Objectif non indiqué" }, row.purposeFr)
                assertEquals(step.instruction.ifBlank { "Consigne non indiquée" }, row.instructionFr)
                assertTrue(row.lines.any { it == "Charge : ${step.load.label()}" })
                val continuous = com.programmesport.experience.training.OnDemandWords.continuousDoseFr(step)
                if (continuous != null) assertTrue(row.lines.any { it == continuous })
                else assertTrue(row.lines.any { it.startsWith("${step.sets} ") && it.contains("Repos").not() })
                assertTrue(row.lines.any { it == "Repos : ${com.programmesport.HumanDuration.seconds(step.rest.toLong(), com.programmesport.HumanDuration.Precision.SPORT_REST)}" })
                if (step.reps != null) assertTrue(row.lines.any { it.contains("${step.reps} répétitions") })
                if (step.seconds != null && continuous == null) assertTrue(row.lines.any { it.contains(com.programmesport.HumanDuration.seconds(step.seconds!!.toLong(), com.programmesport.HumanDuration.Precision.SECONDS)) })
                if (step.tempo != null) assertTrue(row.lines.any { it == "Tempo : ${step.tempo}" })
                if (step.rir != null) assertTrue(row.lines.any { it == "RIR cible : ${step.rir}" })
                if (step.paceLow != null) {
                    assertTrue(row.paceFr!!.contains(pace(step.paceLow!!)))
                    assertTrue(row.paceFr!!.contains("km/h"))
                }
            }
        }
    }

    @Test fun aStartAMinuteLaterStillMatchesWhenTheFactsDidNotChange() {
        val source = facts()
        val view = SessionChange.consult(pack, source, now, SessionKind.STRENGTH, 45, false)
        val session = SessionChange.sessionToStart(SessionChange.accept(view, now + 60_000))!!
        var writes = 0
        assertNull(write(OnDemandStartGate(), source, view, session, false) { writes++ })
        assertEquals(1, writes)
    }

    @Test fun anExpiredPainIsRecheckedAtTheStartInstantAndWritesNothing() {
        val until = now + 60_000
        val source = facts().copy(pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone"), until = until)))
        val view = SessionChange.consult(pack, source, now, SessionKind.STRENGTH, 45, false)
        assertTrue(view.blockers.joinToString(), view.canAccept)
        val session = SessionChange.sessionToStart(SessionChange.accept(view, until + 60_000))!!
        var writes = 0
        val reason = write(OnDemandStartGate(), source, view, session, false) { writes++ }
        assertNotNull(reason)
        assertTrue(reason!!.contains("Rien n'est écrit"))
        assertEquals(0, writes)
        assertEquals(goalFacts(source), goalFacts(source))
        assertTrue(source.decisions.isEmpty() && source.sessions.isEmpty())
    }

    @Test fun aRestrictionChangeAltersTheFingerprintImmediately() {
        val source = facts()
        val base = sessionContextFingerprint(source, false)
        assertTrue(base != sessionContextFingerprint(source.copy(liveBenchmark = true), false))
        assertTrue(base != sessionContextFingerprint(source.copy(declinedToday = true), false))
        assertTrue(base != sessionContextFingerprint(source, true))
        val pain = source.copy(pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone"))))
        assertTrue(base != sessionContextFingerprint(pain, false))
        val quieter = pain.copy(pain = listOf(pain.pain.single().copy(intensity = 1)))
        assertTrue(sessionContextFingerprint(pain, false) != sessionContextFingerprint(quieter, false))
        val gear = source.copy(storedEquipment = pack.equipment.map { it.copy(confirmed = true) })
        assertTrue(base != sessionContextFingerprint(gear, false))
        val heavier = gear.copy(storedEquipment = gear.storedEquipment.map {
            if (it.id == "leg_press_machine") it.copy(values = listOf(40.0, 80.0)) else it
        })
        assertTrue(sessionContextFingerprint(gear, false) != sessionContextFingerprint(heavier, false))
    }

    private fun loadedFacts(): OnDemandLocalFacts {
        val set = SetResult(
            "s1", "step-main", "squat", Block.MAIN, 1, now - 3 * day,
            Load(LoadKind.MACHINE, kg = 80.0, equipment = "leg_press_machine"), reps = 10, techniqueOk = true,
        )
        val inventory = pack.equipment.map {
            if (it.id == "leg_press_machine") it.copy(confirmed = true, values = listOf(40.0, 60.0, 80.0, 100.0))
            else it.copy(confirmed = true)
        }
        val activity = Activity(
            "a1", "strength", now - 3 * day, "dos", duration = 240000,
            sources = listOf(Source(Origin.MANUAL, "test", at = now - 3 * day)), sets = listOf(set),
            planned = mapOf("step-main" to 3),
        )
        return OnDemandLocalFacts(
            activities = listOf(activity),
            goals = listOf(goal()),
            storedEquipment = inventory,
            settings = Settings(easyPace = 390),
        )
    }

    private fun withSteps(view: SessionChangeView, steps: List<Step>): SessionChangeView {
        val offered = view.consultation.proposal.plan!!
        val plan = offered.copy(plan = offered.plan.copy(steps = steps))
        return view.copy(consultation = view.consultation.copy(proposal = view.consultation.proposal.copy(plan = plan)))
    }

    private fun kmh(seconds: Int) = String.format(Locale.FRANCE, "%.1f", 3600.0 / seconds) + " km/h"

    private fun write(
        gate: OnDemandStartGate,
        source: OnDemandLocalFacts,
        view: SessionChangeView,
        session: Session,
        bodyweightOnly: Boolean,
        block: () -> Unit,
    ): String? = runBlocking {
        SessionChange.guardedWrite(gate, pack, source, view, session, bodyweightOnly) { block() }
    }
}
