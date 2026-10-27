package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Provenance réelle des fournisseurs déjà en place. Pas un nouveau relief. */
class AtlasProvenanceTest {
    private val denial = "Relief synthétique de test. Pas une source IGN."

    @Test fun aRealProviderPhraseEstablishesAndAFreeSentenceDoesNot() {
        assertTrue(AtlasProvenance.establishes(IgnRelief.SOURCE_FR))
        val tile = CopernicusDem.source("Copernicus_DSM_COG_10_N45_00_E006_00_DEM", "2026-10-20", "2026-10-27")
        assertTrue(AtlasProvenance.establishes(tile))
        val terra = Terrarium.source(12, 1, 2, "eudem", "2026-10-20", "2026-10-27")
        assertTrue(AtlasProvenance.establishes(terra))
        assertEquals(AtlasProvenance.Standing.ESTABLISHED, AtlasProvenance.altitudeOf(listOf(IgnRelief.SOURCE_FR)).standing)

        assertFalse(AtlasProvenance.establishes("sortie.gpx"))
        assertFalse(AtlasProvenance.establishes("imports/sortie.gpx"))
        assertFalse(AtlasProvenance.establishes("trace.fit"))
        assertFalse(AtlasProvenance.establishes(denial))
        assertFalse(AtlasProvenance.establishes("relief synthétique"))
        assertFalse(AtlasProvenance.establishes("Le relief est connu, déclaration non vérifiée."))
        assertFalse(AtlasProvenance.establishes("altitude barométrique de l'enregistrement"))
        assertFalse(AtlasProvenance.establishes("relief IGN"))
        assertFalse(AtlasProvenance.establishes("MNT"))
        assertFalse(AtlasProvenance.establishes(null))
        assertFalse(AtlasProvenance.establishes(""))
        assertFalse(AtlasProvenance.establishes("IGN RGE ALTI, fixture de test. Échantillons, pas une interpolation."))
        assertFalse(AtlasProvenance.establishes("$denial ${IgnRelief.SOURCE_FR}"))
        assertEquals(AtlasProvenance.Standing.ABSENT, AtlasProvenance.altitudeOf(emptyList()).standing)
        assertEquals(AtlasProvenance.Standing.UNCERTAIN, AtlasProvenance.altitudeOf(listOf("sortie.gpx")).standing)
    }

    @Test fun theServiceNoteIsTheIgnPhraseAndARoutingDisclaimerIsNot() {
        val noted = route(listOf(IgnRelief.PROFILE_NOTE_FR))
        assertEquals(IgnRelief.SOURCE_FR, AtlasRun.reliefPhrase(noted, "sortie.gpx"))
        assertEquals(IgnRelief.SOURCE_FR, AtlasRun.reliefPhrase(noted, denial))
        val routing = route(
            listOf("L'altitude des points vient du profil de routage, pas du relief IGN. Ce n'est pas un dénivelé de corridor."),
        )
        assertEquals("sortie.gpx", AtlasRun.reliefPhrase(routing, "sortie.gpx"))
        assertFalse(AtlasProvenance.establishes(AtlasRun.reliefPhrase(routing, "dénivelé estimé depuis quelque part")))
        assertNull(AtlasRun.reliefPhrase(route(emptyList()), "  "))
    }

    @Test fun partialOrContradictoryReliefDoesNotInventAGrade() {
        val points = climb()
        val hole = points.mapIndexed { index, point ->
            if (index == 4) CellAltitude(null, "Aucune tuile pour cet emplacement. Trou conservé. Ce n'est pas une altitude zéro.")
            else CellAltitude(point.elevation, IgnRelief.SOURCE_FR)
        }
        val partial = AtlasSegmentEffort.ofPoints(points, hole, segmentM = 5_000.0)
        assertNull(partial.ascentM)
        assertTrue(partial.notes.any { it.contains("Trou de relief") })

        val clash = points.map { CellAltitude(it.elevation!! + 30.0, IgnRelief.SOURCE_FR) }
        val contradicted = AtlasSegmentEffort.ofPoints(points, clash, segmentM = 5_000.0)
        assertNull(contradicted.effortSeconds)
        assertTrue(contradicted.notes.any { it.contains("contradictoire") })

        val fileCells = points.map { CellAltitude(it.elevation, "sortie.gpx") }
        val unnamed = AtlasSegmentEffort.ofPoints(points.map { it.copy(elevation = null) }, fileCells, segmentM = 5_000.0)
        assertNull(unnamed.segments.single().meanGradePercent)
        assertTrue(unnamed.notes.any { it.contains("pas une provenance") })
    }

    private fun route(notes: List<String>) = RunningRoute(
        id = "n",
        name = "n",
        origin = GeoPoint(45.0, 6.0),
        points = listOf(GeoPoint(45.0, 6.0), GeoPoint(45.01, 6.0)),
        distanceM = 1_000.0,
        requestedDistanceM = null,
        durationEstimateSeconds = null,
        mode = RunMode.TRAIL,
        computedAt = 0L,
        notes = notes,
        closed = false,
        travel = TravelMode.RUN,
        shape = RouteShape.POINT_TO_POINT,
    )

    private fun climb(): List<GeoPoint> {
        val points = ArrayList<GeoPoint>(6)
        var here = GeoPoint(45.0, 6.0, 200.0)
        points += here
        repeat(5) {
            here = RouteMath.destination(here, 100.0, 90.0).copy(elevation = here.elevation!! + 10.0)
            points += here
        }
        return points
    }
}
