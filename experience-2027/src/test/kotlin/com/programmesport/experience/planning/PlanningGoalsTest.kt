package com.programmesport.experience.planning

import com.programmesport.experience.planning.PlanningFixture.at
import com.programmesport.experience.planning.PlanningFixture.date
import com.programmesport.experience.planning.PlanningFixture.day
import com.programmesport.experience.planning.PlanningFixture.withGoals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Objectifs, programme et planning (décision §A.7) sur le planning SYNTHÉTIQUE de [PlanningFixture]. */
class PlanningGoalsTest {
    private val scene = PlanningAgenda.scene(withGoals)
    private fun proposal(title: String) = scene.days.flatMap { it.rows }.filterIsInstance<ProposedRow>().single { it.titleFr == title }

    @Test fun withoutGoalsFromTheEngineTheAgendaSaysNothingAboutThem() {
        val plain = PlanningAgenda.scene(PlanningFixture.input)
        assertNull(plain.goals)
        val footing = plain.days.flatMap { it.rows }.filterIsInstance<ProposedRow>().single()
        assertNull(footing.servesFr)
        val sheet = PlanningAgenda.proposalSheet(footing, PlanningFixture.input)
        assertNull(sheet.servesFr)
        assertNull(sheet.programFr)
        assertNull(PlanningGoals.sheet("g-10k", plain, PlanningFixture.input))
    }

    @Test fun aProposedSessionSaysWhichGoalsItServesAndItsProgramme() {
        val footing = proposal("Footing facile")
        assertEquals("Utile à : 10 km en 50 min", footing.servesFr)
        assertEquals(listOf("g-10k"), footing.goalIds)
        val sheet = PlanningAgenda.proposalSheet(footing, withGoals)
        assertEquals("Utile à : 10 km en 50 min", sheet.servesFr)
        assertEquals("Programme Prépa printemps", sheet.programFr)
        // La raison du moteur reste dite telle quelle, à part.
        assertTrue(sheet.reasonFr.startsWith("Séance complémentaire pour l'objectif 10 km en 50 min"))
        // Une séance qui sert deux objectifs les nomme tous deux, dans l'ordre du moteur.
        val both = withGoals.copy(proposals = listOf(PlanningFixture.strength.copy(proposal =
            PlanningFixture.strength.proposal.copy(goalsServed = listOf("g-pull", "g-endurance")))))
        val row = PlanningAgenda.scene(both).days.flatMap { it.rows }.filterIsInstance<ProposedRow>().single()
        assertEquals("Utile à : Tractions : 10 répétitions · Endurance générale", row.servesFr)
        // Une séance qui ne sert aucun objectif suivi n'en invente pas.
        val none = withGoals.copy(proposals = listOf(PlanningFixture.run.copy(proposal = PlanningFixture.run.proposal.copy(goalsServed = emptyList()))))
        assertNull(PlanningAgenda.scene(none).days.flatMap { it.rows }.filterIsInstance<ProposedRow>().single().servesFr)
    }

    @Test fun theGoalForWhichTheSlotWasSoughtIsSaidOnlyWhenTheEngineExposesIt() {
        val placed = withGoals.copy(proposals = listOf(PlanningFixture.strength.copy(placedForGoalId = "g-pull",
            proposal = PlanningFixture.strength.proposal.copy(goalsServed = listOf("g-pull", "g-10k")))))
        val row = PlanningAgenda.scene(placed).days.flatMap { it.rows }.filterIsInstance<ProposedRow>().single()
        assertEquals("Pour : Tractions : 10 répétitions · utile aussi à : 10 km en 50 min", row.servesFr)
        // Aujourd'hui `SportPlanner` ne l'expose pas : « Utile à », jamais « Pour ».
        assertFalse(proposal("Force haut du corps").servesFr!!.startsWith("Pour"))
    }

    @Test fun theGoalsBandGroupsByProgrammeInItsChosenOrderAndCountsUsefulSessions() {
        val band = scene.goals!!
        assertEquals("Pour vos objectifs", band.titleFr)
        assertEquals("Tous vos objectifs actifs", band.subtitleFr)
        assertEquals("Choisir les objectifs du Coach", band.chooseFr)
        assertNull(band.emptyFr)
        assertEquals(listOf("Programme Prépa printemps", "Sans programme"), band.groups.map { it.titleFr })
        assertEquals(listOf("10 km en 50 min", "Tractions : 10 répétitions"), band.groups[0].goals.map { it.titleFr })
        assertEquals(listOf("1 séance proposée utile", "1 séance proposée utile"), band.groups[0].goals.map { it.detailFr })
        val endurance = band.groups[1].goals.single()
        assertEquals("Endurance générale", endurance.titleFr)
        assertEquals("Aucune séance proposée utile sur 14 jours", endurance.detailFr)
        assertEquals(0, endurance.served)
        // Sans aucun programme en jeu, un seul groupe sans titre.
        val loose = PlanningAgenda.scene(withGoals.copy(programs = emptyList())).goals!!
        assertEquals(listOf<String?>(null), loose.groups.map { it.titleFr })
        // Un programme en pause le dit.
        val paused = PlanningAgenda.scene(withGoals.copy(programs = listOf(PlanningFixture.program.copy(status = PlanningProgram2027.Status.PAUSED)))).goals!!
        assertEquals("Programme Prépa printemps · en pause", paused.groups[0].titleFr)
    }

    @Test fun whenTwoGoalsCompeteForTheWeekTheOneLeftOutSaysSoAndLeadsToTheReasons() {
        // Un seul créneau : le moteur sert le 10 km et écarte les tractions, avec sa phrase.
        val tight = withGoals.copy(
            proposals = listOf(PlanningFixture.run.copy(proposal = PlanningFixture.run.proposal.copy(goalsServed = listOf("g-10k")))),
            discarded = listOf("Objectif Tractions : 10 répétitions : aucun créneau libre dans l'horizon pour une séance complémentaire — les engagements et vos fenêtres horaires couvrent les disponibilités ; suspendez un engagement ou élargissez les fenêtres."),
            goals = PlanningFixture.goals.filter { it.id != "g-endurance" },
        )
        val s = PlanningAgenda.scene(tight)
        val pull = s.goals!!.groups.single().goals.single { it.goalId == "g-pull" }
        assertEquals("Aucune séance proposée utile sur 14 jours", pull.detailFr)
        val sheet = PlanningGoals.sheet("g-pull", s, tight)!!
        assertEquals("Objectif", sheet.overlineFr)
        assertEquals("Tractions : 10 répétitions", sheet.titleFr)
        assertEquals("Programme Prépa printemps", sheet.programFr)
        assertTrue(sheet.proposals.isEmpty())
        assertEquals("Aucune séance proposée utile sur 14 jours", sheet.noneFr)
        assertEquals("Voir les séances non placées", sheet.seeUnplacedFr)
        assertEquals("1 séance non placée", s.unplaced!!.countFr)
        // Le servi a sa séance, et rien ne parle de priorité : le planificateur n'en applique pas.
        val run = PlanningGoals.sheet("g-10k", s, tight)!!
        assertEquals(listOf("Demain · Footing facile"), run.proposals.map { "${it.dayFr} · ${it.row.titleFr}" })
        assertNull(run.noneFr)
        assertNull(run.seeUnplacedFr)
        assertEquals(PlanningGoals.NOTE, run.noteFr)
        val words = (listOf(sheet.titleFr, sheet.noteFr, sheet.noneFr, sheet.programFr, run.openGoalFr, run.chooseFr) +
            s.goals!!.groups.flatMap { g -> listOf(g.titleFr) + g.goals.flatMap { listOf(it.titleFr, it.detailFr) } }).filterNotNull()
        assertFalse(words.any { it.contains("priorit", ignoreCase = true) })
    }

    @Test fun anUnknownServedListCountsNothingRatherThanCountingWrong() {
        val partial = withGoals.copy(proposals = listOf(PlanningFixture.run, PlanningFixture.strength)) // le footing sans goalsServed
        val s = PlanningAgenda.scene(partial)
        s.goals!!.groups.flatMap { it.goals }.forEach { assertNull(it.detailFr); assertNull(it.served) }
        val sheet = PlanningGoals.sheet("g-endurance", s, partial)!!
        assertNull(sheet.noneFr)
        assertTrue(sheet.proposals.isEmpty())
        assertEquals("Voir les séances non placées", sheet.seeUnplacedFr)
    }

    @Test fun noFollowedGoalIsSaidWithTheWayToChooseOne() {
        val all = PlanningAgenda.scene(withGoals.copy(goals = emptyList(), proposals = emptyList())).goals!!
        assertEquals("Aucun objectif actif : le Coach ne propose pas de séance complémentaire.", all.emptyFr)
        assertTrue(all.groups.isEmpty())
        assertEquals("Choisir les objectifs du Coach", all.chooseFr)
        val chosen = withGoals.copy(goals = emptyList(), proposals = emptyList(), goalSelection = GoalSelection2027.CHOSEN)
        assertEquals("Aucun objectif choisi pour le Coach : il ne propose pas de séance complémentaire.", PlanningAgenda.scene(chosen).goals!!.emptyFr)
        assertEquals("Les objectifs choisis pour le Coach", PlanningAgenda.scene(withGoals.copy(goalSelection = GoalSelection2027.CHOSEN)).goals!!.subtitleFr)
    }

    @Test fun noIdentifierOrEnumNameIsEverShown() {
        val band = scene.goals!!
        val shown = band.groups.flatMap { g -> listOf(g.titleFr) + g.goals.flatMap { listOf(it.titleFr, it.detailFr) } } +
            scene.days.flatMap { it.rows }.filterIsInstance<ProposedRow>().map { it.servesFr }
        shown.filterNotNull().forEach { t ->
            assertFalse(t, t.contains("g-") || t.contains("p-printemps") || t.contains("ACTIVE") || t.contains("PAUSED"))
        }
    }

    @Test fun aProposedSlotIsPlacedAtTheEngineInstantEvenOnAClockChangeDay() {
        // Dimanche 25 octobre 2026, Paris : journée de 25 h. 17:00 civil = minuit + 18 h, pas minuit + 17 h.
        val slot = FreeSlot2027(day(date(10, 25)), 17 * 60, 60, at("2026-10-25T17:00"))
        assertEquals(day(date(10, 25)) + 18 * 3_600_000L, slot.startAt)
        val dst = withGoals.copy(proposals = listOf(PlanningFixture.strength.copy(slot = slot)))
        val row = PlanningAgenda.scene(dst).days.single { it.titleFr == "dim. 25 oct." }.rows.single() as ProposedRow
        assertEquals("17:00 – 17:45", row.timeFr)
    }
}
