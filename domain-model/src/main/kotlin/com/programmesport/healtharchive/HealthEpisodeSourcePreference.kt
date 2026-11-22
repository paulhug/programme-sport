package com.programmesport.healtharchive

/** Presentation preference inside an event already resolved by the identity engine.
 * It never establishes identity or overrides a personally selected / specialised metric source. */
object HealthEpisodeSourcePreference {
    fun rank(record: VersionedHealthRecord): Int = when {
        record.raw.provenance.application == "com.sec.android.app.shealth" || record.raw.key.provider == "samsung_direct" -> 0
        record.raw.provenance.application == "com.samsung.android.wear.shealth" -> 1
        record.raw.provenance.application == "com.garmin.android.apps.connectmobile" -> 2
        else -> 3
    }
    fun label(record: VersionedHealthRecord): String = when (rank(record)) {
        0, 1 -> "Samsung Health"; 2 -> "Garmin"; else -> "la source conservée"
    }
}
