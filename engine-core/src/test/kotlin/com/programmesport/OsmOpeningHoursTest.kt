package com.programmesport

import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class OsmOpeningHoursTest {
    private val tuesday10 = LocalDateTime.of(2026, 11, 24, 10, 0)
    private val sunday10 = LocalDateTime.of(2026, 11, 29, 10, 0)

    @Test fun `24-7 is always open`() {
        assertEquals(true, OsmOpeningHours.isOpen("24/7", LocalDateTime.of(2026, 11, 29, 3, 0)))
    }

    @Test fun `Mo-Fr 8h-20h is open on tuesday at 10h`() {
        assertEquals(true, OsmOpeningHours.isOpen("Mo-Fr 08:00-20:00", tuesday10))
    }

    @Test fun `Mo-Fr 8h-20h is closed on sunday`() {
        assertEquals(false, OsmOpeningHours.isOpen("Mo-Fr 08:00-20:00", sunday10))
    }

    @Test fun `Mo-Fr 8h-20h is closed at 7h30`() {
        assertEquals(false, OsmOpeningHours.isOpen("Mo-Fr 08:00-20:00", LocalDateTime.of(2026, 11, 24, 7, 30)))
    }

    @Test fun `Su off is closed on sunday`() {
        assertEquals(false, OsmOpeningHours.isOpen("Su off", LocalDateTime.of(2026, 11, 29, 12, 0)))
    }

    @Test fun `two ranges with a break are closed at 13h and open at 15h`() {
        val spec = "Mo-Fr 08:00-12:00,14:00-18:00"
        assertEquals(false, OsmOpeningHours.isOpen(spec, LocalDateTime.of(2026, 11, 24, 13, 0)))
        assertEquals(true, OsmOpeningHours.isOpen(spec, LocalDateTime.of(2026, 11, 24, 15, 0)))
    }

    @Test fun `range ending after midnight covers late night and early morning`() {
        val spec = "22:00-02:00"
        assertEquals(true, OsmOpeningHours.isOpen(spec, LocalDateTime.of(2026, 11, 24, 23, 30)))
        assertEquals(true, OsmOpeningHours.isOpen(spec, LocalDateTime.of(2026, 11, 25, 1, 0)))
        assertEquals(false, OsmOpeningHours.isOpen(spec, LocalDateTime.of(2026, 11, 24, 12, 0)))
    }

    @Test fun `semicolon separated rules add opening days`() {
        assertEquals(true, OsmOpeningHours.isOpen("Sa 09:00-12:00; Su off", LocalDateTime.of(2026, 11, 28, 10, 0)))
        assertEquals(false, OsmOpeningHours.isOpen("Sa 09:00-12:00; Su off", sunday10))
    }

    @Test fun `unknown syntax returns null`() {
        assertNull(OsmOpeningHours.isOpen("sunrise-sunset", tuesday10))
    }

    @Test fun `blank specification returns null`() {
        assertNull(OsmOpeningHours.isOpen("   ", tuesday10))
    }
}
