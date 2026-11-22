package com.programmesport.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Run 38407967314 lost `choice-Vue du Coach` on the first SDK 36 case only.
 * `performClick` on Android is a touch at the last measured center. A bar drawn
 * over that center receives the touch. The row's accessibility action does not
 * consult that center, so the Coach navigation can still be proven.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachNavigationSyncTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aCoveringBarReceivesTheCoordinateClickWhileTheAccessibilityActionOpensTheRow() {
        var opened by mutableIntStateOf(0)
        var covered by mutableIntStateOf(0)
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                Text(
                    "Objectifs et trajectoire",
                    Modifier.align(Alignment.Center).clickable { opened++ }.padding(24.dp),
                )
                Box(Modifier.fillMaxSize().clickable { covered++ })
            }
        }
        compose.onNodeWithText("Objectifs et trajectoire").performScrollTo().assertIsDisplayed()
        val coordinate = runCatching { compose.onNodeWithText("Objectifs et trajectoire").performClick() }
        compose.waitForIdle()
        assertTrue(
            "le toucher est injecté : ${coordinate.exceptionOrNull()?.message}",
            coordinate.isSuccess,
        )
        assertEquals("le toucher atteint la barre qui occupe le centre de la ligne", 1, covered)
        assertEquals("la ligne couverte ne reçoit pas ce toucher", 0, opened)
        compose.onNodeWithText("Objectifs et trajectoire").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(1, opened)
        assertEquals(1, covered)
    }
}
