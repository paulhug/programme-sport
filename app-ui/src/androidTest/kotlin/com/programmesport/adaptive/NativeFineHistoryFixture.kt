package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*

/** Million-point, disposable-only production SQLCipher/Keystore bench. No provider/user data. */
internal object NativeFineHistoryFixture {
    val zone=ZoneId.of("Europe/Paris")
    val from=LocalDate.of(2021,1,1);val through=LocalDate.of(2025,12,31)
    val days=java.time.temporal.ChronoUnit.DAYS.between(from,through).toInt()+1
    fun record(index:Int):RawHealthRecord {
            val day=index/2;val producer=index%2
            val start=from.plusDays(day.toLong()).atTime(10,0).atZone(zone)
            return RawHealthRecord(RecordKey("health_connect","HeartRateRecord","SYNTHETIC-native-$index"),
                MeasureTime(start.toInstant().toString(),start.plusSeconds(300).toInstant().toString(),start.offset.totalSeconds,start.offset.totalSeconds),
                Provenance("synthetic.producer.$producer",sdkVersion="SYNTHETIC"),"2026-10-11T00:00:00Z",
                buildJsonObject {
                    putJsonArray("samples") {repeat(300) { n ->add(buildJsonObject {
                        put("time",start.toInstant().plusSeconds(n.toLong()).plusNanos(123456789).toString())
                        putJsonObject("beatsPerMinute") {put("value",JsonPrimitive(java.math.BigDecimal(58+n%73).add(java.math.BigDecimal("0.125"))));put("unit","bpm")}
                    })}}
                })
        }
    fun run(app:SportApplication)=runBlocking {
        val file=java.io.File(app.filesDir,"native-health-fine-metrics.json")
        val metrics=org.json.JSONObject().put("synthetic",true).put("complete",false)
        val profileFile=java.io.File(app.filesDir,"native-health-read-profile.json")
        val profiles=org.json.JSONObject().put("schema",4).put("synthetic",true).put("complete",false)
        val readings=org.json.JSONObject()
        profiles.put("readings",readings)
        file.writeText(metrics.toString())
        fun now()=android.os.SystemClock.elapsedRealtimeNanos()
        val opened=now()
        var data=HealthDataFiles.open(app)
        check(data.bounds()==null) {"NONEMPTY_HEALTH_FIXTURE_REFUSED"}
        metrics.put("openKeyAuthSchemaMs",(now()-opened)/1_000_000)
        val sampler=MemorySampler()
        val retain=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("nativeHealthRetainFixture")=="true"
        var completed=false
        val ready=java.io.File(app.filesDir,"native-health-process-fixture")
        ready.delete()
        val timings=org.json.JSONObject()
        profiles.put("timingsMs",timings)

        try {
            val ingest=now()
            val spec=buildJsonObject {put("legacyArchive","SYNTHETIC fine-history fixture")}
            var run=data.begin(spec,listOf(HealthImportTask("fine",spec)))
            for(offset in 0 until days*2 step 24) {
                val records=(offset until minOf(offset+24,days*2)).map(::record)
                val before=run.tasks.single().cursor ?: ArchiveCursor("fine",run.id,null)
                val end=offset+24>=days*2
                run=data.append(run.id,"fine",ArchiveBatch(before,before.copy(page=before.page+1,
                    token=if(end)null else "SYNTHETIC-${offset+24}",complete=end),records,requestContext=spec))
            }
            data.confirm(run.id,true)
            metrics.put("ingestAndConfirmMs",(now()-ingest)/1_000_000)
            profiles.put("queryPlans",org.json.JSONObject(HealthReadPlans.collect(data,from.atStartOfDay(zone).toInstant(),through.plusDays(1).atStartOfDay(zone).toInstant()).toString()))
            val selected=SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(record(0)))
            suspend fun read(name:String,start:LocalDate,end:LocalDate,resolution:HistoryResolution,expected:Long):HistoryRead.Ready {
                val profile=HealthReadProfile()
                val began=now();var firstProgress:Long?=null
                val result=readHealthHistory2027(data,selected,start,end,resolution,zone,profile) {if(firstProgress==null)firstProgress=(now()-began)/1_000_000} as HistoryRead.Ready
                val duration=(now()-began)/1_000_000
                assertEquals(expected,result.buckets.sumOf {it.count})
                assertEquals(2,result.buckets.map {it.series.sourceKey}.distinct().size)
                timings.put(name,duration)
                if(name!="coldRebuild1" && name!="coldRebuild2")metrics.put(name+"Ms",duration).put(name+"FirstUsefulMs",duration)
                    .put(name+"FirstIndexProgressMs",firstProgress ?: org.json.JSONObject.NULL)
                readings.put(name,org.json.JSONObject().also {obj->profile.snapshot().forEach {(phase,v)->obj.put(phase,org.json.JSONObject().put("count",v.count).put("nanos",v.nanos))}})
                return result
            }
            val expected=days*600L
            val year=read("coldYear",from,through,HistoryResolution.YEAR,expected)
            assertEquals(10,year.buckets.size)
            repeat(2) {index->
                listOf("health_fine_cache_a","health_fine_cache_b","health_fine_cache_c").forEach {data.setting(it,null)}
                HealthDataFiles.close();data=HealthDataFiles.open(app)
                assertEquals(year,read("coldRebuild${index+1}",from,through,HistoryResolution.YEAR,expected))
            }
            read("warmMonth",from,through,HistoryResolution.MONTH,expected)
            val range=HealthMetricRange(through.atStartOfDay(zone).toInstant(),through.plusDays(1).atStartOfDay(zone).toInstant())
            val detail=readHealthMetricWindow(data,range,zone)
            assertFalse(detail.limited);assertEquals(600,detail.values.size)
            val selectedPoint=detail.values.first {it.metric=="heart_rate"}
            val original=data.current(range.from,range.until).records.first().raw
            assertTrue(selectedPoint.at.toString().endsWith(".123456789Z"))
            HealthDataFiles.close();data=HealthDataFiles.open(app)
            val reopened=read("reopenYears",from,through,HistoryResolution.YEAR,expected)
            assertEquals(year,reopened)
            val oneYear=LocalDate.of(2023,1,1)
            read("reopenNarrowYear",oneYear,oneYear.withDayOfYear(oneYear.lengthOfYear()),HistoryResolution.MONTH,365*600L)
            read("reopenDay",through,through,HistoryResolution.DAY,600)
            val next=through.plusDays(1)
            var extra=data.begin(spec,listOf(HealthImportTask("daily",spec)))
            val cursor=extra.tasks.single().cursor ?: ArchiveCursor("daily",extra.id,null)
            extra=data.append(extra.id,"daily",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(record(days*2),record(days*2+1)),requestContext=spec))
            data.confirm(extra.id,true)
            read("afterAppendYears",from,next,HistoryResolution.YEAR,expected+600)
            val source=data.current(range.from,range.until).records.single {it.raw.key==original.key}
            val excluded=HealthEpisodes.points(source).first {it.metric=="heart_rate" && !it.isSummary}
            data.correct(HealthCorrection.exclude(excluded))
            read("afterCorrectionYears",from,next,HistoryResolution.YEAR,expected+599)
            assertEquals(original,data.current(range.from,range.until).records.single {it.raw.key==original.key}.raw)
            // Real consent gate on the same million-point archive, after warming its projection.
            val preferences=Snapshot(app.repo.current(),true).settings
            try {
                val selectedMetric=healthHistoryAssistantSelection(selected,from,next,zone).healthMetric!!
                val scope=AssistantHealthScope(AssistantHealthNeed.METRIC,
                    Instant.ofEpochMilli(selectedMetric.from),Instant.ofEpochMilli(selectedMetric.until),zone,true,metric=selectedMetric)
                var opens=0
                val adapter=AssistantHealthArchive(permitted={Snapshot(app.repo.current(),true).settings.assistantHealthAccess},
                    open={opens++;data})
                app.repo.put("settings","preferences",Codec.json.encodeToString(preferences.copy(assistantHealthAccess=false)))
                val deniedBaseline=adapter.read(scope)
                assertEquals(0,opens)
                app.repo.put("settings","preferences",Codec.json.encodeToString(preferences.copy(assistantHealthAccess=true)))
                val allowed=adapter.read(scope)
                assertTrue(allowed.facts.isNotEmpty())
                assertNotEquals(deniedBaseline,allowed)
                assertEquals(1,opens)
                app.repo.put("settings","preferences",Codec.json.encodeToString(preferences.copy(assistantHealthAccess=false)))
                val beforeDenied=opens
                val deniedAt=now()
                val denied=adapter.read(scope)
                timings.put("revoked",(now()-deniedAt)/1_000_000)
                assertEquals(deniedBaseline,denied)
                assertEquals(beforeDenied,opens)
                profiles.put("revocationArchiveOpens",opens-beforeDenied).put("revocationMatchesDeniedBaseline",denied==deniedBaseline).put("revocationStatusFactCount",denied.facts.size)
            } finally {app.repo.put("settings","preferences",Codec.json.encodeToString(preferences))}
            metrics.put("records",days*2).put("finePoints",expected).put("sources",2).put("originalExact",true)
                .put("dailyAppendRecords",2).put("dailyAppendFinePoints",600).put("personalExcludedPoints",1)
                .put("pssKbNotPeak",InferenceProcessProbes.memoryInfo()?.totalPss ?: org.json.JSONObject.NULL)
            completed=true
        } finally {
            sampler.close()
            profiles.put("sampledPeakPssKb",sampler.peakPss.get()).put("sampledPeakJavaHeapBytes",sampler.peakHeap.get())
            if(!retain || !completed)HealthDataFiles.open(app).clear(true)
        }
        if(retain)ready.writeText("fine-history-v1:"+BuildConfig.SOURCE_REVISION)
        profiles.put("complete",true);profileFile.writeText(profiles.toString(2))
        metrics.put("complete",true)
        file.writeText(metrics.toString(2))
    }
    fun reopenInNewProcess(app:SportApplication)=runBlocking {
        val ready=java.io.File(app.filesDir,"native-health-process-fixture")
        check(ready.readText()=="fine-history-v1:"+BuildConfig.SOURCE_REVISION) {"FINE_HISTORY_PROCESS_FIXTURE_REFUSED"}
        val started=android.os.SystemClock.elapsedRealtimeNanos()
        val data=HealthDataFiles.open(app)
        val opened=(android.os.SystemClock.elapsedRealtimeNanos()-started)/1_000_000
        try {
            val profile=HealthReadProfile()
            val key=SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(record(0)))
            val began=android.os.SystemClock.elapsedRealtimeNanos()
            val result=readHealthHistory2027(data,key,from,through.plusDays(1),HistoryResolution.YEAR,zone,profile) as HistoryRead.Ready
            val ms=(android.os.SystemClock.elapsedRealtimeNanos()-began)/1_000_000
            assertEquals(days*600L+599,result.buckets.sumOf {it.count})
            assertEquals(2,result.buckets.map {it.series.sourceKey}.distinct().size)
            assertEquals(record(0),data.history(record(0).key).single().raw)
            java.io.File(app.filesDir,"native-health-process-read.json").writeText(org.json.JSONObject()
                .put("schema",1).put("synthetic",true).put("complete",true).put("source_sha",BuildConfig.SOURCE_REVISION)
                .put("openMs",opened).put("readMs",ms).put("points",days*600L+599).put("sources",2).put("originalExact",true)
                .put("profile",org.json.JSONObject().also {obj->profile.snapshot().forEach {(name,v)->obj.put(name,org.json.JSONObject().put("count",v.count).put("nanos",v.nanos))}}).toString(2))
        } finally {data.clear(true);ready.delete()}
    }
    private class MemorySampler:AutoCloseable {
        private val running=java.util.concurrent.atomic.AtomicBoolean(true)
        val peakPss=java.util.concurrent.atomic.AtomicLong()
        val peakHeap=java.util.concurrent.atomic.AtomicLong()
        private val worker=Thread {
            while(running.get()) {
                val info=android.os.Debug.MemoryInfo();android.os.Debug.getMemoryInfo(info)
                peakPss.accumulateAndGet(info.totalPss.toLong(),::maxOf)
                val runtime=Runtime.getRuntime()
                peakHeap.accumulateAndGet(runtime.totalMemory()-runtime.freeMemory(),::maxOf)
                try {Thread.sleep(200)}catch(_:InterruptedException) {break}
            }
        }.apply {isDaemon=true;start()}
        override fun close() {running.set(false);worker.interrupt();worker.join(3000);check(!worker.isAlive)}
    }

}
