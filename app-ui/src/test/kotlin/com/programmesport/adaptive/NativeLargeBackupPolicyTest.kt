package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeLargeBackupPolicyTest {
    private val run = "SYNTHETIC_test_20261103"

    @Test fun largeBackupRequiresItsSpecificOptInAndActualMethod() {
        val policy = NativeLargeBackupPolicy
        assertEquals(NativeLargeBackupPolicy.Phase.ROUND_TRIP, policy.admit(policy.SUITE, policy.ROUND_TRIP, null, true, run))
        assertNull(policy.admit(policy.SUITE, policy.ROUND_TRIP, null, false, run))
        assertNull(policy.admit("com.programmesport.adaptive.NativePlatformDurabilityTest", policy.ROUND_TRIP, null, true, run))
        assertNull(policy.admit(policy.SUITE, policy.ROUND_TRIP + "[other]", null, true, run))
    }

    @Test fun processPhasesCannotSubstituteOneAnotherOrTheRoundTrip() {
        val policy = NativeLargeBackupPolicy
        assertEquals(NativeLargeBackupPolicy.Phase.WRITE, policy.admit(policy.SUITE, policy.PROCESS, "write", true, run))
        assertEquals(NativeLargeBackupPolicy.Phase.READ, policy.admit(policy.SUITE, policy.PROCESS, "read", true, run))
        for (phase in listOf(null, "", "recreate", "WRITE")) assertNull(policy.admit(policy.SUITE, policy.PROCESS, phase, true, run))
        assertNull(policy.admit(policy.SUITE, policy.ROUND_TRIP, "read", true, run))
    }

    @Test fun runIdentityCannotEscapeThePrivateSyntheticDirectory() {
        val policy = NativeLargeBackupPolicy
        for (bad in listOf("", "short", "../SYNTHETIC", "SYNTHETIC/other", "a".repeat(65))) {
            assertNull(policy.admit(policy.SUITE, policy.PROCESS, "write", true, bad))
        }
    }
}
