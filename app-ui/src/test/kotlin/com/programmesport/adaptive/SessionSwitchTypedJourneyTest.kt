package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Vrai hôte, vrai contrôleur et moteurs. Le callback de commit est observé, pas simulé comme journal écrit. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class SessionSwitchTypedJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val facts = OnDemandLocalFacts(storedEquipment = pack.equipment.map { it.copy(confirmed = true) })
    private fun awaitTag(tag: String) = compose.awaitOrDump(tag, 45_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    @Test fun swimConfirmationIsExplicitAndConsultationWritesNothing() {
        var commits = 0
        compose.setContent { MaterialTheme { SessionSwitchSheetContent(pack, facts, false, {}, { _, _, _ -> commits++ }) } }
        awaitTag("switch-tile-swim")
        compose.onNodeWithTag("switch-tile-swim").performScrollTo().performClick()
        awaitTag("switch-confirm-box")
        compose.onNodeWithTag("switch-confirm-box").assertIsOff()
        compose.onNodeWithTag("switch-continue").performScrollTo().assertIsNotEnabled()
        assertEquals(0, commits)
        compose.onNodeWithTag("switch-confirm-box").performScrollTo().performClick()
        compose.onNodeWithTag("switch-continue").performScrollTo().performClick()
        awaitTag("switch-tile-45")
        compose.onNodeWithTag("switch-tile-45").performScrollTo().performClick()
        awaitTag("switch-proposal")
        assertEquals(0, commits)
    }
    @Test fun walkingProposalAndFullPreviewShareTheRealPlanAndStartOnlyOnExplicitGesture() {
        var commits = 0
        var started: Session? = null
        val retention=SessionSwitchRetention()
        var mounted by mutableStateOf(true)
        compose.setContent { MaterialTheme { if (mounted) SessionSwitchSheetContent(pack, facts, false, {}, { s, view, done ->
            assertNull(SessionChange.startRefusal(pack, facts, view, s, false))
            started = s; commits++; done(true, null)
        }, retention=retention) } }
        awaitTag("switch-tile-walk")
        compose.onNodeWithTag("switch-tile-walk").performScrollTo().performClick()
        compose.onNodeWithTag("switch-tile-WALK:ENDURANCE").performScrollTo().performClick()
        compose.onNodeWithTag("switch-tile-45").performScrollTo().performClick()
        awaitTag("switch-proposal")
        assertEquals(0, commits)
        val reviewed=retention.controller.displayed!!
        assertNull(reviewed.consultation.started)
        compose.runOnIdle {mounted=false}
        compose.waitForIdle()
        compose.runOnIdle {mounted=true}
        awaitTag("switch-proposal")
        assertSame(reviewed,retention.controller.displayed)
        assertEquals(0,commits)
        compose.onNodeWithTag("switch-detail").performScrollTo().performClick()
        awaitTag("training-preview")
        assertEquals(0, commits)
        compose.onNodeWithTag("training-start").performClick()
        compose.waitForIdle()
        assertEquals(1, commits)
        assertTrue(started!!.actual.isEmpty())
        assertTrue(started!!.done.isEmpty())
        assertNull(started!!.finished)
    }

    @Test fun sameFactsAfterDataReplacementRequireFreshProposalAndRejectPreviousPreviewCallback() {
        var commits = 0
        var epoch by mutableStateOf(1L)
        val retention = SessionSwitchRetention()
        compose.setContent { MaterialTheme {
            SessionSwitchSheetContent(pack, facts, false, {}, { s, view, done ->
                assertNull(SessionChange.startRefusal(pack, facts, view, s, false))
                assertTrue(s.actual.isEmpty())
                commits++
                done(true, null)
            }, retention = retention, sourceEpoch = epoch)
        } }
        awaitTag("switch-tile-walk")
        compose.onNodeWithTag("switch-tile-walk").performScrollTo().performClick()
        compose.onNodeWithTag("switch-tile-WALK:ENDURANCE").performScrollTo().performClick()
        compose.onNodeWithTag("switch-tile-45").performScrollTo().performClick()
        awaitTag("switch-proposal")
        val first = requireNotNull(retention.controller.displayed)
        compose.onNodeWithTag("switch-detail").performScrollTo().performClick()
        awaitTag("training-preview")
        val oldClick = requireNotNull(compose.onNodeWithTag("training-start").fetchSemanticsNode()
            .config[SemanticsActions.OnClick].action)
        compose.runOnIdle { epoch = 2 }
        compose.awaitOrDump("proposition recalculée après remplacement des données", 45_000) {
            retention.controller.displayed != null && retention.controller.displayed !== first && retention.capturedEpoch == 2L
        }
        compose.runOnIdle { oldClick() }
        assertEquals(0, commits)
        compose.onNodeWithTag("switch-detail").performScrollTo().performClick()
        awaitTag("training-preview")
        compose.onNodeWithTag("training-start").performClick()
        compose.waitForIdle()
        assertEquals(1, commits)
    }
}
