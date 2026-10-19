package com.programmesport.experience.planning

import com.programmesport.experience.planning.PlanningFixture.ZONE
import com.programmesport.experience.planning.PlanningFixture.date
import com.programmesport.experience.planning.PlanningFixture.day
import com.programmesport.experience.planning.PlanningFixture.input
import com.programmesport.experience.planning.PlanningFixture.today
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** La feuille d'ajout, « Modifier », « Déplacer » et les mots du planning. */
class PlanningFormTest {
    private fun ids(): () -> String { var n = 0; return { "new-${++n}" } }

    @Test fun anEmptyDraftSaysWhatIsMissingFieldByField() {
        val c = PlanningForm.check(EngagementDraft(minutes = null), today)
        assertFalse(c.ok)
        assertEquals("Donnez un nom au cours.", c[DraftField.NAME])
        assertEquals("Choisissez au moins un jour.", c[DraftField.DAYS])
        assertEquals("Indiquez l'heure de début.", c[DraftField.TIME])
        assertEquals("Indiquez la durée.", c[DraftField.MINUTES])
        assertNull(c[DraftField.UNTIL])
        assertNull(PlanningForm.toAdd(EngagementDraft(), ZONE, today, ids()))
        // Un nom fait de blancs n'est pas un nom ; une heure illisible se dit.
        val bad = PlanningForm.check(EngagementDraft(name = "  ", days = setOf(2), timeText = "25:00", customMinutes = true, customMinutesText = "5"), today)
        assertEquals(setOf(DraftField.NAME, DraftField.TIME, DraftField.MINUTES), bad.errors.keys)
        assertEquals("Heure au format 18:30.", bad[DraftField.TIME])
        assertEquals("Durée entre 10 min et 10 h.", bad[DraftField.MINUTES])
    }

    @Test fun severalDaysMakeOneEngagementPerDayInTheDeviceZone() {
        val d = EngagementDraft(name = " Judo ", sport = "martial_arts", days = setOf(4, 2), timeText = "18h30", minutes = 90)
        assertTrue(PlanningForm.check(d, today).ok)
        val add = PlanningForm.toAdd(d, ZONE, today, ids())!!
        assertEquals(2, add.engagements.size)
        add.engagements.forEach {
            assertEquals("Judo", it.label)
            assertEquals("martial_arts", it.sport)
            assertEquals(Engagement2027.Recurrence.RECURRENT, it.recurrence)
            assertEquals(18 * 60 + 30, it.startMinute)
            assertEquals(90, it.minutes)
            assertEquals(ZONE, it.zoneId)
            assertNull(it.untilAt)
        }
        assertEquals(listOf(2, 4), add.engagements.map { it.dayIso })
        assertEquals(listOf("new-1", "new-2"), add.engagements.map { it.id })
        assertEquals("Ajouté au planning", PlanningReceipts.of(add, input.engagements, ZONE).textFr)
        // Le prototype les pose dans l'agenda : mardi 27 porte désormais deux Judo (l'ancien et le nouveau).
        val after = PlanningAgenda.scene(PlanningPrototype.reduce(input, add))
        assertEquals(2, after.days.single { it.titleFr == "mar. 27 oct." }.rows.size)
    }

    @Test fun onceOnlyNeedsAFutureDateAndUntilComesAfterTheStart() {
        val once = EngagementDraft(name = "Tournoi", weekly = false, timeText = "9", minutes = 120)
        assertEquals("Choisissez la date.", PlanningForm.check(once, today)[DraftField.DATE])
        assertEquals("Cette date est passée.", PlanningForm.check(once.copy(dateText = "19/10/2026"), today)[DraftField.DATE])
        assertEquals("Date au format 22/10.", PlanningForm.check(once.copy(dateText = "demain"), today)[DraftField.DATE])
        val ok = once.copy(dateText = "25/10")
        val e = PlanningForm.toAdd(ok, ZONE, today, ids())!!.engagements.single()
        assertEquals(Engagement2027.Recurrence.ONE_OFF, e.recurrence)
        assertEquals(day(date(10, 25)), e.dayAt)
        assertEquals(9 * 60, e.startMinute)
        assertEquals("Une fois", (PlanningAgenda.scene(PlanningPrototype.reduce(input, PlanningIntent.AddEngagement(listOf(e))))
            .days.single { it.titleFr == "dim. 25 oct." }.rows.single() as PlannedRow).natureFr)
        assertEquals("La fin doit venir après le début.", PlanningForm.check(ok.copy(untilText = "24/10/2026"), today)[DraftField.UNTIL])
        val weekly = EngagementDraft(name = "Judo", days = setOf(2), timeText = "18:30", untilText = "27/10/2026")
        val until = PlanningForm.toAdd(weekly, ZONE, today, ids())!!.engagements.single()
        assertEquals(day(date(10, 27)), until.untilAt)
        // « Jusqu'au 27 » garde le 27 et rien après.
        val laid = PlanningPrototype.layOut(until, input)
        assertEquals(2, laid.size)
    }

    @Test fun editKeepsIdAndExceptionsAndOneDay() {
        val draft = PlanningForm.draftOf(PlanningFixture.judoThu, today)
        assertEquals(EngagementDraft(name = "Judo", sport = "martial_arts", weekly = true, days = setOf(4), timeText = "18:30", minutes = 90), draft)
        assertEquals("Un cours garde un seul jour. Ajoutez-en un autre pour un second jour.",
            PlanningForm.check(draft.copy(days = setOf(4, 5)), today, editing = true)[DraftField.DAYS])
        val edit = PlanningForm.toEdit(draft.copy(timeText = "19:00", minutes = null, customMinutes = true, customMinutesText = "1h15"), PlanningFixture.judoThu, today)!!
        assertEquals("judo-thu", edit.engagement.id)
        assertEquals(19 * 60, edit.engagement.startMinute)
        assertEquals(75, edit.engagement.minutes)
        assertEquals(PlanningFixture.judoThu.exceptions, PlanningWrites.apply(input.engagements, edit).single { it.id == "judo-thu" }.exceptions)
        assertEquals("Judo modifié", PlanningReceipts.of(edit, input.engagements, ZONE).textFr)
        val s = PlanningAgenda.scene(PlanningPrototype.reduce(input, edit))
        assertEquals("19:00\u00A0–\u00A020:15", s.days.single { it.titleFr == "jeu. 29 oct." }.rows.single().timeFr)
        // L'annulation du 22 survit à la modification.
        assertEquals(PlannedState.CANCELLED, (s.days.single { it.titleFr == "jeu. 22 oct." }.rows.single() as PlannedRow).state)
    }

    @Test fun parsersReadWhatPeopleType() {
        assertEquals(18 * 60 + 30, PlanningForm.parseTime("18:30"))
        assertEquals(18 * 60 + 30, PlanningForm.parseTime("18h30"))
        assertEquals(18 * 60 + 30, PlanningForm.parseTime("18 h 30"))
        assertEquals(18 * 60, PlanningForm.parseTime("18h"))
        assertEquals(7 * 60 + 5, PlanningForm.parseTime("0705"))
        assertNull(PlanningForm.parseTime("24:00"))
        assertNull(PlanningForm.parseTime("soir"))
        assertEquals(LocalDate.of(2026, 10, 22), PlanningForm.parseDate("22/10", today))
        assertEquals(LocalDate.of(2027, 1, 5), PlanningForm.parseDate("5/1", today))
        assertEquals(LocalDate.of(2026, 11, 3), PlanningForm.parseDate("03.11.26", today))
        assertNull(PlanningForm.parseDate("31/02", today))
        assertEquals(90, PlanningForm.parseMinutes("90"))
        assertEquals(90, PlanningForm.parseMinutes("1 h 30"))
        assertEquals(120, PlanningForm.parseMinutes("2h"))
        assertEquals(45, PlanningForm.parseMinutes("45 min"))
    }

    @Test fun words() {
        assertEquals("18:30", PlanningWords.hm(18 * 60 + 30))
        assertEquals("07:05", PlanningWords.hm(7 * 60 + 5))
        assertEquals("18:30\u00A0–\u00A020:00", PlanningWords.range(java.time.LocalTime.of(18, 30), 90))
        assertEquals("23:30\u00A0–\u00A000:30", PlanningWords.range(java.time.LocalTime.of(23, 30), 60))
        assertEquals("45 min", PlanningWords.duration(45))
        assertEquals("1 h", PlanningWords.duration(60))
        assertEquals("1 h 30", PlanningWords.duration(90))
        assertEquals("1 h 05", PlanningWords.duration(65))
        assertEquals("2 h", PlanningWords.duration(120))
        assertEquals("52 min", PlanningWords.measured(52 * 60 + 10))
        assertEquals("1 h 28", PlanningWords.measured(88 * 60L))
        assertEquals("moins d'une minute", PlanningWords.measured(20))
        assertEquals("mer. 22 oct.", PlanningWords.shortDate(LocalDate.of(2025, 10, 22)))
        assertEquals("sam. 1 août", PlanningWords.shortDate(LocalDate.of(2026, 8, 1)))
        assertEquals("Aujourd'hui", PlanningWords.dayTitle(today, today))
        assertEquals("Demain", PlanningWords.dayTitle(today.plusDays(1), today))
        assertEquals("Hier", PlanningWords.dayTitle(today.minusDays(1), today))
        assertEquals("jeu. 22 oct.", PlanningWords.dayTitle(today.plusDays(2), today))
        assertEquals("jeudi", PlanningWords.weekday(today.plusDays(2)))
        assertEquals("mar. 18:30", PlanningWords.moment(today, 18 * 60 + 30, today.plusDays(1)))
        assertEquals("mar. 20 oct. 18:30", PlanningWords.moment(today, 18 * 60 + 30, today.plusDays(9)))
        assertEquals("Ce matin", PlanningWords.partOfDay(9 * 60))
        assertEquals("Cet après-midi", PlanningWords.partOfDay(14 * 60))
        assertEquals("Ce soir", PlanningWords.partOfDay(18 * 60 + 30))
        assertEquals("placée le ven. 23 oct. à 18:00, puis le 2026-13-45", PlanningWords.humanizeDates("placée le 2026-10-23 à 18:00, puis le 2026-13-45"))
    }

    @Test fun intentsWriteExactlyWhatTheJournalWillHold() {
        val cancel = PlanningIntent.CancelOn("judo-tue", day(date(10, 20)), "x1")
        val written = PlanningWrites.apply(input.engagements, cancel).single { it.id == "judo-tue" }
        assertEquals(listOf(EngagementException2027("x1", day(date(10, 20)), EngagementException2027.Kind.CANCELLED)), written.exceptions)
        // Annuler puis déplacer le même jour : la dernière exception remplace la première, jamais deux à la fois.
        val moved = PlanningWrites.apply(listOf(written), PlanningIntent.MoveOn("judo-tue", day(date(10, 20)), day(date(10, 21)), 19 * 60, "x2")).single()
        assertEquals(listOf(EngagementException2027.Kind.MOVED), moved.exceptions.map { it.kind })
        assertEquals(emptyList<EngagementException2027>(), PlanningWrites.apply(listOf(moved), PlanningIntent.RestoreOn("judo-tue", day(date(10, 20)))).single().exceptions)
        // Le prototype ne recalcule pas les séances du Coach : elles restent celles du départ.
        assertEquals(input.proposals, PlanningPrototype.reduce(input, cancel).proposals)
        assertEquals(input.discarded, PlanningPrototype.reduce(input, cancel).discarded)
        assertEquals(input, PlanningPrototype.reduce(input, PlanningIntent.Undo(cancel)))
    }
}
