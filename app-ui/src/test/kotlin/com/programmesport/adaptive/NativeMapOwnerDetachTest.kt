package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapOwnerDetachTest {
    @Test fun observerRemovalFailureStillAttemptsTheOtherOwnedDetachActions() {
        val calls=mutableListOf<String>()
        val neighbour=NativeMapLifecycle()
        var neighbourDestroy=0
        neighbour.bind({},{},{},{},{neighbourDestroy++},{})
        val owner=NativeMapLifecycle()
        owner.bind({},{},{},{},{calls+="destroy"},{})
        val failure=IllegalStateException("SYNTHETIC_OBSERVER_REMOVAL")
        val actual=runCatching { owner.disposeOwnedResources({calls+="retire"}) {
            detachNativeMapOwner(
                {calls+="observer";throw failure},
                {calls+="memory"},
                {calls+="probe-clear"},
                {calls+="probe-detach"},
                {calls+="render-listener"},
                {calls+="tile-listener"})
        } }.exceptionOrNull()
        assertSame(failure,actual)
        assertEquals(listOf("retire","observer","memory","probe-clear","probe-detach","render-listener","tile-listener","destroy"),calls)
        assertFalse(owner.alive)
        assertTrue(neighbour.alive)
        assertEquals(0,neighbourDestroy)
        neighbour.destroy()
        assertEquals(1,neighbourDestroy)
    }
    @Test fun multipleDetachFailuresPreserveTheFirstAndDoNotRetryOrSkipAnotherRemoval() {
        val calls=mutableListOf<Int>()
        val first=IllegalArgumentException("SYNTHETIC_FIRST")
        val next=IllegalStateException("SYNTHETIC_SECOND")
        val actual=runCatching {detachNativeMapOwner(
            {calls+=1;throw first}, {calls+=2}, {calls+=3;throw next}, {calls+=4})}.exceptionOrNull()
        assertSame(first,actual)
        assertEquals(listOf(1,2,3,4),calls)
        assertEquals(listOf(next),first.suppressed.toList())
    }
}
