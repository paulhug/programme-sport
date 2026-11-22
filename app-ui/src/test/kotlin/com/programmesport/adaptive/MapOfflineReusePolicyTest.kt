package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class MapOfflineReusePolicyTest {
    private fun allowed(policy: String, expired: Long = 1L, owner: Boolean = true, offline: Boolean = true) =
        MapOfflineReusePolicy.allowStale(policy, expired, owner, offline)

    @Test fun disconnectedPrivateCacheCanServeExpiredUnrestrictedResponsesWithoutInventingADeadline() {
        for (policy in listOf("max-age=60", "public, max-age=0", "private, max-age=60", "", "immutable, max-age=60")) {
            assertTrue(policy, allowed(policy))
            assertTrue(policy, allowed(policy, Long.MAX_VALUE))
        }
    }

    @Test fun currentLiveOwnerAndActualOsDisconnectionAreBothRequired() {
        assertFalse(allowed("max-age=60", owner=false))
        assertFalse(allowed("max-age=60", offline=false))
        assertFalse(allowed("max-age=60", expired=-1L))
        assertTrue(allowed("max-age=60", expired=0L))
    }

    @Test fun prohibitionsAlwaysWinEvenOverAnExplicitStaleIfErrorWindow() {
        for (restriction in listOf("no-store", "NO-CACHE", "must-revalidate", "no-cache=\"Set-Cookie, Authorization\"")) {
            assertFalse(restriction, allowed("max-age=60, $restriction, stale-if-error=600"))
        }
    }

    @Test fun explicitStaleIfErrorBoundsAreExactAndNeverBecomeFreshness() {
        assertTrue(allowed("max-age=60, stale-if-error=120", 120L))
        assertFalse(allowed("max-age=60, stale-if-error=120", 121L))
        assertTrue(allowed("max-age=60, stale-if-error=0", 0L))
        assertFalse(allowed("max-age=60, stale-if-error=0", 1L))
        assertTrue(allowed("max-age=60, stale-if-error=\"120\"", 120L))
        assertTrue(allowed("max-age=60, stale-if-error=${Long.MAX_VALUE}", Long.MAX_VALUE))
    }

    @Test fun malformedOrAmbiguousControlsCannotBecomeAbsentRestrictions() {
        for (policy in listOf("max-age=60, max-age=60", "max-age=-1", "max-age=+60", "max-age=1.0",
            "stale-if-error", "stale-if-error=", "stale-if-error=-1", "stale-if-error=+1",
            "stale-if-error=9223372036854775808", "stale-if-error=1, stale-if-error=2",
            "max-age=60, public, private", "max-age=60,", "max-age=60,,immutable",
            "max-age=60, extension=\"unterminated", "max-age=60\r\nno-cache", "public=1", "\u007f", "\u00a0")) {
            assertFalse(policy, allowed(policy))
        }
    }

    @Test fun validUnknownExtensionsAndQuotedFieldListsDoNotHideAnyProhibition() {
        assertTrue(allowed("private=\"Set-Cookie, Authorization\", max-age=60, extension=\"a,b\""))
        assertFalse(allowed("private=\"Set-Cookie, Authorization\", max-age=60, extension=\"a,b\", no-cache"))
        assertFalse(allowed("max-age=60, extension=\"a\\\"b\", must-revalidate"))
        assertTrue(allowed("max-age=60, proxy-revalidate, s-maxage=0")) // shared-cache directives; this cache is private
    }
}
