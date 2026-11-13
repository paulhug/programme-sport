package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapLocalResourceAccessFailureTest {
    @Test fun failedEnableAfterSdkMutationMustStillBeRestoredByTheLastClose() {
        var actualOverride: Boolean? = null
        var throwOnce = true
        val access = NativeMapLocalResourceAccess { connected ->
            // Exact ordering of SDK13.6.1 ConnectivityReceiver.setConnected:
            // mutate override, then notify potentially throwing listeners (no catch).
            actualOverride = connected
            if (connected == true && throwOnce) {
                throwOnce = false
                throw IllegalStateException("synthetic listener failure after SDK mutation")
            }
        }
        assertTrue(runCatching { access.update(true, true, false) }.isFailure)
        assertEquals(true, actualOverride)
        access.update(true, false, false)
        assertNull("Closing the last owner must restore OS reachability despite a partially failed enable", actualOverride)
    }
}
