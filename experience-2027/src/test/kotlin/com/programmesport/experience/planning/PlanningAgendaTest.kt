package com.programmesport.experience.planning

import com.programmesport.experience.planning.PlanningFixture.at
import com.programmesport.experience.planning.PlanningFixture.date
import com.programmesport.experience.planning.PlanningFixture.day
import com.programmesport.experience.planning.PlanningFixture.input
import com.programmesport.experience.planning.PlanningFixture.occ
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** L'agenda du planning vivant (décisions §A) sur un planning SYNTHÉTIQUE ([PlanningFixture]). */
class PlanningAgendaTest {
    private val scene = PlanningAgenda.scene(input)
    private fun dayOf(title: String) = scene.days.single { it.titleFr == title }

    @Test fun daysAreGroupedTodayTomorrowThenShortDatesAndEmptyDaysSaySo() {
        // Hier n'apparaît que parce qu'une activité y est faite ; puis les quatorze jours de l'horizon.
        assertEquals(15, scene.days.size)
        assertEquals(listOf("Hier", "Aujourd'hui", "Demain", "jeu. 22 oct.", "ven. 23 oct.", "sam. 24 oct."), scene.days.take(6).map { it.titleFr })
        assertEquals("lun. 2 nov.", scene.days.last().titleFr)
        assertTrue(dayOf("Aujourd'hui").isToday)
        assertEquals("Rien de prévu", dayOf("ven. 23 oct.").emptyFr)
        assertNull(dayOf("sam. 24 oct.").emptyFr)
        assertNull(scene.emptyFr)
        // Sans hier, l'agenda commence aujourd'hui.
        val noPast = PlanningAgenda.scene(input.copy(activities = emptyList()))
        assertEquals("Aujourd'hui", noPast.days.first().titleFr)
        assertEquals(14, noPast.days.size)
    }

    @Test fun aPlannedCourseIsNeverDoneWithoutAJournalActivity() {
        val judo = dayOf("Aujourd'hui").rows.single() as PlannedRow
        assertEquals("Judo", judo.titleFr)
        assertEquals("18:30\u00A0–\u00A020:00", judo.timeFr)
        assertEquals("Prévu", judo.natureFr)
        assertEquals(PlannedState.ON, judo.state)
        // Même l'heure passée, sans activité, le cours reste « Prévu ».
        val evening = PlanningAgenda.scene(input.copy(nowAt = at("2026-10-20T21:00")))
        assertTrue(evening.days.single { it.isToday }.rows.single() is PlannedRow)
        // Une course faite à 18:40 ne confirme pas un Judo : deux lignes, deux natures.
        val otherSport = DoneActivity2027("a", "run", "Course à pied", at("2026-10-20T18:40"), 1800, 1800)
        val two = PlanningAgenda.scene(input.copy(activities = listOf(otherSport))).days.single { it.isToday }.rows
        assertEquals(listOf(PlannedRow::class, DoneRow::class), two.map { it::class })
        assertEquals(listOf("Prévu", "Fait · 30 min"), two.map { it.natureFr })
        // Une activité de judo à 18:34 confirme le cours : une seule ligne, « Fait », durée mesurée.
        val judoDone = DoneActivity2027("b", "martial_arts", "Arts martiaux", at("2026-10-20T18:34"), 88 * 60L, null)
        val row = PlanningAgenda.scene(input.copy(activities = listOf(judoDone))).days.single { it.isToday }.rows.single() as DoneRow
        assertEquals("Judo", row.titleFr)
        assertEquals("Fait · 1 h 28", row.natureFr)
        assertEquals("18:34\u00A0–\u00A020:02", row.timeFr)
        assertEquals("judo-tue", row.engagementId)
    }

    @Test fun anActivityDoneYesterdayIsDoneWithItsMeasuredDuration() {
        val done = dayOf("Hier").rows.single() as DoneRow
        assertEquals("Course à pied", done.titleFr)
        assertEquals("Fait · 52 min", done.natureFr)
        assertEquals("18:05\u00A0–\u00A019:00", done.timeFr)
    }

    @Test fun aCancelledCourseStaysVisibleStruckWithRestore() {
        val row = dayOf("jeu. 22 oct.").rows.single() as PlannedRow
        assertEquals(PlannedState.CANCELLED, row.state)
        assertEquals("Annulé ce jour-là", row.natureFr)
        assertEquals("Rétablir", row.restoreFr)
        assertEquals(day(date(10, 22)), row.occurrenceDay)
        val sheet = PlanningAgenda.courseSheet(row, input)
        assertEquals(listOf("Rétablir ce jour-là"), sheet.dayActions.map { it.labelFr })
        assertEquals("Annulé ce jour-là", sheet.stateFr)
        val intent = PlanningAgenda.intentFor(row, CourseAction.RESTORE_DAY, PlanningFixture.ids)
        assertEquals(PlanningIntent.RestoreOn("judo-thu", day(date(10, 22))), intent)
        val restored = PlanningPrototype.reduce(input, intent!!)
        val back = PlanningAgenda.scene(restored).days.single { it.titleFr == "jeu. 22 oct." }.rows.single() as PlannedRow
        assertEquals(PlannedState.ON, back.state)
        assertEquals("Prévu", back.natureFr)
        assertNull(back.restoreFr)
        assertEquals("Judo rétabli jeu. 22 oct.", PlanningReceipts.of(intent, input.engagements, PlanningFixture.ZONE).textFr)
    }

    @Test fun cancellingTodayGivesTheDecisionReceiptAndAnUndo() {
        val judo = dayOf("Aujourd'hui").rows.single() as PlannedRow
        val sheet = PlanningAgenda.courseSheet(judo, input)
        assertEquals("Ce jour-là seulement", sheet.dayGroupFr)
        assertEquals(listOf("Annuler ce jour-là", "Déplacer ce jour-là"), sheet.dayActions.map { it.labelFr })
        assertEquals("Tous les cours", sheet.allGroupFr)
        assertEquals(listOf("Modifier", "Suspendre", "Arrêter ce cours"), sheet.allActions.map { it.labelFr })
        assertEquals("Les séances passées restent dans votre journal.", sheet.endConfirmFr)
        val cancel = PlanningAgenda.intentFor(judo, CourseAction.CANCEL_DAY, { "x-new" }) as PlanningIntent.CancelOn
        assertEquals(PlanningIntent.CancelOn("judo-tue", day(date(10, 20)), "x-new"), cancel)
        val receipt = PlanningReceipts.of(cancel, input.engagements, PlanningFixture.ZONE)
        assertEquals("Judo annulé mar. 20 oct.", receipt.textFr)
        assertEquals(PlanningIntent.Undo(cancel), receipt.undo)
        // Après le recalcul de Codex, le reçu dit ce qui a bougé.
        val replaced = PlanningFixture.run.copy(slot = FreeSlot2027(day(date(10, 22)), 18 * 60 + 30, 30))
        assertEquals("Judo annulé mar. 20 oct. · Une séance a été replacée jeudi",
            PlanningReceipts.of(cancel, input.engagements, PlanningFixture.ZONE, listOf(PlanningFixture.run), listOf(replaced)).textFr)
        // Arrêter s'est confirmé avant : aucun « Annuler » trompeur.
        assertNull(PlanningReceipts.of(PlanningIntent.End("judo-tue"), input.engagements, PlanningFixture.ZONE).undo)
    }

    @Test fun aMovedCourseShowsAtItsNewMomentAndSaysWhenItWasPlanned() {
        val moved = input.copy(occurrences = input.occurrences.map {
            if (it.engagementId == "judo-tue" && it.startAt == at("2026-10-27T18:30")) occ(PlanningFixture.judoTue, date(10, 27), movedTo = at("2026-10-28T19:00")) else it
        })
        val s = PlanningAgenda.scene(moved)
        assertTrue(s.days.single { it.titleFr == "mar. 27 oct." }.rows.isEmpty())
        val row = s.days.single { it.titleFr == "mer. 28 oct." }.rows.single() as PlannedRow
        assertEquals(PlannedState.MOVED, row.state)
        assertEquals("19:00\u00A0–\u00A020:30", row.timeFr)
        assertEquals("Déplacé · prévu mar. 18:30", row.natureFr)
        assertEquals(day(date(10, 27)), row.occurrenceDay)
        assertEquals(listOf("Rétablir ce jour-là"), PlanningAgenda.courseSheet(row, moved).dayActions.map { it.labelFr })
        // Le formulaire « Déplacer » écrit une exception MOVED au jour d'origine.
        val judo = dayOf("Aujourd'hui").rows.single() as PlannedRow
        val draft = PlanningForm.moveDraftOf(judo, PlanningFixture.ZONE)
        assertEquals(MoveDraft("20/10/2026", "18:30"), draft)
        val intent = PlanningForm.toMove(MoveDraft("21/10", "19:00"), judo, PlanningFixture.judoTue, PlanningFixture.today, { "x-m" })!!
        assertEquals(PlanningIntent.MoveOn("judo-tue", day(date(10, 20)), day(date(10, 21)), 19 * 60, "x-m"), intent)
        assertEquals("Judo déplacé au mer. 21 oct. · 19:00", PlanningReceipts.of(intent, input.engagements, PlanningFixture.ZONE).textFr)
        val after = PlanningAgenda.scene(PlanningPrototype.reduce(input, intent))
        assertTrue(after.days.single { it.isToday }.rows.isEmpty())
        val wed = after.days.single { it.titleFr == "Demain" }.rows
        assertEquals(listOf("Footing facile", "Judo"), wed.map { it.titleFr })
        assertEquals("Déplacé · prévu mar. 18:30", (wed[1] as PlannedRow).natureFr)
    }

    @Test fun aProposedSessionSaysWhyThisSlotWithLocalDates() {
        val p = dayOf("Demain").rows.single() as ProposedRow
        assertEquals("Footing facile", p.titleFr)
        assertEquals("17:00\u00A0–\u00A017:45", p.timeFr)
        assertEquals("Proposée par le Coach", p.natureFr)
        assertEquals("Course · 45 min", p.detailFr)
        assertEquals("Pourquoi ce créneau ?", p.whyFr)
        assertEquals("Séance complémentaire pour l'objectif 10 km en 50 min, placée le mer. 21 oct. à 17:00 : créneau libre en dehors de vos engagements.", p.reasonFr)
        assertFalse(p.reasonFr.contains("2026-"))
        assertFalse(p.startable)
        val sheet = PlanningAgenda.proposalSheet(p, input)
        assertNull(sheet.startFr)
        assertEquals("Le Coach la replace si vos cours changent.", sheet.noteFr)
        assertEquals("Demain · 17:00\u00A0–\u00A017:45", sheet.subtitleFr)
        // Le jour même, « Commencer ».
        val sameDay = PlanningAgenda.scene(input.copy(nowAt = at("2026-10-21T08:00"))).days.single { it.isToday }.rows.single() as ProposedRow
        assertEquals("Commencer", PlanningAgenda.proposalSheet(sameDay, input.copy(nowAt = at("2026-10-21T08:00"))).startFr)
    }

    @Test fun unplacedSessionsAreSaidNeverSilent() {
        val u = scene.unplaced!!
        assertEquals("1 séance non placée", u.countFr)
        assertEquals("Pourquoi ?", u.whyFr)
        assertEquals(listOf(PlanningFixture.UNSERVED), u.reasonsFr)
        val two = PlanningAgenda.scene(input.copy(discarded = listOf("Conflit de créneaux le 2026-10-24 : Natation club et Judo se chevauchent.", PlanningFixture.UNSERVED)))
        assertEquals("2 séances non placées", two.unplaced!!.countFr)
        assertEquals("Conflit de créneaux le sam. 24 oct. : Natation club et Judo se chevauchent.", two.unplaced!!.reasonsFr.first())
        assertNull(PlanningAgenda.scene(input.copy(discarded = emptyList())).unplaced)
    }

    @Test fun todayLineAndThisWeek() {
        assertEquals("Ce soir : Judo · 18:30\u00A0–\u00A020:00", PlanningAgenda.todayLine(input))
        assertNull(PlanningAgenda.todayLine(input.copy(nowAt = at("2026-10-20T20:30"))))
        assertNull(PlanningAgenda.todayLine(input.copy(nowAt = at("2026-10-21T08:00"))))
        val week = PlanningAgenda.week(scene)
        assertEquals("Cette semaine", week.titleFr)
        assertEquals("Voir le planning", week.openFr)
        assertEquals(listOf("Aujourd'hui", "Demain", "jeu. 22 oct."), week.days.map { it.titleFr })
    }

    @Test fun suspendingHidesOccurrencesKeepsAResumeLineAndResumeBringsThemBack() {
        val suspended = PlanningPrototype.reduce(input, PlanningIntent.Suspend("swim-sat"))
        val s = PlanningAgenda.scene(suspended)
        assertTrue(s.days.single { it.titleFr == "sam. 24 oct." }.rows.isEmpty())
        val line = s.suspended.single()
        assertEquals("Natation club", line.titleFr)
        assertEquals("Suspendu · chaque samedi · 10:00\u00A0–\u00A011:00", line.detailFr)
        assertEquals("Reprendre", line.actionFr)
        assertEquals("Natation club suspendu", PlanningReceipts.of(PlanningIntent.Suspend("swim-sat"), input.engagements, PlanningFixture.ZONE).textFr)
        val resumed = PlanningAgenda.scene(PlanningPrototype.reduce(suspended, PlanningIntent.Resume("swim-sat")))
        assertEquals("10:00\u00A0–\u00A011:00", resumed.days.single { it.titleFr == "sam. 24 oct." }.rows.single().timeFr)
        assertTrue(resumed.suspended.isEmpty())
        // Arrêté : ni occurrence ni ligne de reprise ; l'engagement reste au journal (statut ENDED).
        val ended = PlanningPrototype.reduce(input, PlanningIntent.End("swim-sat"))
        assertEquals(Engagement2027.Status.ENDED, ended.engagements.single { it.id == "swim-sat" }.status)
        assertTrue(PlanningAgenda.scene(ended).let { sc -> sc.suspended.isEmpty() && sc.days.single { it.titleFr == "sam. 24 oct." }.rows.isEmpty() })
    }

    @Test fun nothingAtAllWelcomesInsteadOfFourteenEmptyDays() {
        val empty = PlanningAgenda.scene(input.copy(engagements = emptyList(), occurrences = emptyList(), proposals = emptyList(), activities = emptyList(), discarded = emptyList()))
        assertEquals("Ajoutez vos cours réguliers : le Coach placera ses séances autour.", empty.emptyFr)
        assertTrue(empty.days.isEmpty())
        assertEquals("Ajouter un cours ou une activité", empty.addFr)
    }

    @Test fun aClubInAnotherZoneSaysItsZoneOnlyThen() {
        val london = PlanningFixture.swim.copy(zoneId = "Europe/London")
        val s = PlanningAgenda.scene(input.copy(engagements = listOf(PlanningFixture.judoTue, PlanningFixture.judoThu, london)))
        assertEquals("Heure du lieu : 09:00", (s.days.single { it.titleFr == "sam. 24 oct." }.rows.single() as PlannedRow).zoneFr)
        assertNull((dayOf("Aujourd'hui").rows.single() as PlannedRow).zoneFr)
    }
}
