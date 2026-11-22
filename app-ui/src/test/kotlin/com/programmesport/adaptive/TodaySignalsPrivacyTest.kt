package com.programmesport.adaptive

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.programmesport.experience.today.Freshness
import com.programmesport.experience.today.SignalCard
import com.programmesport.experience.today.SignalsView
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Recette S21+ (F2) : la fenêtre n'est protégée que pendant l'affichage réel des signaux santé de l'accueil. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class TodaySignalsPrivacyTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private fun secure() = compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    @Test fun healthSignalsProtectTheWindowOnlyWhileTheyAreShown() {
        val ready = SignalsView.Ready(listOf(SignalCard("rhr", "Fréquence au repos", "52 bpm", "ce matin", "Montre", Freshness.TODAY)), secureWindow = true)
        var shown by mutableStateOf(true)
        compose.setContent { if (shown) SignalsBlock(ready) {} }
        compose.waitForIdle()
        assertTrue("signaux affichés : capture bloquée", secure())
        compose.runOnIdle { shown = false }
        compose.waitForIdle()
        assertFalse("pli fermé ou écran quitté : la fenêtre redevient normale", secure())
        compose.runOnIdle { shown = true }
        compose.waitForIdle()
        assertTrue(secure())
    }

    @Test fun aSignalsRefreshDoesNotToggleTheProtection() {
        val ready = SignalsView.Ready(listOf(SignalCard("rhr", "Fréquence au repos", "52 bpm", "ce matin", "Montre", Freshness.TODAY)), secureWindow = true)
        var signals by mutableStateOf<SignalsView>(ready)
        compose.setContent { SignalsBlock(signals) {} }
        compose.waitForIdle(); assertTrue(secure())
        compose.runOnIdle { signals = SignalsView.Loading }
        compose.waitForIdle()
        assertTrue("un rafraîchissement ne retire pas la protection (pas de clignotement)", secure())
        compose.runOnIdle { signals = ready }; compose.waitForIdle(); assertTrue(secure())
        compose.runOnIdle { signals = SignalsView.Hidden }; compose.waitForIdle()
        assertFalse("signaux retirés : protection levée", secure())
    }
}
