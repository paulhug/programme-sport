package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

/** SDK module test: no local JVM execution claimed. */
class JournalGestureSourceGenerationTest {
    @Test fun sourceChangeRetiresOldGestureWithLockAndLifecycleUnchanged() {
        var source=1L
        val authority=JournalGestureAuthority({7L},{true},{source})
        val old=requireNotNull(authority.capture())
        source++
        assertFalse(authority.accepts(old));assertTrue(authority.accepts(authority.capture()))
    }
    @Test fun sourceChangesDuringCaptureCannotAuthorizeAMixedGeneration() {
        var source=1L;var replace=true
        val authority=JournalGestureAuthority({7L},{if(replace) {replace=false;source++};true},{source})
        assertNull(authority.capture())
        assertTrue(authority.accepts(authority.capture()))
    }
}
