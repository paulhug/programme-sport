package com.programmesport.adaptive

import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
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
        var picked = 0
        try {
            compose.setContent {
                MaterialTheme {
                    RadialMenu(listOf(QuickAction2027("Action rapide", SportIcons.Today, "test") {}), motion = true) {
                        picked++
                    }
                }
            }
            // Keep the first animation frame: the real Canvas must draw while its halo is still zero.
            val firstFrame = compose.onNodeWithTag("orb-radial").captureToImage()
            assertTrue(firstFrame.width > 0 && firstFrame.height > 0)
            assertEquals(0, picked)
            compose.mainClock.advanceTimeBy(500)
            compose.onNodeWithTag("orb-quick-test").assertExists()
            compose.onNodeWithContentDescription("Action rapide").performClick()
            compose.runOnIdle { assertEquals(1, picked) }
        } finally {
            compose.mainClock.autoAdvance = true
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, previousScale)
        }
    }
}
