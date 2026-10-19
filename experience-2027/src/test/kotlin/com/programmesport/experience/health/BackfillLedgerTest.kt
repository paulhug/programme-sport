package com.programmesport.experience.health
import org.junit.Test
class BackfillLedgerTest {
    @Test fun recent() = BackfillLedgerChecks.recentReadNeverConfirmsTheRestOfToday()
    @Test fun migration() = BackfillLedgerChecks.v1CoverageSurvivesV2RoundTrip()
    @Test fun hole() = BackfillLedgerChecks.disjointPeriodsKeepOnlyTheirRealHole()
    @Test fun manual() = BackfillLedgerChecks.manualYearsAreAcceptedOnlyByTheDistinctConfirmationPath()
    @Test fun failures() = BackfillLedgerChecks.twoOldFailuresNeverBlockRecentAndExplicitRetryDoesNotConfirmAnything()
    @Test fun permissions() = BackfillLedgerChecks.permissionFloorAndProviderLimitRemainDifferentFromCoverage()
    @Test fun roundTrip() = BackfillLedgerChecks.v2PreservesPendingFailuresAndExactReadHour()
    @Test fun noFalseContinuity() = BackfillLedgerChecks.noGapIsClaimedWhenCoverageMerelyTouchesTheOtherSide()
}
