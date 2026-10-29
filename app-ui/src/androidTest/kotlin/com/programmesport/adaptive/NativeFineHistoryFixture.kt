package com.programmesport.adaptive

import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*

/** Million-point, disposable-only production SQLCipher/Keystore bench. No provider/user data. */
internal object NativeFineHistoryFixture {
    fun run(app:SportApplication)=runBlocking {
        val file=java.io.File(app.filesDir,"native-health-fine-metrics.json")
        val metrics=org.json.JSONObject().put("synthetic",true).put("complete",false)
        val profileFile=java.io.File(app.filesDir,"native-health-read-profile.json")
        val profiles=org.json.JSONObject().put("schema",1).put("synthetic",true).put("complete",false)
        val readings=org.json.JSONObject()
        profiles.put("readings",readings)
        file.writeText(metrics.toString())
        fun now()=android.os.SystemClock.elapsedRealtimeNanos()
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
        val opened=now()
        var data=HealthDataFiles.open(app)
        check(data.bounds()==null) {"NONEMPTY_HEALTH_FIXTURE_REFUSED"}
        metrics.put("openKeyAuthSchemaMs",(now()-opened)/1_000_000)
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
                metrics.put(name+"Ms",duration).put(name+"FirstUsefulMs",duration)
                    .put(name+"FirstIndexProgressMs",firstProgress ?: org.json.JSONObject.NULL)
                readings.put(name,org.json.JSONObject().also {obj->profile.snapshot().forEach {(phase,v)->obj.put(phase,org.json.JSONObject().put("count",v.count).put("nanos",v.nanos))}})
                return result
            }
            val expected=days*600L
            val year=read("coldYear",from,through,HistoryResolution.YEAR,expected)
            assertEquals(10,year.buckets.size)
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
            metrics.put("records",days*2).put("finePoints",expected).put("sources",2).put("originalExact",true)
                .put("dailyAppendRecords",2).put("dailyAppendFinePoints",600).put("personalExcludedPoints",1)
                .put("pssKbNotPeak",InferenceProcessProbes.memoryInfo()?.totalPss ?: org.json.JSONObject.NULL)
        } finally { HealthDataFiles.open(app).clear(true) }
        profiles.put("complete",true);profileFile.writeText(profiles.toString(2))
        metrics.put("complete",true)
        file.writeText(metrics.toString(2))
    }
}
