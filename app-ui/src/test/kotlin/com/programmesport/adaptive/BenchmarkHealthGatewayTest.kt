package com.programmesport.adaptive

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ReadRecordsResponse
import androidx.health.connect.client.units.Length
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.lang.reflect.Proxy
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual gateway + official SDK requests/records. No Android provider or watch is substituted as proof. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class BenchmarkHealthGatewayTest {
    private val start=Instant.parse("2026-11-04T12:00:00Z")
    private val end=start.plusSeconds(720)
    private val source="com.synthetic.samsung"
    private fun attempt():BenchmarkRun {
        val protocol=TestProtocol("cooper_720","Course","distance","m","","",
            guided=BenchmarkProtocol("run",BenchmarkMode.RUN_DISTANCE,720,1,30,"run",""))
        val course=BenchmarkCourse("track",true,true,360,420)
        return BenchmarkRun("gateway-attempt",protocol,
            BenchmarkConditions("SYNTHETIC",warmupDose=1,course=course),start.minusSeconds(960).toEpochMilli(),
            BenchmarkPlanning.warmup(protocol,1,course),"reference",stage=BenchmarkStage.REVIEW,
            warmupClock=BenchmarkClock(start.minusSeconds(960).toEpochMilli(),0,"boot"),
            effortClock=BenchmarkClock(start.toEpochMilli(),960_000,"boot"),elapsedMs=720_000,
            effortEndClock=BenchmarkClock(end.toEpochMilli(),1_680_000,"boot"))
            .also {assertTrue("Canonical benchmark fixture must remain valid",BenchmarkReducer.valid(it))}
    }
    // HC1.1.0 Kotlin factories cannot set provider-populated DataOrigin/id.
    // Its actual JVM constructor is used solely to construct provider response fixtures.
    private fun metadata(id:String,origin:String=source)=Metadata::class.java.getConstructor(
        Int::class.javaPrimitiveType,String::class.java,DataOrigin::class.java,Instant::class.java,
        String::class.java,Long::class.javaPrimitiveType,Device::class.java,
    ).newInstance(Metadata.RECORDING_METHOD_UNKNOWN,id,DataOrigin(origin),end,null,0L,null)
    private fun session()=ExerciseSessionRecord(start.minusSeconds(960),null,end.plusSeconds(120),null,
        metadata("session"),ExerciseSessionRecord.EXERCISE_TYPE_RUNNING)
    private fun distance(id:String,from:Instant=start,until:Instant=end,metres:Double=2500.0,origin:String=source)=
        DistanceRecord(from,null,until,null,Length.meters(metres),metadata(id,origin))

    private class Provider {
        var grants=AndroidBenchmarkHealthGateway.requiredPermissions
        val requests=mutableListOf<ReadRecordsRequest<*>>()
        val unexpected=mutableListOf<String>()
        var records:(ReadRecordsRequest<*>)->ReadRecordsResponse<*> = {error("No provider response configured")}
        private val permissions=object:PermissionController {
            override suspend fun getGrantedPermissions():Set<String> = grants
            override suspend fun revokeAllPermissions() {error("Gateway must be read only")}
        }
        private val unused=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,
            arrayOf(HealthConnectClient::class.java)) {_,method,_->
                unexpected+=method.name
                throw AssertionError("Unexpected SDK call: "+method.name)
            } as HealthConnectClient
        val client=object:HealthConnectClient by unused {
            override val permissionController:PermissionController get()=permissions
            @Suppress("UNCHECKED_CAST")
            override suspend fun <T:Record> readRecords(request:ReadRecordsRequest<T>):ReadRecordsResponse<T> {
                requests+=request
                return records(request) as ReadRecordsResponse<T>
            }
        }
        fun gateway()=AndroidBenchmarkHealthGateway(ApplicationProvider.getApplicationContext<Context>(),{client},{true})
    }

    @Test fun exhaustsRealSdkPagesWithExactUtcAndSameOriginWithoutRequiringHeartRate()=runBlocking {
        val provider=Provider()
        provider.records={request->when(request.recordType) {
            ExerciseSessionRecord::class -> {
                assertEquals(start.minusSeconds(86_400),request.timeRangeFilter.startTime)
                assertEquals(end.plusSeconds(120),request.timeRangeFilter.endTime)
                if(request.pageToken==null)ReadRecordsResponse(emptyList<ExerciseSessionRecord>(),"sessions-next")
                else ReadRecordsResponse(listOf(session()),null)
            }
            DistanceRecord::class -> {
                assertEquals(start,request.timeRangeFilter.startTime)
                assertEquals(end,request.timeRangeFilter.endTime)
                assertEquals(setOf(DataOrigin(source)),request.dataOriginFilter)
                if(request.pageToken==null)ReadRecordsResponse(listOf(distance("first",until=start.plusSeconds(360),metres=1200.0)),"distance-next")
                else ReadRecordsResponse(listOf(distance("second",from=start.plusSeconds(360),metres=1300.0),
                    distance("unrelated-origin",origin="com.synthetic.other")),null)
            }
            else->error("Unexpected record type")
        }}
        val result=provider.gateway().read(attempt())
        assertEquals(BenchmarkHealthState.PROPOSED,result.state)
        assertEquals(2500.0,result.proposal!!.distanceM,0.0)
        assertEquals(listOf("first","second"),result.proposal!!.distanceRecordIds)
        assertNull(result.proposal!!.heartRate)
        assertEquals(listOf(null,"sessions-next",null,"distance-next"),provider.requests.map {it.pageToken})
        assertTrue(provider.unexpected.toString(),provider.unexpected.isEmpty())
    }

    @Test fun revokedDistanceGrantBetweenPagesOrAfterFinalReadNeverPublishesMeasures()=runBlocking {
        for(revokeBetweenPages in listOf(true,false)) {
            val provider=Provider()
            provider.records={request->if(request.recordType==ExerciseSessionRecord::class)
                ReadRecordsResponse(listOf(session()),null)
            else {
                provider.grants=emptySet()
                ReadRecordsResponse(listOf(distance("received-before-revocation")),if(revokeBetweenPages)"must-not-read" else null)
            }}
            val result=provider.gateway().read(attempt())
            assertEquals(BenchmarkHealthState.ACCESS_REQUIRED,result.state)
            assertNull(result.proposal)
            assertEquals(1,provider.requests.count {it.recordType==DistanceRecord::class})
            assertTrue(provider.unexpected.isEmpty())
        }
    }

    @Test fun sessionPublishedBeforeDistanceRemainsUnknownButCompleteZeroRecordIsRealZero()=runBlocking {
        val provider=Provider()
        var hasDistance=false
        provider.records={request->if(request.recordType==ExerciseSessionRecord::class)ReadRecordsResponse(listOf(session()),null)
            else ReadRecordsResponse(if(hasDistance)listOf(distance("measured-zero",metres=0.0)) else emptyList(),null)}
        val gateway=provider.gateway()
        val pending=gateway.read(attempt())
        assertEquals(BenchmarkHealthState.INSUFFICIENT,pending.state)
        assertNull(pending.proposal)
        hasDistance=true
        val actualZero=gateway.read(attempt())
        assertEquals(BenchmarkHealthState.PROPOSED,actualZero.state)
        assertEquals(0.0,actualZero.proposal!!.distanceM,0.0)
        assertNull(actualZero.proposal!!.heartRate)
        assertEquals(2,provider.requests.count {it.recordType==DistanceRecord::class})
        assertTrue(provider.unexpected.isEmpty())
    }
}
