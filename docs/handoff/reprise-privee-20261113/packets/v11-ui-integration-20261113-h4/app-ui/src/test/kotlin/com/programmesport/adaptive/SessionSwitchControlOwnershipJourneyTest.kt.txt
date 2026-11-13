package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SDK written only. Real host/controller/engine; request callbacks below never pretend to write a journal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class SessionSwitchControlOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val facts = OnDemandLocalFacts(storedEquipment = pack.equipment.map { it.copy(confirmed = true) })
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 45000) { has(tag) }
    private fun tap(tag: String) { await(tag); compose.onNodeWithTag(tag).performScrollTo().performClick() }
    private fun callback(tag: String) = requireNotNull(compose.onNodeWithTag(tag).performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    private fun walk() { tap("switch-tile-walk"); tap("switch-tile-WALK:ENDURANCE"); tap("switch-tile-45"); await("switch-proposal") }

    @Test fun aDisposedKeepOrDetailCannotEraseOrOpenTheNewlyMountedReviewUsingTheSameRetention() {
        val retention = SessionSwitchRetention()
        var mounted by mutableStateOf(true)
        var closes = 0
        var requests = 0
        compose.setContent { MaterialTheme { if (mounted) SessionSwitchSheetContent(pack, facts, false,
            { closes++; retention.clear(); mounted = false }, { _, _, _ -> requests++ }, retention = retention) } }
        walk()
        val shown = requireNotNull(retention.controller.displayed)
        val oldKeep = callback("switch-keep")
        val oldDetail = callback("switch-detail")
        val oldStart = callback("switch-start")
        compose.runOnIdle { mounted = false }
        compose.waitForIdle()
        compose.runOnIdle { mounted = true }
        await("switch-proposal")
        assertSame(shown, retention.controller.displayed)
        compose.runOnIdle { oldKeep(); oldDetail(); oldStart() }
        assertEquals(0, closes); assertEquals(0, requests)
        assertSame(shown, retention.controller.displayed)
        assertFalse(has("training-preview"))
        tap("switch-detail"); await("training-preview")
        tap("training-preview-close")
        tap("switch-keep")
        assertEquals(1, closes)
        assertNull(retention.controller.displayed)
    }

    @Test fun oldBackAndKeepAfterFactsChangeDoNotDropTheNewCalculationButFreshBackStillEditsItsChoices() {
        val retention = SessionSwitchRetention()
        var currentFacts by mutableStateOf(facts)
        var closes = 0
        compose.setContent { MaterialTheme { SessionSwitchSheetContent(pack, currentFacts, false,
            { closes++; retention.clear() }, { _, _, _ -> error("No Start gesture in this test") }, retention = retention) } }
        walk()
        val oldBack = callback("switch-back")
        val oldKeep = callback("switch-keep")
        val prior = requireNotNull(retention.controller.displayed)
        compose.runOnIdle { currentFacts = facts.copy(settings = facts.settings.copy(coachMaxMinutes = 60)) }
        compose.awaitOrDump("fresh source-bound calculation", 45000) {
            retention.controller.displayed != null && retention.controller.displayed !== prior && retention.capturedFactsState.value == currentFacts
        }
        val fresh = requireNotNull(retention.controller.displayed)
        compose.runOnIdle { oldBack(); oldKeep() }
        assertEquals(0, closes)
        assertSame(fresh, retention.controller.displayed)
        tap("switch-back")
        await("switch-tile-45")
        assertNull(retention.controller.displayed)
        assertEquals(0, closes)
    }

    @Test fun foregroundLeaseRetiresOldChoicesAndCloseWhileNewGesturesRemainAvailable() {
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }.also { it.registry.currentState = Lifecycle.State.RESUMED }
        val authority = JournalGestureAuthority({ 1L }, { owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) })
        val retention = SessionSwitchRetention()
        var closes = 0
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalJournalGestureAuthority provides authority) {
                SessionSwitchSheetContent(pack, facts, false, { closes++; retention.clear() },
                    { _, _, _ -> error("No Start gesture in this test") }, retention = retention)
            }
        } }
        await("switch-tile-walk")
        val oldTile = callback("switch-tile-walk")
        val oldKeep = callback("switch-keep")
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED; owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        compose.runOnIdle { oldTile(); oldKeep() }
        assertEquals(0, closes)
        assertNull(retention.choiceState.value.sport)
        tap("switch-tile-walk")
        await("switch-tile-WALK:ENDURANCE")
        tap("switch-keep")
        assertEquals(1, closes)
    }
}
