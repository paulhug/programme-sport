package com.programmesport.experience.timeline

import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.actions.ActionPresentation
import com.programmesport.experience.outdoor.AtlasReading
import com.programmesport.experience.outdoor.AtlasRibbon
import com.programmesport.experience.outdoor.FollowVerdict
import com.programmesport.experience.outdoor.GhostKind
import com.programmesport.experience.outdoor.GhostMark
import com.programmesport.experience.outdoor.RibbonSegment
import com.programmesport.experience.outdoor.SegmentState
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/**
 * FIXTURES SYNTHÉTIQUES DE TEST — aucune de ces valeurs n'est une donnée sportive réelle ni un résultat de moteur.
 * Elles éprouvent la présentation de P4 (action), P6 (avenirs comparés) et P9 (ruban Atlas) en attendant l'intégration.
 */
class SyntheticSurfacesTest {
    private fun ev(id: String, day: Int, nature: Nature, minutes: Long, title: String = "Séance $id") = TimelineEvent(id, nature,
        0L, LocalDate.of(2026, 11, day), Lane.RUN, title, "", "SportPlanner.plan",
        if (nature == Nature.PLANNED) TimelineRef.PlannedRef(id) else TimelineRef.ProposalRef(null, false), minutes * 60)
    private val base = FutureArm("inchangee", "Tel qu'il est", "Engagements datés",
        listOf(ev("judo-3", 3, Nature.PLANNED, 90, "Judo"), ev("run-4", 4, Nature.PROPOSED, 45, "Footing"), ev("judo-10", 10, Nature.PLANNED, 90, "Judo")),
        listOf("Force" to 40), listOf("Semi" to "couvert"), null, "Coach.build · SportPlanner.plan")

    @Test fun twoFuturesDivergeWithTheirReasonsReadFromTheArms() {
        val suspended = base.copy(id = "suspendre", labelFr = "Suspendre le judo du 10",
            dated = base.dated.filter { it.id != "judo-10" } + ev("run-11", 11, Nature.PROPOSED, 60, "Sortie longue"),
            goalsFr = listOf("Semi" to "non couvert aujourd'hui"), conditional = emptyList())
        val s = FutureComparison.compare(base, suspended)
        assertTrue(s.divergences.any { it.textFr.startsWith("Retiré : Judo") })
        assertTrue(s.divergences.any { it.textFr.startsWith("Ajouté : Sortie longue") })
        assertTrue(s.divergences.any { it.textFr == "Semi : couvert → non couvert aujourd'hui" })
        assertTrue(s.divergences.any { it.textFr == "Propositions sans date : 1 → 0" })
        assertEquals(2, s.weeks.size)
        assertTrue(s.base.computable && s.alt.computable)
        assertTrue(FutureComparison.compare(base, base.copy(id = "same")).identical)
    }

    @Test fun aRefusedHypothesisIsNotComputableAndDrawsNothing() {
        val refused = base.copy(id = "conflit", labelFr = "Contradictoire", dated = emptyList(), conditional = emptyList(), goalsFr = emptyList(),
            refusedFr = "L'échéance ne peut pas être à la fois déplacée et fixée.", calendarFr = "Hypothèse refusée : aucun calendrier calculé.")
        val s = FutureComparison.compare(base, refused)
        assertFalse(s.alt.computable)
        assertTrue(s.alt.weeks.isEmpty())
        assertEquals(1, s.divergences.size)
        assertTrue(s.divergences.single().textFr.startsWith("Hypothèse refusée"))
    }

    @Test fun anActionReadsAsBeforeAfterWithoutRevisionJargon() {
        val facts = ActionPresentation.fromDraftStrings("pause_goal", "Semi en 1 h 50 : actif", "État : en pause ; autres champs conservés.")
        val v = ActionPresentation.prepared(facts)
        assertEquals(ActionPhase.PREPARED, v.phase)
        assertFalse(v.writes)
        assertEquals("Mettre en pause l'objectif", v.verbFr)
        assertEquals("Semi en 1 h 50", v.objectFr)
        assertEquals("actif", v.changes.single().beforeFr)
        assertEquals("en pause", v.changes.single().afterFr)
        assertEquals("Conservés : autres champs.", v.keptFr)
        assertFalse("aucun numéro de révision", v.provenanceFr.contains("révision"))
        val cancel = ActionPresentation.fromDraftStrings("cancel_planned_activity", "run · 27/10/2026 18:30 (Europe/Paris) : prévue",
            "État : annulée ; date, unités, sources et contenu conservés.")
        assertEquals("run · 27/10/2026 18:30", cancel.objectFr)
        assertEquals("annulée", cancel.changes.single().afterFr)
        val done = ActionPresentation.done(v, "Objectif mis en pause.")
        assertTrue(done.writes); assertEquals(8, done.undoSecondsLeft)
        assertNull(ActionPresentation.tick(done, 0).undoSecondsLeft)
        assertTrue(ActionPresentation.undone(done).receiptFr!!.contains("actif"))
        assertEquals("L'objet a changé depuis l'aperçu.", ActionPresentation.refused(v, "L'objet a changé depuis l'aperçu.").refusedFr)
    }

    @Test fun theAtlasRibbonProvesOnlyWhatTheTraceShowsAndTheGhostSpeaksOnlyWhenMeasured() {
        val segs = listOf(
            RibbonSegment("r#0#0", 0.0, 1000.0, 1000.0, 0.0, 300, 2.0, emptyList()),
            RibbonSegment("r#1#1000", 1000.0, 2000.0, 400.0, 0.0, 140, 6.0, emptyList()),
            RibbonSegment("r#2#2000", 2000.0, 3000.0, 0.0, 0.0, null, null, listOf("Moins de deux points précis")),
            RibbonSegment("r#3#3000", 3000.0, 3500.0, 0.0, 450.0, null, -3.0, emptyList()),
        )
        assertEquals(listOf(SegmentState.FOLLOWED, SegmentState.PARTIAL, SegmentState.UNPROVEN, SegmentState.REVERSED), segs.map(AtlasRibbon::state))
        val reading = AtlasReading("Boucle synthétique", 3500.0, FollowVerdict.NOT_THE_SAME, 1400.0, 450.0, null, segs, listOf("Trou de temps entre deux points acceptés."),
            GhostMark(GhostKind.DIFFERENT_PATH, 1400.0, null, "Parcours différent ou incomplet.", "la sortie du 12 octobre"))
        assertTrue(AtlasRibbon.summaryFr(reading).contains("1 tronçon sans preuve"))
        assertTrue(AtlasRibbon.ghostFr(reading.ghost!!).startsWith("Pas d'écart annoncé"))
        assertEquals("12 s d'avance sur la sortie du 12 octobre", AtlasRibbon.ghostFr(GhostMark(GhostKind.TIME_DELTA, 800.0, -12, "", "la sortie du 12 octobre")))
        assertEquals("temps actif non prouvé", AtlasRibbon.activeFr(null))
    }
}
