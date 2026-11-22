package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Audit bêta : le calendrier Material travaille en minuit UTC, l'échéance en minuit civil de l'appareil.
 * Hors UTC, ouvrir le calendrier puis confirmer sans rien toucher ne doit pas déplacer l'échéance.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class ProgramDateFieldCivilDayTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var previous: TimeZone
    @Before fun travel() { previous = TimeZone.getDefault() }
    @After fun reset() { TimeZone.setDefault(previous) }

    private fun confirmUntouched(zone: String): String {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        var value by mutableStateOf("25/11/2026")
        compose.setContent { MaterialTheme { ProgramDateField("Échéance", value, { value = it }) } }
        compose.onNodeWithText("Calendrier").performClick()
        compose.onNodeWithText("Choisir").performClick()
        compose.waitForIdle()
        return value
    }

    @Test fun `east of UTC the confirmed deadline stays on the written civil day`() {
        assertEquals("25/11/2026", confirmUntouched("Europe/Paris"))
    }

    @Test fun `west of UTC the confirmed deadline stays on the written civil day`() {
        assertEquals("25/11/2026", confirmUntouched("America/New_York"))
    }

    @Test fun `picker conversion keeps the civil day in both directions`() {
        for (zone in listOf("Europe/Paris", "America/New_York", "Pacific/Auckland", "UTC")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            val picker = ProgramDatePicker.toPicker("25/11/2026")
            assertEquals(zone, java.time.LocalDate.of(2026, 11, 25).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), picker)
            assertEquals(zone, "25/11/2026", ProgramDatePicker.fromPicker(picker!!))
        }
    }
}
