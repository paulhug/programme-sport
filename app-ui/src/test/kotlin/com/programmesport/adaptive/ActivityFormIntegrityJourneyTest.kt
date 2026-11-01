package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class ActivityFormIntegrityJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val source = Source(Origin.MEASURED, "SYNTHETIC GPS", "outdoor:fixture", 1_760_000_000_123)
    private val old = Activity("fixture", "run", 1_760_000_000_123, "Europe/Paris", duration = 3601, distanceM = 8432.7,
        activeDuration = 2101, effortContinuity = EffortContinuity.PAUSES_DECLARED, sources = listOf(source),
        fieldSources = mapOf("duration" to source, "distanceM" to source, "activeDuration" to source))

    @Test fun unchangedOutdoorFormDisablesSaveAndDoesNotCallTheWriter() {
        var writes = 0
        compose.activity.setContent { MaterialTheme { ActivityForm(old, listOf(old), {}, traceAvailable = false) { writes++ } } }
        compose.onNodeWithTag("action-Enregistrer").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Aucune modification").assertExists()
        compose.runOnIdle { assertEquals(0, writes) }
    }

    @Test fun noteOnlyEditKeepsSourcePrecisionActiveDurationContinuityAndProvenance() {
        var saved: Activity? = null
        compose.activity.setContent { MaterialTheme { ActivityForm(old, listOf(old), {}, traceAvailable = false) { saved = it } } }
        compose.onNodeWithText("Note · facultatif").performScrollTo().performTextInput("SYNTHETIC")
        compose.onNodeWithText("Enregistrer", useUnmergedTree = true).performScrollTo().performClick()
        compose.runOnIdle {
            val result = requireNotNull(saved)
            assertEquals(old.activeDuration, result.activeDuration)
            assertEquals(old.effortContinuity, result.effortContinuity)
            assertEquals(old.duration, result.duration)
            assertEquals(old.distanceM, result.distanceM)
            assertEquals(old.at, result.at)
            assertEquals(old.zone, result.zone)
            assertEquals(old.fieldSources, result.fieldSources.filterKeys { it != "notes" })
            assertEquals(Origin.MANUAL, result.fieldSources["notes"]?.origin)
            assertEquals(old.sources, result.sources.dropLast(1))
            assertTrue(result.corrected)
        }
    }

    @Test fun editingFromAContextWithoutACalendarPreservesTheExistingAssociation() {
        val linked = old.copy(course = ActivityCourseRef("existing-course", 0))
        var saved: Activity? = null
        compose.activity.setContent { MaterialTheme { ActivityForm(linked, listOf(linked), {}, traceAvailable = false) { saved = it } } }
        compose.onNodeWithText("Note · facultatif").performScrollTo().performTextInput("SYNTHETIC retained")
        compose.onNodeWithText("Enregistrer", useUnmergedTree = true).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(linked.course, requireNotNull(saved).course)
            assertEquals(linked.at, requireNotNull(saved).at)
            assertEquals(linked.activeDuration, requireNotNull(saved).activeDuration)
        }
    }
}
