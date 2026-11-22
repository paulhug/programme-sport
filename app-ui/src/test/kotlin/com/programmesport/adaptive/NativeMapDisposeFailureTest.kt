package com.programmesport.adaptive

import androidx.lifecycle.Lifecycle
import org.junit.Assert.*
import org.junit.Test

class NativeMapDisposeFailureTest {
    @Test fun aThrowingSdkRestoreStillDetachesTheOwnerAndDestroysTheActualLifecycle() {
        val events=mutableListOf<String>()
        val lifetime=NativeMapLifecycle()
        lifetime.bind({events+="start"},{events+="resume"},{events+="pause"},{events+="stop"},
            {events+="destroy"},{events+="memory"})
        lifetime.event(Lifecycle.Event.ON_START)
        lifetime.event(Lifecycle.Event.ON_RESUME)
        var sdkOverride:Boolean?=null
        val failure=IllegalStateException("SDK connectivity listener failed after publication")
        val resources=NativeMapLocalResourceAccess {value ->
            sdkOverride=value
            if(value==null)throw failure
        }
        resources.update(true,true,false)
        var ownerAttached=true
        val actual=runCatching {
            lifetime.disposeOwnedResources({resources.update(true,false,false)}) {
                ownerAttached=false
            }
        }.exceptionOrNull()
        assertSame(failure,actual)
        assertNull(sdkOverride)
        assertFalse(ownerAttached)
        assertFalse("A failed resource close must not leave a live native owner",lifetime.alive)
        assertEquals(listOf("start","resume","pause","stop","destroy"),events)
        lifetime.destroy()
        lifetime.lowMemory()
        assertEquals(1,events.count {it=="destroy"})
        assertFalse(events.contains("memory"))
    }
}
