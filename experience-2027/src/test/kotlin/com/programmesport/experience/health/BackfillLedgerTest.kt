package com.programmesport.experience.health
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
import java.time.ZoneId
class BackfillLedgerTest {
    @Test fun recent() = BackfillLedgerChecks.recentReadNeverConfirmsTheRestOfToday()
    @Test fun migration() = BackfillLedgerChecks.v1CoverageSurvivesV2RoundTrip()
    @Test fun hole() = BackfillLedgerChecks.disjointPeriodsKeepOnlyTheirRealHole()
    @Test fun manual() = BackfillLedgerChecks.manualYearsAreAcceptedOnlyByTheDistinctConfirmationPath()
    @Test fun failures() = BackfillLedgerChecks.twoOldFailuresNeverBlockRecentAndExplicitRetryDoesNotConfirmAnything()
    @Test fun permissions() = BackfillLedgerChecks.permissionFloorAndProviderLimitRemainDifferentFromCoverage()
    @Test fun roundTrip() = BackfillLedgerChecks.v2PreservesPendingFailuresAndExactReadHour()
    @Test fun noFalseContinuity() = BackfillLedgerChecks.noGapIsClaimedWhenCoverageMerelyTouchesTheOtherSide()
    @Test fun realV2PlanCarriesHistoryPermissionFactsWithoutConfirmingUnreadDays() {
        val today = LocalDate.parse("2026-10-18")
        val horizon = LocalDate.parse("2026-07-24")
        val floor = LocalDate.parse("2026-09-18")
        val cursor = BackfillCursor(coverage = listOf(BackfillRange(floor, today)))
        val plan = HealthSync.planBackfill(today, null, null, ZoneId.of("Europe/Paris"), cursor, horizon, false, floor)
        assertEquals(floor, plan.unreadableBefore)
        assertFalse(plan.otherRefusal)
        assertEquals(cursor.coverage, plan.cursor.coverage)
        assertEquals(listOf(BackfillRange(horizon, floor)), plan.missing)
        val available = HealthSync.catchUp(CatchUpFacts(BackfillChannel.HEALTH_CONNECT, plan, today, ZoneId.of("Europe/Paris"),
            historyPermission = HistoryPermission2027.AVAILABLE))
        assertNotNull(available.historyActionFr)
        assertTrue(available.facts.any { it.valueFr.contains("non autorisé") || it.valueFr.contains("sans l’autorisation") })
        val authorized = HealthSync.planBackfill(today, null, null, ZoneId.of("Europe/Paris"), cursor, horizon, true, null)
        assertNull(authorized.unreadableBefore)
        assertNull(HealthSync.catchUp(CatchUpFacts(BackfillChannel.HEALTH_CONNECT, authorized, today, ZoneId.of("Europe/Paris"))).historyActionFr)
        assertEquals(plan.missing, authorized.missing)
        assertEquals(cursor.coverage, authorized.cursor.coverage)
    }
}
