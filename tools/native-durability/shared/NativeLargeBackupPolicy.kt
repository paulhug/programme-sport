package com.programmesport.adaptive

/** A phase argument cannot broaden the actual JUnit method or opt into any other suite. */
internal object NativeLargeBackupPolicy {
    const val SUITE = "com.programmesport.adaptive.NativeLargeSportBackupTest"
    const val ROUND_TRIP = "authenticated416EventsOver50MiBRestoreThroughNativeCipher"
    const val PROCESS = "authenticated416EventsSurviveActualHostProcessDeath"
    enum class Phase { ROUND_TRIP, WRITE, READ }
    fun admit(suite: String, method: String, phase: String?, optIn: Boolean, run: String): Phase? {
        if (!optIn || suite != SUITE || !Regex("[a-zA-Z0-9_-]{8,64}").matches(run)) return null
        return when {
            method == ROUND_TRIP && phase == null -> Phase.ROUND_TRIP
            method == PROCESS && phase == "write" -> Phase.WRITE
            method == PROCESS && phase == "read" -> Phase.READ
            else -> null
        }
    }
}
