package com.programmesport.adaptive

import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Test

class NativeMapLifecycleFailureTest {
    @Test fun pauseFailureCannotSkipStopAndDestroyOrLeaveAnOwnerAlive() = checkFailure("pause")
    @Test fun stopFailureCannotSkipDestroyOrLeaveAnOwnerAlive() = checkFailure("stop")

    private fun checkFailure(failing:String) {
        val events=mutableListOf<String>()
        val owner=NativeMapLifecycle()
        val failure=IllegalStateException("SYNTHETIC_$failing")
        fun event(name:String) { events+=name; if(name==failing)throw failure }
        owner.bind({event("start")},{event("resume")},{event("pause")},{event("stop")},
            {event("destroy")},{event("memory")})
        owner.event(Lifecycle.Event.ON_START)
        owner.event(Lifecycle.Event.ON_RESUME)
        val actual=runCatching { owner.disposeOwnedResources({events+="retire"},{events+="detach"}) }.exceptionOrNull()
        assertSame(failure,actual)
        assertEquals(listOf("start","resume","retire","detach","pause","stop","destroy"),events)
        assertFalse(owner.alive)
        val completed=events.toList()
        owner.destroy();owner.event(Lifecycle.Event.ON_RESUME);owner.lowMemory()
        assertEquals(completed,events)
    }

    @Test fun detachAndNativeDestroyFailuresCannotReviveOrTouchANeighbouringOwner() {
        val events=mutableListOf<String>()
        val owner=NativeMapLifecycle()
        val neighbour=NativeMapLifecycle()
        var neighbourResume=0
        var neighbourDestroy=0
        owner.bind({},{},{},{},{events+="destroy";error("SYNTHETIC_DESTROY")},{})
        neighbour.bind({},{neighbourResume++},{},{},{neighbourDestroy++},{})
        neighbour.event(Lifecycle.Event.ON_START)
        neighbour.event(Lifecycle.Event.ON_RESUME)
        val actual=runCatching {owner.disposeOwnedResources({events+="retire"},{events+="detach";error("SYNTHETIC_DETACH")})}.exceptionOrNull()
        assertNotNull(actual)
        assertEquals(listOf("retire","detach","destroy"),events)
        assertFalse(owner.alive)
        owner.destroy();owner.event(Lifecycle.Event.ON_RESUME)
        assertEquals(1,events.count {it=="destroy"})
        assertTrue(neighbour.alive);assertEquals(1,neighbourResume);assertEquals(0,neighbourDestroy)
        neighbour.event(Lifecycle.Event.ON_PAUSE);neighbour.event(Lifecycle.Event.ON_RESUME)
        assertEquals(2,neighbourResume)
        neighbour.destroy();assertEquals(1,neighbourDestroy)
    }
}
