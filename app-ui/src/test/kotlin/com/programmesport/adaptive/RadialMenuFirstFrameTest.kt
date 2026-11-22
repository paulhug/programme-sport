package com.programmesport.adaptive

import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class RadialMenuFirstFrameTest {
    @get:Rule val compose = createComposeRule()

    @Test fun openingTheOrbAtZeroHaloRadiusDrawsAndKeepsItsQuickActionReachable() {
        val resolver = ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver
        val previousScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        compose.mainClock.autoAdvance = false
        val picked = mutableListOf<String>()
        var dark by mutableStateOf(false)
        var fontScale by mutableStateOf(1f)
        val actions = listOf(
            QuickAction2027("Séance du jour", SportIcons.Resume, "session") {},
            QuickAction2027("Activité libre", SportIcons.Edit, "activity") {},
            QuickAction2027("Douleur", SportIcons.Protection, "pain") {},
            QuickAction2027("Ma semaine", SportIcons.Today, "week-review") {},
            QuickAction2027("Ambition", SportIcons.Edit, "ambition") {},
            QuickAction2027("Assistant", SportIcons.Assistant, "assistant") {},
        )
        try {
            compose.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography) {
                        key(dark, fontScale) { RadialMenu(actions, motion = true) {
                            println("ORB_PICK tag=${it.tag} clock=${compose.mainClock.currentTime} uptime=${android.os.SystemClock.uptimeMillis()}")
                            picked += it.tag
                        } }
                    }
                }
            }
            // Keep the first animation frame: the real Canvas must draw while its halo is still zero.
            val firstFrame = compose.onNodeWithTag("orb-radial").captureToImage()
            assertTrue(firstFrame.width > 0 && firstFrame.height > 0)
            assertTrue(picked.isEmpty())
            // Only the zero-radius frame needs a frozen clock. Later profiles must finish
            // recomposition, layout and pointer-input attachment before receiving real touches.
            compose.mainClock.autoAdvance = true
            for (theme in listOf(false, true)) for (scale in listOf(1f, 2f)) {
                compose.runOnIdle { dark = theme; fontScale = scale }
                compose.waitForIdle()
                val menu = compose.onNodeWithTag("orb-radial").fetchSemanticsNode().boundsInRoot
                val bounds = actions.map { action ->
                    val label = compose.onNodeWithText(action.labelFr, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
                    val layouts = mutableListOf<TextLayoutResult>()
                    label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    assertTrue("Missing text layout for ${action.tag}", layouts.isNotEmpty())
                    layouts.forEach { layout ->
                        assertEquals("Actual font scale for ${action.tag}, dark=$theme", scale, layout.layoutInput.density.fontScale, 0f)
                    }
                    assertFalse("Truncated ${action.labelFr}, dark=$theme scale=$scale", layouts.any { it.hasVisualOverflow })
                    val rect = compose.onNodeWithTag("orb-quick-${action.tag}").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    assertTrue("Action outside menu: ${action.tag}, dark=$theme scale=$scale",
                        rect.left >= menu.left && rect.right <= menu.right && rect.top >= menu.top && rect.bottom <= menu.bottom)
                    action.tag to rect
                }
                bounds.forEachIndexed { index, (tag, rect) ->
                    bounds.drop(index + 1).forEach { (otherTag, other) ->
                        assertFalse("Overlapping $tag / $otherTag, dark=$theme scale=$scale", rect.overlaps(other))
                    }
                }
                actions.forEach { action ->
                    val before = picked.toList()
                    val target = compose.onNodeWithContentDescription(action.labelFr).assertHasClickAction()
                    val node = target.fetchSemanticsNode()
                    val context = "tag=${action.tag}, dark=$theme scale=$scale, menu=$menu, " +
                        "root=${node.boundsInRoot}, window=${node.boundsInWindow}"
                    println("ORB_TOUCH $context clock=${compose.mainClock.currentTime} uptime=${android.os.SystemClock.uptimeMillis()}")
                    target.performTouchInput { click(center) }
                    println("ORB_TOUCH_END tag=${action.tag} clock=${compose.mainClock.currentTime} uptime=${android.os.SystemClock.uptimeMillis()}")
                    compose.runOnIdle {
                        assertEquals("Touch did not dispatch: $context", before + action.tag, picked)
                    }
                }
            }
        } finally {
            compose.mainClock.autoAdvance = true
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
        }
    }
}
