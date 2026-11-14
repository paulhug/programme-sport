package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real credit component, selected provider model, large text and URI port; no map/GPU verdict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class NativeMapCreditSourcesJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun nativePhotoFullCreditsAndLinksStayReachableAtLargeTextInBothThemes() {
        var dark by mutableStateOf(false)
        val opened=mutableListOf<String>()
        // Un AlertDialog compose dans sa propre fenêtre, où Compose re-fournit LocalDensity depuis
        // la configuration : le 200 % du banc passe par la configuration réelle, comme sur appareil.
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val previousFontScale=app.resources.configuration.fontScale
        app.resources.configuration.fontScale=2.4f
        try {
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2.4f),LocalUriHandler provides object:UriHandler {
                override fun openUri(uri:String) {opened+=uri}
            }) {
                MaterialTheme(colorScheme=sportColors(dark)) {Box(Modifier.width(320.dp)) {
                    OutdoorAttribution2027(NativeMapCredits.text(MapLayer.PHOTO,true))
                }}
            }
        }
        for(night in listOf(false,true)) {
            compose.runOnIdle {dark=night}
            compose.onNodeWithTag("outdoor-attribution-label").assertTextEquals("© IGN · © OSM")
            compose.onNodeWithTag("outdoor-attribution-info").performClick()
            val full=compose.onNodeWithText(NativeMapCredits.text(MapLayer.PHOTO,true))
            val layouts=mutableListOf<TextLayoutResult>()
            full.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
            assertFalse(layouts.single().hasVisualOverflow)
            assertEquals(2.4f,layouts.single().layoutInput.density.fontScale,0f)
            compose.onNodeWithText("OpenFreeMap ↗").performScrollTo().performClick()
            compose.onNodeWithText("OpenMapTiles ↗").performScrollTo().performClick()
            compose.onNodeWithText("OpenStreetMap ↗").performScrollTo().performClick()
            compose.onNodeWithText("Fermer").performClick()
        }
        } finally {app.resources.configuration.fontScale=previousFontScale}
        assertEquals(2,opened.count {it=="https://openfreemap.org/"})
        assertEquals(2,opened.count {it=="https://www.openmaptiles.org/"})
        assertEquals(2,opened.count {it=="https://www.openstreetmap.org/copyright"})
    }
    @Test fun anOpenCreditSheetTracksTheCurrentActualProviderAfterRendererOrOfflineReplacement() {
        var native by mutableStateOf(true)
        var regional by mutableStateOf(false)
        val regionalCredit="© contributeurs OpenStreetMap · ODbL · Région synthétique"
        compose.setContent {MaterialTheme {
            OutdoorAttribution2027(NativeMapCredits.text(MapLayer.PHOTO,native,regional=regional,regionalAttribution=regionalCredit))
        }}
        compose.onNodeWithTag("outdoor-attribution-info").performClick()
        compose.onNodeWithText("OpenFreeMap ↗").assertExists()
        compose.runOnIdle {native=false}
        compose.onNodeWithText("OpenFreeMap ↗").assertDoesNotExist()
        compose.onNodeWithText("OpenMapTiles ↗").assertDoesNotExist()
        compose.onNodeWithText("IGN · Géoplateforme ↗").assertExists()
        compose.runOnIdle {regional=true}
        compose.onNodeWithText(regionalCredit).assertExists()
        compose.onNodeWithText("OpenStreetMap ↗").assertExists()
        compose.onNodeWithText("IGN · Géoplateforme ↗").assertDoesNotExist()
        compose.onNodeWithText("Fermer").performClick()
    }
}
