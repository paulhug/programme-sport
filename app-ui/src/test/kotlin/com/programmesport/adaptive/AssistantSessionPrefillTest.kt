package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1200dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantSessionPrefillTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aCompleteConversationOpensItsProposalAndDurationChangeInvalidatesIt() {
        val now = 1_800_000_000_000L
        var accepted: SessionChangeView? = null
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(ContentPack.load(), OnDemandLocalFacts(), false,
                    onClose = {}, onStart = { session, view, done ->
                        assertTrue(session.actual.isEmpty())
                        accepted = view
                        done(true, null)
                    }, now = { now },
                    initialState = OnDemandConversationState(SessionKind.STRENGTH, 45, false, startedAt = now))
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("session-change-preview").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("session-change-minutes").assertTextContains("45")
        compose.onNodeWithTag("session-change-shortcut-20").performScrollTo().performClick()
        compose.onNodeWithTag("session-change-preview").assertDoesNotExist()
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("session-change-start").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("session-change-start").performScrollTo().performClick()
        assertEquals(20, accepted!!.consultation.proposal.request.minutes)
        assertTrue(accepted!!.consultation.proposal.request.bodyweightOnly)
    }
}
