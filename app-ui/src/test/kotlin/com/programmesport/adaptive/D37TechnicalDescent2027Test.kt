package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.chemin.c5.TechnicalDescent
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class D37TechnicalDescent2027Test {
    @get:Rule val compose = createComposeRule()
    private var revision by mutableStateOf("SYNTHETIC-r1")
    private var chosen: D37TechnicalDescentInput? = null
    private var calls = 0
    private var invalidations = 0
    private val candidate = PathSessionCandidate("SYNTHETIC-existing", "SYNTHETIC-method", "1", emptySet(),
        Plan("SYNTHETIC-easy", "Sortie facile existante", "run", listOf(Step("existing-main", "run", Block.MAIN, 1,
            seconds = 1200, rest = 0, instruction = "Facile", purpose = "Synthetic"))), null, emptyList(), emptyList(), emptyList())
    private fun journey(dark: Boolean) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography) {
                    Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        D37TechnicalDescent2027(candidate, revision, { invalidations++ }, { calls++; chosen = it }, {})
                    }
                }
            }
        }
        fun click(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
        fun disabled() = compose.onNodeWithTag("d37-descent-choose").performScrollTo().assertIsNotEnabled()
        disabled()
        click("d37-descent-segment-0")
        compose.onNodeWithTag("d37-descent-route").performScrollTo().performTextInput("SYNTHETIC-trail")
        listOf("existing", "marked", "dry").forEach { click("d37-descent-check-$it") }
        click("d37-descent-stage-dry_rolling")
        click("d37-descent-check-stage")
        disabled() // Unknown poles are not silently interpreted as no poles.
        click("d37-descent-poles-false")
        compose.onNodeWithTag("d37-descent-choose").performScrollTo().assertIsEnabled()
        assertEquals(0, calls)
        click("d37-descent-stage-roots_and_stones")
        disabled() // A new stage needs a new explicit confirmation.
        click("d37-descent-check-stage")
        click("d37-descent-choose")
        assertEquals(1, calls)
        assertEquals(TechnicalDescent.TerrainStage.ROOTS_AND_STONES, chosen!!.stage)
        assertEquals("existing-main", chosen!!.segmentStepId)
        assertFalse(chosen!!.poles)
        compose.runOnIdle { revision = "SYNTHETIC-r2" }
        disabled()
        listOf("existing", "marked", "dry", "stage").forEach {
            compose.onNodeWithTag("d37-descent-check-$it").performScrollTo().assertIsOff()
        }
        assertEquals(1, calls)
        assertTrue(invalidations >= 10)
    }
    @Test fun explicitTerrainAndPolesNeverDefaultOrAdvanceAt200PercentLight() = journey(false)
    @Test fun explicitTerrainAndPolesNeverDefaultOrAdvanceAt200PercentDark() = journey(true)
}
