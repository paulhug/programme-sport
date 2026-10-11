package com.programmesport.pilot

import com.programmesport.pilot.vendor.StructuredAvailability
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.ZoneId
import java.time.ZonedDateTime

class AdapterJvmTest {
    @get:Rule val tmp = TemporaryFolder()
    private val paris = ZoneId.of("Europe/Paris")
    // Lundi 12 octobre 2026, 00:30 à Paris = dimanche 11 octobre 22:30 UTC.
    private val mondayNightParis = ZonedDateTime.of(2026, 10, 12, 0, 30, 0, 0, paris).toInstant().toEpochMilli()

    @Test fun d1_composantMistral_calculeLeJourEnUtc() {
        assertEquals("défaut D1 reproduit : le composant voit dimanche", 7, StructuredAvailability.dayOfWeek(mondayNightParis))
    }

    @Test fun d1_adaptateur_rendLeJourLocal() {
        assertEquals(1, AvailabilityAdapter.localDayOfWeek(mondayNightParis, paris))
        assertEquals(1, StructuredAvailability.dayOfWeek(AvailabilityAdapter.localWallClockAsUtc(mondayNightParis, paris)))
    }

    @Test fun store_ecritureLectureSuppression() {
        val s = AvailabilityStore(tmp.root.resolve("a.txt"))
        assertEquals(AvailabilityStore.Result.Missing, s.load())
        s.save(StructuredAvailability.WeeklyAvailability(mapOf(1 to 45, 3 to 60)))
        assertEquals(AvailabilityStore.Result.Loaded(StructuredAvailability.WeeklyAvailability(mapOf(1 to 45, 3 to 60)), false), s.load())
        assertTrue(s.delete()); assertEquals(AvailabilityStore.Result.Missing, s.load())
    }

    @Test fun store_corrompu_budgetZero_migrationV1() {
        val f = tmp.root.resolve("a.txt"); val s = AvailabilityStore(f)
        f.writeText("\u0000garbage"); assertTrue(s.load() is AvailabilityStore.Result.Corrupt)
        f.writeText("v2\n2=0\n"); assertTrue("budget 0 refusé", s.load() is AvailabilityStore.Result.Corrupt)
        f.writeText("1:30;7:90")
        val r = s.load() as AvailabilityStore.Result.Loaded
        assertTrue(r.migratedFromV1); assertTrue(f.readText().startsWith("v2\n"))
    }
}
