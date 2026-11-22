package com.programmesport.adaptive

/** Pure admission of the NEW isolated APK only. Historical debug guards stay at their callers. */
internal object D20FixturePolicy {
    const val APP = "com.programmesport.adaptive.d20"
    const val TEST_APP = "$APP.test"
    const val MARKER_FILE = "native-d20-isolated-fixture-v1"
    const val KIND = "isolated-v1"
    data class Identity(
        val appPackage: String, val appBuildType: String, val appIsolated: Boolean,
        val appSource: String, val installedSource: String, val installedKind: String,
        val testPackage: String, val testSource: String, val testIsolated: Boolean,
        val instrumentationTarget: String, val signaturesMatch: Boolean,
        val runningUid: Int, val targetUid: Int,
    )
    data class Request(val fixture: Boolean, val isolatedOptIn: Boolean, val source: String,
                       val realNetwork: Boolean = false, val networkOptIn: Boolean = false)
    enum class Refusal { APP_IDENTITY, TEST_ACTOR, OPT_IN, SOURCE_SHA, MARKER, NETWORK_OPT_IN }
    fun marker(source: String) = "d20-fixture-v1:$source"
    fun refusal(identity: Identity, request: Request, marker: String?): Refusal? {
        if (identity.appPackage != APP || identity.appBuildType != "d20" || !identity.appIsolated || identity.installedKind != KIND)
            return Refusal.APP_IDENTITY
        if (identity.testPackage != TEST_APP || identity.instrumentationTarget != APP || !identity.testIsolated ||
            !identity.signaturesMatch || identity.targetUid < 10_000 || identity.runningUid != identity.targetUid)
            return Refusal.TEST_ACTOR
        if (!request.fixture || !request.isolatedOptIn) return Refusal.OPT_IN
        val sha = Regex("[0-9a-f]{40}")
        if (!sha.matches(request.source) || request.source == "0".repeat(40) ||
            identity.appSource != request.source || identity.installedSource != request.source || identity.testSource != request.source)
            return Refusal.SOURCE_SHA
        if (marker != marker(request.source)) return Refusal.MARKER
        if (request.realNetwork && !request.networkOptIn) return Refusal.NETWORK_OPT_IN
        // Only this fixed, compiled, independently verified APK pair can reach here on user0.
        return null
    }
}
