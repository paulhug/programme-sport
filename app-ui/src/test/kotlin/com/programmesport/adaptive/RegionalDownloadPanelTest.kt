package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.regional.RegionalVectorDownloadPlan
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], fontScale = 2f, qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RegionalDownloadPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aPreparedAreaShowsItsMaximumAndStartsOnlyAfterTheSecondExplicitAction() {
        val plan = RegionalVectorDownloadPlan.create(6.87, 45.95, 6.89, 45.97)
        var busy by mutableStateOf(false)
        var publishing by mutableStateOf(false)
        var network by mutableStateOf(true)
        var started = 0
        var name: String? = null
        var cancelled = 0
        var closed = 0
        compose.setContent { MaterialTheme {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                RegionalDownloadPanel(plan, busy, publishing, network, { reviewed, title -> assertSame(plan, reviewed); started++; name = title; busy = true },
                    { cancelled++; busy = false }, { closed++ })
            }
        } }
        compose.onNodeWithTag("regional-download-maximum").assertTextContains("au maximum 50 Mo", substring = true)
        assertEquals(0, started)
        compose.onNodeWithTag("regional-download-title").performScrollTo().performTextReplacement("Carte de ma sortie")
        assertEquals(0, started)
        compose.onNodeWithTag("regional-download-confirm").performScrollTo().performClick()
        assertEquals(1, started)
        assertEquals("Carte de ma sortie", name)
        compose.onNodeWithTag("regional-download-phase").assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag("regional-download-title").assertIsNotEnabled()
        compose.onNodeWithTag("regional-download-confirm").assertDoesNotExist()
        compose.onNodeWithTag("regional-download-cancel").performScrollTo().performClick()
        assertEquals(1, cancelled)
        compose.runOnIdle { busy = true; publishing = true }
        compose.onNodeWithTag("regional-download-phase").assertTextEquals("Vérification et installation de la carte…")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag("regional-download-cancel").assertIsNotEnabled().performClick()
        assertEquals(1, cancelled)
        compose.runOnIdle { busy = false; publishing = false; network = false }
        compose.onNodeWithTag("regional-download-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("regional-download-close").performScrollTo().performClick()
        assertEquals(1, closed)
        assertEquals(1, started)
    }
    @Test fun finalOutcomeAndRefusalHaveAccessibleLiveRegions() {
        var error by mutableStateOf<String?>(null)
        var message by mutableStateOf<String?>("Carte prête et conservée sur cet appareil.")
        compose.setContent { MaterialTheme { RegionalDownloadNotice(message,error) } }
        compose.onNodeWithTag("regional-map-message").assertTextEquals(message!!)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion,LiveRegionMode.Polite))
        compose.runOnIdle {message=null;error="Téléchargement interrompu ; les archives précédentes sont conservées."}
        compose.onNodeWithTag("regional-map-message").assertDoesNotExist()
        compose.onNodeWithTag("regional-map-error").assertTextEquals(error!!)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion,LiveRegionMode.Polite))
    }

}
