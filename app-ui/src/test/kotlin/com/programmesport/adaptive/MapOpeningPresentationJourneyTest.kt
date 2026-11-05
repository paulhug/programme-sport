package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual D52 presentation/frame timer; no MapView, SDK callback, pixels or D50 admission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp-night", fontScale = 2f,
    application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapOpeningPresentationJourneyTest {
    @get:Rule val compose = createComposeRule()

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    @Test fun onlyVisibleResumedTimeRevealsTheMessageAndTheCurrentLateReadyClearsIt() {
        val visible = mutableStateOf(true)
        val initialized = mutableStateOf(false)
        val owner = Owner()
        val notices = mutableListOf<Boolean>()
        var mounts = 0
        var disposals = 0
        var fontScale = 0f
        var focused = false
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.setContent {
            val density = LocalDensity.current
            val windowFocused = LocalWindowInfo.current.isWindowFocused
            SideEffect { fontScale = density.fontScale; focused = windowFocused }
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                    Surface {
                        MapOpeningPresentation(initialized.value,
                            Modifier.fillMaxWidth().height(380.dp).testTag("d52-viewport"), visible = visible.value,
                            onUnavailableChanged = { notices += it }) {
                            DisposableEffect(Unit) { mounts++; onDispose { disposals++ } }
                            Box(Modifier.fillMaxSize().testTag("d52-existing-map-content"))
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("d52-viewport").assertWidthIsEqualTo(360.dp).assertHeightIsEqualTo(380.dp)
        compose.runOnIdle { assertEquals(2f, fontScale, 0f); assertTrue("fixture must have a focused window", focused) }
        val headline = "La carte ne s'affiche pas."
        val detail = "Ta sortie et ton parcours ne sont pas touchés."
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText(headline).assertDoesNotExist()
        compose.runOnIdle { visible.value = false }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(20_000)
        compose.onNodeWithText(headline).assertDoesNotExist()
        compose.runOnIdle { visible.value = true }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText(headline).assertDoesNotExist()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(20_000)
        compose.onNodeWithText(headline).assertDoesNotExist()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText(headline).assertDoesNotExist()
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithText(headline).assertIsDisplayed()
        compose.onNodeWithText(detail).assertIsDisplayed()
        compose.onNodeWithText("Réessayer").assertDoesNotExist()
        compose.onNodeWithTag("map-opening-content").assertExists()
        compose.runOnIdle { assertEquals(1, mounts); assertEquals(0, disposals); assertTrue(notices.contains(true)) }
        // This represents the admitted current generation's readiness input, not a native callback claim.
        compose.runOnIdle { initialized.value = true }
        compose.mainClock.advanceTimeBy(300)
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(headline).assertDoesNotExist()
        compose.onNodeWithText(detail).assertDoesNotExist()
        compose.onNodeWithTag("d52-existing-map-content").assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, mounts); assertEquals(0, disposals); assertFalse(notices.last()) }
    }
}
