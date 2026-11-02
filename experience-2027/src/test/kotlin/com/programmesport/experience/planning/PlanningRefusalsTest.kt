package com.programmesport.experience.planning

import com.programmesport.experience.planning.PlanningFixture.date
import com.programmesport.experience.planning.PlanningFixture.withGoals
import com.programmesport.experience.planning.PlanningRefusal2027.Code
import com.programmesport.experience.planning.PlanningRefusal2027.Facts
import com.programmesport.experience.planning.PlanningRefusal2027.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L-CL-29 — planning à plusieurs objectifs avec les faits typés de #127 (`placedForGoalId`, `Plan.refusals`), sur le
 * planning SYNTHÉTIQUE de [PlanningFixture]. Aucune cause n'est lue dans `discarded` ni dans `reason`.
 */
class PlanningRefusalsTest {
    /** Footing cherché pour le 10 km, utile aussi aux tractions ; aucune séance cherchée pour les tractions. */
    private val run = withGoals.proposals.first().copy(placedForGoalId = "g-10k",
        proposal = withGoals.proposals.first().proposal.copy(goalsServed = listOf("g-10k", "g-pull")))
    private val holding = PlanningRefusal2027("g-pull", Code.NO_USABLE_SLOT, true,
        Facts(holdingDays = listOf(date(10, 21)), holdingGoalIds = listOf("g-10k")))
    private val input = withGoals.copy(proposals = listOf(run), refusals = listOf(holding),
        discarded = listOf("Objectif Tractions : 10 répétitions : aucun créneau libre restant — une seule séance complémentaire par jour."))

    @Test fun aSessionSaysWhichGoalItWasPlacedForAndWhichItAlsoServes() {
        val row = PlanningAgenda.scene(input).days.flatMap { it.rows }.filterIsInstance<ProposedRow>().single()
        assertEquals("Pour : 10 km en 50 min · utile aussi à : Tractions : 10 répétitions", row.servesFr)
        val band = PlanningGoals.band(input)!!
        val lines = band.groups.flatMap { it.goals }.associateBy { it.goalId }
        assertEquals("1 séance pour cet objectif", lines.getValue("g-10k").detailFr)
        assertEquals("Pas de séance pour cet objectif · 1 séance d'un autre objectif lui sert aussi", lines.getValue("g-pull").detailFr)
    }

    @Test fun anUnplacedGoalIsExplainedByItsTypedRefusalNotByThePhrase() {
        val u = PlanningAgenda.scene(input).unplaced!!
        assertEquals("1 objectif sans séance", u.countFr)
        assertEquals(listOf("Tractions : 10 répétitions : Chaque jour libre a déjà sa séance (une par jour) : mer. 21 oct. pour 10 km en 50 min."), u.reasonsFr)
        // La phrase du Coach reste lisible, sous « Détail », telle quelle.
        assertEquals(PlanningRefusals.DETAIL_FR, u.detailTitleFr)
        assertEquals(input.discarded, u.detailFr)
        // Une phrase différente ne change rien : la cause vient du code.
        val other = PlanningAgenda.scene(input.copy(discarded = listOf("texte quelconque"))).unplaced!!
        assertEquals(u.reasonsFr, other.reasonsFr)
    }

    @Test fun aDaySkippedForTheDeclaredBudgetIsSaidEvenWhenAnotherDayWasFound() {
        val skipped = PlanningRefusal2027("g-10k", Code.DECLARED_BUDGET_INSUFFICIENT, false,
            Facts(slotDay = date(10, 20), declaredBudgetMinutes = 20, composedMinutes = 45))
        val i = input.copy(refusals = listOf(skipped))
        val e = PlanningRefusals.explain(i).single { it.goalId == "g-10k" }
        assertEquals(1, e.placedFor); assertNull(e.whyNoneFr)
        assertEquals(listOf("Le mar. 20 oct., tes 20 min déclarées ne suffisaient pas pour une séance de 45 min. Le Coach a cherché un autre jour."), e.skippedFr)
        assertEquals("1 jour écarté", PlanningAgenda.scene(i).unplaced!!.countFr)
        val sheet = PlanningGoals.sheet("g-10k", PlanningAgenda.scene(i), i)!!
        assertNull(sheet.whyFr)
        assertEquals(e.skippedFr, sheet.skippedFr)
    }

    @Test fun eachCodeHasWordsFromItsFactsAndANullFactIsNeverZero() {
        fun say(code: Code, f: Facts = Facts(), terminal: Boolean? = true) = PlanningRefusals.sayFr(PlanningRefusal2027("g", code, terminal, f)) { null }
        assertEquals("Aucune séance à la demande ne sert cet objectif : le Coach n'en invente pas.", say(Code.NO_COMPATIBLE_DISCIPLINE))
        assertEquals("Les créneaux libres de la période sont déjà passés (3 départs).", say(Code.SLOTS_ALREADY_PAST, Facts(pastSlotStarts = 3)))
        assertEquals("Les créneaux libres de la période sont déjà passés.", say(Code.SLOTS_ALREADY_PAST))
        assertEquals("Créneau trop court : 20 min, il en faut au moins 30.", say(Code.SLOT_TOO_SHORT, Facts(slotMinutes = 20, minimumMinutes = 30)))
        assertEquals("Créneau trop court.", say(Code.SLOT_TOO_SHORT))
        assertEquals("Aucun créneau libre sur la période.", say(Code.NO_USABLE_SLOT, Facts(freeSlots = 0)))
        assertEquals("Aucun créneau utilisable sur la période.", say(Code.NO_USABLE_SLOT))
        assertEquals("Plusieurs raisons, sans cause unique : 2 départs passés, 1 départ pendant un cours.",
            say(Code.OTHER, Facts(pastSlotStarts = 2, occupiedSlotStarts = 1)))
        assertEquals("La séance n'a pas pu être composée le mar. 20 oct. Le moteur indique : « Budget trop court. »",
            say(Code.SESSION_ON_DEMAND_REFUSED, Facts(slotDay = date(10, 20), sessionOnDemandBlockers = listOf("Budget trop court."))))
    }

    @Test fun aGlobalFindingExplainsAGoalWithoutItsOwnRefusalAndIsNeverCopiedOntoIt() {
        val dst = PlanningRefusal2027(null, Code.OTHER, null, Facts(provenSubject = Subject.CIVIL_TIME_UNRESOLVED,
            engagementLabels = listOf("Judo"), localDate = date(10, 25)))
        val i = withGoals.copy(proposals = emptyList(), refusals = listOf(dst), discarded = emptyList())
        val e = PlanningRefusals.explain(i)
        assertTrue(e.all { it.fromGlobal && it.whyNoneFr!!.startsWith("Changement d'heure le dim. 25 oct.") })
        val u = PlanningAgenda.scene(i).unplaced!!
        assertEquals(listOf("Changement d'heure le dim. 25 oct. : l'heure de Judo n'existe pas ou se répète, rien n'est placé à cette heure."), u.reasonsFr)
        // La contradiction d'exceptions a déjà sa ligne sur le jour : pas de second message.
        assertNull(PlanningRefusals.globalFr(dst.copy(facts = Facts(provenSubject = Subject.CONTRADICTORY_EXCEPTIONS))))
    }

    @Test fun withoutAnyCauseNothingIsInventedAndWithoutTypedRefusalsTheOldLineStays() {
        val none = withGoals.copy(proposals = emptyList(), refusals = emptyList(), discarded = listOf("phrase du Coach"))
        assertEquals("1 séance non placée", PlanningAgenda.scene(none).unplaced!!.countFr)
        assertTrue(PlanningAgenda.scene(none).unplaced!!.detailFr.isEmpty())
        val e = PlanningRefusals.explain(none.copy(refusals = listOf(holding)))
        assertNull("g-10k : ni séance ni refus ni constat : aucune cause", e.single { it.goalId == "g-10k" }.whyNoneFr)
        assertFalse(e.single { it.goalId == "g-10k" }.fromGlobal)
    }
}
