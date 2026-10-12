package com.programmesport.healtharchive

/** Display names over exact source provenance, never producer detection from the channel,
 * device model or a substring. Unknown identities remain distinct in all filters/calculations.
 * Public publisher listings verifying the IDs are recorded in docs/V2-SOURCE-PRODUCER-LABELS.md. */
object HealthProducerLabels {
    private val labels = mapOf(
        "com.sec.android.app.shealth" to "Samsung Health",
        "com.samsung.android.wear.shealth" to "Samsung Health · montre",
        "com.strava" to "Strava",
        "com.garmin.android.apps.connectmobile" to "Garmin Connect",
        "com.google.android.apps.fitness" to "Google Fit",
        "com.whoop.android" to "WHOOP",
        "com.hevy" to "Hevy",
    )

    fun known(application: String?): String? = application?.let { labels[it] }

    /** Deterministic names in a displayed list, not new identities or provenance evidence. */
    fun unknownNames(applications: Collection<String?>): Map<String, String> = applications
        .filterNotNull().filter { it.isNotBlank() && known(it) == null }.distinct().sorted()
        .mapIndexed { index, application -> application to "Autre application ${index + 1}" }.toMap()
}
