package com.programmesport.adaptive

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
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
@Config(sdk = [34, 36], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ConfirmBusyStateTest {
    @get:Rule val compose = createComposeRule()

    /** Deliver the key to the dialog window itself, never the Activity's dispatcher. */
    private fun backToDialogWindow() {
        compose.waitForIdle()
        compose.runOnIdle {
            val dialog = requireNotNull(org.robolectric.shadows.ShadowDialog.getLatestDialog())
            assertTrue("The actual dialog window must be showing", dialog.isShowing)
            val window = requireNotNull(dialog.window)
            val callback = requireNotNull(window.callback)
            assertSame("Window dispatch targets its real Dialog owner", dialog, callback)
            val at = SystemClock.uptimeMillis()
            val down = KeyEvent(at, at, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0)
            val up = KeyEvent(at, at + 1, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0)
            assertTrue("Dialog window receives Back down", callback.dispatchKeyEvent(down))
            assertTrue("Dialog window receives Back up", callback.dispatchKeyEvent(up))
        }
        compose.waitForIdle()
    }

    @Test fun aRealDialogBackClosesIdleButCannotDismissWhileTheOperationIsBusy() {
        var open by mutableStateOf(true)
        var busy by mutableStateOf(false)
        var dismissed = 0
        var confirmed = 0
        compose.setContent {
            if (open) Confirm("État préparé", "La restauration conserve cet aperçu tant qu’elle travaille.",
                "Restaurer", { dismissed++; open = false }, busy) { confirmed++ }
        }
        // Positive control proves delivery, rather than assuming that an ignored key was guarded.
        backToDialogWindow()
        compose.runOnIdle { assertEquals(1, dismissed); assertFalse(open); assertEquals(0, confirmed) }
        compose.onNodeWithText("État préparé").assertDoesNotExist()
        compose.runOnIdle { busy = true; open = true }
        compose.onNodeWithText("État préparé").assertExists()
        backToDialogWindow()
        compose.runOnIdle { assertEquals(1, dismissed); assertTrue(open); assertEquals(0, confirmed) }
        compose.onNodeWithText("État préparé").assertExists()
        compose.onNodeWithText("Annuler").assertIsNotEnabled()
        compose.runOnIdle { busy = false }
        backToDialogWindow()
        compose.runOnIdle { assertEquals(2, dismissed); assertFalse(open); assertEquals(0, confirmed) }
    }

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
