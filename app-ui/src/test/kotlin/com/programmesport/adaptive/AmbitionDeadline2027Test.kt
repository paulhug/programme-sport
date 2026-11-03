package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.programmesport.Goal
import com.programmesport.GoalStatus
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionDeadline2027Test {
    @get:Rule val compose = createComposeRule()
    private val goal = Goal("deadline-fixture", "Marathon de Paris le 28 mars 2027", null, "ambition", null,
        "", 1.0, null, GoalStatus.ACTIVE, 1000, 2000, notes = "Notes et provenance conservées exactement")
    private var prepared = 0
    private var dismissed = 0
    private var expected: Goal? = null
    private var deadline: Long? = null
    private fun show(value: Goal = goal) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
            MaterialTheme(typography = SportTypography) {
                AmbitionDeadline2027(value, "Europe/Paris", { dismissed++ }) { frozen, date ->
                    prepared++; expected = frozen; deadline = date
                }
            }
        }
    }

    @Test fun thePhraseNeverSuppliesADateAndOnlyAnExplicitValidCivilDatePreparesP4() {
        show()
        assertEquals("", compose.onNodeWithTag("ambition-deadline-date").fetchSemanticsNode()
            .config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("ambition-deadline-prepare").assertIsNotEnabled()
        compose.onNodeWithTag("ambition-deadline-date").performTextReplacement("31/02/2027")
        compose.onNodeWithTag("ambition-deadline-prepare").assertIsNotEnabled()
        assertEquals(0, prepared)
        compose.onNodeWithTag("ambition-deadline-date").performTextReplacement("28/03/2027")
        compose.onNodeWithTag("ambition-deadline-prepare").assertIsEnabled().performClick()
        assertEquals(1, prepared)
        assertSame(goal, expected)
        assertEquals(Instant.parse("2027-03-27T23:00:00Z").toEpochMilli(), deadline)
        assertNull(goal.deadline)
        assertEquals("Notes et provenance conservées exactement", expected!!.notes)
        assertEquals(1, dismissed)
    }

    @Test fun anExistingInstantIsNotNormalizedAndClearingTheFieldDoesNotSilentlyRemoveTheDate() {
        val original = goal.copy(deadline = Instant.parse("2027-03-27T11:00:00Z").toEpochMilli())
        show(original)
        compose.onNodeWithTag("ambition-deadline-date").assertTextContains("27/03/2027")
        compose.onNodeWithTag("ambition-deadline-prepare").assertIsNotEnabled()
        compose.onNodeWithTag("ambition-deadline-date").performTextReplacement("")
        compose.onNodeWithTag("ambition-deadline-prepare").assertIsNotEnabled()
        assertEquals(0, prepared)
        compose.onNodeWithTag("ambition-deadline-remove").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-deadline-prepare").assertIsEnabled().performClick()
        assertEquals(1, prepared)
        assertSame(original, expected)
        assertNull(deadline)
        assertEquals(Instant.parse("2027-03-27T11:00:00Z").toEpochMilli(), original.deadline)
    }
}
