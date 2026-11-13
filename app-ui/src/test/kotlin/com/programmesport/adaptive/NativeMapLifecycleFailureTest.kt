package com.programmesport.adaptive

import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Test

class NativeMapLifecycleFailureTest {
    @Test fun failedLockPauseIsNotRepeatedByStopOrDestroyAndNeverSkipsTheirOwnCleanup() {
        val owner = NativeMapLifecycle()
        val calls = mutableListOf<String>()
        owner.bind({calls += "start"},{calls += "resume"},{calls += "pause";error("SYNTHETIC_PAUSE")},
            {calls += "stop"},{calls += "destroy"},{})
        owner.event(Lifecycle.Event.ON_START);owner.event(Lifecycle.Event.ON_RESUME)
        assertNotNull(runCatching {owner.event(Lifecycle.Event.ON_PAUSE)}.exceptionOrNull())
        owner.event(Lifecycle.Event.ON_STOP)
        owner.event(Lifecycle.Event.ON_DESTROY)
        assertEquals(listOf("start","resume","pause","stop","destroy"),calls)
        assertFalse(owner.alive)
    }

    @Test fun synchronousSdkCallbackDuringRetirementCannotReadOrReviveTheRetiredMap() {
        val owner = NativeMapLifecycle()
        val events = mutableListOf<String>()
        var staleReads = 0
        owner.bind({events += "start"},{events += "resume"},{events += "pause"},{events += "stop"},
            {events += "destroy"},{events += "memory"})
        owner.event(Lifecycle.Event.ON_START); owner.event(Lifecycle.Event.ON_RESUME)
        owner.disposeOwnedResources({
            assertFalse(owner.alive)
            if (owner.alive) staleReads++
            owner.event(Lifecycle.Event.ON_RESUME)
            owner.lowMemory()
            owner.disposeOwnedResources({error("reentrant retirement")},{error("reentrant detach")})
            events += "retire"
        }, {events += "detach"})
        assertEquals(0, staleReads)
        assertEquals(listOf("start","resume","retire","detach","pause","stop","destroy"),events)
    }

    @Test fun activityDestroyBeforeCompositionDisposalStillRetiresAllJavaResourcesExactlyOnce() {
        val owner = NativeMapLifecycle()
        var nativeDestroyed = 0
        val removals = mutableListOf<String>()
        owner.bind({},{},{},{},{nativeDestroyed++},{})
        owner.event(Lifecycle.Event.ON_DESTROY)
        assertFalse(owner.alive)
        owner.disposeOwnedResources({removals += "SDK listeners and requests"}, {removals += "observers and parent"})
        owner.disposeOwnedResources({error("second retirement")},{error("second detach")})
        assertEquals(1,nativeDestroyed)
        assertEquals(listOf("SDK listeners and requests","observers and parent"),removals)
    }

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
