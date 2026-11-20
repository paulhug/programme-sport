package com.programmesport.adaptive

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.programmesport.GeoPoint
import com.programmesport.OsmPlaces
import com.programmesport.RouteMath
import com.programmesport.osmdata.LocalOsmIndex
import com.programmesport.osmdata.OsmLocalSchema
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Faits lus dans une base locale synthétique : lieu et chemin au point touché, revêtement et éclairage d'un tracé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalFactsTest {
    private val origin = GeoPoint(44.50, 6.50)
    private val area = OsmPlaces.Box(44.0, 6.0, 45.0, 7.0)

    /** Un sentier de gravier éclairé au nord du départ (1 km), puis une route asphaltée vers l'est (1 km). */
    private fun database(): SQLiteDatabase {
        val db = SQLiteDatabase.create(null); OsmLocalSchema.create(db)
        fun way(osm: Long, highway: String, surface: String?, sac: String?, lit: String?, pts: List<GeoPoint>) = db.insert("paths", null, ContentValues().apply {
            put("osm_id", osm); put("highway", highway); put("surface", surface); put("sac_scale", sac); put("lit", lit); put("name", "Chemin $osm")
            val mid = pts[pts.size / 2]; put("cell", OsmLocalSchema.cell(mid.lat, mid.lon))
            put("min_lat", pts.minOf { it.lat }); put("min_lon", pts.minOf { it.lon }); put("max_lat", pts.maxOf { it.lat }); put("max_lon", pts.maxOf { it.lon })
            put("length_m", 1000.0); put("geometry", pts.joinToString(";") { "%.5f,%.5f".format(java.util.Locale.ROOT, it.lat, it.lon) })
        })
        val north = (0..50).map { RouteMath.destination(origin, it * 20.0, 0.0) }
        val east = (0..50).map { RouteMath.destination(origin, it * 20.0, 90.0) }
        way(1, "path", "gravel", "mountain_hiking", "yes", north)
        way(2, "residential", "asphalt", null, "no", east)
        db.insert("places", null, ContentValues().apply {
            put("osm", "n1"); put("kind", "CAFE"); put("name", "Café du col"); put("lat", 44.5003); put("lon", 6.5003); put("cell", OsmLocalSchema.cell(44.5003, 6.5003))
            put("opening_hours", "Mo-Su 08:00-19:00"); put("access", "customers"); put("fee", "yes"); put("extra", "surface=paved;lit=yes")
        })
        return db
    }
    private fun index(db: SQLiteDatabase) = LocalOsmIndex { listOf(db to area) }

    @Test fun aTouchedPointGetsTheNearestPlaceAndPathFacts() {
        val facts = index(database()).facts(GeoPoint(44.5003, 6.5003))!!
        assertEquals("Café du col", facts.place!!.name); assertEquals("Mo-Su 08:00-19:00", facts.place!!.openingHours)
        assertEquals("customers", facts.place!!.access); assertEquals("yes", facts.place!!.fee)
        assertEquals("paved", facts.place!!.surface); assertEquals("yes", facts.place!!.lit)
        val onGravel = index(database()).facts(RouteMath.destination(origin, 300.0, 0.0))!!
        assertNull("rien d'autre que le sentier", onGravel.place)
        assertEquals("gravel", onGravel.path!!.surface); assertEquals("mountain_hiking", onGravel.path!!.sacScale); assertEquals("yes", onGravel.path!!.lit)
    }

    @Test fun nothingNearbyIsAnEmptyAnswerAndNoCoverageIsNull() {
        val index = index(database())
        assertTrue(index.facts(GeoPoint(44.60, 6.60))!!.isEmpty)
        assertNull("hors couverture : on ne sait rien, on ne dit pas « rien »", index.facts(GeoPoint(10.0, 10.0)))
    }

    @Test fun aRouteOnGravelIsUnpavedAndLit() {
        val route = (0..40).map { RouteMath.destination(origin, it * 20.0, 0.0) }
        val r = index(database()).routeSurface(route)!!
        assertEquals(1.0, r.unpavedShare!!, 0.01); assertEquals(1.0, r.litShare!!, 0.01)
        assertTrue(r.matchedShare > 0.95); assertTrue(r.knownSurfaceShare > 0.95)
    }

    @Test fun aMixedRouteGetsItsShareAndAnUnknownRouteStaysUnknown() {
        val half = (0..20).map { RouteMath.destination(origin, it * 20.0, 0.0) } + (1..20).map { RouteMath.destination(origin, it * 20.0, 90.0) }
        val mixed = index(database()).routeSurface(half)!!
        assertTrue("environ la moitié sans bitume : ${mixed.unpavedShare}", mixed.unpavedShare!! in 0.35..0.65)
        val elsewhere = (0..20).map { RouteMath.destination(origin, 3_000.0 + it * 20.0, 180.0) }
        val none = index(database()).routeSurface(elsewhere)!!
        assertNull(none.unpavedShare); assertNull(none.litShare); assertEquals(0.0, none.matchedShare, 0.0)
        assertNull("aucune région : null", index(database()).routeSurface(listOf(GeoPoint(10.0, 10.0), GeoPoint(10.01, 10.0))))
    }
}
