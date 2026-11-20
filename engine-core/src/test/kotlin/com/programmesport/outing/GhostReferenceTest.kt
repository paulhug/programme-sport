package com.programmesport.outing

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import com.programmesport.RunMode
import com.programmesport.TravelMode
import org.junit.Assert.*
import org.junit.Test

class GhostReferenceTest {
    private fun sample(i: Int, timeMs: Long, use: SampleUse = SampleUse.ACCEPTED) =
        GpsSample(45.0 + i * 0.0001, 6.0, timeMs, 5.0, 100.0 + i, use)

    /** 20 points espacés de ~11 m, toutes les 5 s. */
    private fun steady(count: Int = 20, step: Long = 5_000L, first: Long = 1_000_000L) =
        (0 until count).map { sample(it, first + it * step) }

    @Test fun `samples carry the active time from zero and strictly increase`() {
        val built = GhostReference.build(steady(), emptyList())!!
        assertEquals(20, built.samples.size)
        assertEquals(0L, built.samples.first().elapsedMs)
        assertEquals(19 * 5_000L, built.samples.last().elapsedMs)
        assertEquals(built.activeMs, built.samples.last().elapsedMs)
        assertTrue(built.samples.zipWithNext().all { (a, b) -> b.elapsedMs > a.elapsedMs })
        assertTrue(built.distanceM in 200.0..220.0)
        // La référence est directement acceptée par le moteur.
        assertEquals(built.activeMs, built.race().totalMs())
    }

    @Test fun `a pause is not counted in the reference time`() {
        val before = (0 until 10).map { sample(it, 1_000_000L + it * 5_000L) }
        // Dix minutes de pause, puis la reprise.
        val after = (10 until 20).map { sample(it, 1_000_000L + 600_000L + it * 5_000L) }
        val marks = listOf(
            OutingMark(OutingMarkKind.PAUSE, 1_000_000L + 9 * 5_000L, afterSamples = 10),
            OutingMark(OutingMarkKind.RESUME, 1_000_000L + 600_000L + 10 * 5_000L, afterSamples = 10),
        )
        val built = GhostReference.build(before + after, marks)!!
        assertEquals(2, built.legs.size)
        // 9 intervalles par tronçon de 10 points : 18 × 5 s, la pause n'est pas comptée (1 ms de reprise pour rester croissant).
        assertEquals(18 * 5_000L + 1L, built.activeMs)
    }

    @Test fun `rejected points and time going backwards are ignored not corrected`() {
        val s = steady(10).toMutableList()
        s[4] = sample(4, 1_000_000L + 4 * 5_000L, SampleUse.JUMP)
        s[6] = sample(6, 1_000_000L + 4 * 5_000L) // temps qui recule
        val built = GhostReference.build(s, emptyList())!!
        assertTrue(built.samples.zipWithNext().all { (a, b) -> b.elapsedMs > a.elapsedMs })
        assertTrue(built.samples.size < 10)
    }

    @Test fun `standing still adds neither time nor distance`() {
        // Cinq points qui avancent, puis dix points à l'arrêt (STILL), puis cinq qui avancent.
        val moving1 = (0 until 5).map { sample(it, 1_000_000L + it * 5_000L) }
        val still = (0 until 10).map { GpsSample(45.0 + 4 * 0.0001, 6.0, 1_000_000L + (5 + it) * 5_000L, 5.0, null, SampleUse.STILL) }
        val moving2 = (5 until 10).map { sample(it, 1_000_000L + (10 + it) * 5_000L) }
        val built = GhostReference.build(moving1 + still + moving2, emptyList())!!
        assertTrue(built.samples.zipWithNext().all { (a, b) -> b.elapsedMs > a.elapsedMs })
        // Aucun point STILL n'est une étape de la référence.
        assertEquals(10, built.samples.size)
    }

    @Test fun `too short or untimed traces give no reference`() {
        assertNull(GhostReference.build(emptyList(), emptyList()))
        assertNull(GhostReference.build(steady(1), emptyList()))
        assertNull(GhostReference.build((0 until 5).map { sample(it, 1_000_000L) }, emptyList()))
    }

    @Test fun `the route is an imported valid line that keeps the legs`() {
        // Points tous les ~3 m : la ligne à suivre est éclaircie, la référence reste complète.
        val dense = (0 until 200).map { GpsSample(45.0 + it * 0.00003, 6.0, 1_000_000L + it * 1_000L, 5.0, null, SampleUse.ACCEPTED) }
        val built = GhostReference.build(dense, emptyList())!!
        assertEquals(200, built.samples.size)
        val route = GhostReference.route("ghost-1", "Ma sortie", built, RunMode.EASY, TravelMode.RUN, 5L)!!
        assertTrue(route.imported)
        assertFalse(route.closed)
        assertTrue(RouteMath.valid(route))
        assertEquals(route.points, route.segments.flatten())
        assertEquals(route.points.first(), route.origin)
        assertTrue(route.points.size in 2..120) // éclairci à 8 m
    }

    @Test fun `the ghost reads ahead then behind with the built reference`() {
        val built = GhostReference.build(steady(), emptyList())!!
        val race = built.race()
        val half = built.distanceM / 2
        val atHalfTime = built.activeMs / 2
        assertTrue(race.read(half, atHalfTime - 20_000).deltaSeconds > 0)
        assertTrue(race.read(half, atHalfTime + 20_000).deltaSeconds < 0)
    }

    @Test fun `the label signs and formats the gap`() {
        assertEquals("Fantôme : +12 s", GhostReference.deltaLabel(12))
        assertEquals("Fantôme : −7 s", GhostReference.deltaLabel(-7))
        assertEquals("Fantôme : 0 s", GhostReference.deltaLabel(0))
        assertEquals("Fantôme : +1 min 05 s", GhostReference.deltaLabel(65))
        assertEquals("Fantôme : −2 min 00 s", GhostReference.deltaLabel(-120))
    }

    @Test fun `the description never prints the coordinates`() {
        val built = GhostReference.build(steady(), emptyList())!!
        assertFalse(built.toString().contains("45.0"))
    }
}
