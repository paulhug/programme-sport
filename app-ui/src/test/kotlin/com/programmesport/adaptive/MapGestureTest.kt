package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class MapGestureTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun pinchZoomsBothWaysInsideTheScrollablePlannerWithoutChoosingADeparture() {
        var picked: GeoPoint? = null
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    NativeRouteMap(GeoPoint(48.86, 2.35), null, null, false, { picked = it })
                }
            }
        }
        val map = compose.onNodeWithTag("map-gestures")
        fun zoom(): Double {
            val description = map.fetchSemanticsNode()
                .config[SemanticsProperties.StateDescription]
            assertTrue("Map semantics must describe the zoom: $description", description.startsWith("Zoom "))
            assertEquals("Localisation inactive", description.substringAfter(" · "))
            return description.substringBefore(" · ").removePrefix("Zoom ").toDouble()
        }
        compose.onNodeWithText("Choisir ce point ?").assertDoesNotExist()
        val initial = zoom()
        map.performTouchInput {
            val c = Offset(width * .43f, height * .46f)
            down(0, c - Offset(25f, 0f))
            down(1, c + Offset(25f, 0f))
            repeat(12) { i ->
                updatePointerTo(0, c - Offset(25f + 5f * (i + 1), 0f))
                updatePointerTo(1, c + Offset(25f + 5f * (i + 1), 0f))
                move(16)
            }
            up(0)
            up(1)
        }
        val expanded = zoom()
        assertTrue("Pinch out must increase zoom: $initial -> $expanded", expanded > initial + .5)
        assertNull(picked)
        compose.onNodeWithText("Choisir ce point ?").assertDoesNotExist()
        map.performTouchInput {
            val c = Offset(width * .43f, height * .46f)
            down(0, c - Offset(85f, 0f))
            down(1, c + Offset(85f, 0f))
            repeat(12) { i ->
                updatePointerTo(0, c - Offset(85f - 5f * (i + 1), 0f))
                updatePointerTo(1, c + Offset(85f - 5f * (i + 1), 0f))
                move(16)
            }
            up(0)
            up(1)
        }
        assertTrue(zoom() < expanded - .5)
        assertNull(picked)
        compose.onNodeWithText("Choisir ce point ?").assertDoesNotExist()
        map.performTouchInput { click(Offset(width * .4f, height * .5f)) }
        // A tap prepares a private point; only the existing explicit action retains the departure.
        assertNull(picked)
        compose.onNodeWithText("Choisir ce point ?").assertExists()
        compose.onNodeWithText("Confirmer").performClick()
        compose.onNodeWithText("Choisir ce point ?").assertDoesNotExist()
        assertTrue(picked?.valid() == true)
    }
}
