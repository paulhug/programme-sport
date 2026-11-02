package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.experience.health.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Counter-proof for campaign line 14, synthetic prose only; no provider or health archive. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class NarrationConsentReceptionTest {
    @get:Rule val compose = createComposeRule()
    @Test fun withdrawingTheNarratorConsentHidesAnAlreadyDisplayedHealthNarrative() {
        var allowed by mutableStateOf(true)
        val scene = HealthBriefScene(BriefMoment.MORNING, "Synthétique", "fixture", listOf(BriefLine("Fait synthétique", null)), null, "fixture", "fixture")
        val narrator: suspend (com.programmesport.FactNarrator.Scene, List<String>, String) -> String? = { _, _, _ -> "Lecture synthétique autorisée" }
        compose.setContent { MaterialTheme {
            CompositionLocalProvider(LocalNarrate provides if (allowed) narrator else null) { HealthBrief2027(scene) {} }
        } }
        compose.onNodeWithTag("health-brief-narrated").assertExists()
        compose.runOnIdle { allowed = false }
        compose.onNodeWithTag("health-brief-narrated").assertDoesNotExist()
    }
}
