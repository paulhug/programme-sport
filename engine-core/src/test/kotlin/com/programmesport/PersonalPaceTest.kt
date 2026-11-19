package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersonalPaceTest {
    private val now = 1_800_000_000_000L
    private fun run(daysAgo: Int, km: Double, minutes: Int, sport: String = "run") = Activity(
        id = "a$daysAgo$sport", sport = sport, at = now - daysAgo * 86_400_000L, zone = "UTC",
        duration = minutes * 60L, distanceM = km * 1000, sources = emptyList())

    @Test fun medianOfRecentComparableOutings() {
        val acts = listOf(run(1, 10.0, 60), run(3, 5.0, 25), run(6, 8.0, 48), run(9, 12.0, 80))
        val r = PersonalPace.read(acts, "course", now)!!
        assertEquals(4, r.samples)
        assertEquals(10.0, r.kmh, .01)
        assertEquals("6:00/km", r.paceFr)
    }

    @Test fun tooFewOrTooOldOutingsGiveNothing() {
        assertNull(PersonalPace.read(listOf(run(1, 10.0, 60), run(2, 5.0, 30)), "course", now))
        assertNull(PersonalPace.read(listOf(run(200, 10.0, 60), run(201, 5.0, 30), run(202, 6.0, 36)), "course", now))
        assertNull(PersonalPace.read(listOf(run(1, .3, 3), run(2, .5, 2), run(3, .2, 1)), "course", now))
    }

    @Test fun otherSportsAreNotMixed() {
        val acts = listOf(run(1, 30.0, 60, "bike"), run(2, 40.0, 90, "bike"), run(3, 20.0, 50, "bike"), run(4, 10.0, 60))
        assertNull(PersonalPace.read(acts, "course", now))
        assertEquals(26.67, PersonalPace.read(acts, "velo", now)!!.kmh, .1)
    }

    @Test fun aLongBreakFallsBackToTheGenericPace() {
        // Trois sorties il y a 50 à 60 jours : la forme a pu changer, on ne s'y fie plus.
        assertNull(PersonalPace.read(listOf(run(50, 10.0, 50), run(55, 8.0, 40), run(60, 6.0, 30)), "course", now))
    }
}
