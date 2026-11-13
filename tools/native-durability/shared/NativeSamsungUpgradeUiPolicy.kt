package com.programmesport.adaptive

/** Closed admission for three existing, already-consented archive UI journeys. No storage or writes. */
internal object NativeSamsungUpgradeUiPolicy {
    const val SUITE = "com.programmesport.adaptive.NativeSamsungUpgradeUiTest"
    const val RECREATE = "migration17AndImportRemainAvailableAfterActivityRecreation"
    const val RELAUNCH = "completeActivityRelaunchReopensExisting17RecordsAndReader"
    const val LOCK = "confirmedImportDetailSurvivesActualActivityBackgroundAndLock"
    val requiredAliases = setOf("programme-sport-database-wrap-v1", "programme-sport-health-data-wrap-v1",
        "programme-sport-samsung-confirmed-v1")
    data class Owners(val secretKeyAliases: Set<String>, val mainDatabase: Boolean, val mainEnvelope: Boolean,
        val healthDatabase: Boolean, val healthEnvelope: Boolean)
    enum class Refusal { SELECTION, OWNER_ALIAS, OWNER_FILES, LOCK_STATE, NATIVE_AUTH_UNAVAILABLE }
    fun refusal(suite: String, method: String, optIn: Boolean, owners: Owners,
        lockEnabled: Boolean, nativeAuthenticationAvailable: Boolean): Refusal? {
        if (!optIn || suite != SUITE || method !in setOf(RECREATE, RELAUNCH, LOCK)) return Refusal.SELECTION
        if (!owners.secretKeyAliases.containsAll(requiredAliases)) return Refusal.OWNER_ALIAS
        if (!owners.mainDatabase || !owners.mainEnvelope || !owners.healthDatabase || !owners.healthEnvelope)
            return Refusal.OWNER_FILES
        if (lockEnabled != (method == LOCK)) return Refusal.LOCK_STATE
        if (method == LOCK && !nativeAuthenticationAvailable) return Refusal.NATIVE_AUTH_UNAVAILABLE
        return null
    }
}
