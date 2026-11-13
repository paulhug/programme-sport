package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import com.programmesport.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivityFormCurrentDraftJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun anAlreadyRenderedSaveRechecksAFieldEventBeforeTheNextFrame() {
        val original = Activity("activity", "strength", Instant.parse("2026-03-08T11:30:00.123Z").toEpochMilli(),
            "UTC", duration = 600, sources = listOf(Source(Origin.IMPORTED, "SYNTHETIC source", at = Instant.parse("2026-03-08T11:30:00.123Z").toEpochMilli())))
        var saved: Activity? = null
        compose.setContent { MaterialTheme { ActivityForm(original, listOf(original), {}) { saved = it } } }
        compose.onNodeWithText("Note · facultatif").performScrollTo().performTextReplacement("SYNTHETIC note")
        val save = compose.onNodeWithTag("action-Enregistrer").performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        val field = compose.onNodeWithText("Durée en minutes · facultatif").performScrollTo().fetchSemanticsNode().config[SemanticsActions.SetText].action!!
        compose.runOnIdle {
            assertTrue(field(AnnotatedString("20")))
            assertTrue(save()) // Deliberately invoke the previously rendered action before a new frame.
        }
        assertNotNull(saved)
        assertEquals(1200L, saved!!.duration)
        assertEquals("SYNTHETIC note", saved!!.notes)
        assertEquals(original.id, saved!!.id)
        assertEquals(original.at, saved!!.at)
        assertEquals(original.zone, saved!!.zone)
        assertEquals(original.sources.first(), saved!!.sources.first())
    }
    @Test fun anAlreadyRenderedEquipmentSaveReadsTheNewExactChargesBeforeTheNextFrame() {
        val original = Equipment("machine", "SYNTHETIC machine", LoadKind.MACHINE,
            values = listOf(50.125, 60.375), confirmed = true)
        var saved: Equipment? = null
        compose.setContent { MaterialTheme { EquipmentForm(original, {}) { saved = it } } }
        val save = compose.onNodeWithText("Enregistrer").performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        val field = compose.onNodeWithText("Charges affichées disponibles, séparées par ;").performScrollTo().fetchSemanticsNode().config[SemanticsActions.SetText].action!!
        compose.runOnIdle { assertTrue(field(AnnotatedString("55,125 ; 65,375"))); assertTrue(save()) }
        assertNotNull(saved)
        assertEquals(listOf(55.125, 65.375), saved!!.values)
        assertEquals(original.id, saved!!.id); assertTrue(saved!!.confirmed)
        assertNull(saved!!.minKg); assertNull(saved!!.maxKg)
    }

}
