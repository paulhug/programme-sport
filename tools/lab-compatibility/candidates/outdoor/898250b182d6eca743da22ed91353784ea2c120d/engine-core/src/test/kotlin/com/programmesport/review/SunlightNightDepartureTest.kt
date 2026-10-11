package com.programmesport.review

import com.programmesport.SunlightWindows
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contre-épreuves du correctif CE4 (départs de nuit), oracle indépendant NOAA (NoaaSolarReference). */
class SunlightNightDepartureTest {
    private fun utc(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) = LocalDate.of(y, m, d).atTime(h, min).toEpochSecond(ZoneOffset.UTC) * 1000

    /** Attendu NOAA : arrivée de jour ⇔ soleil levé à l'arrivée ET un lever a eu lieu depuis le départ nocturne. */
    private fun noaa(lat: Double, lon: Double, depart: Long, durS: Int): Boolean? {
        val f = depart + durS * 1000L
        val cs = NoaaSolarReference.crossings(lat, lon, depart, f + 60_000)
        if (cs.any { kotlin.math.abs(it.utcMillis - f) < 4 * 60_000 }) return null   // trop près d'un passage : ambigu
        val rise = cs.firstOrNull { it.rising } ?: return false
        return cs.none { !it.rising && it.utcMillis > rise.utcMillis }
    }

    @Test fun `oracle NOAA - 600 departs nocturnes aleatoires, 8 lieux mondiaux`() {
        val places = listOf(48.8566 to 2.3522, -33.87 to 151.21, -54.80 to -68.30, 64.15 to -21.94, 1.29 to 103.85, -16.80 to 179.99, -16.80 to -179.99, 35.68 to 139.69)
        val rnd = Random(4); var checked = 0
        repeat(600) {
            val (lat, lon) = places[it % places.size]
            val t = utc(2026, 1, 1) + rnd.nextLong(365L * 86_400_000)
            if (NoaaSolarReference.elevationDeg(lat, lon, t) > -2.0) return@repeat   // nuit nette seulement
            val dur = 600 + rnd.nextInt(14 * 3600)
            val exp = noaa(lat, lon, t, dur) ?: return@repeat
            val p = SunlightWindows.plan(lat, lon, t, dur)
            assertEquals("lat=$lat lon=$lon t=$t dur=$dur", exp, p.finishesInDaylight); checked++
        }
        assertTrue("cas vérifiés : $checked", checked > 150)
    }

    @Test fun `nuit polaire et jour polaire`() {
        val night = SunlightWindows.plan(69.65, 18.96, utc(2026, 12, 21, 12), 3600)     // Tromsø
        assertTrue(night.polarNight); assertNotEquals(true, night.finishesInDaylight)
        val day = SunlightWindows.plan(69.65, 18.96, utc(2026, 6, 21, 23), 3600)
        assertTrue(day.polarDay); assertNotEquals(false, day.finishesInDaylight)
    }

    @Test fun `hemisphere sud - nuit puis traversee du lever (Sydney, ete austral)`() {
        assertEquals(false, SunlightWindows.plan(-33.87, 151.21, utc(2026, 12, 21, 12), 1800).finishesInDaylight)     // 23:00 locale
        val span = SunlightWindows.plan(-33.87, 151.21, utc(2026, 12, 21, 18), 2 * 3600)                             // 05:00 → 07:00 locale
        assertEquals(true, span.departsInNight); assertEquals(true, span.finishesInDaylight)
    }

    @Test fun `antimeridien - memes conclusions de part et d'autre de 180 degres (Fidji)`() {
        val t = utc(2026, 10, 11, 12)   // minuit local
        val a = SunlightWindows.plan(-16.80, 179.999, t, 7 * 3600); val b = SunlightWindows.plan(-16.80, -179.999, t, 7 * 3600)
        assertEquals(a.departsInNight, b.departsInNight); assertEquals(a.finishesInDaylight, b.finishesInDaylight)
        assertEquals(false, SunlightWindows.plan(-16.80, -179.999, t, 1800).finishesInDaylight)
    }

    @Test fun `heure d'ete sans effet - nuit du changement et fuseau par defaut`() {
        val t = utc(2026, 3, 29, 0, 30)   // Paris : 01:30 → saut à 03:00 locale cette nuit
        val ref = SunlightWindows.plan(48.8566, 2.3522, t, 3600)
        assertEquals(false, ref.finishesInDaylight)
        val old = TimeZone.getDefault()
        try { listOf("Europe/Paris", "Pacific/Fiji", "America/Santiago", "UTC").forEach { TimeZone.setDefault(TimeZone.getTimeZone(it)); assertEquals(it, ref, SunlightWindows.plan(48.8566, 2.3522, t, 3600)) } }
        finally { TimeZone.setDefault(old) }
    }

    @Test fun `traversee du lever - bornes a plus ou moins 10 min du lever NOAA (Paris, 21 decembre)`() {
        val depart = utc(2026, 12, 21, 5)
        val rise = NoaaSolarReference.crossings(48.8566, 2.3522, depart, depart + 6 * 3_600_000).first { it.rising }.utcMillis
        val before = ((rise - depart) / 1000 - 600).toInt(); val after = ((rise - depart) / 1000 + 600).toInt()
        assertEquals(false, SunlightWindows.plan(48.8566, 2.3522, depart, before).finishesInDaylight)
        assertEquals(true, SunlightWindows.plan(48.8566, 2.3522, depart, after).finishesInDaylight)
        // Nuit + jour entier + coucher suivant dépassé : finit de nuit.
        assertEquals(false, SunlightWindows.plan(48.8566, 2.3522, depart, 14 * 3600).finishesInDaylight)
    }
}
