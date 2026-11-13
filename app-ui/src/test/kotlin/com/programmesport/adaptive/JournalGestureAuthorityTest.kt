package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class JournalGestureAuthorityTest {
    @Test fun aHiddenThenRestoredSurfaceNeverRevivesAnOldLease() {
        var generation=1L;var visible=true
        val authority=JournalGestureAuthority({generation},{visible})
        val old=requireNotNull(authority.capture())
        visible=false;generation++
        assertFalse(authority.accepts(old));assertNull(authority.capture())
        visible=true
        assertFalse(authority.accepts(old))
        assertTrue(authority.accepts(authority.capture()))
    }
    @Test fun activityReplacementAndMissingLeaseFailClosedButFreshRenderIsStable() {
        val first=JournalGestureAuthority({1L},{true})
        val old=requireNotNull(first.capture())
        assertEquals(old,first.capture())
        val replacement=JournalGestureAuthority({1L},{true})
        assertFalse(replacement.accepts(old));assertFalse(replacement.accepts(null))
        first.close();assertFalse(first.accepts(old));assertNull(first.capture())
        assertTrue(replacement.accepts(replacement.capture()))
    }
    @Test fun admissionThatAlreadySucceededIsIndependentOfLaterLock() {
        var visible=true
        val authority=JournalGestureAuthority({1L},{visible})
        val lease=requireNotNull(authority.capture())
        val admitted=authority.accepts(lease)
        visible=false
        assertTrue(admitted)
        assertFalse(authority.accepts(lease))
    }
}
