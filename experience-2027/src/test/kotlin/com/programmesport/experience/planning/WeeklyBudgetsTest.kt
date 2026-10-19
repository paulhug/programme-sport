package com.programmesport.experience.planning

import com.programmesport.experience.planning.PlanningFixture.date
import com.programmesport.experience.planning.PlanningFixture.input
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** L-CL-27 : « Temps disponible pour mes séances » ; données SYNTHÉTIQUES (PlanningFixture). */
class WeeklyBudgetsTest {
    @Test fun sevenUnsetDaysSayNothingIsAssumed() {
        val s = WeeklyBudgets.section(WeeklyBudget2027())
        assertEquals("Temps disponible pour mes séances", s.titleFr)
        assertEquals(listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"), s.rows.map { it.dayFr })
        assertTrue(s.rows.all { it.valueFr == "Non renseigné" && !it.declared })
        assertEquals("Aucun temps renseigné", s.summaryFr)
        assertTrue("non renseigné n'est ni libre ni indisponible", s.explainFr.contains("ni libre ni indisponible"))
        assertTrue(s.scopeFr.contains("ne change aucun cours"))
        assertEquals("Lundi, non renseigné", s.rows.first().accessibilityFr)
    }

    @Test fun oneBudgetIsShownAndSpokenWithItsDay() {
        val s = WeeklyBudgets.section(WeeklyBudget2027(mapOf(2 to 45)))
        assertEquals("45 min", s.rows[1].valueFr)
        assertEquals("Mardi, 45 minutes", s.rows[1].accessibilityFr)
        assertEquals("Renseigné pour 1 jour sur 7", s.summaryFr)
        assertEquals("1 h 30", WeeklyBudgets.section(WeeklyBudget2027(mapOf(6 to 90))).rows[5].valueFr)
    }

    @Test fun changingThenCancellingWritesNothing() {
        val saved = WeeklyBudget2027(mapOf(2 to 45))
        val draft = BudgetDraft(saved).set(2, 30).set(4, 60)
        assertEquals(listOf(2, 4), draft.changedDays)
        assertEquals("Mardi, 30 minutes, modifié, non enregistré", WeeklyBudgets.rows(draft)[1].accessibilityFr)
        val confirm = WeeklyBudgets.confirm(draft)!!
        assertEquals(listOf("Mardi : 45 min → 30 min", "Jeudi : Non renseigné → 1 h"), confirm.changesFr)
        assertEquals(WeeklyBudgetIntent.Save(WeeklyBudget2027(mapOf(2 to 30, 4 to 60))), WeeklyBudgets.save(draft))
        // Annuler : on repart des valeurs conservées, rien n'est émis.
        val reopened = BudgetDraft(saved)
        assertFalse(reopened.dirty)
        assertNull(WeeklyBudgets.save(reopened))
        assertNull(WeeklyBudgets.confirm(reopened))
        // Revenir à la valeur conservée n'est pas un changement.
        assertNull(WeeklyBudgets.save(BudgetDraft(saved).set(2, 30).set(2, 45)))
    }

    @Test fun clearingTheLastBudgetSavesSevenUnsetDaysAndTheReceiptSaysSo() {
        val saved = WeeklyBudget2027(mapOf(5 to 60))
        val draft = BudgetDraft(saved).clear(5)
        val intent = WeeklyBudgets.save(draft)!!
        assertEquals(WeeklyBudget2027(), intent.budget)
        assertEquals(listOf("Vendredi : 1 h → Non renseigné"), WeeklyBudgets.confirm(draft)!!.changesFr)
        val (text, undo) = WeeklyBudgets.receipt(saved, intent.budget, PlanningFixture.ZONE)
        assertEquals("Temps disponible effacé : les sept jours sont non renseignés", text)
        assertEquals(WeeklyBudgetIntent.Save(saved), undo)
    }

    @Test fun invalidValuesAreRefusedWithAWayOut() {
        assertEquals(BudgetEntry.Valid(35), WeeklyBudgets.parse(" 35 min"))
        listOf("0", "5", "9").forEach { assertTrue(it, (WeeklyBudgets.parse(it) as BudgetEntry.Invalid).messageFr.startsWith("Au moins 10 minutes")) }
        assertEquals(BudgetEntry.Invalid("Au plus 180 minutes (3 h)."), WeeklyBudgets.parse("181"))
        assertEquals(BudgetEntry.Invalid("Indiquez un nombre entier de minutes."), WeeklyBudgets.parse("45,5"))
        assertTrue((WeeklyBudgets.parse("") as BudgetEntry.Invalid).messageFr.contains("Non renseigné"))
        assertEquals(BudgetEntry.Valid(10), WeeklyBudgets.parse("10")); assertEquals(BudgetEntry.Valid(180), WeeklyBudgets.parse("180"))
    }

    @Test fun anEngineRefusalWritesNothingAndKeepsItsWords() {
        assertEquals("Temps disponible non enregistré : Budget invalide pour le jour 3. Rien n'a été modifié.",
            WeeklyBudgets.refusedFr("Budget invalide pour le jour 3."))
    }

    @Test fun aSessionThatFitsTheDeclaredDaySaysSo() {
        val p = PlanningFixture.run.copy(declaredDayBudgetMinutes = 45)
        val scene = PlanningAgenda.scene(input.copy(proposals = listOf(p), weeklyBudget = WeeklyBudget2027(mapOf(3 to 45))))
        val row = scene.days.flatMap { it.rows }.filterIsInstance<ProposedRow>().single()
        assertEquals("Tient dans vos 45 min du mercredi", row.budgetFr)
        assertEquals(row.budgetFr, PlanningAgenda.proposalSheet(row, input).budgetFr)
        // Jour non renseigné : rien n'est dit, rien n'est supposé.
        assertNull(PlanningAgenda.scene(input).days.flatMap { it.rows }.filterIsInstance<ProposedRow>().single().budgetFr)
    }

    @Test fun aContradictionIsShownOnItsDayOnceWithRestoreAndNoGuess() {
        val reason = "Judo du 2026-10-27 : annulation et déplacement contradictoires ; aucune n'est appliquée."
        val c = ContradictoryOccurrence2027("judo-tue", "Judo", PlanningFixture.ZONE, date(10, 27), 18 * 60 + 30, 90,
            listOf(ContradictoryOccurrence2027.Candidate(EngagementException2027.Kind.CANCELLED),
                ContradictoryOccurrence2027.Candidate(EngagementException2027.Kind.MOVED, date(10, 29), 19 * 60)), reason, originStartAt = PlanningFixture.at("2026-10-27T18:30"))
        val base = input.copy(occurrences = input.occurrences.filterNot { it.engagementId == "judo-tue" && PlanningWords.localDate(it.startAt, PlanningFixture.zone) == date(10, 27) })
        val scene = PlanningAgenda.scene(base.copy(contradictions = listOf(c), discarded = input.discarded + reason))
        val day = scene.days.single { it.date == date(10, 27) }
        val row = day.rows.filterIsInstance<PlannedRow>().single { it.engagementId == "judo-tue" }
        assertEquals(PlannedState.CONTRADICTORY, row.state)
        assertEquals("Deux changements contradictoires · aucun n'est appliqué", row.natureFr)
        assertEquals("Annulé ce jour-là, ou déplacé au jeu. 29 oct. · 19:00. Rétablissez la date, puis annulez-la ou déplacez-la.", row.detailFr)
        assertEquals("Rétablir", row.restoreFr)
        assertEquals(PlanningWords.range(java.time.LocalTime.of(18, 30), 90), row.timeFr)
        assertTrue("aucun jour n'est inventé : rien le jeudi 29 pour ce cours", scene.days.single { it.date == date(10, 29) }.rows
            .filterIsInstance<PlannedRow>().none { it.engagementId == "judo-tue" })
        assertEquals("la raison n'est pas comptée deux fois", listOf("1 séance non placée"), listOfNotNull(scene.unplaced?.countFr))
        val sheet = PlanningAgenda.courseSheet(row, base)
        assertEquals(listOf(CourseAction.RESTORE_DAY), sheet.dayActions.map { it.action })
        assertEquals(PlanningIntent.RestoreOn("judo-tue", row.occurrenceDay), PlanningAgenda.intentFor(row, CourseAction.RESTORE_DAY) { "x" })
    }
    @Test fun aContradictionWithoutAnExactInstantKeepsItsCauseWithoutInventingARow() {
        val reason = "SYNTHETIC_CONFLICT"
        val c = ContradictoryOccurrence2027("judo-tue", "Judo", PlanningFixture.ZONE, date(10, 27), 150, 90,
            emptyList(), reason, originStartAt = null)
        val scene = PlanningAgenda.scene(input.copy(occurrences = emptyList(), contradictions = listOf(c), discarded = listOf(reason)))
        assertTrue(scene.days.flatMap { it.rows }.filterIsInstance<PlannedRow>().isEmpty())
        assertEquals(listOf(reason), scene.unplaced!!.reasonsFr)
    }
    @Test fun contradictionUsesTheExactInstantInTheViewingZoneAndKeepsTheLocalTime() {
        val c = ContradictoryOccurrence2027("judo-tue", "Judo", PlanningFixture.ZONE, date(10, 27), 18 * 60 + 30, 90,
            emptyList(), "SYNTHETIC", originStartAt = PlanningFixture.at("2026-10-27T18:30"))
        val scene = PlanningAgenda.scene(input.copy(occurrences = emptyList(), contradictions = listOf(c), zoneId = "America/New_York"))
        val row = scene.days.flatMap { it.rows }.filterIsInstance<PlannedRow>().single()
        assertEquals("Heure du lieu : 18:30", row.zoneFr)
        assertEquals(PlanningWords.range(java.time.LocalTime.of(13, 30), 90), row.timeFr)
        assertEquals(c.originStartAt, row.startAt)
    }
}
