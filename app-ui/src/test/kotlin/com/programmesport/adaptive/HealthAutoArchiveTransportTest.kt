package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Every delegated archive port must retain auto ownership across a suspended provider. */
class HealthAutoArchiveTransportTest {
    private val from=Instant.parse("2026-10-01T00:00:00Z")
    private val until=from.plusSeconds(86400)
    private val cursor=ArchiveCursor("hc.synthetic","synthetic",token=null)
    private class Source(private val response:()->Unit):HealthConnectArchiveTransport {
        var calls=0
        private fun answer() {calls++;response()}
        override suspend fun allowed(type:String):Boolean {answer();return true}
        override suspend fun reserve(type:String):String {answer();return "SYNTHETIC-token"}
        override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
            answer();return ArchiveBatch(cursor,cursor.copy(page=1,complete=true),emptyList())
        }
        override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
            answer();return HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next",false,false)
        }
        override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
            answer();return emptyList()
        }
        override suspend fun requireHistoryAccess(from:Instant) {answer()}
        override suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {answer()}
    }
    private fun operations():List<suspend(HealthConnectArchiveTransport)->Unit> = listOf(
        {it.reserve("WeightRecord");Unit},
        {it.snapshot("WeightRecord",from,until,cursor);Unit},
        {it.changes("WeightRecord","SYNTHETIC-before");Unit},
        {it.dailyTotals("StepsRecord",LocalDate.of(2026,10,1),LocalDate.of(2026,10,2),ZoneOffset.UTC);Unit},
        {it.requireHistoryAccess(from)},
        {it.requirePublicationAccess(setOf("WeightRecord"),from)},
    )
    @Test fun disabledOrRetiredWorkersNeverReachAnyDelegatePort()=runBlocking {
        for(operation in operations()) {
            val source=Source {}
            val protected=healthAutoArchiveTransport(source) {false}
            val error=runCatching {operation(protected)}.exceptionOrNull()
            assertTrue(error.toString(),error is IllegalStateException)
            assertEquals(0,source.calls)
        }
        val source=Source {};assertFalse(healthAutoArchiveTransport(source) {false}.allowed("WeightRecord"))
        assertEquals(0,source.calls)
    }
    @Test fun disableOrSelectionChangeDuringAnyDelegateDiscardsItsResponseAndPublicationGrant()=runBlocking {
        for(operation in operations()) {
            var active=true
            val source=Source {active=false}
            val protected=healthAutoArchiveTransport(source) {active}
            val error=runCatching {operation(protected)}.exceptionOrNull()
            assertTrue(error.toString(),error is IllegalStateException)
            assertEquals(1,source.calls)
        }
        var active=true
        val source=Source {active=false}
        assertFalse(healthAutoArchiveTransport(source) {active}.allowed("WeightRecord"))
        assertEquals(1,source.calls)
    }
    @Test fun cancellationDuringPolicyInspectionCannotAuthorizeEvenOneProviderRead()=runBlocking {
        val source=Source {}
        val stopped=CompletableDeferred<Unit>()
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val task=launch {
            try {
                healthAutoArchiveTransport(source) {
                    withContext(NonCancellable) {entered.complete(Unit);release.await()};true
                }.reserve("WeightRecord")
            } catch(_:CancellationException) {stopped.complete(Unit)}
        }
        entered.await();task.cancel();release.complete(Unit)
        withTimeout(2000) {task.join();stopped.await()}
        assertEquals(0,source.calls)
    }
}
