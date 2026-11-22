package com.programmesport

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.*

interface BenchmarkHealthGateway {
    suspend fun read(run:BenchmarkRun):BenchmarkHealthReading
}

/** Foreground D51 read only. Uses existing Health Connect grants; never writes or prompts. */
class AndroidBenchmarkHealthGateway(
    context:Context,
    private val client:()->HealthConnectClient={HealthConnectClient.getOrCreate(context.applicationContext)},
    private val available:()->Boolean={HealthConnectClient.getSdkStatus(context.applicationContext)==HealthConnectClient.SDK_AVAILABLE},
):BenchmarkHealthGateway {
    companion object {
        val requiredPermissions:Set<String> get()=setOf(
            HealthPermission.getReadPermission(ExerciseSessionRecord::class),HealthPermission.getReadPermission(DistanceRecord::class))
    }
    override suspend fun read(run:BenchmarkRun):BenchmarkHealthReading=withContext(Dispatchers.IO) {
        if(run.result!=null)return@withContext BenchmarkHealthReading(BenchmarkHealthState.PRESERVED,"Ton résultat enregistré ou corrigé reste inchangé.")
        val window=BenchmarkHealthMeasures.window(run) ?: return@withContext BenchmarkHealthMeasures.assess(run,emptyList(),emptyList())
        try {
            if(!available())return@withContext unavailable()
            val hc=client()
            suspend fun admitted():Set<String> {
                val granted=hc.permissionController.getGrantedPermissions()
                if(!granted.containsAll(requiredPermissions))throw SecurityException("BENCHMARK_HEALTH_ACCESS_REQUIRED")
                return granted
            }
            withTimeout(15_000) {
                admitted()
                // An interval record may start with a long warmup. This bounds the search,
                // not the distance: only the exact test window is ever summed below.
                val search=TimeRangeFilter.between(window.from.minusSeconds(86_400),window.until.plusSeconds(120))
                val sessions=healthPages {token ->
                    admitted()
                    val page=hc.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class,search,pageSize=250,pageToken=token))
                    page.records to page.pageToken
                }
                val mapped=sessions.map {s -> BenchmarkHealthSession(s.metadata.id,s.metadata.dataOrigin.packageName,
                    s.startTime,s.endTime,s.exerciseType in setOf(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL))}
                val preliminary=BenchmarkHealthMeasures.assess(run,mapped,emptyList())
                if(preliminary.state==BenchmarkHealthState.WAITING) {admitted();return@withTimeout preliminary}
                val matches=mapped.filter {it.running && it.source.isNotBlank() &&
                    it.from<=window.from.plusMillis(BenchmarkHealthMeasures.ASSOCIATION_TOLERANCE_MS) &&
                    it.until>=window.until.minusMillis(BenchmarkHealthMeasures.ASSOCIATION_TOLERANCE_MS)}.distinct()
                if(matches.size!=1) {admitted();return@withTimeout preliminary}
                val source=matches.single().source
                val origin=setOf(DataOrigin(source))
                val exact=TimeRangeFilter.between(window.from,window.until)
                val distances=healthPages {token ->
                    admitted()
                    val page=hc.readRecords(ReadRecordsRequest(DistanceRecord::class,exact,dataOriginFilter=origin,pageSize=250,pageToken=token))
                    page.records to page.pageToken
                }.map {d -> BenchmarkHealthDistance(d.metadata.id,d.metadata.dataOrigin.packageName,d.startTime,d.endTime,d.distance.inMeters)}
                var result=BenchmarkHealthMeasures.assess(run,mapped,distances)
                val hrPermission=HealthPermission.getReadPermission(HeartRateRecord::class)
                var heartRate:Int?=null
                if(result.proposal!=null && hrPermission in admitted()) {
                    try {
                        val aggregate=hc.aggregate(AggregateRequest(setOf(HeartRateRecord.BPM_AVG),exact,dataOriginFilter=origin))
                        if(aggregate.dataOrigins.isNotEmpty() && aggregate.dataOrigins.all {it.packageName==source})
                            heartRate=aggregate[HeartRateRecord.BPM_AVG]?.takeIf {it in 30L..260L}?.toInt()
                    } catch(c:CancellationException) {throw c}
                    catch(t:Throwable) { if(ScreenFailures.fatal(t))throw t /* Optional HR never blocks a valid distance. */ }
                }
                val finalGrants=admitted()
                if(hrPermission !in finalGrants)heartRate=null
                val raw=sessions.singleOrNull {it.metadata.id==matches.single().id}
                result=result.copy(proposal=result.proposal?.copy(heartRate=heartRate,
                    watchDeclared=raw?.metadata?.recordingMethod!=androidx.health.connect.client.records.metadata.Metadata.RECORDING_METHOD_MANUAL_ENTRY &&
                        raw?.metadata?.device?.type==androidx.health.connect.client.records.metadata.Device.TYPE_WATCH))
                result
            }
        } catch(c:TimeoutCancellationException) {unavailable()}
        catch(c:CancellationException) {throw c}
        catch(_:SecurityException) {BenchmarkHealthReading(BenchmarkHealthState.ACCESS_REQUIRED,
            "Autorise la lecture des courses et des distances dans Health Connect pour proposer ces mesures. La saisie manuelle reste disponible.")}
        catch(t:Throwable) {if(ScreenFailures.fatal(t))throw t;unavailable()}
    }
    private fun unavailable()=BenchmarkHealthReading(BenchmarkHealthState.UNAVAILABLE,
        "La lecture Health Connect est indisponible pour le moment. La saisie manuelle reste disponible.")
}
