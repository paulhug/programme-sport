package com.programmesport.adaptive

import com.programmesport.*
import java.time.*
import kotlinx.serialization.json.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Pure admission/reconciliation tests; SDK journeys exercise actual turns, permits and receipts. */
class AssistantActionQueueTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val selected = AssistantContextSelection("activity", "planned")
    private val activity = Activity("planned", "run", now + 86_400_000L, zone.id, duration = 1200,
        sources = emptyList(), state = ActivityState.PLANNED)
    private fun world() = AssistantWorld(pack,
        Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(timeZoneId = zone.id)).copy(activities = listOf(activity)),
        emptyList(), activities = listOf(activity), now = now, zone = zone)
    private val command = "Prévois du repos aujourd’hui et déplace cette séance au 15/11/2026 à 18 h"
    private val steps = listOf(
        AssistantActionSequences.Step("Prévois du repos aujourd’hui", "Repos", "binding1", "choose_rest_today", null),
        AssistantActionSequences.Step("Déplace cette séance au 15/11/2026 à 18 h", "Déplacer", "binding2", "move_planned_activity", "planned"))
    private fun row(id: String, entity: String, kind: String) = Entry(id, entity, kind, now, now, zone.id, "{}")
    private val source = AssistantTurn("source", "thread", now, "Compound request", "Préparations séparées", "local",
        actions = listOf(AssistantAction(AssistantActions.REVIEW, "Vérifier", "source-binding")))
    private val sourceRow = row("source-head", source.id, "assistant_turn").copy(payload = Codec.json.encodeToString(source))
    private val baselineRows = listOf(row("activity-old", "planned", "activity"), sourceRow)
    private fun queue() = AssistantActionQueue("thread", "source", AssistantActionSequences.fingerprint(source), selected, 1, 2, 3, 0, "context", Any(), steps,
        AssistantActionSequences.heads(baselineRows)).copy(sending = true, beforeTurnIds = setOf("source"))
    private fun turn(confirmed: Boolean = false, conversation: String = "thread", id: String = "child") = AssistantTurn(
        id, conversation, now, steps[0].text, "Proposition", "local", confirmed = confirmed,
        receipt = if (confirmed) "Repos choisi · révision decision-head" else "",
        actions = listOf(AssistantAction(AssistantActions.REVIEW, "Vérifier", "binding1")), selectedContext = selected)
    private val receipt = AssistantActionQueue.ReceiptEvidence("choose_rest_today", "rest-decision", "decision-head")
    private val committedRows = baselineRows + row("decision-head", "rest-decision", "decision")
    private fun reconcile(q: AssistantActionQueue, rows: List<Entry> = baselineRows, turns: List<AssistantTurn> = listOf(turn()),
        r: AssistantActionQueue.ReceiptEvidence? = null, writing: Boolean = false, draft: String? = null) =
        q.reconcile(rows, turns, null, r, draft, null, writing, false)

    @Test fun explicitCommandsBecomeTwoTypedPreparationsAndModelCannotDiscardTheSecond() {
        val resolution = AssistantIntentOrchestrator.resolve(command, world(), selected)!!
        val sequence = resolution.intent as AssistantExecutableIntent.Sequence
        assertEquals(listOf("choose_rest_today", "move_planned_activity"), sequence.steps.map { it.capability })
        assertEquals("planned", sequence.steps[1].entity)
        assertEquals(2, sequence.steps.size)
        val model = buildJsonObject { put("operation", "rest_today"); put("quote", "Prévois du repos aujourd’hui") }
        val translated = AssistantStructuredActions.resolve(model, command, world(), selected)!!
        assertEquals(sequence, translated.intent)
        assertEquals(resolution.actionBinding(), translated.actionBinding())
    }

    @Test fun nounConjunctionsNeverSplitAndUnsupportedTailCannotExecuteOnlyTheFirstCommand() {
        assertNull(AssistantActionSequences.resolve("Améliorer force et endurance", world(), null))
        assertNull(AssistantActionSequences.resolve("Modifie les cibles tractions et pompes à 30 répétitions", world(), null))
        val result = AssistantIntentOrchestrator.resolve("Prévois du repos aujourd’hui puis envoie un email", world(), selected)!!
        assertNull(result.intent)
        assertTrue(result.explanation.contains("envoie un email"))
        assertTrue(result.explanation.contains("Aucune"))
        val live = AssistantIntentOrchestrator.resolve("Remplace l’exercice actuel par squat puis raccourcis ma séance à 20 minutes au total", world(), null)!!
        assertNull(live.intent)
        assertTrue(live.explanation.contains("geste séparé"))
    }

    @Test fun childTurnNeedsItsOwnCanonicalReceiptBeforeAnotherPreparationBecomesAvailable() {
        val waiting = reconcile(queue())
        assertEquals("child", waiting.childTurnId)
        assertFalse(waiting.ready)
        assertTrue(waiting.receipts.isEmpty())
        val next = reconcile(waiting, committedRows, listOf(turn(true)), receipt)
        assertEquals(1, next.index)
        assertEquals(listOf("decision-head"), next.receipts)
        assertTrue(next.ready)
        assertFalse(next.done)
        assertEquals(AssistantActionSequences.heads(committedRows), next.baseline)
    }

    @Test fun sameWordsInAnotherThreadAndForeignReceiptCannotAdvanceTheQueue() {
        assertNotNull(reconcile(queue(), committedRows, listOf(turn(true, "another-thread")), receipt).stopped)
        val waiting = reconcile(queue())
        val wrong = receipt.copy(revision = "foreign-revision")
        val result = reconcile(waiting, committedRows, listOf(turn(true)), wrong)
        assertEquals(0, result.index)
        assertTrue(result.receipts.isEmpty())
        assertNotNull(result.stopped)
        val otherTurn = turn(true, id = "another-child")
        assertNotNull(reconcile(waiting, committedRows, listOf(otherTurn), receipt).stopped)
    }

    @Test fun cancellationAfterOneSuccessKeepsItsReceiptAndNeverRestartsFromAnOldCallback() {
        val one = reconcile(reconcile(queue()), committedRows, listOf(turn(true)), receipt)
        val stopped = one.stop("Annulé")
        assertEquals(stopped, reconcile(stopped, committedRows, listOf(turn(true)), receipt))
        assertEquals(listOf("decision-head"), stopped.receipts)
        assertFalse(stopped.ready)
        assertFalse(stopped.done)
    }

    @Test fun ownPublicationMayPrecedeAcknowledgementButExternalHeadChangesStopFutureSteps() {
        val waiting = reconcile(queue())
        assertEquals(waiting, reconcile(waiting, committedRows, listOf(turn(true)), null, writing = true))
        val external = committedRows + row("equipment-new", "equipment", "equipment")
        val result = reconcile(waiting, external, listOf(turn(true)), receipt)
        assertEquals(listOf("decision-head"), result.receipts)
        assertEquals(1, result.index)
        assertNotNull(result.stopped)
        assertFalse(result.ready)
        assertNotNull(reconcile(waiting, baselineRows + row("foreign", "goal", "goal")).stopped)
    }

    @Test fun dismissedReviewAndOtherPreparationStopTheFileWithoutPretendingSuccess() {
        val reviewed = reconcile(queue(), draft = "choose_rest_today")
        assertTrue(reviewed.reviewSeen)
        val cancelled = reconcile(reviewed)
        assertNotNull(cancelled.stopped)
        assertTrue(cancelled.receipts.isEmpty())
        assertNotNull(reconcile(queue(), draft = "pause_goal").stopped)
    }

    @Test fun childAndReceiptAreReconciledFromOneCanonicalSnapshotRatherThanTwoDifferentReadTimes() {
        val waiting = queue()
        val before = baselineRows + row("child-before", "child", "assistant_turn").copy(payload = Codec.json.encodeToString(turn()))
        val admitted = waiting.reconcile(before, waiting.canonicalTurns(before), null, receipt, null, null, true, false)
        assertNull(admitted.stopped)
        assertEquals(0, admitted.index)
        val after = committedRows + row("child-confirmed", "child", "assistant_turn").copy(payload = Codec.json.encodeToString(turn(true)))
        val acknowledged = admitted.reconcile(after, admitted.canonicalTurns(after), null, receipt, null, null, false, false)
        assertEquals(1, acknowledged.index)
        assertEquals(listOf("decision-head"), acknowledged.receipts)
        assertTrue(acknowledged.ready)
    }

    @Test fun retiringTheCompoundSourceStopsTheQueueEvenWhenNoSportingHeadChanged() {
        val ready = queue().copy(sending = false)
        val retired = sourceRow.copy(id = "source-retired", payload = Codec.json.encodeToString(source.copy(actions = emptyList())))
        val rows = baselineRows.filterNot { it.kind == "assistant_turn" } + retired
        assertEquals(AssistantActionSequences.heads(baselineRows), AssistantActionSequences.heads(rows))
        assertFalse(ready.sourceCurrent(rows))
        assertNotNull(ready.reconcile(rows, emptyList(), null, null, null, null, false, false).stopped)
    }

    @Test fun explicitResumeAfterOneSuccessRetainsOnlyItsRealReceiptAndPreparesNothingByItself() {
        val one = reconcile(reconcile(queue()), committedRows, listOf(turn(true)), receipt)
        val stopped = one.stopManually()
        assertTrue(stopped.resumable)
        val resumed = stopped.resume(committedRows)
        assertTrue(resumed.ready)
        assertEquals(1, resumed.index)
        assertEquals(listOf("decision-head"), resumed.receipts)
        assertNull(resumed.childTurnId)
        assertFalse(resumed.sending)
        assertTrue(runCatching { stopped.resume(baselineRows) }.isFailure) // an undo changed the canonical heads
        assertTrue(runCatching { one.stop("Correction externe").resume(committedRows) }.isFailure)
    }

    @Test fun correctingTheUnconfirmedSecondChildStopsFutureWorkAndNeverConsumesTheCorrectedTurnReceipt() {
        val one = reconcile(reconcile(queue()), committedRows, listOf(turn(true)), receipt)
        val second = AssistantTurn("second-child", "thread", now + 1, steps[1].text, "À vérifier", "local",
            actions = listOf(AssistantAction(AssistantActions.REVIEW, "Vérifier", "second-binding")), selectedContext = selected)
        val waiting = one.copy(sending = false, childTurnId = second.id)
        val retired = second.copy(actions = emptyList())
        val revised = second.copy(id = "correction-child", userText = "Seulement demain", confirmed = true, receipt = "révision foreign")
        val rows = committedRows + listOf(row("second-retired", second.id, "assistant_turn").copy(payload = Codec.json.encodeToString(retired)),
            row("corrected", revised.id, "assistant_turn").copy(payload = Codec.json.encodeToString(revised)))
        val result = waiting.reconcile(rows, waiting.canonicalTurns(rows), null,
            AssistantActionQueue.ReceiptEvidence("move_planned_activity", "planned", "foreign"), null, null, false, false)
        assertNotNull(result.stopped)
        assertFalse(result.ready)
        assertEquals(1, result.index)
        assertEquals(listOf("decision-head"), result.receipts)
    }

    @Test fun stopDuringAcceptedWritingKeepsItsExactCanonicalReceiptAndNeverEnablesTheNextAction() {
        val waiting = reconcile(queue()).stopManually(writing = true)
        assertTrue(waiting.stopAfterReceipt)
        assertNull(waiting.stopped)
        assertFalse(waiting.ready)
        assertEquals(waiting, reconcile(waiting, committedRows, listOf(turn(true)), null, writing = true))
        val finished = reconcile(waiting, committedRows, listOf(turn(true)), null, writing = false)
        assertNotNull(finished.stopped)
        assertEquals(1, finished.index)
        assertEquals(listOf("decision-head"), finished.receipts)
        assertFalse(finished.ready)
        assertFalse(finished.resumable)
    }

    @Test fun sourceRetirementAtPublicationPreservesTheActualReceiptBeforeStoppingAndChangedChildCannotBorrowIt() {
        val waiting = reconcile(queue())
        val retiredSource = sourceRow.copy(id = "source-retired", payload = Codec.json.encodeToString(source.copy(actions = emptyList())))
        val rows = committedRows.filterNot { it.entity == source.id && it.kind == "assistant_turn" } + retiredSource
        val result = reconcile(waiting, rows, listOf(turn(true)), receipt)
        assertEquals(1, result.index)
        assertEquals(listOf("decision-head"), result.receipts)
        assertNotNull(result.stopped)
        val changed = turn(true).copy(userText = "Une autre demande")
        val foreign = reconcile(waiting, committedRows, listOf(changed), receipt)
        assertEquals(0, foreign.index)
        assertTrue(foreign.receipts.isEmpty())
        assertNotNull(foreign.stopped)
    }
    private fun targetSource() = Goal("goal", "Distance régulière", "aerobic", "exercise_run_distance", 10000.0, "m",
        1.0, now + 60 * 86400000L, GoalStatus.ACTIVE, now - 1000, now - 1000,
        exerciseTarget = ExerciseGoalSpec("run", GoalMeasure.DISTANCE))
    private fun targetResolution(source: Goal, value: Double = 12000.0) = AssistantIntentResolution(
        AssistantExecutableIntent.GoalTarget(source, value), "Vérifier", label = "Vérifier la cible")
    private fun targetStep(resolution: AssistantIntentResolution) = AssistantActionSequences.Step(
        "Modifie ma cible à 12 km", "Cible", requireNotNull(resolution.actionBinding()), "adjust_goal_target", "goal",
        AssistantActionSequences.effect(requireNotNull(resolution.intent)))

    @Test fun aFreshTargetPreparationUsesOnlyAnOwnAcknowledgedSourceAndTheExactSameAbsoluteEffect() {
        val original = targetSource()
        val old = targetResolution(original)
        val step = targetStep(old)
        val rows = baselineRows + row("own-goal-head", original.id, "goal")
        val ready = queue().copy(sending = false, steps = listOf(step), baseline = AssistantActionSequences.heads(rows),
            ownedRevisions = mapOf("goal:goal" to "own-goal-head"))
        val fresh = targetResolution(original.copy(deadline = original.deadline!! + 86400000L, modified = now))
        assertNotEquals(step.binding, fresh.actionBinding()) // the old queue rejected the legitimate source revision
        assertTrue(ready.acceptsPreparation(step, fresh, rows))
        assertNull(ready.childTurnId); assertFalse(ready.sending); assertTrue(ready.receipts.isEmpty())
        assertFalse(ready.acceptsPreparation(step, fresh.copy(intent = AssistantExecutableIntent.GoalTarget(original, 13000.0)), rows))
        assertFalse(ready.acceptsPreparation(step, targetResolution(original.copy(unit = "km")), rows))
        assertFalse(ready.copy(ownedRevisions = emptyMap()).acceptsPreparation(step, fresh, rows))
        assertFalse(ready.copy(ownedRevisions = mapOf("goal:other" to "own-goal-head")).acceptsPreparation(step, fresh, rows))
    }

    @Test fun evenAnOwnSourceCannotAuthorizeAConcurrentHeadOrAChangedCompoundRequest() {
        val original = targetSource(); val step = targetStep(targetResolution(original))
        val rows = baselineRows + row("own-goal-head", original.id, "goal")
        val ready = queue().copy(sending = false, steps = listOf(step), baseline = AssistantActionSequences.heads(rows),
            ownedRevisions = mapOf("goal:goal" to "own-goal-head"))
        val fresh = targetResolution(original.copy(modified = now))
        val concurrent = rows.filterNot { it.kind == "goal" } + row("concurrent-goal", "goal", "goal")
        assertFalse(ready.acceptsPreparation(step, fresh, concurrent))
        assertFalse(ready.acceptsPreparation(step, fresh, rows + row("foreign-equipment", "rack", "equipment")))
        val retired = rows.filterNot { it.kind == "assistant_turn" } + sourceRow.copy(payload = Codec.json.encodeToString(source.copy(actions = emptyList())))
        assertFalse(ready.acceptsPreparation(step, fresh, retired))
        assertFalse(ready.copy(ownedRevisions = mapOf("goal:goal" to "older-receipt")).acceptsPreparation(step, fresh, rows))
    }

    @Test fun aMovedSourceMayBeRereadButAnImplicitChangedDestinationOrAnotherObjectCannotBeRebased() {
        val original = AssistantIntentResolution(AssistantExecutableIntent.ActivityMove(activity, now + 172800000L, zone.id), "Déplacer")
        val step = AssistantActionSequences.Step("Déplace cette séance", "Déplacer", requireNotNull(original.actionBinding()),
            "move_planned_activity", activity.id, AssistantActionSequences.effect(requireNotNull(original.intent)))
        val rows = baselineRows.map { if (it.kind == "activity") it.copy(id = "own-moved-head") else it }
        val ready = queue().copy(sending = false, steps = listOf(step), baseline = AssistantActionSequences.heads(rows),
            ownedRevisions = mapOf("activity:planned" to "own-moved-head"))
        val moved = activity.copy(at = activity.at + 3600000)
        val fresh = original.copy(intent = AssistantExecutableIntent.ActivityMove(moved, now + 172800000L, zone.id))
        assertTrue(ready.acceptsPreparation(step, fresh, rows))
        assertFalse(ready.acceptsPreparation(step, fresh.copy(intent = AssistantExecutableIntent.ActivityMove(moved, now + 172800000L + 3600000, zone.id)), rows))
        assertFalse(ready.acceptsPreparation(step, fresh.copy(intent = AssistantExecutableIntent.ActivityMove(moved.copy(id = "another"), now + 172800000L, zone.id)), rows))
    }

    @Test fun legacyStepsWithoutEffectNeverObtainARebaseAndOwnReceiptIdentitySurvivesManualResumeOnly() {
        val one = reconcile(reconcile(queue()), committedRows, listOf(turn(true)), receipt)
        assertEquals(mapOf("decision:rest-decision" to "decision-head"), one.ownedRevisions)
        assertEquals(one.ownedRevisions, one.stopManually().resume(committedRows).ownedRevisions)
        val original = targetSource(); val step = targetStep(targetResolution(original)).copy(effect = null)
        val rows = baselineRows + row("own-goal-head", original.id, "goal")
        val ready = one.copy(steps = listOf(steps[0], step), baseline = AssistantActionSequences.heads(rows),
            ownedRevisions = mapOf("goal:goal" to "own-goal-head"))
        assertFalse(ready.acceptsPreparation(step, targetResolution(original.copy(modified = now)), rows))
    }

    @Test fun restTargetAndMoveKeepThreeIndependentTypedEffectsInsteadOfDroppingTheTail() {
        val goal = targetSource()
        val base = world()
        val current = base.copy(goals = listOf(goal), input = base.input.copy(goals = listOf(goal)))
        val text = "Prévois du repos aujourd’hui puis modifie ma cible Distance régulière à 12 km puis déplace cette séance au 15/11/2026 à 18 h"
        val resolved = AssistantIntentOrchestrator.resolve(text, current, selected)!!
        val sequence = resolved.intent as AssistantExecutableIntent.Sequence
        assertEquals(listOf("choose_rest_today", "adjust_goal_target", "move_planned_activity"), sequence.steps.map { it.capability })
        assertEquals(listOf(null, goal.id, activity.id), sequence.steps.map { it.entity })
        assertTrue(sequence.steps.all { it.effect != null })
        assertEquals(3, sequence.steps.map { it.effect }.distinct().size)
    }

}
