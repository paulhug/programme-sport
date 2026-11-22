package com.programmesport.adaptive

/** Closed additions to the isolated bench, never a class-wide admission by an instrumentation argument. */
internal object D20FixtureScenarios {
    enum class Kind { DOCUMENTS, BACKUP, SPORT_SMOKE }
    private const val FUNCTIONAL = "com.programmesport.adaptive.NativeFunctionalConvergenceTest"
    private const val PLATFORM = "com.programmesport.adaptive.NativePlatformDurabilityTest"

    fun kind(suite: String, method: String, dataOptIn: Boolean = false): Kind? = when (suite to method) {
        FUNCTIONAL to "contentResolverTcxPreviewSurvivesActivityRecreationAndFailedReplacementWithoutImplicitImport" -> Kind.DOCUMENTS
        PLATFORM to "aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts" -> if (dataOptIn) Kind.BACKUP else null
        FUNCTIONAL to "sessionNavigationNotificationActivityRecreationAndActualFinish",
        FUNCTIONAL to "weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity" -> if (dataOptIn) Kind.SPORT_SMOKE else null
        else -> null
    }
}
