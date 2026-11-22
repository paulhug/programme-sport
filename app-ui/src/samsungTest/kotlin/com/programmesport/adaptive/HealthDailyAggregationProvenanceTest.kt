package com.programmesport.adaptive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.aggregate.AggregationResult
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real grouped reader, synthetic SDK aggregate/permission port; no health service or hardware. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthDailyAggregationProvenanceTest {
    private val samsung="com.sec.android.app.shealth"
    private val wear="com.samsung.android.wear.shealth"
    private val garmin="com.garmin.android.apps.connectmobile"
    private val phone="synthetic.phone"
    private class Fixture {
        val zone=ZoneId.of("Europe/Paris")
        var deviceZone=zone
        val now=Instant.parse("2026-11-01T12:00:00Z")
        val metrics=mapOf<String,AggregateMetric<*>>("StepsRecord" to StepsRecord.COUNT_TOTAL,
            "DistanceRecord" to DistanceRecord.DISTANCE_TOTAL,
            "ActiveCaloriesBurnedRecord" to ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
        var producer="com.sec.android.app.shealth"
        var discoveryOrigins:Set<String>?=null
        var absentDay:LocalDate?=null
        var revoked=false
        var permissionCalls=0
        var afterCall:((Int)->Unit)?=null
        var filteredMetadata:String?=null
        val calls=mutableListOf<Pair<String,String?>>()
        val publishedOrigins=mutableListOf<Set<String>>()
        private fun member(value:Any,prefix:String):Any=value.javaClass.methods.single {it.name.startsWith(prefix)}.invoke(value)
        val permission=object:PermissionController {
            override suspend fun getGrantedPermissions():Set<String> {
                permissionCalls++
                return if(revoked)emptySet() else metrics.keys.map {AndroidHealthConnectArchiveTransport.permission(it)}.toSet()+
                    HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
            }
            override suspend fun revokeAllPermissions() {error("No permission changes")}
        }
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,arrayOf(HealthConnectClient::class.java)) {_,method,args->
            when(method.name) {
                "getPermissionController"->permission
                "aggregate"->{
                    val request=args!![0] as AggregateRequest
                    @Suppress("UNCHECKED_CAST")
                    val requested=member(request,"getMetrics") as Set<AggregateMetric<*>>
                    val type=metrics.entries.single {setOf(it.value)==requested}.key
                    val key=metrics.getValue(type).metricKey
                    // No producer can be certified by this synthetic old-platform response.
                    if(type=="StepsRecord")AggregationResult(mapOf(key to 0L),emptyMap(),emptySet())
                    else AggregationResult(emptyMap(),mapOf(key to 123.0),emptySet())
                }
                "aggregateGroupByPeriod"->{
                    val request=args!![0] as AggregateGroupByPeriodRequest
                    @Suppress("UNCHECKED_CAST")
                    val requested=member(request,"getMetrics") as Set<AggregateMetric<*>>
                    val type=metrics.entries.single {setOf(it.value)==requested}.key
                    @Suppress("UNCHECKED_CAST")
                    val filter=member(request,"getDataOriginFilter") as Set<DataOrigin>
                    require(filter.size<=1)
                    val origin=filter.singleOrNull()?.packageName
                    calls+=type to origin
                    val range=member(request,"getTimeRangeFilter") as TimeRangeFilter
                    assertNull(range.startTime);assertNull(range.endTime)
                    val from=requireNotNull(range.localStartTime);val until=requireNotNull(range.localEndTime)
                    assertEquals(Period.ofDays(1),member(request,"getTimeRangeSlicer"))
                    val rows=if(origin!=null && origin!=producer)emptyList() else
                        generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.filterNot {it.toLocalDate()==absentDay}.map {day->
                            val origins=if(origin==null)(discoveryOrigins ?: setOf(producer)) else setOf(filteredMetadata ?: producer)
                            val key=metrics.getValue(type).metricKey
                            val metadata=origins.map(::DataOrigin).toSet()
                            val result=if(type=="StepsRecord")AggregationResult(mapOf(key to 0L),emptyMap(),metadata)
                                else AggregationResult(emptyMap(),mapOf(key to 123.0),metadata)
                            AggregationResultGroupedByPeriod(result,day,day.plusDays(1))
                        }.toList()
                    afterCall?.invoke(calls.size)
                    rows
                }
                else->error("Unexpected synthetic SDK method: ${method.name}")
            }
        } as HealthConnectClient
        fun reader()=HealthConnectDailyAggregateReader(client,{now},{publishedOrigins+=it},{deviceZone})
    }

    @Test fun threeFamiliesOver365DaysReuseExplicitSingleProducerBucketsWithoutChangingWholeDayPreference()=runBlocking {
        for((producer,perWindow) in listOf(samsung to 1,wear to 2,garmin to 3,phone to 4)) {
            val f=Fixture();f.producer=producer
            val until=LocalDate.of(2026,11,2);val first=until.minusDays(365)
            val rows=mutableListOf<HealthConnectDailyTotal>()
            for(type in f.metrics.keys) {
                var end=until
                while(end>first) {
                    val from=maxOf(first,end.minusDays(if(end==until)1 else 28))
                    rows+=f.reader().read(type,from,end,f.zone)
                    end=from
                }
            }
            assertEquals(1095,rows.size)
            assertEquals(1095,rows.map {it.type to it.day}.distinct().size)
            assertTrue(rows.filter {it.type=="StepsRecord"}.all {it.value==0.0})
            assertEquals(42*perWindow,f.calls.size)
            // Discovery has before/after permission checks, each actual filtered request
            // has two more, and final publication rechecks even when discovery is reused.
            assertEquals(42*(3+2*(perWindow-1)),f.permissionCalls)
            assertTrue(f.publishedOrigins.all {it==setOf(producer)})
            assertEquals(42,f.publishedOrigins.size)
        }
    }

    @Test fun absentOriginsCannotBeClaimedAsSamsungAndMissingDaysDoNotReuseIncompleteDiscovery()=runBlocking {
        val from=LocalDate.of(2026,10,24);val until=from.plusDays(3) // includes a 25-hour civil day.
        val unproven=Fixture();unproven.producer="synthetic.unlisted";unproven.discoveryOrigins=emptySet()
        val failure=runCatching {unproven.reader().read("StepsRecord",from,until,unproven.zone)}.exceptionOrNull()
        assertTrue(failure is HealthImportFailure)
        assertEquals(HealthFailureReason.ASSOCIATION_MISMATCH,(failure as HealthImportFailure).fault.reason)
        assertTrue(unproven.publishedOrigins.isEmpty()) // A received but unattributable zero is not a certified absent day.
        assertEquals(4,unproven.calls.size) // discovery and three known-producer probes, no invented origin.
        val sparse=Fixture();sparse.absentDay=from.plusDays(1)
        val rows=sparse.reader().read("StepsRecord",from,until,sparse.zone)
        assertEquals(0.0,rows.first().value!!,0.0);assertNull(rows[1].value)
        assertEquals(4,sparse.calls.size) // incomplete Samsung requires Wear/Garmin absence checks too.
        assertEquals(listOf(setOf(samsung)),sparse.publishedOrigins)
    }

    @Test fun revocationCancellationOrDeviceZoneChangeAfterDiscoveryCannotPublishAReusedValue()=runBlocking {
        for(mode in 0..2) {
            val f=Fixture()
            f.afterCall={if(it==1)when(mode) {
                0->f.revoked=true
                1->f.deviceZone=ZoneId.of("America/New_York")
                else->throw CancellationException("SYNTHETIC cancelled grouped read")
            }}
            val failure=runCatching {f.reader().read("StepsRecord",LocalDate.of(2026,10,25),LocalDate.of(2026,10,26),f.zone)}.exceptionOrNull()
            assertNotNull(failure);assertEquals(1,f.calls.size);assertTrue(f.publishedOrigins.isEmpty())
            if(mode==2)assertTrue(failure is CancellationException)
        }
    }

    @Test fun inconsistentFilteredMetadataCannotEscapeAsTheRequestedProducer()=runBlocking {
        val f=Fixture();f.discoveryOrigins=setOf(samsung,phone);f.filteredMetadata=garmin
        val failure=runCatching {f.reader().read("StepsRecord",LocalDate.of(2026,10,25),LocalDate.of(2026,10,26),f.zone)}.exceptionOrNull()
        assertNotNull(failure);assertEquals(2,f.calls.size);assertTrue(f.publishedOrigins.isEmpty())
    }
}
