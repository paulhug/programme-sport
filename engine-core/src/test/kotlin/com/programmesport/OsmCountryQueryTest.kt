package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class OsmCountryQueryTest {
    private val box = OsmPlaces.Box(50.55, 3.10, 50.70, 3.35)

    @Test fun countryLimitsTheSearchToItsOsmBorder() {
        val q = OsmPlaces.categoryQuery(box, OsmPlaces.Category.VILLAGE, "be")
        assertTrue(q, q.contains("area[\"ISO3166-1\"=\"BE\"][admin_level=2]->.pays;"))
        assertTrue(q, q.contains("node[\"place\"~\"^(village|town|city)$\"](area.pays)(50.55,3.10,50.70,3.35);"))
        assertFalse(OsmPlaces.categoryQuery(box, OsmPlaces.Category.VILLAGE, "B\"E").contains("area["))
        assertFalse(OsmPlaces.categoryQuery(box, OsmPlaces.Category.VILLAGE).contains("area["))
    }

    @Test fun tracksIncludeNodesAndUntaggedSport() {
        val q = OsmPlaces.categoryQuery(box, OsmPlaces.Category.TRACK)
        assertTrue(q, q.contains("nwr[\"leisure\"=\"track\"][!\"sport\"]"))
        assertTrue(q, q.contains("nwr[\"leisure\"=\"track\"][\"sport\"~\"athletics|running\"]"))
    }
}
