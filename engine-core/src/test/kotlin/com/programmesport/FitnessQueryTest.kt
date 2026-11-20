package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class FitnessQueryTest {
    @Test fun parksAreAskedButNotEachSingleApparatus() {
        val q = OsmPlaces.categoryQuery(OsmPlaces.Box(48.80, 2.35, 48.85, 2.40), OsmPlaces.Category.FITNESS)
        assertTrue(q, q.contains("way[\"leisure\"=\"fitness_station\"]"))
        assertTrue(q, q.contains("node[\"leisure\"=\"fitness_station\"][!\"fitness_station\"]"))
        assertFalse(q, q.contains("nwr[\"leisure\"=\"fitness_station\"]("))
    }

    @Test fun bercyStreetWorkoutAsAWayIsParsedWithItsName() {
        val raw = """{"osm3s":{"timestamp_osm_base":"2026-11-20"},"elements":[{"type":"way","id":629272043,"center":{"lat":48.8366,"lon":2.3832},
            "tags":{"leisure":"fitness_station","name":"Bercy Street Workout","sport":"fitness"}}]}"""
        assertEquals("Bercy Street Workout", OsmPlaces.parse(raw, "2026-11-20").places.single().name)
    }
}
