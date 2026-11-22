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
import com.programmesport.chemin.c4.PathTimeEnvelope
import com.programmesport.chemin.c5.NightRehearsal
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** UI declarations only: callbacks cannot commit a journal fact or claim readiness. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class D37NightChecklist2027Test {
    @get:Rule val compose = createComposeRule()
    private var revision by mutableStateOf("SYNTHETIC-r1")
    private var chosen = 0
    private var invalidated = 0
    private var day = 0
    private var declaration: NightRehearsal.Checklist? = null
    private val candidate = PathSessionCandidate("SYNTHETIC-existing", "SYNTHETIC-method", "SYNTHETIC-version", setOf("a0/run"),
        Plan("SYNTHETIC-plan", "Sortie facile existante", "run", listOf(Step("main", "run", Block.MAIN, 1,
            seconds = 1200, rest = 0, instruction = "Facile", purpose = "Fixture"))), null, emptyList(), emptyList(), emptyList(),
        PathTimeEnvelope("2026-11-02", "UTC", 20, 60, 0))
    private fun show(dark: Boolean) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography) {
                Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                    D37NightChecklist2027(candidate, revision, java.time.Instant.parse("2026-11-02T20:17:00Z").toEpochMilli(),
                        { invalidated++ }, { chosen++; declaration = it.checklist }, { day++ })
                }
            }
        }
    }
    private fun journey(dark: Boolean) {
        show(dark)
        repeat(4) { compose.onNodeWithTag("d37-night-check-$it").performScrollTo().assertIsOff() }
        compose.onNodeWithTag("d37-night-choose").performScrollTo().assertIsNotEnabled()
        repeat(3) { compose.onNodeWithTag("d37-night-check-$it").performScrollTo().performClick() }
        compose.onNodeWithTag("d37-night-choose").performScrollTo().assertIsNotEnabled()
        assertEquals(0, chosen)
        compose.onNodeWithTag("d37-night-check-3").performScrollTo().performClick()
        compose.onNodeWithTag("d37-night-choose").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("d37-night-route").performScrollTo().performTextInput("SYNTHETIC-known-route")
        compose.onNodeWithTag("d37-night-date-2026-11-02").performScrollTo().performClick()
        compose.onNodeWithTag("d37-night-choose").performScrollTo().assertIsEnabled()
        assertEquals(0, chosen)
        compose.onNodeWithTag("d37-night-fatigue-strong").performScrollTo().performClick()
        compose.onNodeWithTag("d37-night-choose").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("d37-night-fatigue-not_strong").performScrollTo().performClick()
        compose.onNodeWithTag("d37-night-choose").performScrollTo().performClick()
        assertEquals(1, chosen); assertTrue(declaration!!.complete)
        compose.runOnIdle { revision = "SYNTHETIC-r2" }
        repeat(4) { compose.onNodeWithTag("d37-night-check-$it").performScrollTo().assertIsOff() }
        compose.onNodeWithTag("d37-night-choose").performScrollTo().assertIsNotEnabled()
        assertEquals(1, chosen)
        compose.onNodeWithText(D37PracticeTexts.NIGHT_INCOMPLETE).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Tu es prêt pour la nuit").assertCountEquals(0)
        compose.onNodeWithTag("d37-night-day").performScrollTo().performClick()
        assertEquals(1, day); assertTrue(invalidated >= 7)
    }
    @Test fun voluntaryChecklistRequiresAllFourPointsAndFreshContextAt200PercentLight() = journey(false)
    @Test fun voluntaryChecklistRequiresAllFourPointsAndFreshContextAt200PercentDark() = journey(true)
}
