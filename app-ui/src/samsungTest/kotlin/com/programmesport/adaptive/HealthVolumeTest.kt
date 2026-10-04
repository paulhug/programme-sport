package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.io.File
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** SYNTHETIC three-year history: minute heart rate, daily sleep/steps, 3 observers per weekly run.
 * Reports this JVM/SQLite execution only. Never extrapolate timings to SQLCipher on Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthVolumeTest {
    private fun q(v:Number,u:String)=buildJsonObject { put("value",v);put("unit",u) }
    @Test fun threeYearsOfFineSamplesStayPagedAndThirtyDayViewDoesNotLoadWholeHistory()=runBlocking {
        val db=SyntheticHealthDatabase();val d=db.data;val start=Instant.parse("2023-10-01T00:00:00Z")
        val days=1095;var records=0;val begin=System.nanoTime()
        fun record(id:String,type:String,at:Instant,end:Instant,app:String,fields:JsonObject)=RawHealthRecord(
            RecordKey("health_connect",type,"SYNTHETIC-$id"),MeasureTime(at.toString(),end.toString()),Provenance(app,sdkVersion="SYNTHETIC"),start.toString(),fields)
        var run=d.begin(buildJsonObject { put("fixture","SYNTHETIC-THREE-YEARS") },listOf(HealthImportTask("days",buildJsonObject {})))
        repeat(days) { day->
            val at=start.plusSeconds(day*86400L)
            val daily=mutableListOf(record("HR-$day","HeartRateRecord",at,at.plusSeconds(86400),"SYNTHETIC-WATCH",buildJsonObject {
                putJsonArray("samples") { repeat(1440) { minute->add(buildJsonObject { put("time",at.plusSeconds(minute*60L).toString());put("beatsPerMinute",q(55+minute%70,"bpm")) }) } }
            }),record("STEPS-$day","StepsRecord",at,at.plusSeconds(86400),"SYNTHETIC-WATCH",buildJsonObject { put("count",q(6000+day%3000,"count")) }),
                record("SLEEP-$day","SleepSessionRecord",at,at.plusSeconds(28800),"SYNTHETIC-WATCH",buildJsonObject { putJsonArray("stages") {
                    repeat(16) { phase->add(buildJsonObject { put("startTime",at.plusSeconds(phase*1800L).toString());put("endTime",at.plusSeconds((phase+1)*1800L).toString());put("stage",listOf(4,5,6,4)[phase%4]) }) }
                } }))
            if(day%7==0)repeat(3) { provider->
                if(provider==0) {
                    val from=at.plusSeconds(43200);val until=from.plusSeconds(1800)
                    daily.add(record("RUN-$day-0","ExerciseType",from,until,"SYNTHETIC-SAMSUNG",buildJsonObject {
                        put("EXERCISE_TYPE","RUNNING")
                        putJsonArray("SESSIONS") {add(buildJsonObject {
                            put("exerciseType","RUNNING");put("startTime",from.toString());put("endTime",until.toString());put("distance",q(5000,"m"))
                            putJsonArray("log") {repeat(1200) {i->add(buildJsonObject {
                                put("timestamp",from.plusMillis(i*1500L).toString());put("heartRate",q(120+i%30,"bpm"))
                            })} }
                        })}
                    }).copy(key=RecordKey("samsung_direct","ExerciseType","SYNTHETIC-RUN-$day-0"),importedAt="2026-10-04T10:00:00Z"))
                } else daily.add(record("RUN-$day-$provider","ExerciseSessionRecord",at.plusSeconds(43200+provider*10L),at.plusSeconds(45000+provider*10L),"SYNTHETIC-PROVIDER-$provider",buildJsonObject { put("exerciseType",56) }))
            }
            records+=daily.size
            val before=run.tasks.single().cursor ?: ArchiveCursor("days",run.id,null)
            run=d.append(run.id,"days",ArchiveBatch(before,before.copy(page=before.page+1,token=if(day==days-1)null else "SYNTHETIC-${day+1}",complete=day==days-1),daily,requestContext=buildJsonObject {}))
        }
        val staged=System.nanoTime();val receipt=d.confirm(run.id,true);val confirmed=System.nanoTime()
        assertEquals(records,receipt.newRecords);assertEquals(days,run.pages)
        val until=start.plusSeconds(days*86400L);val from=until.minusSeconds(30*86400L)
        val overview=HealthDataWorkspace.overview(d,from,until,ZoneOffset.UTC);val loaded=System.nanoTime()
        assertEquals(30,overview.count { it.kind==HealthEpisodeKind.SLEEP })
        assertTrue(overview.filter { it.kind==HealthEpisodeKind.RUN }.all { it.seeds.size==3 })
        assertTrue(overview.none { it.attachments.any { p->p.point.metric=="heart_rate" } })
        assertTrue(overview.flatMap {it.seeds}.none {it.raw.fields.toString().contains("timestamp")})
        val samsung=overview.flatMap {it.seeds}.first {it.raw.key.provider=="samsung_direct"}
        assertEquals("2026-10-04T10:00:00Z",samsung.raw.importedAt)
        assertTrue(Instant.parse(samsung.raw.time.start)<Instant.parse("2026-10-01T00:00:00Z"))
        val original=d.source(samsung.revision)!!.raw
        assertEquals(1200,original.fields["SESSIONS"]!!.jsonArray.single().jsonObject["log"]!!.jsonArray.size)
        val detail=HealthDataWorkspace.detail(d,overview.first { it.kind==HealthEpisodeKind.SLEEP },ZoneOffset.UTC)
        assertEquals(480,HealthEpisodes.series(detail).single { it.metric=="heart_rate" }.points.size)
        val completed=System.nanoTime()
        val before=overview.filter { it.seeds.isNotEmpty() }.map { it.id to d.derivations(it.id) }
        val again=HealthDataWorkspace.overview(d,from,until,ZoneOffset.UTC)
        assertEquals(overview,again);assertEquals(before,again.filter { it.seeds.isNotEmpty() }.map { it.id to d.derivations(it.id) })
        db.reopen();assertEquals(records,db.data.runs().single().records)
        val report=buildJsonObject {
            put("fixture","SYNTHETIC, native desktop SQLite, not Galaxy/SQLCipher");put("years",3);put("records",records);put("heartRateSamples",days*1440);put("samsungExerciseSamples",((days+6)/7)*1200)
            put("rawBytes",db.data.setting("raw_bytes")!!.toLong());put("pages",run.pages)
            put("stagingMs",(staged-begin)/1000000);put("confirmMs",(confirmed-staged)/1000000);put("overview30DaysMs",(loaded-confirmed)/1000000);put("nightDetailMs",(completed-loaded)/1000000)
            put("heapUsedBytes",Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory());put("heapMaxBytes",Runtime.getRuntime().maxMemory())
        }
        File("build/reports/health-volume-synthetic.json").apply { parentFile!!.mkdirs();writeText(report.toString()) }
        db.helper.close()
    }
}
