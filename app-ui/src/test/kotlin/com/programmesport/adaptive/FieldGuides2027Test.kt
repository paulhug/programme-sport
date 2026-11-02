package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** D-30 : les fiches terrain se cherchent, s'ouvrent et se mettent en favori, sans réseau ni modèle. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class FieldGuides2027Test {
    @get:Rule val compose = createComposeRule()

    @Test fun aGuideIsFoundOpenedAndKeptAsFavorite() {
        var favorites by mutableStateOf(emptySet<String>())
        compose.setContent { MaterialTheme { FieldGuides2027(favorites, { id -> favorites = if (id in favorites) favorites - id else favorites + id }, {}) } }
        compose.onNodeWithTag("field-guides-search").performTextInput("filtrer l'eau")
        compose.onNodeWithTag("field-guide-eau").performScrollTo().performClick()
        compose.onNodeWithTag("field-guide-summary").assertExists()
        compose.onNodeWithText("3 minutes au-dessus de 2 000 m", substring = true).assertExists()
        compose.onNodeWithTag("field-guide-emergency").assertTextContains("112", substring = true)
        compose.onNodeWithTag("field-guide-favorite").performClick()
        compose.runOnIdle { assertEquals(setOf("eau"), favorites) }
        compose.onNodeWithTag("field-guide-favorite").assertTextContains("Retirer des favoris", substring = true)
    }
}
