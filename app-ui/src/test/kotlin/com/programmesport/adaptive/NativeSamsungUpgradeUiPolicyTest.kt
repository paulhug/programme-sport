package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeSamsungUpgradeUiPolicyTest {
    private val owners = NativeSamsungUpgradeUiPolicy.Owners(NativeSamsungUpgradeUiPolicy.requiredAliases,
        true, true, true, true)
    private fun refusal(method: String = NativeSamsungUpgradeUiPolicy.RECREATE, enabled: Boolean = false,
        authentication: Boolean = false, present: NativeSamsungUpgradeUiPolicy.Owners = owners,
        optIn: Boolean = true, suite: String = NativeSamsungUpgradeUiPolicy.SUITE) =
        NativeSamsungUpgradeUiPolicy.refusal(suite, method, optIn, present, enabled, authentication)

    @Test fun onlyThreeExactMethodsAndTheirSpecificOptInAreAdmitted() {
        assertNull(refusal())
        assertNull(refusal(NativeSamsungUpgradeUiPolicy.RELAUNCH))
        assertEquals(NativeSamsungUpgradeUiPolicy.Refusal.SELECTION, refusal(optIn = false))
        assertEquals(NativeSamsungUpgradeUiPolicy.Refusal.SELECTION, refusal(suite = "Other"))
        assertEquals(NativeSamsungUpgradeUiPolicy.Refusal.SELECTION, refusal(method = NativeSamsungUpgradeUiPolicy.RECREATE + "[other]"))
    }
    @Test fun aMissingOrNonSecretAliasCannotBeReplacedByFixtureKeyMaterial() {
        for (alias in owners.secretKeyAliases) {
            assertEquals(NativeSamsungUpgradeUiPolicy.Refusal.OWNER_ALIAS,
                refusal(present = owners.copy(secretKeyAliases = owners.secretKeyAliases - alias)))
        }
    }
    @Test fun existingOwnerFilesAreRequiredBeforeAnyOpeningThatCouldInitializeAnOwner() {
        for (state in listOf(owners.copy(mainDatabase=false), owners.copy(mainEnvelope=false),
            owners.copy(healthDatabase=false), owners.copy(healthEnvelope=false))) {
            assertEquals(NativeSamsungUpgradeUiPolicy.Refusal.OWNER_FILES, refusal(present=state))
        }
    }
    @Test fun readJourneysNeverDisableAnExistingApplicationLock() {
        assertEquals(NativeSamsungUpgradeUiPolicy.Refusal.LOCK_STATE, refusal(enabled=true))
    }
    @Test fun lockJourneyRequiresPreExistingLockAndRealNativeAuthentication() {
        val method=NativeSamsungUpgradeUiPolicy.LOCK
        assertEquals(NativeSamsungUpgradeUiPolicy.Refusal.LOCK_STATE, refusal(method))
        assertEquals(NativeSamsungUpgradeUiPolicy.Refusal.NATIVE_AUTH_UNAVAILABLE, refusal(method,enabled=true))
        assertNull(refusal(method,enabled=true,authentication=true))
    }
}
