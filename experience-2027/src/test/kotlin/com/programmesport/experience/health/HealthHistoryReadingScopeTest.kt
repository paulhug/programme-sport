package com.programmesport.experience.health

import java.math.BigDecimal
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class HealthHistoryReadingScopeTest {
    private val first=LocalDate.parse("2026-08-01")
    private val last=LocalDate.parse("2026-10-19")
    private val channel=BackfillChannel.HEALTH_CONNECT
    private fun bucket(source:String)=HistoryBucket(SeriesKey("weight","kg",source),source,LocalDate.parse("2026-10-01"),last,
        1,BigDecimal("70"),BigDecimal("70"),BigDecimal("70"),BigDecimal("70"),Instant.parse("2026-10-10T08:00:00Z"))
    private fun inputs(source:String,buckets:List<HistoryBucket>,unread:List<UnreadSpan>)=HistoryInputs(
        "weight","kg","Poids",first,last,HistoryResolution.MONTH,HistoryRead.Ready(buckets),source,last,ZoneId.of("UTC"),
        unread,mapOf("watch-A" to channel,"watch-B" to channel))
    @Test fun twoDevicesOfOneChannelDoNotBorrowEachOthersMissingPeriods() {
        val a=UnreadSpan(channel,first,first.plusMonths(1).minusDays(1),UnreadKind.PENDING,"watch-A")
        val b=UnreadSpan(channel,first.plusMonths(1),first.plusMonths(2).minusDays(1),UnreadKind.PENDING,"watch-B")
        val scene=HealthHistory.scene(inputs("watch-A",listOf(bucket("watch-A"),bucket("watch-B")),listOf(a,b)))
        assertEquals(UnreadKind.PENDING,scene.columns[0].unread)
        assertNull(scene.columns[1].unread)
        assertEquals(1,scene.unreadFr.size)
        assertEquals(channel,scene.catchUp)
    }
    @Test fun anEmptyExplicitSourceDoesNotSilentlyBecomeTheOtherProducer() {
        val scene=HealthHistory.scene(inputs("watch-A",listOf(bucket("watch-B")),listOf(
            UnreadSpan(channel,first,last,UnreadKind.PENDING,"watch-A"))))
        assertTrue(scene.columns.isEmpty())
        assertEquals("watch-A",scene.sources.single {it.selected}.key)
        assertEquals(0L,scene.sources.single {it.selected}.count)
        assertEquals(channel,scene.catchUp)
        assertFalse(scene.statusFr!!.contains("valeur nulle"))
    }
    @Test fun aDifferentSourceGapCannotTurnAReadEmptySelectionIntoPending() {
        val scene=HealthHistory.scene(inputs("watch-A",emptyList(),listOf(
            UnreadSpan(channel,first,last,UnreadKind.PENDING,"watch-B"))))
        assertNull(scene.catchUp);assertTrue(scene.unreadFr.isEmpty())
        assertTrue(scene.statusFr!!.contains("Aucune mesure sur cette période"))
    }
    @Test fun permissionAndPendingRangesNeverCoverAnAlreadyConfirmedIsland() {
        val floor=LocalDate.parse("2026-09-18")
        val cursor=BackfillCursor(horizon=first,coverage=listOf(BackfillRange(LocalDate.parse("2026-10-01"),LocalDate.parse("2026-10-10"))))
        val plan=BackfillLedger.plan(last,ZoneId.of("UTC"),cursor,first,false,floor,BackfillPhase.HISTORY)
        val spans=HealthSync.unreadSpans(channel,plan,"watch-A")
        assertEquals(floor.minusDays(1),spans.single {it.kind==UnreadKind.NOT_AUTHORIZED}.through)
        assertTrue(spans.filter {it.kind==UnreadKind.PENDING}.all {it.from>=floor})
        assertFalse(spans.any {LocalDate.parse("2026-10-05") in it.from..it.through})
        assertTrue(spans.any {LocalDate.parse("2026-10-15") in it.from..it.through})
        assertTrue(spans.all {it.sourceKey=="watch-A"})
    }
    @Test fun aProviderLimitIsNotAnInventedPendingRead() {
        val cursor=BackfillCursor(horizon=first,refusal="PROVIDER_LIMIT")
        val plan=BackfillLedger.plan(last,ZoneId.of("UTC"),cursor,first,true,null,BackfillPhase.HISTORY)
        assertTrue(HealthSync.unreadSpans(channel,plan,"watch-A").isEmpty())
        assertEquals(cursor.coverage,plan.cursor.coverage)
    }
    @Test fun aReadFailureKeepsItsRetryAndNeverBecomesAPendingOrAnEmptySuccess() {
        val scene=HealthHistory.scene(inputs("watch-A",emptyList(),listOf(
            UnreadSpan(channel,first,last,UnreadKind.PENDING,"watch-A"))).copy(read=HistoryRead.Failed))
        assertTrue(scene.retry);assertTrue(scene.statusFr!!.contains("Lecture impossible"));assertTrue(scene.unreadFr.isEmpty())
        assertNull(scene.catchUp)
    }
}
