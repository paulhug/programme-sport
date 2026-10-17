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
    @Test fun assistantFocusAndExplicitDumbbellsReachTheRealStartWithoutWritingTheProfile() {
        val now = 1_800_000_000_000L
        var accepted: SessionChangeView? = null
        val facts = OnDemandLocalFacts()
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(ContentPack.load(), facts, true,
                    onClose = {}, onStart = {session,view,done ->
                        assertTrue(session.actual.isEmpty())
                        assertNull(SessionChange.startRefusal(ContentPack.load(),facts,view,session,false))
                        accepted=view;done(true,null)
                    }, now={now},
                    initialState=OnDemandConversationState(kind=SessionKind.STRENGTH,minutes=23,startedAt=now,
                        focus=SessionFocus.UPPER_BODY,sessionEquipment=setOf("dumbbells")))
            }
        }
        compose.waitUntil(10_000) {compose.onAllNodesWithTag("session-change-start").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("session-equipment-dumbbells").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("session-change-focus-UPPER_BODY").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("session-change-start").performScrollTo().performClick()
        val request=accepted!!.consultation.proposal.request
        assertEquals(23,request.minutes)
        assertEquals(SessionFocus.UPPER_BODY,request.focus)
        assertEquals(setOf("dumbbells"),request.sessionEquipment)
        assertFalse(request.bodyweightOnly)
        assertTrue(accepted!!.consultation.proposal.plan!!.plan.steps.any {it.load.equipment=="dumbbells"})
        assertTrue(facts.storedEquipment.isEmpty())
    }
}
