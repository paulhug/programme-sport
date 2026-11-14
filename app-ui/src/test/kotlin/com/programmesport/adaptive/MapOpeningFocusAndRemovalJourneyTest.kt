package com.programmesport.adaptive

import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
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
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowViewRootImpl
import org.robolectric.util.ReflectionHelpers

/** Real Compose window-focus propagation and component cancellation; no native-map readiness claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp-night", fontScale = 2f,
    application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapOpeningFocusAndRemovalJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val headline = "La carte ne s'affiche pas."

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private inner class Scene {
        val owner = Owner()
        val present = mutableStateOf(true)
        val notices = mutableListOf<Boolean>()
        var mounts = 0
        var disposals = 0
        var appliedPresent: Boolean? = null
        var appliedFocused: Boolean? = null
        lateinit var actualComposeView: View

        fun mount() {
            compose.mainClock.autoAdvance = false
            compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
            compose.setContent {
                val view = LocalView.current
                val focused = LocalWindowInfo.current.isWindowFocused
                val renderedPresent = present.value
                SideEffect {
                    actualComposeView = view
                    appliedPresent = renderedPresent
                    appliedFocused = focused
                }
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                        Surface(Modifier.fillMaxWidth().height(380.dp).testTag("d52-owner")) {
                            if (renderedPresent) MapOpeningPresentation(false, Modifier.fillMaxSize(),
                                onUnavailableChanged = { notices += it }) {
                                DisposableEffect(Unit) { mounts++; onDispose { disposals++ } }
                                Box(Modifier.fillMaxSize().testTag("d52-retained-content"))
                            }
                        }
                    }
                }
            }
            // Same applied-input protocol as the acquired default-null path; no second timer observer.
            repeat(2) {
                compose.runOnUiThread { Snapshot.sendApplyNotifications() }
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
            }
            assertApplied(present = true, focused = true)
            compose.onNodeWithTag("d52-owner").assertWidthIsEqualTo(360.dp).assertHeightIsEqualTo(380.dp)
        }

        fun change(expectedPresent: Boolean, expectedFocused: Boolean, action: () -> Unit) {
            compose.runOnUiThread {
                action()
                Snapshot.sendApplyNotifications()
            }
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            assertApplied(expectedPresent, expectedFocused)
        }

        fun assertApplied(present: Boolean, focused: Boolean) = compose.runOnIdle {
            assertEquals(present, appliedPresent)
            // This comes from the real LocalWindowInfo, never a provided/fake WindowInfo.
            assertEquals(focused, appliedFocused)
            assertEquals(Lifecycle.State.RESUMED, owner.lifecycle.currentState)
        }

        /** Compose 1.12 observes the window's ViewTreeObserver, not child onWindowFocusChanged. */
        fun dispatchRootFocus(focused: Boolean) {
            val root = ReflectionHelpers.callInstanceMethod<Any>(actualComposeView, "getViewRootImpl")
            checkNotNull(root) { "Attached Compose view must have a real ViewRootImpl" }
            Shadow.extract<ShadowViewRootImpl>(root).callWindowFocusChanged(focused)
            // ViewRoot posts its focus message on Main; drain pending messages, never advance its clock.
            ShadowLooper.idleMainLooper()
            assertEquals("Real attached window focus must change before composition", focused, actualComposeView.hasWindowFocus())
        }

        fun hasView() = ::actualComposeView.isInitialized

        fun close() = compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.DESTROYED }
    }

    @Test fun actualWindowFocusLossExcludesHiddenTimeAndResumeUsesOnlyVisibleTime() {
        val scene = Scene()
        try {
            scene.mount()
            compose.mainClock.advanceTimeBy(2_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            // Use the real root focus event, which dispatches the global ViewTreeObserver callback.
            scene.change(true, false) { scene.dispatchRootFocus(false) }
            compose.mainClock.advanceTimeBy(20_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            compose.runOnIdle { assertFalse(scene.notices.contains(true)); assertEquals(1, scene.mounts); assertEquals(0, scene.disposals) }
            scene.change(true, true) { scene.dispatchRootFocus(true) }
            compose.mainClock.advanceTimeBy(2_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            compose.mainClock.advanceTimeBy(1_200)
            compose.waitForIdle()
            compose.onNodeWithText(headline).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Ta sortie et ton parcours ne sont pas touchés.").performScrollTo().assertIsDisplayed()
            compose.runOnIdle { assertEquals(listOf(false, true), scene.notices); assertEquals(1, scene.mounts); assertEquals(0, scene.disposals) }
        } finally {
            // Restore only the test host's focus before cleanup, no device/screen control.
            try {
                if (scene.hasView()) compose.runOnUiThread { scene.dispatchRootFocus(true) }
            } finally { scene.close() }
        }
    }

    @Test fun removingTheActualComponentCancelsItsTimerAndReinsertionStartsAFreshCounter() {
        val scene = Scene()
        try {
            scene.mount()
            compose.mainClock.advanceTimeBy(2_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            scene.change(false, true) { scene.present.value = false }
            var noticeCountAfterRemoval = -1
            compose.runOnIdle {
                assertEquals(1, scene.mounts); assertEquals(1, scene.disposals)
                noticeCountAfterRemoval = scene.notices.size
                assertFalse(scene.notices.contains(true))
            }
            compose.mainClock.advanceTimeBy(20_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            compose.onNodeWithTag("map-opening-content").assertDoesNotExist()
            compose.runOnIdle { assertEquals(noticeCountAfterRemoval, scene.notices.size); assertEquals(1, scene.disposals) }
            scene.change(true, true) { scene.present.value = true }
            compose.runOnIdle { assertEquals(2, scene.mounts); assertEquals(1, scene.disposals) }
            // Old two seconds must not survive a genuine removal/reinsertion.
            compose.mainClock.advanceTimeBy(4_000)
            compose.onNodeWithText(headline).assertDoesNotExist()
            compose.mainClock.advanceTimeBy(1_200)
            compose.waitForIdle()
            compose.onNodeWithText(headline).performScrollTo().assertIsDisplayed()
            compose.runOnIdle { assertEquals(listOf(false, false, true), scene.notices); assertEquals(2, scene.mounts); assertEquals(1, scene.disposals) }
            scene.change(false, true) { scene.present.value = false }
            compose.runOnIdle { assertEquals(2, scene.mounts); assertEquals(2, scene.disposals) }
        } finally { scene.close() }
    }
}
