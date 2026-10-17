package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.programmesport.ContentPack
import com.programmesport.OnDemandLocalFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w400dp-h900dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionChangeSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aFreeDurationIsProposedAndLeavingDoesNotStart() {
        val pack = ContentPack.load()
        var started = 0
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = OnDemandLocalFacts(),
                    bodyweightOnly = false,
                    onClose = {},
                    onStart = { _, _, done -> started++; done(true, null) },
                    now = { 1_800_000_000_000L },
                )
            }
        }
        compose.onNodeWithTag("session-change-sport-swim").assertIsEnabled()
        compose.onNodeWithTag("session-change-sport-other").assertIsNotEnabled()
        compose.onNodeWithTag("session-change-disabled-other")
            .assertTextContains("ne propose pas cette discipline", substring = true)
        compose.onNodeWithTag("session-change-sport-run").performClick()
        compose.onNodeWithTag("session-change-minutes").performTextReplacement("75")
        compose.onNodeWithTag("session-change-consult").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-estimated")).fetchSemanticsNodes().isNotEmpty()
        }
        val shown = compose.onNodeWithTag("session-change-estimated").fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
        val minutes = shown.removeSuffix(" min").trim().toInt()
        assertTrue("durée affichée $shown", minutes <= 75)
        compose.onNodeWithTag("session-change-notices").assertTextContains(minutes.toString(), substring = true)
        if (minutes != 75) {
            compose.onNodeWithTag("session-change-notices").assertTextContains("75", substring = true)
        }
        compose.onNodeWithTag("session-change-keep").performClick()
        assertEquals(0, started)
    }

    @Test fun anUnrealisticDurationShowsTheRefusalAndNoStart() {
        val pack = ContentPack.load()
        var started = false
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = OnDemandLocalFacts(),
                    bodyweightOnly = false,
                    onClose = {},
                    onStart = { _, _, done -> started = true; done(false, null) },
                    now = { 1_800_000_000_000L },
                )
            }
        }
        compose.onNodeWithTag("session-change-sport-strength").performClick()
        compose.onNodeWithTag("session-change-kind-STRENGTH").performClick()
        compose.onNodeWithTag("session-change-shortcut-45").performClick()
        compose.onNodeWithTag("session-change-minutes").performTextReplacement("5")
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-blockers")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("session-change-blockers").assertTextContains("10", substring = true)
        assertFalse(started)
        assertEquals(0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-start")).fetchSemanticsNodes().size)
    }
}
