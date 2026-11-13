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
}
