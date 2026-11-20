package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class TrekPackingListTest {
    @Test fun `day hike without night gives only the three base items`() {
        val list = TrekPackingList.build(TrekFacts(nights = 0, nightsWithoutLodging = 0, longestDryKm = 5.0, maxAltitudeM = 1500.0, minTempC = 15.0, rainExpected = false))
        assertEquals(listOf("Trousse de secours", "Frontale", "Couverture de survie"), list)
    }

    @Test fun `two nights without lodging add tent sleeping bag and mat`() {
        val list = TrekPackingList.build(TrekFacts(nights = 2, nightsWithoutLodging = 2, longestDryKm = 5.0, maxAltitudeM = null, minTempC = null, rainExpected = false))
        assertTrue(list.contains("Tente"))
        assertTrue(list.contains("Duvet"))
        assertTrue(list.contains("Matelas"))
        assertTrue(list.contains("Vêtements de rechange"))
    }

    @Test fun `high altitude and low temperature list gloves and hat only once`() {
        val list = TrekPackingList.build(TrekFacts(nights = 1, nightsWithoutLodging = 0, longestDryKm = 5.0, maxAltitudeM = 2500.0, minTempC = 2.0, rainExpected = false))
        assertEquals(1, list.count { it == "Bonnet et gants" })
        assertTrue(list.contains("Couche chaude (doudoune)"))
        assertTrue(list.contains("Sac de couchage confort 0 °C"))
    }

    @Test fun `expected rain adds waterproof jacket and pack cover`() {
        val list = TrekPackingList.build(TrekFacts(nights = 0, nightsWithoutLodging = 0, longestDryKm = 5.0, maxAltitudeM = null, minTempC = null, rainExpected = true))
        assertTrue(list.contains("Veste imperméable"))
        assertTrue(list.contains("Housse de sac"))
    }
}
