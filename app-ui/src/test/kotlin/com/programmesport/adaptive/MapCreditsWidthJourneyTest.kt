package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.map.VectorBasemapSource
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real text measurement, not a map/GPU pixel verdict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class MapCreditsWidthJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun fullFontScaleAndNarrowWidthsKeepAllGlyphsAndTheRealCreditAction() {
        var width by mutableIntStateOf(120)
        var scale by mutableFloatStateOf(1f)
        val credit="© IGN · Géoplateforme · "+VectorBasemapSource.ATTRIBUTION
        compose.setContent {
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,scale)) {
                MaterialTheme {Box(Modifier.width(width.dp)) {OutdoorAttribution2027(credit)}}
            }
        }
        for(w in listOf(120,160,360))for(font in listOf(1f,2f,3f)) {
            compose.runOnIdle {width=w;scale=font}
            val label=compose.onNodeWithTag("outdoor-attribution-label",useUnmergedTree=true).assertTextEquals("© IGN · © OSM")
            val layouts=mutableListOf<TextLayoutResult>()
            label.performSemanticsAction(SemanticsActions.GetTextLayoutResult){it(layouts)}
            val layout=layouts.single()
            assertEquals(font,layout.layoutInput.density.fontScale,0.0f)
            // BUG produit B4 (HELPER-OUTDOOR.md) : à 120 dp, la mesure de largeur du produit
            // choisit la branche Row (60 px au libellé) et la ligne est clippée ; maintenu.
            assertFalse("No clipped credits at width=$w scale=$font",layout.hasVisualOverflow)
            val parent=compose.onNodeWithTag("outdoor-attribution").fetchSemanticsNode().boundsInRoot
            val info=compose.onNodeWithTag("outdoor-attribution-info").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(parent.contains(info.topLeft));assertTrue(info.right<=parent.right+1)
            assertFalse(info.overlaps(label.fetchSemanticsNode().boundsInRoot))
            compose.onNodeWithTag("outdoor-attribution-info").performClick()
            compose.onNode(hasText(credit) and hasAnyAncestor(isDialog())).assertExists()
            compose.onNodeWithText("OpenStreetMap ↗").assertExists()
            compose.onNodeWithText("IGN · Géoplateforme ↗").assertExists()
            compose.onNodeWithText("Fermer").performClick()
        }
    }
}
