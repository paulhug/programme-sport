package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import com.programmesport.map.VectorBasemapSource
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34],application=TestSportApplication::class)
class MapAttributionContrastTest {
    @get:Rule val compose=createComposeRule()
    @Test fun translucentAttributionKeepsFourPointFiveContrastOverAnyMapBackground() {
        for(dark in listOf(false,true)) {
            val foreground=if(dark) Color(0xFFC9CDC9) else Color(0xFF4A4F4B)
            val background=if(dark) Color(0xFF111312).copy(alpha=.85f) else Color(0xFFF4F5F2).copy(alpha=.9f)
            for(map in listOf(Color.Black,Color.White,Color.Magenta)) {
                val composed=background.compositeOver(map)
                val ratio=(maxOf(foreground.luminance(),composed.luminance())+.05f)/(minOf(foreground.luminance(),composed.luminance())+.05f)
                assertTrue("Attribution dark=$dark contrast=$ratio",ratio>=4.5f)
            }
        }
    }
    @Test fun realLightAttributionUsesApprovedTranslucentColors() = checkRealAttribution(false)
    @Test fun realDarkAttributionUsesApprovedTranslucentColors() = checkRealAttribution(true)
    private fun checkRealAttribution(dark:Boolean) {
        val captureTheme=mutableStateOf(false)
        compose.setContent {
            val scheme=if(captureTheme.value) { if(dark) darkColorScheme() else lightColorScheme() } else sportColors(dark)
            MaterialTheme(colorScheme=scheme) {
                Box(Modifier.background(Color.Magenta)) { OutdoorAttribution2027(VectorBasemapSource.ATTRIBUTION) }
            }
        }
        for(capture in listOf(false,true)) {
            compose.runOnIdle { captureTheme.value=capture }
            val node=compose.onNodeWithTag("outdoor-attribution")
            node.assertIsDisplayed()
            compose.onNodeWithText("© OpenStreetMap",useUnmergedTree=true).assertIsDisplayed()
            val layouts=mutableListOf<TextLayoutResult>()
            compose.onNodeWithTag("outdoor-attribution-label",useUnmergedTree=true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
            val layout=layouts.single()
            assertFalse("Credit must wrap rather than truncate",layout.hasVisualOverflow)
            assertEquals(if(dark) Color(0xFFC9CDC9) else Color(0xFF4A4F4B),layout.layoutInput.style.color)
            val bitmap=node.captureToImage().asAndroidBitmap()
            // Top-centre lies in the real padding, away from rounded corners and glyphs.
            try {
                assertTrue(bitmap.width>2 && bitmap.height>2)
                val background=if(dark) Color(0xFF111312).copy(alpha=.85f) else Color(0xFFF4F5F2).copy(alpha=.9f)
                val expected=background.compositeOver(Color.Magenta).toArgb()
                val actual=bitmap.getPixel(bitmap.width/2,1)
                for(shift in listOf(0,8,16,24)) assertEquals(((expected ushr shift) and 255).toDouble(),((actual ushr shift) and 255).toDouble(),1.0)
            } finally { bitmap.recycle() }
        }
    }

    @Test @Config(qualifiers="fr-rFR-w411dp-h891dp")
    fun creditsStayOnTheVisibleMapEdgeAndExpandWithoutCoveringMapActions() {
        var fullCredit by mutableStateOf(VectorBasemapSource.ATTRIBUTION)
        var dark by mutableStateOf(false)
        var planner by mutableStateOf(false)
        var scale by mutableStateOf(1f)
        var chrome:OutdoorChromeLayout2027?=null
        var density=1f
        var leftInset=0
        var bottomInset=0
        compose.setContent {
            val original=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(original.density,scale)) {
                val d=LocalDensity.current
                density=d.density
                leftInset=WindowInsets.safeDrawing.getLeft(d,LocalLayoutDirection.current)
                bottomInset=WindowInsets.safeDrawing.getBottom(d)
                MaterialTheme(colorScheme=sportColors(dark),typography=SportTypography) {
                    OutdoorMap2027(map={modifier,_->Box(modifier.background(Color.Magenta))},
                        backLabelFr="Jour",onBack={},onSearch={},onLayers={},
                        gps=OutdoorGps2027(OutdoorGps2027.Kind.OFF),onLocate={},attributionFr=fullCredit,
                        onPrimary={},panel=if(planner) OutdoorPanel2027(OutdoorSheet.HALF,{},header={ Text("Tracer un parcours") }) else null,
                        onLayout={chrome=it})
                }
            }
        }
        for (credit in listOf(VectorBasemapSource.ATTRIBUTION,"© IGN · Géoplateforme"))
            for (theme in listOf(false,true)) for (font in listOf(1f,2f)) for (open in listOf(false,true)) {
                compose.runOnIdle {fullCredit=credit;dark=theme;scale=font;planner=open}
                compose.waitForIdle()
                val screen=compose.onNodeWithTag("outdoor-map-screen").fetchSemanticsNode().boundsInRoot
                val attribution=compose.onNodeWithTag("outdoor-attribution").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                val visibleBottom=chrome?.placed?.get("panel")?.top?.let {screen.top+it*density}
                    ?: (screen.bottom-bottomInset)
                assertEquals("Credits must touch the visible map's bottom, panel=$open dark=$theme font=$font",
                    visibleBottom,attribution.bottom,1f)
                assertEquals("Credits must touch the visible map's left edge",screen.left+leftInset,attribution.left,1f)
                compose.onAllNodesWithTag("outdoor-primary").fetchSemanticsNodes().forEach { primary ->
                    assertFalse("Credits must not cover the primary action",attribution.overlaps(primary.boundsInRoot))
                }
                val compact=if("OpenStreetMap" in credit) "© OpenStreetMap" else "© IGN · Géoplateforme"
                val layouts=mutableListOf<TextLayoutResult>()
                compose.onNodeWithText(compact,useUnmergedTree=true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
                assertEquals("Compact credit stays on one line",1,layouts.single().lineCount)
                assertFalse(layouts.single().hasVisualOverflow)
                compose.onNodeWithContentDescription("Afficher les crédits de la carte").performClick()
                compose.onNode(hasText(credit) and hasAnyAncestor(isDialog())).assertIsDisplayed()
                compose.onNodeWithText("Fermer").performClick()
            }
    }

}
