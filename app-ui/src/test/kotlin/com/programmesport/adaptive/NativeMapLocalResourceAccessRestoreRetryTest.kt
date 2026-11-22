package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapLocalResourceAccessRestoreRetryTest {
    @Test fun failedDisableBeforeSdkMutationMustBeRetriedWhileNoOwnerRemains() {
        var actualOverride: Boolean? = null
        var failRestore = true
        val access = NativeMapLocalResourceAccess { connected ->
            if (connected == null && failRestore) {
                failRestore = false
                throw IllegalStateException("synthetic pre-mutation restore failure")
            }
            actualOverride = connected
        }
        access.update(true, true, false)
        assertTrue(runCatching { access.update(true, false, false) }.isFailure)
        assertEquals(true, actualOverride)
        access.update(true, false, false)
        assertNull("An uncertain restore must be retried even if the desired target is unchanged", actualOverride)
    }
}
