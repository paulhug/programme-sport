package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ChangesResponse
import androidx.health.connect.client.response.ReadRecordsResponse
import androidx.health.connect.client.time.TimeRangeFilter
import java.lang.reflect.Proxy
import java.time.*
import kotlinx.serialization.json.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/** Synthetic records only; the actual HC adapter/core and SQL transactions are exercised. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthConnectDailyAggregationJourneyTest {
    private val types=listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord","TotalCaloriesBurnedRecord")
    private val metrics=listOf(StepsRecord.COUNT_TOTAL,DistanceRecord.DISTANCE_TOTAL,
        ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,TotalCaloriesBurnedRecord.ENERGY_TOTAL)
    private class Fixture(val selected:List<String>,from:String="2026-03-28",until:String="2026-03-31"):AutoCloseable {
        val db=SyntheticHealthDatabase()
        var now=Instant.parse("2026-03-30T10:00:00Z")
        val zone=ZoneId.of("Europe/Paris")
        val choice=HealthConnectImportChoice(from,until,zone.id,selected)
        val aggregateCalls=mutableListOf<Pair<String,Pair<LocalDateTime,LocalDateTime>>>()
        val originFilters=mutableListOf<Set<String>>()
        val rawCalls=mutableMapOf<String,Int>()
        var aggregateError:String?=null
        var aggregateErrorBefore:LocalDateTime?=null
        var rawError:String?=null
        var interruptAtAggregateCall:Int?=null
        var historyGranted=true
        var revoked=false
        var revokeAfterAggregate=false
        var cancelAfterAggregate=false
        val marker="SYNTHETIC_PRIVATE_AGGREGATE_70991"
        val values=mutableMapOf("StepsRecord" to 1234.0,"DistanceRecord" to 4321.0,
            "ActiveCaloriesBurnedRecord" to 321.0,"TotalCaloriesBurnedRecord" to 1987.0)
        private val metrics=mapOf<String,AggregateMetric<*>>("StepsRecord" to StepsRecord.COUNT_TOTAL,
            "DistanceRecord" to DistanceRecord.DISTANCE_TOTAL,"ActiveCaloriesBurnedRecord" to ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
            "TotalCaloriesBurnedRecord" to TotalCaloriesBurnedRecord.ENERGY_TOTAL)
        private fun member(value:Any,prefix:String):Any=requireNotNull(value.javaClass.methods.single {it.name.startsWith(prefix)}.invoke(value))
        val permission=object:PermissionController {
            override suspend fun getGrantedPermissions():Set<String> = if(revoked)emptySet() else
                selected.map {AndroidHealthConnectArchiveTransport.permission(it)}.toSet()+
                    if(historyGranted)setOf(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY) else emptySet()
            override suspend fun revokeAllPermissions() {error("No permission mutation is permitted")}
        }
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,arrayOf(HealthConnectClient::class.java)) {_,method,args->
            when(method.name) {
                "getPermissionController"->permission
                "getChangesToken"->"SYNTHETIC-reserved"
                "getChanges"->ChangesResponse(emptyList(),"SYNTHETIC-next",false,false)
                "readRecords"->{
                    val request=args!![0] as ReadRecordsRequest<*>
                    val type=request.recordType.simpleName!!
                    rawCalls[type]=(rawCalls[type] ?: 0)+1
                    if(rawError==type)throw IllegalArgumentException(marker)
                    ReadRecordsResponse<androidx.health.connect.client.records.Record>(emptyList(),null)
                }
                "aggregateGroupByPeriod"->{
                    val request=args!![0] as AggregateGroupByPeriodRequest
                    @Suppress("UNCHECKED_CAST")
                    val requested=member(request,"getMetrics") as Set<AggregateMetric<*>>
                    val type=metrics.entries.single {setOf(it.value)==requested}.key
                    val range=member(request,"getTimeRangeFilter") as TimeRangeFilter
                    assertNull(range.startTime);assertNull(range.endTime)
                    val start=requireNotNull(range.localStartTime);val end=requireNotNull(range.localEndTime)
                    assertEquals(Period.ofDays(1),member(request,"getTimeRangeSlicer"))
                    @Suppress("UNCHECKED_CAST")
                    val filter=member(request,"getDataOriginFilter") as Set<DataOrigin>
                    val requestedOrigins=filter.map {it.packageName}.toSet()
                    // A grouped source-priority reader legitimately issues exact producer
                    // filters. This port models ONE explicit Samsung producer; other filters
                    // must answer empty, never replay the unfiltered amount under another name.
                    assertTrue(requestedOrigins.size<=1)
                    assertTrue(requestedOrigins.all {it in setOf(HealthConnectDailyAggregateReader.SAMSUNG,
                        "com.samsung.android.wear.shealth","com.garmin.android.apps.connectmobile")})
                    assertEquals(start.toLocalDate().atStartOfDay(),start)
                    assertEquals(end.toLocalDate().atStartOfDay(),end)
                    assertTrue(start<end && Duration.between(start,end)<=Duration.ofDays(28))
                    aggregateCalls+=type to (start to end)
                    originFilters+=requestedOrigins
                    if(interruptAtAggregateCall==aggregateCalls.size)throw CancellationException("SYNTHETIC interruption")
                    if(aggregateError==type && (aggregateErrorBefore?.let {start<it} ?: true))throw IllegalArgumentException(marker)
                    if(revokeAfterAggregate)revoked=true
                    if(cancelAfterAggregate)runBlocking {HealthConnectDurableImport.cancelManual(db.data,now)}
                    if(requestedOrigins.isNotEmpty() && requestedOrigins!=setOf(HealthConnectDailyAggregateReader.SAMSUNG))emptyList() else
                    generateSequence(start) {it.plusDays(1)}.takeWhile {it<end}.mapNotNull {day->
                        // An absent source day must remain absent, never become zero.
                        if(day.toLocalDate()==LocalDate.parse("2026-03-29"))null else {
                            val value=values.getValue(type);val key=metrics.getValue(type).metricKey
                            val result=if(type=="StepsRecord")AggregationResult(mapOf(key to value.toLong()),emptyMap(),setOf(DataOrigin(HealthConnectDailyAggregateReader.SAMSUNG)))
                                else AggregationResult(emptyMap(),mapOf(key to value),setOf(DataOrigin(HealthConnectDailyAggregateReader.SAMSUNG)))
                            AggregationResultGroupedByPeriod(result,day,day.plusDays(1))
                        }
                    }.toList()
                }
                else->error("Unexpected HC method: ${method.name}")
            }
        } as HealthConnectClient
        val queue=mutableListOf<Triple<String,Int,Long>>()
        val machine get()=HealthConnectDurableImport(db.data,AndroidHealthConnectArchiveTransport(client,{now},{zone}),
            {HealthManualAccess.AVAILABLE},{token,step,delay->queue+=Triple(token,step,delay)},{now})
        suspend fun start() {machine.startManual(choice)}
        suspend fun drain() {
            var count=0
            while(queue.isNotEmpty()) {
                check(count++<12)
                val (token,step,delay)=queue.removeAt(0);now=now.plusMillis(delay)
                machine.execute(token,step)
            }
        }
        override fun close() {db.helper.close()}
    }

    @Test fun fourDailyTotalsUseTheLocalPeriodSdkAcrossDstAndReplaceTheStillOpenDay()=runBlocking {
        Fixture(types).use {f->
            f.start();f.drain()
            assertEquals("Each selected cumulative family must actually call the HC aggregation API",types.toSet(),f.aggregateCalls.map {it.first}.toSet())
            assertEquals(types,f.aggregateCalls.take(4).map {it.first})
            f.aggregateCalls.take(4).forEach {assertEquals(LocalDateTime.parse("2026-03-30T00:00"),it.second.first)}
            val rows=f.db.data.healthConnectDailyTotals(LocalDate.parse(f.choice.from),LocalDate.parse(f.choice.until),f.zone)
            assertEquals(12,rows.size)
            types.forEach {type->
                assertEquals(f.values.getValue(type),rows.single {it.type==type && it.day=="2026-03-30"}.value!!,0.00001)
                assertNull(rows.single {it.type==type && it.day=="2026-03-29"}.value)
            }
            assertEquals(HealthManualImportPhase.SUCCEEDED,HealthConnectDurableImport.latestManual(f.db.data)!!.phase)
            assertEquals(types.associateWith {1},f.rawCalls)
            f.values["StepsRecord"]=2345.0;f.now=f.now.plusSeconds(10)
            f.start();f.drain();f.db.reopen()
            val refreshed=f.db.data.healthConnectDailyTotals(LocalDate.parse("2026-03-30"),LocalDate.parse("2026-03-31"),f.zone)
            assertEquals(2345.0,refreshed.single {it.type=="StepsRecord"}.value!!,0.0)
        }
    }

    @Test fun historicalDailyWindowsStayBoundedAndAnInterruptedReadResumesAfterTheFourNewestDays()=runBlocking {
        Fixture(types,"2026-01-01","2026-03-31").use {f->
            f.interruptAtAggregateCall=5;f.start()
            val work=f.queue.removeAt(0)
            try {f.machine.execute(work.first,work.second);fail("The synthetic process interruption must propagate")}
            catch(_:CancellationException) {}
            val recent=f.db.data.healthConnectDailyTotals(LocalDate.parse("2026-03-30"),LocalDate.parse("2026-03-31"),f.zone)
            assertEquals(types.toSet(),recent.map {it.type}.toSet())
            f.db.reopen();f.interruptAtAggregateCall=null
            f.machine.execute(work.first,work.second);f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,HealthConnectDurableImport.latestManual(f.db.data)!!.phase)
            types.forEach {type->
                val newest=f.aggregateCalls.filter {it.first==type && it.second.first==LocalDateTime.parse("2026-03-30T00:00")}
                assertEquals("A persisted newest-day checkpoint must not replay after reopening",1,newest.size)
            }
            val rows=f.db.data.healthConnectDailyTotals(LocalDate.parse(f.choice.from),LocalDate.parse(f.choice.until),f.zone)
            assertEquals(4*89,rows.size)
            assertEquals(rows.size,rows.map {Triple(it.type,it.day,it.zone)}.distinct().size)
        }
    }

    @Test fun aDeniedOldHistoryWindowCannotPreventTheThirtiethRecentCivilDayFromBeingPersisted()=runBlocking {
        val selected=listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
        Fixture(selected,"2026-01-01","2026-03-31").use {f->
            f.historyGranted=false
            f.start();f.drain()
            val floor=com.programmesport.experience.health.HealthSync.historyPermissionFloor(f.now,f.zone)
            val until=LocalDate.parse(f.choice.until)
            val expected=generateSequence(floor) {it.plusDays(1)}.takeWhile {it<until}.map {it.toString()}.toSet()
            assertEquals(30,expected.size)
            val rows=f.db.data.healthConnectDailyTotals(floor,until,f.zone)
            for(type in selected)assertEquals("All recent days must commit before a denied historical request: $type",expected,
                rows.filter {it.type==type}.map {it.day}.toSet())
            assertEquals(30*selected.size,rows.size)
            // The real HC permission boundary rejects older history before provider IPC.
            assertTrue(f.aggregateCalls.all {it.second.first.toLocalDate()>=floor})
            assertTrue(f.aggregateCalls.any {it.second.first.toLocalDate()==floor})
            val status=HealthConnectDurableImport.latestManual(f.db.data)!!
            assertEquals(HealthManualImportPhase.FAILED,status.phase)
            assertEquals(selected.toSet(),status.failedTypes)
            val ticket=Json.parseToJsonElement(f.db.data.setting(HealthConnectDurableImport.SETTING)!!).jsonObject
            val faults=ticket.getValue("dailyFaults").jsonObject
            for(type in selected)assertEquals("HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED",faults.getValue(type).jsonObject.getValue("code").jsonPrimitive.content)
            assertNull(f.db.data.setting("hc_auto_choice"))
        }
    }

    @Test fun explicitRetryKeepsEveryAlreadyPublishedDayOfAPartiallyFailedFamily()=runBlocking {
        Fixture(listOf("StepsRecord"),"2026-03-01","2026-03-31").use {f->
            f.aggregateError="StepsRecord";f.aggregateErrorBefore=LocalDateTime.parse("2026-03-30T00:00")
            // Keep an actual pending raw failure as well, isolating checkpoint retention
            // from the separate case where all raw records have already been confirmed.
            f.rawError="StepsRecord"
            f.start();f.drain()
            assertEquals(HealthManualImportPhase.FAILED,HealthConnectDurableImport.latestManual(f.db.data)!!.phase)
            val newest=f.db.data.healthConnectDailyTotals(LocalDate.parse("2026-03-30"),LocalDate.parse("2026-03-31"),f.zone).single()
            assertEquals(1,f.aggregateCalls.count {it.second.first==LocalDateTime.parse("2026-03-30T00:00")})
            assertTrue(f.db.data.pendingImports(HealthImportSource.HEALTH_CONNECT).isNotEmpty())
            f.db.reopen();f.aggregateError=null;f.rawError=null
            f.start();f.drain()
            assertEquals(HealthManualImportPhase.SUCCEEDED,HealthConnectDurableImport.latestManual(f.db.data)!!.phase)
            assertEquals("An explicit resume starts at the failed window, never replays a committed day",1,
                f.aggregateCalls.count {it.second.first==LocalDateTime.parse("2026-03-30T00:00")})
            assertEquals(newest,f.db.data.healthConnectDailyTotals(LocalDate.parse("2026-03-30"),LocalDate.parse("2026-03-31"),f.zone).single())
        }
    }

    @Test fun aggregateFailureIsClosedVisibleAndRetriedTwiceWithoutRereadingAnAdmittedRawFamily()=runBlocking {
        ShadowLog.clear()
        Fixture(listOf("StepsRecord")).use {f->
            f.aggregateError="StepsRecord";f.start();f.drain()
            assertEquals(3,f.aggregateCalls.size)
            assertEquals(1,f.rawCalls["StepsRecord"])
            val status=HealthConnectDurableImport.latestManual(f.db.data)!!
            assertEquals(HealthManualImportPhase.FAILED,status.phase);assertEquals(setOf("StepsRecord"),status.failedTypes)
            val logs=ShadowLog.getLogsForTag("HealthConnectRead").map {it.msg}
            assertTrue(logs.any {it.contains("stage=SDK_READ") && it.contains("exception=java.lang.IllegalArgumentException")})
            assertTrue(logs.none {it.contains(f.marker)})
            assertFalse(f.db.data.setting(HealthConnectDurableImport.SETTING)!!.contains(f.marker))
        }
    }

    @Test fun validDailyTotalsDoNotTurnAFailingRawFamilyIntoASuccess()=runBlocking {
        Fixture(listOf("StepsRecord")).use {f->
            f.rawError="StepsRecord";f.start();f.drain()
            assertEquals(3,f.rawCalls["StepsRecord"])
            val rows=f.db.data.healthConnectDailyTotals(LocalDate.parse("2026-03-30"),LocalDate.parse("2026-03-31"),f.zone)
            assertEquals(1234.0,rows.single().value!!,0.0)
            assertEquals(HealthManualImportPhase.FAILED,HealthConnectDurableImport.latestManual(f.db.data)!!.phase)
            assertTrue(f.db.data.pendingRuns().single().tasks.any {it.failed && it.diagnostic?.fault?.stage==HealthImportStage.SDK_READ})
        }
    }

    @Test fun cancellationOrPermissionRevocationDuringAnAggregateResponseCannotPublishIt()=runBlocking {
        for(cancel in listOf(false,true))Fixture(listOf("StepsRecord")).use {f->
            f.revokeAfterAggregate=!cancel;f.cancelAfterAggregate=cancel
            f.start();f.drain()
            assertEquals(1,f.aggregateCalls.size)
            assertTrue(f.db.data.healthConnectDailyTotals(LocalDate.parse(f.choice.from),LocalDate.parse(f.choice.until),f.zone).isEmpty())
            assertTrue(f.rawCalls.isEmpty())
            assertEquals(if(cancel)HealthManualImportPhase.CANCELLED else HealthManualImportPhase.FAILED,
                HealthConnectDurableImport.latestManual(f.db.data)!!.phase)
        }
    }
    @Test fun theSyntheticProducerHonorsExactOriginFiltersAndTracksEveryGroupedIpcWithoutAddingTheirAnswers()=runBlocking {
        Fixture(listOf("StepsRecord")).use {f->
            f.start();f.drain()
            assertTrue(f.originFilters.any {it.isEmpty()})
            assertTrue(f.originFilters.any {it==setOf(HealthConnectDailyAggregateReader.SAMSUNG)})
            assertTrue(f.originFilters.any {it==setOf("com.samsung.android.wear.shealth")})
            assertTrue(f.originFilters.any {it==setOf("com.garmin.android.apps.connectmobile")})
            assertEquals(f.aggregateCalls.size,f.originFilters.size)
            val rows=f.db.data.healthConnectDailyTotals(LocalDate.parse(f.choice.from),LocalDate.parse(f.choice.until),f.zone)
            assertEquals(3,rows.size)
            assertEquals(1234.0,rows.single {it.day=="2026-03-30"}.value!!,0.0)
            assertNull(rows.single {it.day=="2026-03-29"}.value)
            assertEquals(HealthManualImportPhase.SUCCEEDED,HealthConnectDurableImport.latestManual(f.db.data)!!.phase)
        }
    }

}
