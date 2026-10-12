package com.programmesport.experience.outdoor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Faits synthétiques. Aucun géocodage, aucun fichier de carte. */
class OutdoorPlanningTest {
    @Test fun homonymsAreNotChosenAutomatically() {
        val scene = OutdoorPlanning.places("Annecy", PlanningPhase.READY, listOf(
            PlaceHit("a", "Annecy", "Haute-Savoie, France", "commune"),
            PlaceHit("b", "Annecy", "Nouvelle-Écosse, Canada", "commune"),
        ), chosenId = null)
        assertEquals("Plusieurs lieux portent ce nom", scene.headlineFr)
        assertTrue(scene.detailFr.contains("pas retenu"))
        assertTrue(scene.lines.all { !it.chosen })
    }

    @Test fun aMissingAreaIsSaid() {
        val line = OutdoorPlanning.places("Col", PlanningPhase.READY, listOf(PlaceHit("c", "Col", "  ", null)), null).lines.single()
        assertTrue(line.subtitleFr.contains("Situation non reçue"))
        assertTrue(line.subtitleFr.contains("Type de lieu non reçu"))
    }

    @Test fun aFailedSearchDoesNotInventAPlace() {
        val scene = OutdoorPlanning.places("Lyon", PlanningPhase.FAILED, emptyList(), null)
        assertTrue(scene.retryable)
        assertTrue(scene.lines.isEmpty())
        assertFalse(scene.detailFr.contains("0"))
    }

    @Test fun anUnknownStageBlocksTheTotal() {
        val scene = OutdoorPlanning.route(listOf(
            RouteStageInput("1", "Vers le lac", StageKind.LINK, 1, 4_200.0),
            RouteStageInput("2", "Tour", StageKind.LOOP, 2, null),
            RouteStageInput("3", "Retour", StageKind.OUT_AND_BACK, 0, 3_000.0),
        ))
        assertNull(scene.totalFr)
        assertTrue(scene.detailFr.contains("ne sont pas additionnées"))
        assertTrue(scene.lines[1].subtitleFr.contains("distance inconnue"))
        assertTrue(scene.lines[2].subtitleFr.contains("répétition non reçue"))
        assertFalse(scene.lines[2].subtitleFr.contains("3"))
        assertFalse(scene.lines[0].canMoveUp)
        assertFalse(scene.lines[2].canMoveDown)
    }

    @Test fun aReceivedTotalIsNotRecalculated() {
        val scene = OutdoorPlanning.route(listOf(RouteStageInput("1", "Boucle", StageKind.LOOP, 3, 2_000.0)))
        assertEquals(OutdoorScenes.km(2_000.0), scene.totalFr)
        assertFalse(scene.detailFr.contains("6"))
    }

    @Test fun anAbsentZoneIsNotAZeroFile() {
        val scene = OutdoorPlanning.zones(PlanningPhase.READY, listOf(
            ZoneInput("z", "Vercors", ZoneState.ABSENT, 0),
            ZoneInput("y", "Belledonne", ZoneState.STALE, 2_500_000),
        ))
        assertFalse(scene.lines[0].subtitleFr.contains("0"))
        assertTrue(scene.lines[1].subtitleFr.contains("2,5\u00A0Mo"))
    }

    @Test fun aFailedPreparationKeepsTheZones() {
        val scene = OutdoorPlanning.zones(PlanningPhase.FAILED, listOf(ZoneInput("z", "Chartreuse", ZoneState.READY, null)))
        assertTrue(scene.retryable)
        assertEquals(1, scene.lines.size)
        assertFalse(scene.lines.single().subtitleFr.contains("Mo"))
    }

    @Test fun onePlaceIsNamedAndNotChosenForThePerson() {
        val scene = OutdoorPlanning.places("Lyon", PlanningPhase.READY, listOf(PlaceHit("lyon", "Lyon", "Rhône", "commune")), null)
        assertEquals("Lyon", scene.headlineFr)
        assertFalse(scene.lines.single().chosen)
        assertFalse(scene.retryable)
    }

    @Test fun aReadingSearchDoesNotInventARetry() {
        val scene = OutdoorPlanning.places("Gap", PlanningPhase.READING, emptyList(), null)
        assertEquals("Recherche en cours", scene.headlineFr)
        assertEquals("Recherche de «\u00A0Gap\u00A0».", scene.detailFr)
        assertFalse(scene.detailFr.contains("« "))
        assertFalse(scene.detailFr.contains(" »"))
        assertFalse(scene.retryable)
        assertTrue(scene.lines.isEmpty())
    }

    @Test fun anEmptyRouteDoesNotInventADistance() {
        val scene = OutdoorPlanning.route(emptyList())
        assertNull(scene.totalFr)
        assertTrue(scene.lines.isEmpty())
        assertTrue(scene.detailFr.contains("Aucune distance"))
    }

    @Test fun aSinglePartUsesTheSingularAndCannotMove() {
        val scene = OutdoorPlanning.route(listOf(RouteStageInput("1", "Liaison", StageKind.LINK, 1, 1_500.0)))
        assertEquals("Itinéraire en 1 partie", scene.headlineFr)
        assertFalse(scene.lines.single().canMoveUp)
        assertFalse(scene.lines.single().canMoveDown)
        assertEquals("1,5 km", scene.totalFr)
    }

    @Test fun aBadDistanceBlocksTheTotal() {
        val scene = OutdoorPlanning.route(listOf(
            RouteStageInput("1", "Montée", StageKind.LINK, 1, Double.NaN),
            RouteStageInput("2", "Descente", StageKind.LINK, 1, -20.0),
        ))
        assertNull(scene.totalFr)
        assertTrue(scene.lines.all { it.subtitleFr.contains("distance inconnue") })
        assertTrue(scene.lines[0].canMoveDown)
        assertFalse(scene.lines[1].canMoveDown)
    }
}
