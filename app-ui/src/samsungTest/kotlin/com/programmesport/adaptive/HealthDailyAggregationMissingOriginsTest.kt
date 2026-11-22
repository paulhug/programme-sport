package com.programmesport.adaptive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Models actual pre-extension10 SDK responses: grouped values have no origin metadata,
 * while the non-grouped response exposes metadata. Only exact filtered day values are used. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthDailyAggregationMissingOriginsTest {
    private val samsung="com.sec.android.app.shealth"
    private val phone="synthetic.phone"
    private data class Call(val operation:String,val type:String,val origin:String?,val from:LocalDate,val until:LocalDate)
    private class Fixture {
        val zone=ZoneId.of("Europe/Paris")
        var deviceZone=zone
        val now=Instant.parse("2026-11-01T12:00:00Z")
        val metrics=linkedMapOf<String,AggregateMetric<*>>("StepsRecord" to StepsRecord.COUNT_TOTAL,
            "DistanceRecord" to DistanceRecord.DISTANCE_TOTAL,"ActiveCaloriesBurnedRecord" to ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
        var producer="synthetic.phone"
        var metadataOrigins:Set<String>?=null
        var metadataMetric=true
        var disappear=false
        var contradictoryFilteredOrigins=false
        var revoked=false
        var permissionCalls=0
        var after:((Call)->Unit)?=null
        val calls=mutableListOf<Call>()
        val origins=mutableListOf<Set<String>>()
        val permission=object:PermissionController {
            override suspend fun getGrantedPermissions():Set<String> {
                permissionCalls++
                return if(revoked)emptySet() else metrics.keys.map {AndroidHealthConnectArchiveTransport.permission(it)}.toSet()+
                    HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
            }
            override suspend fun revokeAllPermissions() {error("No permission mutation")}
        }
        private fun member(value:Any,prefix:String):Any=value.javaClass.methods.single {it.name.startsWith(prefix)}.invoke(value)
        private fun value(type:String,metadata:Boolean=false):Double=if(metadata)73451.0 else if(type=="StepsRecord")0.0 else 4321.0
        private fun result(type:String,number:Double,originNames:Set<String>):AggregationResult {
            val key=metrics.getValue(type).metricKey;val dataOrigins=originNames.map(::DataOrigin).toSet()
            return if(type=="StepsRecord")AggregationResult(mapOf(key to number.toLong()),emptyMap(),dataOrigins)
                else AggregationResult(emptyMap(),mapOf(key to number),dataOrigins)
        }
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,arrayOf(HealthConnectClient::class.java)) {_,method,args->
            when(method.name) {
                "getPermissionController"->permission
                "aggregateGroupByPeriod","aggregate"->{
                    val request=requireNotNull(args!![0])
                    @Suppress("UNCHECKED_CAST")
                    val requested=member(request,"getMetrics") as Set<AggregateMetric<*>>
                    val type=metrics.entries.single {setOf(it.value)==requested}.key
                    val range=member(request,"getTimeRangeFilter") as TimeRangeFilter
                    assertNull(range.startTime);assertNull(range.endTime)
                    val start=requireNotNull(range.localStartTime);val end=requireNotNull(range.localEndTime)
                    assertEquals(start.toLocalDate().atStartOfDay(),start);assertEquals(end.toLocalDate().atStartOfDay(),end)
                    assertTrue(ChronoUnit.DAYS.between(start.toLocalDate(),end.toLocalDate()) in 1..28)
                    @Suppress("UNCHECKED_CAST")
                    val filter=member(request,"getDataOriginFilter") as Set<DataOrigin>
                    require(filter.size<=1)
                    val origin=filter.singleOrNull()?.packageName
                    val call=Call(method.name,type,origin,start.toLocalDate(),end.toLocalDate());calls+=call
                    val response=if(request is AggregateRequest) {
                        assertNull(origin)
                        val names=metadataOrigins ?: setOf(producer)
                        if(metadataMetric)result(type,value(type,true),names) else AggregationResult(emptyMap(),emptyMap(),names.map(::DataOrigin).toSet())
                    } else {
                        assertTrue(request is AggregateGroupByPeriodRequest)
                        assertEquals(Period.ofDays(1),member(request,"getTimeRangeSlicer"))
                        if(origin!=null && (origin!=producer || disappear))emptyList() else
                            generateSequence(start) {it.plusDays(1)}.takeWhile {it<end}.map {day->
                                val names=if(origin!=null && contradictoryFilteredOrigins)setOf("synthetic.wrong.origin") else emptySet()
                                AggregationResultGroupedByPeriod(result(type,value(type),names),day,day.plusDays(1))
                            }.toList()
                    }
                    after?.invoke(call)
                    response
                }
                else->error("Unexpected synthetic SDK method: ${method.name}")
            }
        } as HealthConnectClient
        fun reader()=HealthConnectDailyAggregateReader(client,{now},{origins+=it},{deviceZone})
    }

    @Test fun threeFamiliesOver365DaysDiscoverThePhoneWithoutAcceptingTheCompanionValueOrRepeatingKnownProbes()=runBlocking {
        val f=Fixture();val until=LocalDate.of(2026,11,2);val first=until.minusDays(365)
        val rows=mutableListOf<HealthConnectDailyTotal>()
        for(type in f.metrics.keys) {
            var end=until
            while(end>first) {
                val from=maxOf(first,end.minusDays(if(end==until)1 else 28))
                rows+=f.reader().read(type,from,end,f.zone);end=from
            }
        }
        assertEquals(1095,rows.size);assertEquals(1095,rows.map {it.type to it.day}.distinct().size)
        assertTrue(rows.filter {it.type=="StepsRecord"}.all {it.value==0.0})
        assertTrue(rows.filter {it.type!="StepsRecord"}.all {it.value==4321.0})
        assertTrue(rows.none {it.value==73451.0})
        assertEquals(42,f.calls.count {it.operation=="aggregate"})
        assertEquals(210,f.calls.count {it.operation=="aggregateGroupByPeriod"})
        assertEquals(42*13,f.permissionCalls)
        assertEquals(42,f.origins.size);assertTrue(f.origins.all {it==setOf(phone)})
        val windows=f.calls.groupBy {Triple(it.type,it.from,it.until)}
        assertEquals(42,windows.size)
        windows.values.forEach {calls->
            assertEquals(6,calls.size)
            assertEquals(4,calls.filter {it.origin!=null}.map {it.origin}.distinct().size)
            assertEquals(1,calls.count {it.operation=="aggregate"})
        }
    }

    @Test fun anExactKnownSamsungFilterNeedsNoMetadataCompanionEvenWhenAllGroupedOriginsAreMissing()=runBlocking {
        val f=Fixture();f.producer=samsung
        val rows=f.reader().read("StepsRecord",LocalDate.of(2026,10,24),LocalDate.of(2026,10,27),f.zone)
        assertTrue(rows.all {it.value==0.0});assertEquals(2,f.calls.size)
        assertTrue(f.calls.none {it.operation=="aggregate"});assertEquals(listOf(setOf(samsung)),f.origins)
    }

    @Test fun unidentifiableOrDisappearingSourcesCannotTurnAReceivedValueIntoASuccessfulAbsentDay()=runBlocking {
        for(mode in 0..2) {
            val f=Fixture()
            when(mode) {0->f.metadataOrigins=emptySet();1->f.disappear=true;else->f.metadataMetric=false}
            val error=runCatching {f.reader().read("StepsRecord",LocalDate.of(2026,10,25),LocalDate.of(2026,10,26),f.zone)}.exceptionOrNull()
            assertTrue(error is HealthImportFailure)
            assertEquals(HealthFailureReason.ASSOCIATION_MISMATCH,(error as HealthImportFailure).fault.reason)
            assertTrue(f.origins.isEmpty())
            assertEquals(1,f.calls.count {it.operation=="aggregate"})
            assertEquals(f.calls.size,f.calls.distinct().size) // no reread of a known empty exact filter
        }
    }

    @Test fun revocationZoneChangeOrCancellationDuringTheCompanionCannotPublishOrReadThePhone()=runBlocking {
        for(mode in 0..2) {
            val f=Fixture()
            f.after={call->if(call.operation=="aggregate")when(mode) {
                0->f.revoked=true
                1->f.deviceZone=ZoneId.of("America/New_York")
                else->throw CancellationException("SYNTHETIC metadata call retired")
            }}
            val error=runCatching {f.reader().read("StepsRecord",LocalDate.of(2026,10,25),LocalDate.of(2026,10,26),f.zone)}.exceptionOrNull()
            assertNotNull(error);assertTrue(f.origins.isEmpty())
            assertEquals(5,f.calls.size);assertTrue(f.calls.none {it.origin==phone})
            if(mode==2)assertTrue(error is CancellationException)
        }
    }

    @Test fun aFilteredResponseWithAnotherNonemptyOriginIsStillRejectedAfterMetadataDiscovery()=runBlocking {
        val f=Fixture();f.contradictoryFilteredOrigins=true
        val error=runCatching {f.reader().read("StepsRecord",LocalDate.of(2026,10,25),LocalDate.of(2026,10,26),f.zone)}.exceptionOrNull()
        assertNotNull(error);assertTrue(f.origins.isEmpty());assertEquals(1,f.calls.count {it.origin==phone})
    }
    @Test fun aDurableImportKeepsTheUnattributableDayAsAnExplicitDailyFaultInsteadOfSucceeded()=runBlocking {
        val f=Fixture();f.metadataOrigins=emptySet()
        val db=SyntheticHealthDatabase();var clock=f.now
        data class Work(val token:String,val step:Int,val wait:Long)
        val queue=ArrayDeque<Work>()
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals=true
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String)="SYNTHETIC-reserved"
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor)=
                ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),emptyList())
            override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next",false,false)
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId)=f.reader().read(type,from,until,zone)
        }
        try {
            val machine=HealthConnectDurableImport(db.data,transport,{HealthManualAccess.AVAILABLE},
                {token,step,wait->queue.addLast(Work(token,step,wait));Unit},{clock})
            machine.startManual(HealthConnectImportChoice("2026-10-25","2026-10-26",f.zone.id,listOf("StepsRecord")))
            var count=0
            while(queue.isNotEmpty()) {check(count++<12);val work=queue.removeFirst();clock=clock.plusMillis(work.wait);machine.execute(work.token,work.step)}
            val state=requireNotNull(HealthConnectDurableImport.latestManual(db.data))
            assertEquals(HealthManualImportPhase.FAILED,state.phase)
            assertEquals(HealthFailureReason.ASSOCIATION_MISMATCH,state.dailyFaults.getValue("StepsRecord").reason)
            assertTrue(state.dailyUntil.isEmpty());assertTrue(f.origins.isEmpty())
            assertTrue(db.data.healthConnectDailyTotals(LocalDate.of(2026,10,25),LocalDate.of(2026,10,26),f.zone).isEmpty())
            assertEquals(1,db.data.runs().size)
        } finally {db.helper.close()}
    }

    @Test fun aCancelledReadDoesNotReuseOldCandidateOrEmptyFilteredResponsesAfterTheProducerChanges()=runBlocking {
        val f=Fixture();f.after={if(it.operation=="aggregate")throw CancellationException("SYNTHETIC cancelled discovery")}
        val from=LocalDate.of(2026,10,25);val until=from.plusDays(1)
        assertTrue(runCatching {f.reader().read("StepsRecord",from,until,f.zone)}.exceptionOrNull() is CancellationException)
        val before=f.calls.size;f.after=null;f.producer="synthetic.replacement"
        val rows=f.reader().read("StepsRecord",from,until,f.zone)
        assertEquals(0.0,rows.single().value!!,0.0)
        val resumed=f.calls.drop(before)
        assertEquals(6,resumed.size);assertEquals(1,resumed.count {it.origin=="synthetic.replacement"})
        assertTrue(resumed.none {it.origin==phone});assertEquals(listOf(setOf("synthetic.replacement")),f.origins)
    }

}
