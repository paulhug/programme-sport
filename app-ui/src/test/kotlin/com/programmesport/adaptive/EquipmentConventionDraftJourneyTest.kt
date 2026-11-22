package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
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
class EquipmentConventionDraftJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun emptyField(label: String) = assertEquals("", compose.onNodeWithText(label).performScrollTo()
        .fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    private fun choose(label: String, value: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNodeWithText(value).performClick()
    }
    private fun kind(kind: LoadKind) = choose("Comment compter ce matériel", EquipmentFormDraft.kinds.getValue(kind.name))
    private fun verify() = compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff().performClick()
    private fun save() = compose.onNodeWithText("Enregistrer").performScrollTo().performClick()

    @Test fun pairAndTotalDraftsRemainSeparateAcrossRotationAndReturningNeverRestoresTheOtherConventionsVerification() {
        val source = Equipment("reference", "SYNTHETIC référence", LoadKind.PAIR, values = listOf(10.125, 20.375), confirmed = true, source = "import")
        val restoration = StateRestorationTester(compose)
        var saved: Equipment? = null
        restoration.setContent { MaterialTheme { EquipmentForm(source, {}) { saved = it } } }
        kind(LoadKind.BAR_TOTAL)
        emptyField("Poids de la barre seule (kg)")
        emptyField("Totaux disponibles, barre comprise, séparés par ;")
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff()
        save()
        assertNull(saved)
        compose.onNodeWithTag("equipment-form-error").assertExists()
        field("Poids de la barre seule (kg)", "15")
        field("Totaux disponibles, barre comprise, séparés par ;", "47,125 ; 60,375")
        verify()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Poids de la barre seule (kg)").performScrollTo().assertTextContains("15")
        compose.onNodeWithText("Totaux disponibles, barre comprise, séparés par ;").performScrollTo().assertTextContains("47,125 ; 60,375")
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOn()
        kind(LoadKind.PAIR)
        compose.onNodeWithText("Masses disponibles par main, séparées par ;").performScrollTo().assertTextContains("10,125 ; 20,375")
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff()
        kind(LoadKind.BAR_TOTAL)
        compose.onNodeWithText("Totaux disponibles, barre comprise, séparés par ;").performScrollTo().assertTextContains("47,125 ; 60,375")
        verify(); save()
        val result = requireNotNull(saved)
        assertEquals(source.copy(kind = LoadKind.BAR_TOTAL, tare = 15.0, values = listOf(47.125, 60.375)), result)
        assertFalse(result.allows(Load(LoadKind.PAIR, 10.125, source.id)))
        assertTrue(result.allows(Load(LoadKind.BAR_TOTAL, 47.125, source.id, tare = 15.0)))
        assertEquals(listOf(10.125, 20.375), source.values)
    }
    @Test fun changingTareDoesNotAddOrSubtractWeightsAndUnknownTareHasItsOwnAddedMassDraft() {
        val source = Equipment("reference", "SYNTHETIC barre", LoadKind.BAR_TOTAL,
            values = listOf(20.0, 40.125, 60.375), tare = 20.0, confirmed = true)
        var saved: Equipment? = null
        compose.setContent { MaterialTheme { EquipmentForm(source, {}) { saved = it } } }
        field("Poids de la barre seule (kg)", "15")
        emptyField("Totaux disponibles, barre comprise, séparés par ;")
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff()
        field("Totaux disponibles, barre comprise, séparés par ;", "15 ; 35,125")
        kind(LoadKind.ADDED_UNKNOWN_TARE)
        emptyField("Masses ajoutées disponibles, séparées par ;")
        compose.onNodeWithText("Poids de la barre seule (kg)").assertDoesNotExist()
        field("Masses ajoutées disponibles, séparées par ;", "0 ; 10,125")
        kind(LoadKind.BAR_TOTAL)
        compose.onNodeWithText("Poids de la barre seule (kg)").performScrollTo().assertTextContains("15")
        compose.onNodeWithText("Totaux disponibles, barre comprise, séparés par ;").performScrollTo().assertTextContains("15 ; 35,125")
        field("Poids de la barre seule (kg)", "20")
        compose.onNodeWithText("Totaux disponibles, barre comprise, séparés par ;").performScrollTo().assertTextContains("20 ; 40,125 ; 60,375")
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff()
        save()
        assertEquals(source.copy(confirmed = false), saved)
    }
    @Test fun bandNamesNeedAnExplicitNewVerificationAndNeverBecomeKilograms() {
        val source = Equipment("reference", "SYNTHETIC élastiques", LoadKind.BAND,
            bands = listOf("rouge", "bleu"), confirmed = true, source = "import")
        val restoration = StateRestorationTester(compose)
        var saved: Equipment? = null
        restoration.setContent { MaterialTheme { EquipmentForm(source, {}) { saved = it } } }
        kind(LoadKind.PAIR)
        field("Masses disponibles par main, séparées par ;", "8,125 ; 12,375")
        verify()
        restoration.emulateSavedInstanceStateRestore()
        kind(LoadKind.BAND)
        compose.onNodeWithText("Niveaux identifiés, séparés par ;").performScrollTo().assertTextContains("rouge ; bleu")
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff()
        field("Niveaux identifiés, séparés par ;", "vert ; violet")
        verify(); save()
        val result = requireNotNull(saved)
        assertEquals(source.copy(bands = listOf("vert", "violet")), result)
        assertTrue(result.values.isEmpty()); assertNull(result.tare); assertNull(result.minKg); assertNull(result.maxKg)
        assertFalse(result.allows(Load(LoadKind.BAND, equipment = source.id, band = "rouge")))
        assertTrue(result.allows(Load(LoadKind.BAND, equipment = source.id, band = "vert")))
    }
    @Test fun returningFromARangeToExactMachineStepsDoesNotInventIntermediateWeightsOrCarryItsVerification() {
        val source = Equipment("reference", "SYNTHETIC machine", LoadKind.MACHINE,
            values = listOf(50.125, 60.375), confirmed = true)
        val restoration = StateRestorationTester(compose)
        var saved: Equipment? = null
        restoration.setContent { MaterialTheme { EquipmentForm(source, {}) { saved = it } } }
        choose("Saisie des charges", "Minimum et maximum")
        compose.onNodeWithTag("equipment-verify").performScrollTo().assertIsOff()
        field("Charge minimale affichée (kg)", "10,125")
        field("Charge maximale affichée (kg)", "70,375")
        verify()
        restoration.emulateSavedInstanceStateRestore()
        choose("Saisie des charges", "Liste de charges précises")
        compose.onNodeWithText("Charges affichées disponibles, séparées par ;").performScrollTo().assertTextContains("50,125 ; 60,375")
        verify(); save()
        val result = requireNotNull(saved)
        assertEquals(source, result)
        assertFalse(result.hasRange)
        assertFalse(result.allows(Load(LoadKind.MACHINE, 52.5, source.id)))
        assertTrue(result.allows(Load(LoadKind.MACHINE, 50.125, source.id)))
    }
}
