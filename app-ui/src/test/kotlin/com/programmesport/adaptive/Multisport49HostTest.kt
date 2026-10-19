package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.MultisportOnDemand.MultisportSessionKind as Type
import org.junit.Assert.*
import org.junit.Test

class Multisport49HostTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    @Test fun theRealCatalogueOffersAllSixDisciplinesWithoutInventingClimbPrescription() {
        val offered = sessionChangeSports().filter { it.enabled }.flatMap { it.kinds }
        assertTrue(offered.containsAll(listOf(SessionKind.WALK,SessionKind.BIKE,SessionKind.SWIM,SessionKind.RUCK,SessionKind.HYROX,SessionKind.CLIMB)))
        val climb = SessionChange.consult(pack, OnDemandLocalFacts(), now, SessionKind.CLIMB, 37, false)
        assertFalse(climb.canAccept)
        assertTrue(climb.blockers.any { it.contains("pratique libre",ignoreCase=true) })
        assertFalse(SessionChange.consult(pack, OnDemandLocalFacts(), now, SessionKind.HYROX, 90, false).canAccept)
    }
    @Test fun intervalsAreTransportedPreviewedAndRecheckedAtTheRealStart() {
        val facts=OnDemandLocalFacts()
        val view=SessionChange.consult(pack,facts,now,SessionKind.WALK,45,false,multisportKind=Type.INTERVALS)
        assertTrue(view.blockers.joinToString(),view.canAccept)
        val preview=SessionChange.preview(pack,view)!!
        assertTrue(preview.typeFr.contains("Fractionné"))
        val plan=view.consultation.proposal.plan!!.plan
        assertTrue(plan.steps.any { it.block==Block.MAIN && it.sets>1 })
        assertTrue(plan.steps.all {it.paceLow==null && it.paceHigh==null})
        val demand=SessionDemand(SessionKind.WALK,45,false,multisportKind=Type.INTERVALS)
        assertTrue(view.matchesDemand(demand))
        assertFalse(view.matchesDemand(demand.copy(multisportKind=Type.ENDURANCE)))
        val accepted=SessionChange.accept(view,now)
        val session=SessionChange.sessionToStart(accepted)!!
        assertNull(SessionChange.startRefusal(pack,facts,accepted,session,false))
        assertEquals("walk",session.plan.sport)
        assertTrue(session.actual.isEmpty() && session.done.isEmpty())
    }
    @Test fun poolMustBeConfirmedAndRevokingProfileAccessRefusesTheStart() {
        val noPool=SessionChange.consult(pack,OnDemandLocalFacts(),now,SessionKind.SWIM,40,false)
        assertFalse(noPool.canAccept)
        val pool=pack.equipment.first {it.id=="pool"}.copy(confirmed=true)
        val facts=OnDemandLocalFacts(storedEquipment=listOf(pool))
        val unconfirmed=SessionChange.consult(pack,facts,now,SessionKind.SWIM,40,false)
        assertFalse("Le matériel ne confirme pas la piscine surveillée", unconfirmed.canAccept)
        assertNull(SessionChange.sessionToStart(SessionChange.accept(unconfirmed,now)))
        val view=unconfirmed.copy(confirmationProof=com.programmesport.experience.training.OnDemandTypedAdapter.SessionProof(supervisedPool=true))
        assertTrue(view.blockers.joinToString(),view.canAccept)
        val accepted=SessionChange.accept(view,now)
        val session=SessionChange.sessionToStart(accepted)!!
        assertNotNull(SessionChange.startRefusal(pack,OnDemandLocalFacts(),accepted,session,false))
        assertFalse(SessionChange.consult(pack,facts,now,SessionKind.SWIM,40,false,multisportKind=Type.INTERVALS).copy(confirmationProof=view.confirmationProof).canAccept)
        val local=SessionChange.consult(pack,OnDemandLocalFacts(),now,SessionKind.SWIM,40,false,sessionEquipmentIds=setOf("pool"))
        assertFalse("Le matériel ponctuel ne vaut pas confirmation de piscine", local.canAccept)
        assertTrue(local.blockers.joinToString(),local.copy(confirmationProof=com.programmesport.experience.training.OnDemandTypedAdapter.SessionProof(supervisedPool=true)).canAccept)
        assertFalse(pack.equipment.first {it.id=="pool"}.confirmed)
    }
    @Test fun conversationIntervalsStayWithBikeOrSwimAndNeverBecomeRunning() {
        val bike=pack.equipment.first {it.id=="bike"}.copy(confirmed=true)
        val input=SessionOnDemandBridge.input(pack,OnDemandLocalFacts(storedEquipment=listOf(bike)))
        val (state,turn)=SessionOnDemandConversation.turn(pack,input,now,OnDemandConversationState(startedAt=now),"Je veux faire du vélo fractionné pendant 45 minutes")
        assertEquals(SessionKind.BIKE,state.kind);assertEquals(Type.INTERVALS,state.multisportKind);assertNull(state.runKind)
        assertTrue(turn.toString(),turn is OnDemandConversationTurn.Offered)
        val (swim,refused)=SessionOnDemandConversation.turn(pack,input,now,state,"Finalement natation fractionnée 40 minutes")
        assertEquals(SessionKind.SWIM,swim.kind);assertEquals(Type.INTERVALS,swim.multisportKind)
        assertTrue(refused is OnDemandConversationTurn.Refused)
    }
}
