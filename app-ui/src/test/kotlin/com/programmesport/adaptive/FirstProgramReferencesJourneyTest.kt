package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.experience.ambition.SessionScene
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 2f, application = TestSportApplication::class)
class FirstProgramReferencesJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val plan = Plan("synthetic-calibration", "SYNTHETIC repères développé couché", "strength", emptyList(), calibration = true)
    private val candidate = PathSessionCandidate("synthetic-candidate", "synthetic-method", "1", emptySet(), plan, null, emptyList(), emptyList(), emptyList())
    private val session = SessionScene(candidate, plan.name, emptyList(), "Séance proposée, sans date confirmée")
    private val reading = FirstProgramReferenceRead(listOf("Développé couché"), listOf(session))
    @Test fun previewTimeChoiceAndGlobalWeekAreSeparateExplicitGestures() {
        var previewed: PathSessionCandidate? = null
        var placed: PathSessionCandidate? = null
        var weekReads = 0
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FirstProgramReferences2027(reading, true, { previewed = it }, { placed = it }, {}, {}, { weekReads++ })
            }
        } }
        compose.onNodeWithTag("first-program-unknown").assertTextEquals("Niveau encore inconnu : Développé couché")
        compose.onNodeWithTag("first-program-measure").performScrollTo().assertIsDisplayed().performClick()
        assertSame(candidate, previewed)
        assertNull(placed)
        assertEquals(0, weekReads)
        compose.onNodeWithTag("first-program-place-0").performScrollTo().assertIsDisplayed().performClick()
        assertSame(candidate, placed)
        compose.onNodeWithTag("first-program-week").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, weekReads)
    }
    @Test fun staleProgramCannotOpenAnOldMeasurementOrPlacement() {
        var refreshes = 0
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FirstProgramReferences2027(reading, false, { error("stale candidate") }, { error("stale placement") }, { refreshes++ }, {})
            }
        } }
        compose.onNodeWithTag("first-program-measure").assertDoesNotExist()
        compose.onNodeWithTag("first-program-place-0").assertDoesNotExist()
        compose.onNodeWithTag("first-program-refresh").performScrollTo().performClick()
        assertEquals(1, refreshes)
    }
    @Test fun absentExactCandidateKeepsTheLevelUnknownAndOffersConditionsInsteadOfAnUnrelatedSession() {
        var conditions = 0
        compose.setContent { MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FirstProgramReferences2027(reading.copy(measurementSessions = emptyList()), true,
                    { error("no candidate") }, null, {}, { conditions++ }, null)
            }
        } }
        compose.onNodeWithTag("first-program-measure").assertDoesNotExist()
        compose.onNodeWithTag("first-program-unknown").assertTextEquals("Niveau encore inconnu : Développé couché")
        compose.onNodeWithTag("first-program-conditions").performScrollTo().performClick()
        assertEquals(1, conditions)
    }
}
