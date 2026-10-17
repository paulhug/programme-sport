package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class Sport47HostTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    @Test fun explicitDumbbellsStayInThePrescriptionAndAreRecheckedAtStart() {
        val facts = OnDemandLocalFacts()
        val view = SessionChange.consult(pack, facts, now, SessionKind.STRENGTH, 45, false,
            setOf("dumbbells"), focus=SessionFocus.UPPER_BODY)
        assertTrue(view.blockers.joinToString(), view.canAccept)
        val mains = view.consultation.proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }
        assertTrue(mains.any { it.load.kind == LoadKind.EQUIPMENT_UNKNOWN && it.load.equipment == "dumbbells" })
        assertTrue(mains.filter { it.load.kind == LoadKind.EQUIPMENT_UNKNOWN }.all { it.load.kg == null })
        assertTrue(facts.storedEquipment.isEmpty())
        val session = SessionChange.sessionToStart(SessionChange.accept(view, now))!!
        assertNull(SessionChange.startRefusal(pack, facts, view, session, false))
        val demand = SessionDemand(SessionKind.STRENGTH,45,false,setOf("dumbbells"),focus=SessionFocus.UPPER_BODY)
        assertTrue(view.matchesDemand(demand))
        assertFalse(view.matchesDemand(demand.copy(focus=SessionFocus.LOWER_BODY)))
        assertFalse(view.matchesDemand(demand.copy(sessionEquipmentIds=setOf("bar20"))))
    }
    @Test fun allDurationsArePassedToTheSameEngineWithoutAHiddenFortyFiveMinuteDefault() {
        for (minutes in listOf(10,20,30,45,60,90,120,180)) {
            val view = SessionChange.consult(pack,OnDemandLocalFacts(),now,SessionKind.STRENGTH,minutes,false,
                setOf("dumbbells"),focus=SessionFocus.UPPER_BODY)
            assertEquals(minutes,view.consultation.proposal.request.minutes)
            if (view.canAccept) assertTrue(view.estimatedMinutes!! <= minutes)
            else {
                assertNull(view.estimatedMinutes)
                assertTrue("Le refus doit expliquer la durée demandée",view.blockers.any {it.contains("$minutes minutes")})
            }
        }
    }
}
