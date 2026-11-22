package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.io.File
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SecondaryFormsJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Before fun useLargeText() { RuntimeEnvironment.setFontScale(1.3f) }
    @After fun restoreTextSize() { RuntimeEnvironment.setFontScale(1f) }

    private fun field(label: String, value: String) =
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun fixed(label: String) =
        compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    private fun choose(label: String, option: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNode(hasText(option) and hasClickAction()).performClick()
    }

    @Test fun qualitativeDraftDoesNotDisappearWhenChangingTypeOrClosing() {
        val restoration = StateRestorationTester(compose)
        var dismisses = 0
        var saves = 0
        restoration.setContent { MaterialTheme {
            GeneralGoalForm(null, ContentPack.load(), { dismisses++ }) { saves++ }
        } }
        field("Nom de l’objectif", "Retrouver mon aisance")
        choose("Type", "Suivre une mesure de santé")
        compose.onNodeWithText("Changer de type d’objectif ?").assertExists()
        fixed("Annuler")
        fixed("Fermer")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Abandonner l’objectif ?").assertExists()
        fixed("Annuler")
        compose.onNodeWithText("Nom de l’objectif").performScrollTo().assertTextContains("Retrouver mon aisance")
        compose.runOnIdle { assertEquals(0, dismisses); assertEquals(0, saves) }
        fixed("Fermer")
        fixed("Abandonner")
        compose.runOnIdle { assertEquals(1, dismisses); assertEquals(0, saves) }
    }

    @Test fun measurementReferenceOnlyDraftRestoresAndRetainsUnknownTargetAndExistingMetadata() {
        val restoration = StateRestorationTester(compose)
        val old = Goal("weight-goal", "Mon repère", "aerobic", "weight", null, "kg", 1.5,
            GoalDates.parse("25/11/2026"), GoalStatus.PAUSED, 1000, 2000, notes = "Repère personnel",
            lowerIsBetter = true, programId = "trajectory", inheritProgramPriority = true, inheritProgramDeadline = true)
        var saved: Goal? = null
        var saves = 0
        var dismisses = 0
        restoration.setContent { MaterialTheme {
            GoalForm(old, ContentPack.load(), { dismisses++ }) { saved = it; saves++ }
        } }
        field("Référence initiale · facultatif", "82,5")
        field("Date de la référence", "2026-10-07 12:30")
        fixed("Fermer")
        restoration.emulateSavedInstanceStateRestore()
        fixed("Annuler")
        compose.onNodeWithText("Référence initiale · facultatif").performScrollTo().assertTextContains("82,5")
        compose.onNodeWithText("Date de la référence").performScrollTo().assertTextContains("2026-10-07 12:30")
        compose.runOnIdle { assertNull(saved); assertEquals(0, dismisses) }
        fixed("Enregistrer l’objectif")
        compose.runOnIdle {
            val goal = requireNotNull(saved)
            assertEquals(1, saves)
            assertEquals(old.copy(baseline = 82.5, baselineAt = parseDate("2026-10-07 12:30"), modified = goal.modified), goal)
            assertNull(goal.target)
        }
    }

    @Test fun equipmentVerificationAloneIsProtectedAndRestoredWithoutInventingLoadSteps() {
        val restoration = StateRestorationTester(compose)
        val old = ContentPack.load().equipment.first { it.kind == LoadKind.MACHINE }
            .copy(confirmed = false, values = emptyList(), minKg = 10.0, maxKg = 70.0)
        var saved: Equipment? = null
        var saves = 0
        var dismisses = 0
        restoration.setContent { MaterialTheme { EquipmentForm(old, { dismisses++ }) { saved = it; saves++ } } }
        compose.onAllNodes(isToggleable()).onLast().performScrollTo().performClick()
        fixed("Fermer")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Abandonner les modifications ?").assertExists()
        fixed("Annuler")
        compose.onAllNodes(isToggleable()).onLast().performScrollTo().assertIsOn()
        compose.runOnIdle { assertNull(saved); assertEquals(0, dismisses) }
        fixed("Enregistrer")
        compose.runOnIdle {
            assertEquals(1, saves)
            assertEquals(old.copy(confirmed = true), saved)
            assertTrue(requireNotNull(saved).values.isEmpty())
        }
    }

    @Test fun preferencesKeepAvailabilityAndObservedPaceThroughCancelledCloseAndRestoration() {
        val restoration = StateRestorationTester(compose)
        val old = Settings()
        val sport = sports.entries.first { it.key != "other" }
        var saved: Settings? = null
        var saves = 0
        var dismisses = 0
        restoration.setContent { MaterialTheme { SettingsForm(old, { dismisses++ }) { saved = it; saves++ } } }
        choose(sport.value, "En pause")
        field("Allure facile actuelle (min/km)", "6,25")
        fixed("Fermer")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Abandonner les préférences ?").assertExists()
        fixed("Annuler")
        compose.onNodeWithTag("choice-${sport.value}").performScrollTo().assertTextContains("En pause")
        compose.onNodeWithText("Allure facile actuelle (min/km)").performScrollTo().assertTextContains("6,25")
        compose.runOnIdle { assertNull(saved); assertEquals(0, dismisses) }
        fixed("Enregistrer")
        compose.runOnIdle {
            assertEquals(1, saves)
            assertEquals(old.copy(easyPace = 375, availability = old.availability + (sport.key to "paused")), saved)
        }
    }

    @Test fun programmeDescriptionOnlyDraftRestoresInBothThemesAndSavesWithoutApplyingUncheckedDefaults() {
        val restoration = StateRestorationTester(compose)
        val old = GoalProgram("trajectory", "Préparation personnelle", description = "Mon cap",
            defaultPriority = 1.5, defaultDeadline = GoalDates.parse("25/11/2026"), created = 1000, modified = 2000,
            goalOrder = listOf("first", "second"))
        val description = "Retrouver mon aisance\nConserver mes repères"
        var dark by mutableStateOf(false)
        var saved: GoalProgram? = null
        var saves = 0
        var dismisses = 0
        restoration.setContent {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                GoalProgramForm(old, { dismisses++ }) { programme, priority, deadline ->
                    assertFalse(priority); assertFalse(deadline); saved = programme; saves++
                }
            }
        }
        field("Description facultative", description)
        listOf(false, true).forEach { theme ->
            compose.runOnIdle { dark = theme }
            compose.onNodeWithText("Ta destination commune").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Enregistrer").performScrollTo().assertIsDisplayed().assertIsEnabled()
            capture("programme-${if (theme) "dark" else "light"}")
        }
        fixed("Fermer")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Abandonner les modifications ?").assertExists()
        fixed("Annuler")
        compose.onNodeWithText("Description facultative").performScrollTo().assertTextContains(description)
        compose.runOnIdle { assertNull(saved); assertEquals(0, dismisses) }
        fixed("Enregistrer")
        compose.runOnIdle {
            val programme = requireNotNull(saved)
            assertEquals(1, saves)
            assertEquals(old.copy(description = description, modified = programme.modified), programme)
        }
    }

    private fun capture(name: String) {
        val output = File("build/screenshots/v2-secondary-${name}-360-font130-api${android.os.Build.VERSION.SDK_INT}-SYNTHETIC.png")
        output.parentFile!!.mkdirs()
        val bitmap = compose.runOnIdle {
            val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(android.graphics.Canvas(it)) }
        }
        output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
