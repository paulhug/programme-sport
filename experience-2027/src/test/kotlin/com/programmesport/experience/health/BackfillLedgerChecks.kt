package com.programmesport.experience.health

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Mêmes contre-épreuves exécutables dans JUnit ou avec le compilateur Kotlin autonome, sans doubles de l'algorithme. */
object BackfillLedgerChecks {
    private val zone = ZoneId.of("Europe/Paris")
    private fun day(s: String) = LocalDate.parse(s)
    private val today = day("2026-10-19")
    private val nine = Instant.parse("2026-10-19T07:00:00Z")
    private val sixteen = Instant.parse("2026-10-19T14:00:00Z")
    fun recentReadNeverConfirmsTheRestOfToday() {
        val from = today.minusDays(2); val until = today.plusDays(1)
        val c = BackfillLedger.confirmRead(BackfillLedger.mark(BackfillCursor(), from, until), from, until, nine, zone, false)
        check(c.recentUntil == nine)
        check(BackfillLedger.ranges(c) == listOf(BackfillRange(from, today)))
        val next = BackfillLedger.plan(today, zone, c, day("2024-01-01"), true, null, BackfillPhase.RECENT)
        check(next.request == BackfillWindow(from, until))
        val later = BackfillLedger.confirmRead(BackfillLedger.mark(c, from, until), from, until, sixteen, zone, false)
        check(later.recentUntil == sixteen && BackfillLedger.ranges(later) == BackfillLedger.ranges(c))
    }
    fun v1CoverageSurvivesV2RoundTrip() {
        val raw = "1|2024-01-01|1|2024-01-01|2026-09-01||||"
        val c = BackfillLedger.decode(raw.removeSuffix("|"))
        check(c.confirmedFrom == day("2024-01-01"))
        check(BackfillLedger.decode(BackfillLedger.encode(c)) == c)
        check(BackfillLedger.ranges(c) == listOf(BackfillRange(day("2024-01-01"), day("2026-09-01"))))
    }
    fun disjointPeriodsKeepOnlyTheirRealHole() {
        val old = BackfillCursor(confirmedFrom = day("2026-01-01"), confirmedUntilExclusive = day("2026-02-01"))
        val fresh = BackfillLedger.confirmRead(old, today.minusDays(2), today.plusDays(1), nine, zone, true)
        check(BackfillLedger.ranges(fresh) == listOf(BackfillRange(day("2026-01-01"), day("2026-02-01")), BackfillRange(today.minusDays(2), today)))
        check(BackfillLedger.missing(fresh, day("2026-01-01"), today) == listOf(BackfillRange(day("2026-02-01"), today.minusDays(2))))
        val merged = BackfillLedger.confirmRead(fresh, day("2026-02-01"), today.minusDays(2), nine, zone, true)
        check(BackfillLedger.ranges(merged) == listOf(BackfillRange(day("2026-01-01"), today)))
    }
    fun manualYearsAreAcceptedOnlyByTheDistinctConfirmationPath() {
        val from = day("2024-01-01")
        check(BackfillLedger.confirm(BackfillCursor(), from, today) == BackfillCursor())
        val manual = BackfillLedger.confirmRead(BackfillCursor(), from, today.plusDays(1), nine, zone, true)
        check(BackfillLedger.ranges(manual) == listOf(BackfillRange(from, today)))
        check(BackfillLedger.plan(today, zone, manual, from, true, null, BackfillPhase.HISTORY).kind == BackfillKind.DONE)
        check(BackfillLedger.confirmRead(manual, from, today.plusDays(1), nine, zone, true) == manual)
    }
    fun twoOldFailuresNeverBlockRecentAndExplicitRetryDoesNotConfirmAnything() {
        val c = BackfillCursor(confirmedFrom = today.minusDays(2), confirmedUntilExclusive = today)
        val until = today.minusDays(2); val from = until.minusDays(28)
        val one = BackfillLedger.failed(c, from, until, "TRANSIENT_SOURCE_ERROR")
        val two = BackfillLedger.failed(one, from, until, "TRANSIENT_SOURCE_ERROR")
        check(two.failures.single().attempts == 2)
        check(BackfillLedger.plan(today, zone, two, day("2024-01-01"), true, null, BackfillPhase.RECENT).request != null)
        check(BackfillLedger.plan(today, zone, two, day("2024-01-01"), true, null, BackfillPhase.HISTORY).kind == BackfillKind.BLOCKED)
        val retry = BackfillLedger.retry(two)
        check(BackfillLedger.ranges(retry) == BackfillLedger.ranges(two))
        check(BackfillLedger.plan(today, zone, retry, day("2024-01-01"), true, null, BackfillPhase.HISTORY).request == BackfillWindow(from, until))
    }
    fun permissionFloorAndProviderLimitRemainDifferentFromCoverage() {
        val c = BackfillCursor(refusal = "PROVIDER_LIMIT")
        val p = BackfillLedger.plan(today, zone, c, day("2024-01-01"), false, today.minusDays(29), BackfillPhase.RECENT)
        check(p.request != null && p.missing.single() == BackfillRange(day("2024-01-01"), today))
        check(p.cursor.refusal == "PROVIDER_LIMIT" && BackfillLedger.ranges(p.cursor).isEmpty())
        check(BackfillLedger.plan(today, zone, c, day("2024-01-01"), false, today.minusDays(29), BackfillPhase.HISTORY).request == null)
    }
    fun v2PreservesPendingFailuresAndExactReadHour() {
        val from=today.minusDays(2);val until=today.plusDays(1)
        val c=BackfillLedger.mark(BackfillCursor(recentFrom=from,recentUntil=nine,failures=listOf(BackfillFailure(today.minusDays(30),from,"PERMISSION_REQUIRED",2)),recentAttemptAt=nine),from,until)
        check(BackfillLedger.decode(BackfillLedger.encode(c))==c)
    }
    fun noGapIsClaimedWhenCoverageMerelyTouchesTheOtherSide() {
        val c=BackfillCursor(coverage=listOf(BackfillRange(day("2024-01-01"),day("2024-02-01")),BackfillRange(day("2024-03-01"),day("2024-04-01"))))
        check(BackfillLedger.missing(c,day("2024-01-01"),day("2024-04-01"))==listOf(BackfillRange(day("2024-02-01"),day("2024-03-01"))))
        check(BackfillLedger.decode(BackfillLedger.encode(c))==c)
    }
}
