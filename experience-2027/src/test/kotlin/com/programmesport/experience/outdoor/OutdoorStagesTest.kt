package com.programmesport.experience.outdoor

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Décisions CV-OUTDOOR-6 et CV-OUTDOOR-13 : valeurs selon leur nature, heure seulement si elle est justifiée. */
class OutdoorStagesTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val nine = Instant.parse("2026-10-18T07:00:00Z").toEpochMilli()
    private fun at(h: Int, m: Int) = Instant.parse("2026-10-18T%02d:%02d:00Z".format(h - 2, m)).toEpochMilli()

    private fun points(declaredPause: Boolean = true) = listOfNotNull(
        StagePointInput2027("start", StageRole2027.START, "Départ", true, 0.0, nine, sunlightFr = "Plein jour"),
        StagePointInput2027("fontaine", StageRole2027.STAGE, "Fontaine", true, 4_200.0, at(10, 5), sunlightFr = "Plein jour"),
        StagePointInput2027("p1", StageRole2027.PAUSE, "Pause", true, 6_000.0, at(10, 40), declared = true, pauseSeconds = 600).takeIf { declaredPause },
        StagePointInput2027("col", StageRole2027.STAGE, "Col", true, 9_800.0, at(12, 30), sunlightFr = "Plein jour"),
        StagePointInput2027("end", StageRole2027.FINISH, "Arrivée", true, 12_400.0, at(13, 20)),
        StagePointInput2027("loin", StageRole2027.SUPPLY, "Source", false, null, null, declared = true),
    )

    private fun legs(colKind: FigureKind2027) = listOf(
        StageLegInput2027("start", "fontaine", 4_200.0, FigureKind2027.JUSTIFIED_ESTIMATE, 3_900.0),
        StageLegInput2027("fontaine", "p1", 1_800.0, FigureKind2027.JUSTIFIED_ESTIMATE, 1_500.0),
        StageLegInput2027("p1", "col", 3_800.0, colKind, 5_700.0, FigureCause2027.CLIMB_NOT_COUNTED),
        StageLegInput2027("col", "end", 2_600.0, FigureKind2027.JUSTIFIED_ESTIMATE, 2_900.0),
    )

    @Test fun anHourIsGivenOnlyWhileEveryDurationLeadingToItIsJustified() {
        val sc = OutdoorStages.scene(StagesInput2027(points(), legs(FigureKind2027.UNCERTAIN), zone))
        val byId = sc.rows.associateBy { it.id }
        assertEquals("Étapes et pauses", sc.titleFr)
        assertEquals("départ à 09:00", byId["start"]!!.timeFr)
        assertEquals("au départ", byId["start"]!!.placeFr)
        assertEquals("≈ 10:05", byId["fontaine"]!!.timeFr)
        assertEquals("à 4,2 km", byId["fontaine"]!!.placeFr)
        assertEquals("pause de 10 min", byId["p1"]!!.detailFr)
        assertEquals("après un tronçon incertain, plus d'heure", "heure non estimée", byId["col"]!!.timeFr)
        assertEquals("ni après", "heure non estimée", byId["end"]!!.timeFr)
        assertNull("pas de lumière du jour sans heure justifiée", byId["col"]!!.detailFr)
        val leg = sc.legs.single { it.toId == "col" }
        assertEquals("3,8 km · ≈ 1 h 35", leg.textFr)
        assertEquals("d'après votre allure, sans la montée", leg.noteFr)
        assertEquals(listOf("« Ravitaillement · Source » n'est pas sur le tracé : étape non retenue."), sc.refusedFr)
        assertTrue(byId["p1"]!!.removable); assertFalse(byId["col"]!!.removable)
        assertEquals("Effacer les étapes de ce parcours", sc.forgetFr)
        assertTrue(sc.rows.none { "oadbook" in it.titleFr })
    }

    @Test fun allJustifiedGivesEveryHourAndTheReachedStagesAreSaid() {
        val sc = OutdoorStages.scene(StagesInput2027(points(declaredPause = false).filter { !it.declared }, legs(FigureKind2027.JUSTIFIED_ESTIMATE).filter { it.toId != "p1" && it.fromId != "p1" } +
            StageLegInput2027("fontaine", "col", 5_600.0, FigureKind2027.JUSTIFIED_ESTIMATE, 7_000.0), zone),
            states = mapOf("fontaine" to StageState2027.REACHED), nextId = "col")
        val byId = sc.rows.associateBy { it.id }
        assertEquals("≈ 12:30", byId["col"]!!.timeFr)
        assertEquals("Atteinte", byId["fontaine"]!!.stateFr)
        assertTrue(byId["col"]!!.next)
        assertNull("rien d'ajouté : rien à effacer", sc.forgetFr)
    }

    @Test fun onlyStartAndFinishSayHowToAddAStage() {
        val sc = OutdoorStages.scene(StagesInput2027(points().filter { it.role == StageRole2027.START || it.role == StageRole2027.FINISH }, emptyList(), zone))
        assertEquals(OutdoorStages.EMPTY_FR, sc.emptyFr)
        val actions = OutdoorStages.pausedActions(positionKnown = false)
        assertEquals(listOf("Ajouter une pause ici", "Ajouter un ravitaillement ici"), actions.map { it.labelFr })
        assertTrue(actions.none { it.enabled })
        assertEquals(OutdoorStages.NO_POSITION_FR, actions.first().disabledFr)
        assertEquals("Pause ajoutée", OutdoorStages.receiptFr(StagesIntent2027.AddPauseHere))
    }

    @Test fun figuresCarryTheirNatureAndDurationsAreRoundedToFiveMinutes() {
        assertEquals("12,4 km", RouteFigures.distanceFr(FigureKind2027.MEASURED, 12_400.0).valueFr)
        val straight = RouteFigures.distanceFr(FigureKind2027.UNCERTAIN, 12_400.0, FigureCause2027.STRAIGHT_SEGMENT)
        assertEquals("≈ 12,4 km", straight.valueFr); assertEquals(RouteFigures.STRAIGHT_NOTE_FR, straight.noteFr)
        assertEquals("≈ 3 h 10", RouteFigures.durationFr(FigureKind2027.JUSTIFIED_ESTIMATE, 11_350.0, basisFr = "marche").valueFr)
        assertEquals("marche", RouteFigures.durationFr(FigureKind2027.JUSTIFIED_ESTIMATE, 11_350.0, basisFr = "marche").noteFr)
        val none = RouteFigures.durationFr(FigureKind2027.NOT_CALCULABLE, null, FigureCause2027.CLIMB_TOO_STEEP)
        assertEquals("non estimée", none.valueFr); assertEquals("la montée compte trop pour une allure de plat", none.noteFr)
        assertEquals("5 min", RouteFigures.clockFr(40.0))
        assertEquals("1 h", RouteFigures.clockFr(3_590.0))
        assertEquals("durée approximative", RouteFigures.durationFr(FigureKind2027.UNCERTAIN, 600.0, FigureCause2027.UNKNOWN).noteFr)
        listOf("hystérésis", "corde", "levé", "géométrie").forEach { w ->
            FigureCause2027.values().forEach { c -> assertFalse(w in (RouteFigures.missingFr(c) ?: "") + RouteFigures.uncertainFr(c)) }
        }
    }
}
