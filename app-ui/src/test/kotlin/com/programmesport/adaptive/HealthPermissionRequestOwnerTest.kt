package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

/** SDK module tests written only. No Health provider or system permission grant. */
class HealthPermissionRequestOwnerTest {
    private fun newOwner()=HealthPermissionRequestOwner<String>()
    @Test fun currentSelectionMayContinueOnlyOnceAndOnlyAfterReturningResumed() {
        val owner=newOwner();val source=Any();val ticket=owner.begin(source,1,"A",setOf("synthetic"))!!
        assertEquals(HealthPermissionRequestOwner.Claim.WAITING,owner.claim(ticket,source,1,"A",true))
        assertTrue(owner.returned(ticket));assertFalse(owner.returned(ticket))
        assertEquals(HealthPermissionRequestOwner.Claim.WAITING,owner.claim(ticket,source,1,"A",false))
        assertEquals(HealthPermissionRequestOwner.Claim.IMPORT,owner.claim(ticket,source,1,"A",true))
        assertEquals(HealthPermissionRequestOwner.Claim.WAITING,owner.claim(ticket,source,1,"A",true))
        assertNull(owner.begin(source,1,"B",emptySet()))
        owner.finish(ticket);assertNotNull(owner.begin(source,1,"B",emptySet()))
    }
    @Test fun aDifferentPeriodOrFamilyCannotUseTheOlderPermissionResult() {
        val owner=newOwner();val source=Any();val old=owner.begin(source,1,"period-A/family-A",emptySet())!!
        owner.returned(old)
        assertEquals(HealthPermissionRequestOwner.Claim.STALE,owner.claim(old,source,1,"period-B/family-B",true))
    }
    @Test fun changingAwayAndBackDoesNotReviveTheRetiredSelection() {
        val owner=newOwner();val source=Any();val old=owner.begin(source,1,"A",emptySet())!!
        owner.retire();owner.returned(old)
        assertEquals(HealthPermissionRequestOwner.Claim.STALE,owner.claim(old,source,1,"A",true))
    }
    @Test fun duplicateOldCallbackCannotConsumeANewerRequest() {
        val owner=newOwner();val source=Any();val old=owner.begin(source,1,"A",emptySet())!!
        owner.returned(old);owner.finish(old)
        val fresh=owner.begin(source,1,"B",emptySet())!!
        assertFalse(owner.returned(old));owner.finish(old)
        assertEquals(HealthPermissionRequestOwner.Claim.WAITING,owner.claim(fresh,source,1,"B",true))
        assertTrue(owner.returned(fresh))
        assertEquals(HealthPermissionRequestOwner.Claim.IMPORT,owner.claim(fresh,source,1,"B",true))
    }
    @Test fun aRecreatedHostCannotAdoptAnOldRamTicket() {
        val owner=newOwner();val source=Any();val old=owner.begin(source,1,"A",emptySet())!!
        owner.close();assertFalse(owner.returned(old))
        val replacement=newOwner()
        assertFalse(replacement.returned(old))
        assertEquals(HealthPermissionRequestOwner.Claim.WAITING,replacement.claim(old,source,1,"A",true))
    }
    @Test fun sameIdsAfterSourceReplacementStillRequireANewExplicitRequest() {
        val owner=newOwner();val source=Any();val old=owner.begin(source,1,"A",emptySet())!!
        owner.returned(old)
        assertEquals(HealthPermissionRequestOwner.Claim.STALE,owner.claim(old,source,2,"A",true))
        owner.finish(old)
        val fresh=owner.begin(source,2,"A",emptySet())!!;owner.returned(fresh)
        assertEquals(HealthPermissionRequestOwner.Claim.STALE,owner.claim(fresh,Any(),2,"A",true))
    }
    @Test fun aHistoryOnlyPermissionResultRefreshesAndNeverCarriesAReadSelection() {
        val owner=newOwner();val source=Any();val ticket=owner.begin(source,1,null,setOf("history"))!!
        owner.returned(ticket)
        assertEquals(HealthPermissionRequestOwner.Claim.REFRESH,owner.claim(ticket,source,1,"new selection",true))
        assertNull(ticket.selection)
    }
    @Test fun sourceAndSelectionAreRevalidatedAfterSuspendedPermissionInspection() {
        val owner=newOwner();val source=Any();val ticket=owner.begin(source,1,"A",emptySet())!!
        owner.returned(ticket);owner.claim(ticket,source,1,"A",true)
        assertTrue(owner.current(ticket,source,1,"A"))
        owner.retire();assertFalse(owner.current(ticket,source,1,"A"))
        assertFalse(owner.current(ticket,source,2,"A"))
    }
}
