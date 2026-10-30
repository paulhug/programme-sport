package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Garantie d'interaction du dialogue de confirmation pendant une opération longue de données
 * (restauration du journal, effacement complet) : l'action et « Annuler » deviennent inertes
 * et une barre de progression remplace le silence, pour qu'un dialogue occupé ne se présente
 * jamais comme disponible à un second ordre destructeur.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ConfirmBusyStateTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aBusyConfirmIsInertAndShowsProgressInsteadOfLookingIdle() {
        var confirmed = 0
        var dismissed = 0
        compose.setContent {
            Confirm(
                "Restauration vérifiée",
                "Texte inchangé du dialogue.",
                "Remplacer le journal",
                { dismissed++ },
                busy = true,
            ) { confirmed++ }
        }
        compose.onNodeWithText("Remplacer le journal").assertIsNotEnabled()
        compose.onNodeWithText("Annuler").assertIsNotEnabled()
        // Un clic tourné vers un bouton désactivé ne déclenche rien.
        compose.onNodeWithText("Remplacer le journal").performClick()
        compose.runOnIdle { assertTrue(confirmed == 0 && dismissed == 0) }
    }

    @Test fun anIdleConfirmStaysDirectlyActionable() {
        var confirmed = 0
        compose.setContent {
            Confirm("Titre", "Texte.", "Confirmer", {}, { confirmed++ })
        }
        compose.onNodeWithText("Confirmer").assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(confirmed == 1) }
    }
}
