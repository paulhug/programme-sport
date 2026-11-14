package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w320dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayResponsiveRecipeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @org.junit.After fun resetFont() { RuntimeEnvironment.setFontScale(1f) }

    @Test fun whyAndHideReasoningHaveRoomAt320DpAndLargeText() {
        compose.runOnIdle { RuntimeEnvironment.setFontScale(2f) }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Today session", 20000) { compose.onAllNodesWithTag("today-open-session").fetchSemanticsNodes().isNotEmpty() }
        val why = compose.onNodeWithTag("today-why")
        val vertical = compose.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(
            androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange))
        fun revealWhy() {
            // A child of HorizontalPager has that pager as its nearest semantic scroller.
            // Exercise the actual vertical gesture instead of asking the horizontal pager
            // to scroll vertically via performScrollTo().
            // Pas courts et lents (sans élan) : un balayage long peut dépasser l'action selon la hauteur de l'en-tête.
            repeat(30) {
                if (why.isDisplayed()) return
                vertical.performTouchInput { swipeUp(startY = height * .7f, endY = height * .4f, durationMillis = 800) }
            }
            why.assertIsDisplayed()
        }
        revealWhy()
        val before = why.fetchSemanticsNode().boundsInRoot
        val density = compose.activity.resources.displayMetrics.density
        assertTrue("The secondary action must not become a narrow leftover column", before.width / density >= 160)
        why.performClick()
        compose.onNodeWithText("Masquer le raisonnement").assertExists()
        revealWhy()
        assertTrue(why.fetchSemanticsNode().boundsInRoot.width / density >= 160)
    }
}
