package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class ObservationFormValuesTest {
    @Test fun frenchEditableValuesRoundTripWithoutDisplayRounding() {
        listOf(84.12345, 0.000000123456, 100.0, 0.0, -0.0, 999999999.12345).forEach { value ->
            val text = ObservationFormValues.editableValue(value)
            assertFalse(text.contains('.'))
            assertEquals(value.toRawBits(), text.replace(',', '.').toDouble().toRawBits())
        }
    }

    @Test fun unchangedDateKeepsSecondsMillisecondsAndOriginalOffsetInstant() {
        val exact = 1793781296789L
        assertEquals(exact, ObservationFormValues.measuredAt(exact, "2026-11-04 12:34", "2026-11-04 12:34") {
            fail("An unchanged minute field must not reparse or truncate its instant")
            0L
        })
    }

    @Test fun changedDateAndNewMeasurementsStillUseTheRealParser() {
        var parsed = ""
        val parser: (String) -> Long = { parsed = it; 123000L }
        assertEquals(123000L, ObservationFormValues.measuredAt(123456L, "before", "after", parser))
        assertEquals("after", parsed)
        assertEquals(123000L, ObservationFormValues.measuredAt(null, "new", "new", parser))
        assertEquals("new", parsed)
    }
}
