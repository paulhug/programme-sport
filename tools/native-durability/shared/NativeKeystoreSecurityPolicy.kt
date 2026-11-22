package com.programmesport.adaptive

import android.security.keystore.KeyProperties

/** Observation policy only: neither a key factory nor a hardware requirement for the product. */
internal object NativeKeystoreSecurityPolicy {
    const val SUITE = "com.programmesport.adaptive.NativeKeystoreSecurityDeviceTest"
    const val METHOD = "reportsExistingFactoryKeySecurityWithoutCreatingOrExportingKeys"
    const val OPT_IN = "nativeD20KeystoreSecurityFixture"
    const val CONTRACT = "existing-production-keyinfo-v2"
    const val RUN_ARGUMENT = "nativeKeystoreSecurityRun"

    enum class Level { MATERIEL, LOGICIEL, INCONNU }
    enum class Detail(val level: Level) {
        SECURITY_LEVEL_TRUSTED_ENVIRONMENT(Level.MATERIEL),
        SECURITY_LEVEL_STRONGBOX(Level.MATERIEL),
        SECURITY_LEVEL_UNKNOWN_SECURE(Level.MATERIEL),
        SECURITY_LEVEL_SOFTWARE(Level.LOGICIEL),
        SECURITY_LEVEL_UNKNOWN(Level.INCONNU),
        SECURITY_LEVEL_UNRECOGNIZED(Level.INCONNU),
        KEYINFO_UNAVAILABLE(Level.INCONNU),
        LEGACY_INSIDE_SECURE_HARDWARE_TRUE(Level.MATERIEL),
        LEGACY_INSIDE_SECURE_HARDWARE_FALSE(Level.LOGICIEL),
        ALIAS_ABSENT(Level.INCONNU),
        NOT_SECRET_KEY(Level.INCONNU),
        KEYINFO_ALIAS_MISMATCH(Level.INCONNU),
        GENERAL_SECURITY_EXCEPTION(Level.INCONNU),
        PROVIDER_EXCEPTION(Level.INCONNU),
        SECURITY_EXCEPTION(Level.INCONNU),
    }
    data class FactoryKey(val role: String, val alias: String)

    // Exact existing factory aliases at the source compiled into the D20 pair. No enumeration,
    // user-supplied alias, synthetic replacement key or factory invocation is permitted.
    val keys = listOf(
        FactoryKey("journal_enveloppement", "programme-sport-database-wrap-v1"),
        FactoryKey("sante_archive_enveloppement", "programme-sport-health-data-wrap-v1"),
        FactoryKey("sante_import_attente", "programme-sport-health-sync-v1"),
        FactoryKey("outdoor_et_atelier", "programme-sport-outdoor-journal-v1"),
        FactoryKey("assistant_identifiants", "programme-sport-cloud-key-v1"),
        FactoryKey("assistant_budget", "programme-sport-cloud-budget-v1"),
        FactoryKey("cartes_hors_ligne", "programme-sport-offline-maps-v1"),
        FactoryKey("samsung_archive_confirmee", "programme-sport-samsung-confirmed-v1"),
    )

    fun admits(suite: String, method: String, selector: String?, optIn: String?, source: String, run: String): Boolean =
        suite == SUITE && method == METHOD && selector == "$SUITE#$METHOD" && optIn == CONTRACT &&
            source.matches(Regex("[0-9a-f]{40}")) &&
            run.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))

    /** UNKNOWN_SECURE guarantees at least TEE-equivalent protection, not a particular backend. */
    fun securityDetail(value: Int?): Detail = when (value) {
        KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> Detail.SECURITY_LEVEL_TRUSTED_ENVIRONMENT
        KeyProperties.SECURITY_LEVEL_STRONGBOX -> Detail.SECURITY_LEVEL_STRONGBOX
        KeyProperties.SECURITY_LEVEL_UNKNOWN_SECURE -> Detail.SECURITY_LEVEL_UNKNOWN_SECURE
        KeyProperties.SECURITY_LEVEL_SOFTWARE -> Detail.SECURITY_LEVEL_SOFTWARE
        KeyProperties.SECURITY_LEVEL_UNKNOWN -> Detail.SECURITY_LEVEL_UNKNOWN
        null -> Detail.KEYINFO_UNAVAILABLE
        else -> Detail.SECURITY_LEVEL_UNRECOGNIZED
    }

    /** Used only below API31, never as a fallback for a failed/unknown getSecurityLevel result. */
    fun legacyDetail(value: Boolean?): Detail = when (value) {
        true -> Detail.LEGACY_INSIDE_SECURE_HARDWARE_TRUE
        false -> Detail.LEGACY_INSIDE_SECURE_HARDWARE_FALSE
        null -> Detail.KEYINFO_UNAVAILABLE
    }
}
