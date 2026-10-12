package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.PlaceResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceAdmissionTest {
    private val point = GeoPoint(44.6168, 6.8117)

    @Test fun anAddressIsConfirmableAndABlankQueryIsRefused() {
        val address = PlaceResult("12 rue de la Gare", point, "Ceillac", "address", ignType = "housenumber")
        assertEquals(PlacePrecision.ADDRESS, PlaceAdmission.precision(address))
        assertTrue(PlaceAdmission.providerPointConfirmable(address))
        assertTrue(PlaceAdmission.blankQuery("  "))
        assertFalse(PlaceAdmission.blankQuery("Gap"))
    }

    @Test fun aLakeOrWatercourseIsAnExtentAndNotAnExactPoint() {
        listOf("lac", "étang", "cours d'eau", "plan d'eau", "hydrographie", "réservoir").forEach { category ->
            val place = PlaceResult("Lieu", point, "Ceillac", "poi", categories = listOf(category), ignType = "poi")
            assertEquals(category, PlacePrecision.AREA, PlaceAdmission.precision(place))
            assertFalse(PlaceAdmission.providerPointConfirmable(place))
            assertTrue(PlaceAdmission.waterExtent(place))
        }
    }

    @Test fun aCommuneAStreetAndALocalityStayImpreciseWhileASummitIsAPoint() {
        val commune = PlaceResult("Annecy", point, "Annecy", "poi", categories = listOf("commune"), ignType = "municipality")
        val street = PlaceResult("Rue", point, "Gap", "address", ignType = "street")
        val hamlet = PlaceResult("Les Roberts", point, "Ceillac", "poi", ignType = "locality")
        val summit = PlaceResult("Tête de la Courbe", point, "Ceillac", "poi", categories = listOf("sommet"))
        assertFalse(PlaceAdmission.providerPointConfirmable(commune))
        assertFalse(PlaceAdmission.providerPointConfirmable(street))
        assertFalse(PlaceAdmission.providerPointConfirmable(hamlet))
        assertTrue(PlaceAdmission.providerPointConfirmable(summit))
        assertEquals(PlacePrecision.FEATURE, PlaceAdmission.precision(summit))
    }

    @Test fun homonymsStayDistinctAndANameDoesNotInventWater() {
        val a = PlaceResult("Annecy, France", point, "Haute-Savoie", "poi", categories = listOf("commune"), ignType = "municipality")
        val b = PlaceResult("Annecy — Nouvelle-Écosse, France", GeoPoint(44.7, -63.6), "Nouvelle-Écosse", "poi", categories = listOf("commune"))
        assertTrue(PlaceAdmission.sharesAName(listOf(a, b)))
        assertFalse(PlaceAdmission.sharesAName(listOf(a)))
        val namedLake = PlaceResult("Lac Sainte-Anne", point, "Ceillac", "poi")
        assertFalse(PlaceAdmission.waterExtent(namedLake))
        assertTrue(PlaceAdmission.providerPointConfirmable(namedLake))
    }
}
