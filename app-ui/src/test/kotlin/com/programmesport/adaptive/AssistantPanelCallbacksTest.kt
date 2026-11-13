package com.programmesport.adaptive

import com.programmesport.experience.assistant.AssistantCommitGate
import org.junit.Assert.*
import org.junit.Test

/** Delivery-order counterexamples using the same callbacks wired into production panels. */
class AssistantPanelCallbacksTest {
    private data class Panel(val request:String,val value:Int)
    @Test fun delayedCancelACannotCloseNewerB() {
        val a=Panel("a",20);val b=Panel("b",30);var current:Panel?=a
        val cancelA=AssistantPanelCallbacks(a,{current}).action {current=null}
        current=b;cancelA();assertSame(b,current)
    }
    @Test fun identicalContentStillHasDifferentOpeningOwnership() {
        val a=Panel("same",20);val b=a.copy();var current:Panel?=a
        val invalidA=AssistantPanelCallbacks(a,{current}).action {current=null}
        current=b;assertEquals(a,b);invalidA();assertSame(b,current)
    }
    @Test fun reopeningTheSameSourceUsesANewPanelIdentity() {
        val source=Panel("source",20)
        val a=AssistantPanelItem(source);var current:AssistantPanelItem<Panel>?=a
        val oldClose=AssistantPanelCallbacks(a,{current}).action {current=null}
        oldClose();assertNull(current)
        val b=AssistantPanelItem(source);current=b;oldClose();assertSame(b,current)
    }
    @Test fun theCurrentPanelCanCloseAndAnAlreadyDeliveredCloseHasNoSecondEffect() {
        val a=Panel("a",20);var current:Panel?=a;var calls=0
        val close=AssistantPanelCallbacks(a,{current}).action {calls++;current=null}
        close();close();assertEquals(1,calls);assertNull(current)
    }
    @Test fun aDelayedInvalidationCannotReplaceTheNewPanelsMessage() {
        val a=Panel("a",20);val b=Panel("b",30);var current:Panel?=a;var message="B is current"
        val invalidate=AssistantPanelCallbacks(a,{current}).action {current=null;message="A expired"}
        current=b;invalidate();assertSame(b,current);assertEquals("B is current",message)
    }
    @Test fun aLateFinallyCannotUnlockANewerClarificationAttempt() {
        val a=Any();val b=Any();var attempt:Any?=a
        val finishA=AssistantPanelCallbacks(a,{attempt}).action {attempt=null}
        attempt=b;finishA();assertSame(b,attempt)
        AssistantPanelCallbacks(b,{attempt}).run {attempt=null};assertNull(attempt)
    }
    @Test fun oldSaveCannotPrepareOrRetireTheNewWeeklyBudget() {
        val a=Panel("a",20);val b=Panel("b",30);var current:Panel?=a;val prepared=mutableListOf<Int>()
        val saveA=AssistantPanelCallbacks(a,{current}).action {prepared+=a.value;current=null}
        current=b;saveA();assertTrue(prepared.isEmpty());assertSame(b,current)
        AssistantPanelCallbacks(b,{current}).run {prepared+=b.value;current=null}
        assertEquals(listOf(30),prepared)
    }
    @Test fun currentIdentityDoesNotOverrideALockThreadOrLeaseRefusal() {
        val a=Panel("a",20);var current:Panel?=a;var allowed=false
        val close=AssistantPanelCallbacks(a,{current},{allowed}).action {current=null}
        close();assertSame(a,current);allowed=true;close();assertNull(current)
    }
    @Test fun replacingAPanelRetiresItsApplyPredicateAsWellAsItsCancel() {
        val a=Panel("a",20);val b=a.copy(value=30);var current:Panel?=a
        val reviewA=AssistantPanelCallbacks(a,{current})
        assertTrue(reviewA.isCurrent());current=b;assertFalse(reviewA.isCurrent())
        assertTrue(AssistantPanelCallbacks(b,{current}).isCurrent())
    }
    @Test fun closingTheOldRepositoryTicketNeverRevokesTheNewTicket() {
        val gate=AssistantCommitGate();val a=gate.open("same-thread");val b=gate.open("same-thread")
        var panel:AssistantCommitGate.Ticket?=a
        val old=AssistantPanelCallbacks(a,{panel},{gate.allows(a)})
        panel=b;gate.close(a)
        assertTrue(gate.allows(b));assertFalse(old.isCurrent())
        old.run {gate.close(b)};assertTrue(gate.allows(b))
    }
}
