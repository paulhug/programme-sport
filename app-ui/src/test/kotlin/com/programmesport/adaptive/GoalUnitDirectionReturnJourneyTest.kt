package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 1.3f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class GoalUnitDirectionReturnJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val parent = GoalProgram("parent", "Programme source", defaultPriority = 1.5,
        defaultDeadline = 1_900_000_042_123L, created = 10, modified = 20)
    private val source = Goal("goal", "Mon allure déclarée", null, "custom", 300.123456789, "s/km", 0.5,
        1_901_000_000_123L, GoalStatus.ACTIVE, 10, 20, baseline = 320.987654321,
        baselineAt = 1_700_000_000_123L, lowerIsBetter = true, programId = parent.id, inheritProgramPriority = true)
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun chooseDirection(label: String) {
        compose.onNodeWithTag("choice-Sens de l’objectif").performScrollTo().performClick()
        compose.onNodeWithText(label).performClick()
    }
    private fun save() = compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
    private fun emptyField(label: String) = assertEquals("", compose.onNodeWithText(label).performScrollTo()
        .fetchSemanticsNode().config[SemanticsProperties.EditableText].text)

    @Test fun switchingPaceUnitsToSpeedRequiresAnExplicitNewDirectionInsteadOfKeepingDecrease() {
        val restoration = StateRestorationTester(compose)
        var saved: Goal? = null
        restoration.setContent { MaterialTheme { CompositionLocalProvider(LocalGoalEditorPrograms provides listOf(parent),
            LocalGoalFormZone provides ZoneOffset.UTC) { GoalForm(source, ContentPack.load(), {}) { saved = it } } } }
        field("Unité", "km/h")
        emptyField("Cible chiffrée · facultatif")
        emptyField("Référence initiale · facultatif")
        emptyField("Date de la référence")
        field("Cible chiffrée · facultatif", "12")
        save()
        assertNull(saved)
        compose.onNodeWithTag("goal-form-error").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Unité").performScrollTo().assertTextContains("km/h")
        compose.onNodeWithText("Cible chiffrée · facultatif").performScrollTo().assertTextContains("12")
        compose.onNodeWithTag("choice-Sens de l’objectif").performScrollTo().assertTextContains("Choisir le sens de progression")
        chooseDirection("Augmenter la valeur")
        save()
        val value = requireNotNull(saved)
        assertEquals(source.copy(unit = "km/h", target = 12.0, baseline = null, baselineAt = null,
            lowerIsBetter = false, modified = value.modified), value)
        assertEquals(0.5, value.priority, 0.0) // Effective 1.5 is not copied into RAW.
        assertTrue(value.inheritProgramPriority)
        assertEquals(source.deadline, value.deadline)
        assertFalse(value.inheritProgramDeadline)
    }
    @Test fun returningToTheOriginalUnitAfterRotationRestoresItsOwnNumbersDirectionAndExactReferenceDate() {
        val restoration = StateRestorationTester(compose)
        var saved: Goal? = null
        restoration.setContent { MaterialTheme { CompositionLocalProvider(LocalGoalEditorPrograms provides listOf(parent),
            LocalGoalFormZone provides ZoneOffset.UTC) { GoalForm(source, ContentPack.load(), {}) { saved = it } } } }
        field("Unité", "km/h")
        field("Cible chiffrée · facultatif", "12")
        chooseDirection("Augmenter la valeur")
        restoration.emulateSavedInstanceStateRestore()
        field("Unité", "s/km")
        compose.onNodeWithText("Cible chiffrée · facultatif").performScrollTo().assertTextContains("300,123456789")
        compose.onNodeWithText("Référence initiale · facultatif").performScrollTo().assertTextContains("320,987654321")
        compose.onNodeWithTag("choice-Sens de l’objectif").performScrollTo().assertTextContains("Diminuer la valeur")
        field("Nom", "Mon cap renommé")
        save()
        val value = requireNotNull(saved)
        assertEquals(source.copy(name = "Mon cap renommé", modified = value.modified), value)
        assertEquals(1_700_000_000_123L, value.baselineAt)
    }
    @Test fun correctingAnInvalidOwnDeadlineAfterValidationFailureDoesNotConsumeTheSaveGesture() {
        var saved: Goal? = null
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalGoalEditorPrograms provides listOf(parent),
            LocalGoalFormZone provides ZoneOffset.UTC) { GoalForm(source, ContentPack.load(), {}) { saved = it } } } }
        field("Échéance facultative", "date invalide")
        save()
        assertNull(saved)
        compose.onNodeWithTag("goal-form-error").assertExists()
        field("Échéance facultative", "15/07/2030")
        save()
        val value = requireNotNull(saved)
        val expectedAt = java.time.LocalDate.of(2030, 7, 15).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(source.copy(deadline = expectedAt, modified = value.modified), value)
    }
}
