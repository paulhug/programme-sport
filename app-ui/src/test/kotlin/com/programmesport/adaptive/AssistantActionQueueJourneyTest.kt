package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.*
import java.time.format.DateTimeFormatter
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real chat, two distinct turns and P4 receipts; no mocked writes or native/network calls. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantActionQueueJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 30_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }
    // Old application callback, not Compose's live semantic node (see CapturedApplicationClick).
    private fun click(tag: String) = compose.onNodeWithTag(tag).captureApplicationClick()
    private data class Fixture(val vm: AppModel, val original: Activity, val target: Long)
    private fun fixture(conjunction: String = "puis"): Fixture {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val zone = ZoneId.of("Europe/Paris")
        val today = LocalDate.now(zone)
        val now = System.currentTimeMillis()
        val plan = vm.pack.templates.single { it.id == "foundation" }
        val original = Activity("SYNTHETIC-queue-planned", plan.sport, today.plusDays(2).atTime(18, 0).atZone(zone).toInstant().toEpochMilli(),
            zone.id, duration = Coach.estimateMinutes(plan) * 60L,
            sources = listOf(Source(Origin.MANUAL, plan.name, at = now, recordId = "planner:${plan.id}")),
            targets = plan.steps, state = ActivityState.PLANNED,
            planned = plan.steps.groupBy { it.exercise }.mapValues { (_, steps) -> steps.sumOf { it.sets } })
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id,
                localAssistantEnabled = false, easyPace = 390, coachMaxMinutes = 180, windows = listOf("06:00", "23:00"),
                weeklyMinutes = (1..7).associateWith { 180 })))
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
            vm.repo.put("activity", original.id, Codec.json.encodeToString(original), original.at)
        }
        compose.runOnIdle { vm.cloudPreferences.enabled = false }
        compose.awaitOrDump("planned source loaded") { vm.state.value.activities.any { it.id == original.id } }
        compose.openProductDestination("assistant")
        await("assistant-input")
        val date = today.plusDays(3).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
        compose.onNodeWithTag("assistant-input").performTextReplacement("Prévois du repos aujourd’hui $conjunction déplace cette séance au $date à 18 h")
        tap("assistant-send")
        compose.awaitOrDump("compound proposal") {
            compose.onAllNodesWithText("Voir les actions séparées").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Voir les actions séparées").performScrollTo().performClick()
        await("assistant-action-queue")
        return Fixture(vm, original, today.plusDays(3).atTime(18, 0).atZone(zone).toInstant().toEpochMilli())
    }
    private fun confirmRest(fixture: Fixture) {
        tap("assistant-queue-prepare")
        compose.awaitOrDump("own rest child turn") {
            compose.onAllNodesWithText("Vérifier le repos d’aujourd’hui").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Vérifier le repos d’aujourd’hui").performScrollTo().performClick()
        await("action-card-prepared")
        assertEquals("choose_rest_today", fixture.vm.actionDraft.value!!.capability)
        compose.repositoryFixture {
            assertTrue(Snapshot(fixture.vm.repo.current(), true).decisions.isEmpty())
            assertEquals(fixture.original, fixture.vm.repo.activity(fixture.original.id))
        }
        tap("action-confirm")
        compose.awaitOrDump("first exact receipt") { fixture.vm.actionReceipt.value?.capability == "choose_rest_today" }
        tap("action-close")
        compose.awaitOrDump("second action needs explicit preparation") {
            compose.onAllNodesWithTag("assistant-queue-prepare").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Préparer l’action 2").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun cancellationAfterFirstReceiptAndQueuedOldButtonsCannotPrepareOrWriteTheSecondAction() {
        val f = fixture()
        val oldFirst = click("assistant-queue-prepare")
        confirmRest(f)
        val second = click("assistant-queue-prepare")
        val before = compose.repositoryFixture { f.vm.repo.conversation(f.vm.assistantConversation.value).map { it.id } }
        compose.runOnIdle { oldFirst() }
        assertNull(f.vm.assistantPending.value)
        tap("assistant-queue-stop")
        compose.runOnIdle { second() }
        compose.waitForIdle()
        assertNull(f.vm.assistantPending.value)
        compose.repositoryFixture {
            val snapshot = Snapshot(f.vm.repo.current(), true)
            assertEquals(1, snapshot.decisions.size)
            assertEquals(f.original, f.vm.repo.activity(f.original.id))
            assertEquals(before, f.vm.repo.conversation(f.vm.assistantConversation.value).map { it.id })
            assertEquals(1, f.vm.repo.conversation(f.vm.assistantConversation.value).count { it.confirmed })
        }
    }

    @Test fun everyActionNeedsItsOwnPreparationReviewConfirmationAndPersistedReceipt() {
        val f = fixture()
        confirmRest(f)
        val first = requireNotNull(f.vm.actionReceipt.value)
        compose.repositoryFixture { assertEquals(f.original, f.vm.repo.activity(f.original.id)) }
        tap("assistant-queue-prepare")
        compose.awaitOrDump("move child proposed") {
            compose.onAllNodesWithText("Vérifier le déplacement").fetchSemanticsNodes().isNotEmpty()
        }
        assertNull(f.vm.actionDraft.value)
        compose.onNodeWithText("Vérifier le déplacement").performScrollTo().performClick()
        await("action-card-prepared")
        assertEquals("move_planned_activity", f.vm.actionDraft.value!!.capability)
        compose.repositoryFixture { assertEquals(f.original, f.vm.repo.activity(f.original.id)) }
        tap("action-confirm")
        compose.awaitOrDump("second exact receipt") { f.vm.actionReceipt.value?.capability == "move_planned_activity" }
        val second = requireNotNull(f.vm.actionReceipt.value)
        assertNotEquals(first.revision, second.revision)
        tap("action-close")
        compose.awaitOrDump("two acknowledged receipts") {
            compose.onAllNodesWithText("Les 2 actions ont chacune un reçu vérifié.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.repositoryFixture {
            assertEquals(f.original.copy(at = f.target), f.vm.repo.activity(f.original.id))
            val turns = f.vm.repo.conversation(f.vm.assistantConversation.value)
            assertEquals(3, turns.size) // compound request + two independently confirmed child turns
            assertEquals(2, turns.count { it.confirmed })
            assertEquals(1, turns.count { it.confirmed && it.receipt.contains(first.revision) })
            assertEquals(1, turns.count { it.confirmed && it.receipt.contains(second.revision) })
            assertEquals(1, Snapshot(f.vm.repo.current(), true).decisions.size)
        }
    }

    @Test fun switchingConversationBeforeNextPreparationRetiresItsQueuedCallbackAndKeepsFirstResult() {
        val f = fixture()
        confirmRest(f)
        val oldOwner = f.vm.assistantConversation.value
        val next = click("assistant-queue-prepare")
        compose.runOnIdle { f.vm.newAssistantConversation(); next() }
        compose.waitForIdle()
        assertNull(f.vm.assistantPending.value)
        compose.repositoryFixture {
            assertEquals(f.original, f.vm.repo.activity(f.original.id))
            assertEquals(1, Snapshot(f.vm.repo.current(), true).decisions.size)
            assertEquals(2, f.vm.repo.conversation(oldOwner).size)
            assertEquals(1, f.vm.repo.conversation(oldOwner).count { it.confirmed })
            assertTrue(f.vm.repo.conversation(f.vm.assistantConversation.value).isEmpty())
        }
    }

    @Test fun explicitResumeAfterFirstConfirmationRereadsTheRemainingStepButDoesNotSendOrMoveUntilNewGestures() {
        val f = fixture()
        confirmRest(f)
        tap("assistant-queue-stop")
        compose.awaitOrDump("remaining steps can be reread explicitly") { compose.onAllNodesWithTag("assistant-queue-resume").fetchSemanticsNodes().isNotEmpty() }
        val oldResume = click("assistant-queue-resume")
        val turnsBefore = compose.repositoryFixture { f.vm.repo.conversation(f.vm.assistantConversation.value).map { it.id } }
        tap("assistant-queue-resume")
        compose.awaitOrDump("second preparation awaits a new user gesture") {
            compose.onAllNodesWithText("Préparer l’action 2").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { oldResume() }
        assertNull(f.vm.assistantPending.value)
        compose.repositoryFixture {
            assertEquals(turnsBefore, f.vm.repo.conversation(f.vm.assistantConversation.value).map { it.id })
            assertEquals(f.original, f.vm.repo.activity(f.original.id))
        }
        compose.runOnIdle { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(1)) }
        tap("assistant-queue-prepare")
        compose.awaitOrDump("resumed step has its own ordinary review") { compose.onAllNodesWithText("Vérifier le déplacement").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Vérifier le déplacement").performScrollTo().performClick()
        await("action-card-prepared")
        compose.repositoryFixture { assertEquals(f.original, f.vm.repo.activity(f.original.id)) }
        tap("action-confirm")
        compose.awaitOrDump("resumed action has an actual receipt") { f.vm.actionReceipt.value?.capability == "move_planned_activity" }
        tap("action-close")
        compose.awaitOrDump("two receipts acknowledged after manual resume") {
            compose.onAllNodesWithText("Les 2 actions ont chacune un reçu vérifié.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.repositoryFixture {
            assertEquals(f.original.copy(at = f.target), f.vm.repo.activity(f.original.id))
            assertEquals(2, f.vm.repo.conversation(f.vm.assistantConversation.value).count { it.confirmed })
        }
    }

    @Test fun correctionOfSecondPreparedActionRetiresItsOldConfirmationAndCannotImplicitlyContinueTheOriginalQueue() {
        val f = fixture()
        confirmRest(f)
        compose.runOnIdle { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(1)) }
        tap("assistant-queue-prepare")
        compose.awaitOrDump("second child review") { compose.onAllNodesWithText("Vérifier le déplacement").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Vérifier le déplacement").performScrollTo().performClick()
        await("action-card-prepared")
        val oldConfirm = click("action-confirm")
        tap("action-dismiss")
        compose.runOnIdle { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(1)) }
        compose.onNodeWithTag("assistant-input").performTextReplacement("Seulement demain")
        val beforeCorrection = f.vm.assistantTurns.value
        tap("assistant-send")
        compose.awaitOrDump("corrected move is a separate proposal") {
            f.vm.assistantPending.value == null && f.vm.assistantTurns.value > beforeCorrection &&
                compose.onAllNodesWithText("Seulement demain").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Vérifier le déplacement").fetchSemanticsNodes().size == 1
        }
        compose.runOnIdle { oldConfirm() }
        compose.repositoryFixture {
            assertEquals(f.original, f.vm.repo.activity(f.original.id))
            assertEquals(1, f.vm.repo.conversation(f.vm.assistantConversation.value).count { it.confirmed })
        }
        assertTrue(compose.onAllNodesWithTag("assistant-queue-prepare").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithTag("assistant-queue-resume").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("Vérifier le déplacement").performScrollTo().performClick()
        await("action-card-prepared")
        tap("action-confirm")
        compose.awaitOrDump("corrected move has its own receipt") { f.vm.actionReceipt.value?.capability == "move_planned_activity" }
        val tomorrow = java.time.LocalDate.now(java.time.ZoneId.of(f.original.zone)).plusDays(1)
            .atTime(18, 0).atZone(java.time.ZoneId.of(f.original.zone)).toInstant().toEpochMilli()
        compose.repositoryFixture {
            assertEquals(f.original.copy(at = tomorrow), f.vm.repo.activity(f.original.id))
            assertEquals(1, Snapshot(f.vm.repo.current(), true).decisions.size)
        }
    }

    @Test fun externalRealizationAfterFirstReceiptStopsTheRemainingMoveWithoutCreatingItsChildTurn() {
        val f = fixture()
        confirmRest(f)
        val realized = f.original.copy(state = ActivityState.COMPLETED)
        compose.repositoryFixture { f.vm.repo.put("activity", realized.id, Codec.json.encodeToString(realized), realized.at) }
        compose.awaitOrDump("changed canonical source stops remaining move") {
            compose.onAllNodesWithTag("assistant-queue-prepare").fetchSemanticsNodes().isEmpty()
        }
        compose.repositoryFixture {
            assertEquals(realized, f.vm.repo.activity(realized.id))
            val turns = f.vm.repo.conversation(f.vm.assistantConversation.value)
            assertEquals(2, turns.size)
            assertEquals(1, turns.count { it.confirmed })
            assertEquals(1, Snapshot(f.vm.repo.current(), true).decisions.size)
        }
    }

    @Test fun aQueuedNextPreparationNeverRevivesAfterAStopAndResumeLifecycleEvenWithTheSameThreadAndContext() {
        val f = fixture()
        confirmRest(f)
        val next = click("assistant-queue-prepare")
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        compose.runOnUiThread { next() }
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        compose.runOnIdle { next() }
        compose.waitForIdle()
        assertNull(f.vm.assistantPending.value)
        compose.repositoryFixture {
            assertEquals(f.original, f.vm.repo.activity(f.original.id))
            val turns = f.vm.repo.conversation(f.vm.assistantConversation.value)
            assertEquals(2, turns.size)
            assertEquals(1, turns.count { it.confirmed })
            assertEquals(1, Snapshot(f.vm.repo.current(), true).decisions.size)
        }
    }
    @Test fun accentedCommandAfterEtKeepsBothActionsAndTheSecondStillWaitsForItsOwnConfirmation() {
        val f = fixture("et")
        confirmRest(f)
        val obsoletePreparation = click("assistant-queue-prepare")
        tap("assistant-queue-prepare")
        compose.awaitOrDump("move child from accented second command") {
            compose.onAllNodesWithText("Vérifier le déplacement").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Vérifier le déplacement").performScrollTo().performClick()
        await("action-card-prepared")
        assertEquals("move_planned_activity", f.vm.actionDraft.value!!.capability)
        compose.runOnIdle { obsoletePreparation() }
        compose.repositoryFixture {
            assertEquals(f.original, f.vm.repo.activity(f.original.id))
            assertEquals(1, f.vm.repo.conversation(f.vm.assistantConversation.value).count { it.confirmed })
        }
        tap("action-confirm")
        compose.awaitOrDump("second action's own receipt") { f.vm.actionReceipt.value?.capability == "move_planned_activity" }
        val receipt = requireNotNull(f.vm.actionReceipt.value)
        assertEquals(f.original.id, receipt.entity)
        compose.repositoryFixture {
            assertEquals(f.target, f.vm.repo.activity(f.original.id)!!.at)
            assertEquals(2, f.vm.repo.conversation(f.vm.assistantConversation.value).count { it.confirmed })
            f.vm.repo.undoJournalChange(receipt.undo)
            assertEquals(f.original, f.vm.repo.activity(f.original.id))
            assertEquals(1, f.vm.repo.conversation(f.vm.assistantConversation.value).count { it.confirmed })
        }
    }

}
