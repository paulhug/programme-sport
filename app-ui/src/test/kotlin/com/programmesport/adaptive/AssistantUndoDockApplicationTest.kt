package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real Main/P4 receipt, pointer injection and canonical undo; no model callback substitute. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AssistantUndoDockApplicationTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    private fun click(tag: String) {
        val node = compose.onNodeWithTag(tag)
        if (compose.onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty())
            node.performScrollTo()
        node.performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
    }

    private fun journey(compact: Boolean = false) {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        vm.cloudPreferences.enabled = false
        vm.cloudPreferences.forced = "ENGINE"
        compose.awaitOrDump("Main initialized", 20_000) { vm.state.value.loaded }
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC")), System.currentTimeMillis())
        }
        compose.openProductDestination("programs")
        click("ambition-new")
        // Les déclarations de sources vivent dans l'atelier détaillé, derrière la création compacte.
        if (compose.onAllNodesWithTag("ambition-declarations-toggle").fetchSemanticsNodes().isEmpty())
            click("ambition-creation-advanced")
        click("ambition-declarations-toggle")
        click("ambition-declaration-new")
        compose.onNodeWithTag("ambition-declaration-label").performScrollTo().performTextReplacement("SYNTHETIC · reçu local")
        click("ambition-declaration-kind-personal_multisport_brick")
        click("ambition-declaration-sequence-bike→run")
        click("ambition-declaration-prepare")
        compose.awaitOrDump("real P4 prepared", 20_000) { vm.ambitionDeclarations.action.value?.phase == ActionPhase.PREPARED }
        click("action-confirm")
        compose.awaitOrDump("real canonical receipt", 20_000) {
            vm.ambitionDeclarations.records.value.size == 1 && vm.journalUndo.value != null
        }
        val sourceId = vm.ambitionDeclarations.records.value.single().id
        click("ambition-close")
        compose.openProductDestination("assistant")
        compose.awaitOrDump("composer and actual undo visible together", 20_000) {
            compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Annuler", substring = false).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue("Canonical eight-second window is still live", vm.journalUndoSecondsLeft.value in 1..8)
        if (compact) {
            compose.runOnIdle {
                RuntimeEnvironment.setQualifiers("fr-rFR-w740dp-h360dp-land")
                RuntimeEnvironment.setFontScale(2f)
            }
            compose.activityRule.scenario.recreate()
            assertSame(vm, ViewModelProvider(compose.activity)[AppModel::class.java])
            assertEquals(360, compose.activity.resources.configuration.screenHeightDp)
            assertEquals(2f, compose.activity.resources.configuration.fontScale, 0f)
            compose.awaitOrDump("same live receipt after rotating the real Assistant", 20_000) {
                compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithText("Annuler", substring = false).fetchSemanticsNodes().isNotEmpty()
            }
        }
        val input = compose.onNodeWithTag("assistant-input").performScrollTo().assertIsDisplayed()
        input.performTextReplacement("Bonjour")
        val send = compose.onNodeWithTag("assistant-send").assertIsEnabled().assertIsDisplayed()
        val undo = compose.onNodeWithText("Annuler", substring = false).performScrollTo().assertIsDisplayed()
        val sendBounds = send.fetchSemanticsNode().boundsInRoot
        val undoBounds = undo.fetchSemanticsNode().boundsInRoot
        val inputBounds = input.fetchSemanticsNode().boundsInRoot
        val density = compose.activity.resources.displayMetrics.density
        val viewport = compose.onAllNodes(isRoot()).fetchSemanticsNodes().map { it.boundsInRoot }
            .maxBy { it.width * it.height }
        if (compact) {
            assertTrue("Actual landscape viewport: " + viewport, viewport.width / density in 730f..750f)
            assertTrue("Actual short viewport: " + viewport, viewport.height / density in 300f..361f)
        }
        assertTrue("The input keeps a touchable visible height: " + inputBounds, inputBounds.height / density >= 48f)
        assertTrue("Send keeps its touch target: " + sendBounds, sendBounds.height / density >= 48f)
        println("ASSISTANT_UNDO_DOCK compact=" + compact + " viewport=" + viewport + " input=" + inputBounds +
            " send=" + sendBounds + " undo=" + undoBounds + " seconds=" + vm.journalUndoSecondsLeft.value)
        assertFalse("Undo must not intercept Send: " + sendBounds + " / " + undoBounds, sendBounds.overlaps(undoBounds))
        assertFalse("Undo must not cover input", inputBounds.overlaps(undoBounds))
        assertTrue("CW062: the receipt stays above the input", undoBounds.bottom <= inputBounds.top)
        send.performTouchInput { click(center) }
        compose.awaitOrDump("real send consumed its draft", 20_000) {
            compose.onNodeWithTag("assistant-input").fetchSemanticsNode().config[SemanticsProperties.EditableText].text.isEmpty()
        }
        compose.awaitOrDump("offline sender reached a real terminal", 20_000) {
            vm.assistantPending.value == null && (vm.assistantFailed.value != null ||
                compose.repositoryFixture { vm.repo.conversationTurnCount(vm.assistantConversation.value) } > 0)
        }
        assertTrue("Send did not suppress the canonical undo", vm.journalUndoSecondsLeft.value in 1..8)
        compose.onNodeWithText("Annuler", substring = false).performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
        compose.awaitOrDump("real pointer undo removed the canonical source", 20_000) {
            vm.journalUndo.value == null && compose.repositoryFixture {
                vm.repo.currentKinds(setOf(AmbitionDeclarationDrafts.SOURCE_KIND)).none { it.entity == sourceId }
            }
        }
        assertTrue(vm.state.value.goals.isEmpty())
        assertTrue(compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "session", "test", "observation")) }.isEmpty())
    }

    @Test fun aRealReceiptLeavesSendAndUndoClickableInPortrait() = journey()

    @Test
    fun aRealReceiptLeavesSendAndUndoClickableInShortLandscapeAtTwoHundredPercent() = journey(compact = true)
}
