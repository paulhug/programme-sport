package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.Observation
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ObservationValidationAnnouncementTest {
    @get:Rule val compose = createComposeRule()

    @Test fun invalidSubmissionAnnouncesTheErrorAndClosingDiscardsItWithoutSaving() {
        var open by mutableStateOf(true)
        val saved = mutableListOf<Observation>()
        compose.setContent { MaterialTheme { Column {
            TextButton({ open = true }) { Text("Ouvrir la mesure") }
            if (open) ObservationForm(dismiss = { open = false }, save = { saved += it })
        } } }
        compose.onNodeWithText("Enregistrer la mesure").performScrollTo().performClick()
        compose.onNodeWithTag("observation-form-error").performScrollTo().assertIsDisplayed()
            .assertTextEquals("Valeur ou date invalide")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("Valeur en kg").performScrollTo().performTextInput("79,25")
        assertTrue("Editing a valid draft is not an explicit save", saved.isEmpty())
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithTag("observation-form-error").assertDoesNotExist()
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("Ouvrir la mesure").performClick()
        compose.onNodeWithTag("observation-form-error").assertDoesNotExist()
        val reopenedValue = compose.onNodeWithText("Valeur en kg").performScrollTo()
        assertEquals("", reopenedValue.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        reopenedValue.performTextInput("80,5")
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("Enregistrer la mesure").performScrollTo().performClick()
        assertEquals(1, saved.size)
        assertEquals(80.5, saved.single().value, 0.0)
    }
}
