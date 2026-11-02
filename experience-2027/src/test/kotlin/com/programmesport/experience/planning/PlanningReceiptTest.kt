package com.programmesport.experience.planning

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Les reçus du planning : ce qui a réellement changé.
 *
 * Deux règles :
 *  - on ne dit « replacée » que si c'est la même séance qui a changé de créneau (l'identité du
 *    moteur prime, pas l'heure) ; sinon, on le dit neutre (L3) ;
 *  - une intention qui ne modifie rien ne produit pas de faux reçu (L3).
 */
class PlanningReceiptTest {
    private val zone = PlanningFixture.zone

    private fun session(planId: String, day: Int, minute: Int, goalId: String? = "g-10k", minutes: Int = 45) =
        ProposedSession2027(
            FreeSlot2027(PlanningFixture.day(PlanningFixture.date(10, day)), minute, minutes,
                PlanningFixture.day(PlanningFixture.date(10, day)) + minute * 60_000L),
            SessionProposal2027("Footing", minutes, "Course", "run", planId, goalsServed = listOfNotNull(goalId)),
            "Séance complémentaire placée le 2026-10-$day.",
            placedForGoalId = goalId,
        )

    @Test fun twoSessionsThatSwapTheirSlotsAreReportedAsMoved() {
        // Deux séances échangent leurs créneaux : l'ensemble des heures ne change pas, le placement change.
        val before = listOf(session("plan-a", 21, 17 * 60), session("plan-b", 22, 18 * 60))
        val after = listOf(session("plan-a", 22, 18 * 60), session("plan-b", 21, 17 * 60))
        val receipt = PlanningReceipts.replaced(before, after, zone)
        assertTrue("les deux séances ont été replacées : $receipt", receipt != null && receipt.contains("2 séances"))
    }

    @Test fun aNewProposalInANewSlotIsNotReportedAsMoved() {
        // Une proposition entièrement nouvelle dans un nouveau créneau : rien ne prouve un déplacement.
        val before = listOf(session("plan-a", 21, 17 * 60))
        val after = listOf(session("plan-b", 22, 18 * 60))
        val receipt = PlanningReceipts.replaced(before, after, zone)
        assertTrue("le reçu ne prétend pas d'une séance replacée : $receipt", receipt == null || !receipt.contains("replacée"))
    }

    @Test fun anUnchangedProposalProducesNoReceipt() {
        val same = listOf(session("plan-a", 21, 17 * 60))
        assertNull("rien n'a bougé : pas de reçu", PlanningReceipts.replaced(same, same, zone))
    }

    @Test fun anIntentThatChangesNothingProducesNoFalseReceipt() {
        // Le cours visé n'existe plus (écran resté ouvert) : rien ne doit être écrit, rien ne doit être annoncé.
        val receipt = PlanningReceipts.of(
            PlanningIntent.CancelOn("judo-disparu", PlanningFixture.day(PlanningFixture.date(10, 20)), "ex-1"),
            listOf(PlanningFixture.judoTue), PlanningFixture.ZONE,
        )
        assertTrue("le reçu n'affirme aucun changement : ${receipt.textFr}", !receipt.textFr.contains("annulé"))
        assertTrue("le reçu dit que rien n'a changé : ${receipt.textFr}", receipt.textFr.contains("rien n'a été modifié"))
        assertNull("rien à annuler", receipt.undo)
    }
}
