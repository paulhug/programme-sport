package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h740dp", application = TestSportApplication::class)
class NativeMapPointConfirmationTest {
    @get:Rule val compose = createComposeRule()
    @Test fun largeTextKeepsCancelAndExplicitCommitUsableAt360dp() {
        var open by mutableStateOf(true)
        var commits = 0
        var dark by mutableStateOf(false)
        compose.setContent { MaterialTheme(colorScheme = sportColors(dark)) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                if (open) NativeMapPointConfirmation({ open = false }) { commits++; open = false }
            }
        } }
        for (shade in listOf(false, true)) {
            compose.runOnIdle { dark = shade; open = true }
            val before = commits
            compose.onNodeWithText("Annuler").performScrollTo().assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals(before, commits); open = true }
            compose.onNodeWithText("Confirmer").performScrollTo().assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals(before + 1, commits) }
        }
    }
}
