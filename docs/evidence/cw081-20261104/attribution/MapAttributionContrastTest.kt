package com.programmesport.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    @Test fun existingProductionAndCaptureThemePairsExceedFourPointFiveToOneWithoutTransparency() {
        for (scheme in listOf(sportColors(false),sportColors(true),lightColorScheme(),darkColorScheme())) {
            val fg=scheme.onSurface;val bg=scheme.surface
            assertEquals(1f,fg.alpha,0f);assertEquals(1f,bg.alpha,0f)
            val ratio=(maxOf(fg.luminance(),bg.luminance())+.05f)/(minOf(fg.luminance(),bg.luminance())+.05f)
            assertTrue("Opaque attribution contrast=$ratio",ratio>=4.5f)
        }
    }
    @Test fun realLightAttributionKeepsAllProvidersAndPaintsAnOpaqueSurface() = checkRealAttribution(false)
    @Test fun realDarkAttributionKeepsAllProvidersAndPaintsAnOpaqueSurface() = checkRealAttribution(true)
    private fun checkRealAttribution(dark:Boolean) {
        val scheme=sportColors(dark)
        compose.setContent { MaterialTheme(colorScheme=scheme) {
            Box(Modifier.background(Color.Magenta)) { OutdoorAttribution2027(VectorBasemapSource.ATTRIBUTION) }
        } }
        val node=compose.onNodeWithTag("outdoor-attribution")
        node.assertIsDisplayed().assertTextContains("OpenStreetMap",substring=true)
            .assertTextContains("OpenMapTiles",substring=true).assertTextContains("OpenFreeMap",substring=true)
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
        val layout=layouts.single()
        assertFalse("Credit must wrap rather than truncate",layout.hasVisualOverflow)
        assertEquals(scheme.onSurface,layout.layoutInput.style.color)
        val bitmap=node.captureToImage().asAndroidBitmap()
        // Top-centre lies in the real padding, away from rounded corners and glyphs.
        try {
            assertTrue(bitmap.width>2 && bitmap.height>2)
            assertEquals(scheme.surface.toArgb(),bitmap.getPixel(bitmap.width/2,1))
        } finally { bitmap.recycle() }
    }
}
