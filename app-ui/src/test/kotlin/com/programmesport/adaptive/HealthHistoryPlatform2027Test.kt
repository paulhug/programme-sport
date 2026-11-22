package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Synthetic original records, real store/readers; Framework SQLite, not SQLCipher/Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthHistoryPlatform2027Test {
    private companion object {
        // Multiple real databases in one method must stay distinct with short native paths.
        val databaseIds=java.util.concurrent.atomic.AtomicLong()
    }
    @Test fun anOpenedEpisodeCannotReturnItsOldOverviewAfterTheArchiveWasCleared()=runBlocking {
        val db=database()
        try {
            val data=HealthDataStore(db.writableDatabase)
            val day=LocalDate.of(2024,3,31)
            val raw=record("SYNTHETIC-event",day,"ExerciseSessionRecord",buildJsonObject {
                put("exerciseType",8);put("title","SYNTHETIC-run")
            })
            put(data,listOf(raw))
            val start=Instant.parse(raw.time.start);val end=Instant.parse(raw.time.end)
            val original=HealthEpisodes.build(data.current(start,end).records,zone=zone).single {it.seeds.isNotEmpty()}
            assertTrue(HealthDataWorkspace.detail(data,original,zone).seeds.any {it.raw.key==raw.key})
            val before=data.projectionStamp(start,end)
            data.clear(true)
            assertNotEquals(before,data.projectionStamp(start,end))
            val failure=runCatching {HealthDataWorkspace.detail(data,original,zone)}.exceptionOrNull()
            assertEquals("HEALTH_EVENT_CHANGED",failure?.message)
            assertTrue(HealthDataWorkspace.sessionObservations(data,start,end,zone).isEmpty())
        } finally {db.close()}
    }

    @Test fun aPersistedOverviewRequiresAUniqueCompatibleImmutableWitness()=runBlocking {
        val db=database()
        try {
            val data=HealthDataStore(db.writableDatabase)
            val day=LocalDate.of(2026,10,9)
            val first=record("SYNTHETIC-first-event",day,"ExerciseSessionRecord",buildJsonObject {put("exerciseType",56)})
            val a=Instant.parse(first.time.start)
            val second=first.copy(key=first.key.copy(externalId="SYNTHETIC-second-event"),
                time=MeasureTime(a.plusSeconds(3600).toString(),a.plusSeconds(3603).toString()))
            put(data,listOf(first,second))
            val actual=HealthEpisodes.build(data.current(a,a.plusSeconds(7200)).records,zone=zone).sortedBy {it.start}
            assertEquals(2,actual.size)
            val target=actual.first()
            val known=target.copy(id="SYNTHETIC-persisted-overview",seeds=emptyList(),attachments=emptyList())
            assertEquals(target.id,HealthDataWorkspace.detail(data,known,zone).id)
            assertEquals("HEALTH_EVENT_CHANGED",runCatching {
                HealthDataWorkspace.detail(data,known.copy(kind=HealthEpisodeKind.SLEEP),zone)
            }.exceptionOrNull()?.message)
            assertEquals("HEALTH_EVENT_CHANGED",runCatching {
                HealthDataWorkspace.detail(data,known.copy(start=a.plusSeconds(1800),end=a.plusSeconds(1803)),zone)
            }.exceptionOrNull()?.message)
            val ambiguous=known.copy(start=a,end=a.plusSeconds(7200),sourceRevisions=actual.flatMap {it.sourceRevisions})
            assertEquals("HEALTH_EVENT_CHANGED",runCatching {
                HealthDataWorkspace.detail(data,ambiguous,zone)
            }.exceptionOrNull()?.message)
            // An exact current resolver ID takes precedence over broad fallback evidence.
            assertEquals(target.id,HealthDataWorkspace.detail(data,ambiguous.copy(id=target.id),zone).id)
        } finally {db.close()}
    }

    @Test fun anIncoherentFineClockDoesNotPoisonHealthyWeightFromTheSameSource()=runBlocking {
        HealthFactDatabase().use {fixture ->
            val t=HealthFactFixture.t
            val zone=ZoneId.of("UTC")
            val day=t.atZone(zone).toLocalDate()
            val bad=HealthFactFixture.record(id="SYNTHETIC-bad-fine-clock",a=t,b=t.plusSeconds(3600),type="ExerciseType",fields=buildJsonObject {
                put("EXERCISE_TYPE","TREADMILL")
                putJsonArray("SESSIONS") {add(buildJsonObject {
                    put("startTime",t.plusSeconds(7200).toString());put("endTime",t.plusSeconds(10800).toString())
                    putJsonArray("log") {add(buildJsonObject {
                        put("timestamp",t.plusSeconds(7300).toString())
                        put("heartRate",buildJsonObject {put("value",123);put("unit","bpm")})
                    })}
                })}
            })
            val healthy=HealthFactFixture.record(id="SYNTHETIC-healthy-weight",a=t,b=t,v=70,type="WeightRecord")
            val source=HealthMetricExplorer.sourceKey(healthy)
            assertEquals("Both metrics really share the same producer/device scope",source,HealthMetricExplorer.sourceKey(bad))
            assertTrue(HealthTimeAudit.inspect(bad).issues.contains("SESSION_OUTSIDE_SOURCE_INTERVAL"))
            HealthFactFixture.put(fixture.data,listOf(bad,healthy))
            val weight=HealthReading2027.metric(fixture.data,SeriesKey("weight","kg",source),false,HealthPeriod.MONTH,day,null,zone)
            assertTrue("Healthy weight remains readable",weight is HealthReading2027.MetricRead.Values)
            assertEquals(listOf("70"),(weight as HealthReading2027.MetricRead.Values).values.filter {it.metric=="weight"}.map {it.value.toPlainString()})
            assertSame("An incompatible fine clock must stay unknown, never an empty healthy graph",HealthReading2027.MetricRead.Limited,
                HealthReading2027.metric(fixture.data,SeriesKey("heart_rate","bpm",source),true,HealthPeriod.MONTH,day,null,zone))
        }
    }

    private val zone=ZoneId.of("Europe/Paris")
    private fun database()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name("h-${databaseIds.incrementAndGet()}.db")
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC")}
        val run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)))
        val cursor=ArchiveCursor("synthetic",run.id,null)
        data.append(run.id,"synthetic",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),records,requestContext=spec))
        data.confirm(run.id,true)
    }
    private fun record(id:String,day:LocalDate,type:String,fields:JsonObject,device:String="SYNTHETIC-WATCH",fullDay:Boolean=false):RawHealthRecord {
        val at=if(fullDay)day.atStartOfDay(zone).toInstant() else day.atTime(10,0).atZone(zone).toInstant()
        return RawHealthRecord(RecordKey("health_connect",type,id),
            MeasureTime(at.toString(),if(fullDay)day.plusDays(1).atStartOfDay(zone).toInstant().toString() else at.plusSeconds(3).toString()),
            Provenance("test.synthetic",deviceId=device,sdkVersion="SYNTHETIC",modifiedAt="2026-10-11T00:00:00Z"),
            "2026-10-11T00:00:00Z",fields)
    }
    private fun heart(id:String,day:LocalDate,values:List<Int>,device:String="SYNTHETIC-WATCH")=record(id,day,"HeartRateRecord",buildJsonObject {
        put("heartRate",buildJsonObject {put("value",999);put("unit","bpm")})
        putJsonArray("samples") {values.forEachIndexed {i,v->add(buildJsonObject {
            put("time",day.atTime(10,0).atZone(zone).toInstant().plusSeconds(i.toLong()).plusNanos(123456789).toString())
            put("beatsPerMinute",buildJsonObject {put("value",v);put("unit","bpm")})
        })}}
    },device)
    private fun key(raw:RawHealthRecord)=HealthMetricExplorer.value(
        HealthEpisodes.points(VersionedHealthRecord("synthetic",raw)).first(),raw)!!.let {SeriesKey(it.metric,it.unit,it.sourceKey)}

    @Test fun fineHistoryUsesSamplesKeepsSourcesAndReReadsCorrectionsAndRevisions()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase);val a=LocalDate.of(2021,1,1);val b=LocalDate.of(2025,1,1)
            val raw=heart("SYNTHETIC-a",a,listOf(80,120));val later=heart("SYNTHETIC-b",b,listOf(60))
            put(data,listOf(raw,later,heart("SYNTHETIC-other",a,listOf(200),"OTHER")))
            val selected=key(raw)
            suspend fun read()=(readHealthHistory2027(data,selected,a,b,HistoryResolution.YEAR,zone) as HistoryRead.Ready).buckets
            val before=read();val mine=before.filter {it.series==selected}
            assertEquals(before,(readHealthHistory2027(HealthDataStore(db.writableDatabase),selected,a,b,HistoryResolution.YEAR,zone) as HistoryRead.Ready).buckets)
            assertEquals(2,before.map {it.series.sourceKey}.distinct().size)
            assertEquals(3L,mine.sumOf {it.count});assertEquals(BigDecimal("260"),mine.fold(BigDecimal.ZERO) {s,v->s+v.sum})
            assertEquals(123456789,mine.first {it.from.year==2021}.latestAt.nano)
            assertEquals(BigDecimal("120"),mine.first {it.from.year==2021}.max)
            val excluded=HealthEpisodes.points(VersionedHealthRecord("synthetic",raw)).single {it.evidence.normalizedValue==BigDecimal("120")}
            data.correct(HealthCorrection.exclude(excluded))
            assertEquals(2L,read().filter {it.series==selected}.sumOf {it.count})
            val revised=heart("SYNTHETIC-b",b,listOf(61)).copy(provenance=later.provenance.copy(modifiedAt="2026-10-11T01:00:00Z"),sourceChangedAt="2026-10-11T01:00:00Z")
            put(data,listOf(revised))
            assertEquals(BigDecimal("61"),read().single {it.series==selected && it.from.year==2025}.latest)
            assertEquals(2,data.history(later.key).size)
            assertEquals(raw,data.current(a.atStartOfDay(zone).toInstant(),a.plusDays(1).atStartOfDay(zone).toInstant()).records.single {it.raw.key==raw.key}.raw)
        } finally {db.close()}
    }
    @Test fun fourSourcesReuseOneFinePassWithoutEvictingEachOther()=runBlocking {
        val db=database();try {
            var occupiedScans=0
            val backing=db.writableDatabase
            val traced=object:SupportSQLiteDatabase by backing {
                override fun query(query:SupportSQLiteQuery):android.database.Cursor {
                    if(query.sql.startsWith("SELECT DISTINCT r.startSecond,r.endSecond"))occupiedScans++
                    return backing.query(query)
                }
            }
            val data=HealthDataStore(traced);val day=LocalDate.of(2022,5,1)
            val raws=(0 until 4).map { heart("SYNTHETIC-source-$it",day,listOf(60+it),"SOURCE-$it") }
            put(data,raws)
            val range=HealthMetricRange(day.atStartOfDay(zone).toInstant(),day.plusYears(5).atStartOfDay(zone).toInstant())
            var visited=0
            val first=readHealthMetricAggregation(data,"heart_rate","bpm",key(raws.first()).sourceKey,range,zone) {visited++}
            assertFalse(first.limited);assertTrue(visited>0);assertEquals(4,first.sources.size)
            assertEquals("five bounded year passes, rather than sixty month scans",5,occupiedScans)
            val reopened=HealthDataStore(db.writableDatabase)
            for (raw in raws) {
                var repeated=0
                val read=readHealthMetricAggregation(reopened,"heart_rate","bpm",key(raw).sourceKey,range,zone) {repeated++}
                assertFalse(read.limited);assertEquals(1L,read.days.sumOf {it.count})
                assertEquals(0,repeated)
            }
            // Reopening a month must reuse the persisted projection, including all
            // sources, even though this window never existed in the in-memory cache.
            val month=HealthMetricRange(range.from,day.plusMonths(1).atStartOfDay(zone).toInstant())
            var repeated=0
            val monthRead=readHealthMetricAggregation(HealthDataStore(db.writableDatabase),"heart_rate","bpm",
                key(raws.last()).sourceKey,month,zone) {repeated++}
            assertFalse(monthRead.limited);assertEquals(1L,monthRead.days.sumOf {it.count})
            assertEquals(4,monthRead.sources.size);assertEquals(0,repeated)
            // An exact partial-month preview may require a fold, but cannot replace
            // the wider frame used by the next complete history read.
            val preview=HealthMetricRange(range.from,day.plusDays(15).atStartOfDay(zone).toInstant())
            val previewRead=readHealthMetricAggregation(HealthDataStore(db.writableDatabase),"heart_rate","bpm",
                key(raws.first()).sourceKey,preview,zone)
            assertFalse(previewRead.limited);assertEquals(1L,previewRead.days.sumOf {it.count})
            repeated=0
            val returned=readHealthMetricAggregation(HealthDataStore(db.writableDatabase),"heart_rate","bpm",
                key(raws.first()).sourceKey,range,zone) {repeated++}
            assertEquals(first,returned);assertEquals(0,repeated)
        } finally {db.close()}
    }

    @Test fun dailyAppendCorrectionAndProviderRevisionOnlyRebuildTheirOwnMonths()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase)
            val first=LocalDate.of(2021,1,1);val last=LocalDate.of(2025,12,31)
            val a=heart("SYNTHETIC-incremental-a",first,listOf(80,120))
            val b=heart("SYNTHETIC-incremental-b",last,listOf(60))
            put(data,listOf(a,b));val selected=key(a)
            fun range(end:LocalDate)=HealthMetricRange(first.atStartOfDay(zone).toInstant(),end.plusDays(1).atStartOfDay(zone).toInstant())
            readHealthMetricAggregation(data,"heart_rate","bpm",selected.sourceKey,range(last),zone)
            val next=last.plusDays(1)
            put(data,listOf(heart("SYNTHETIC-incremental-next",next,listOf(64))))
            val reopened=HealthDataStore(db.writableDatabase)
            var folded=0
            suspend fun read()=readHealthMetricAggregation(reopened,"heart_rate","bpm",selected.sourceKey,range(next),zone) {folded++}
            val appended=read()
            assertFalse(appended.limited);assertEquals(4L,appended.days.sumOf {it.count});assertEquals(1,folded)
            val december=HealthMetricRange(last.withDayOfMonth(1).atStartOfDay(zone).toInstant(),next.atStartOfDay(zone).toInstant())
            suspend fun checkDecember(expected:String) {
                var repeated=0
                val read=readHealthMetricAggregation(HealthDataStore(db.writableDatabase),"heart_rate","bpm",
                    selected.sourceKey,december,zone) {repeated++}
                assertFalse(read.limited);assertFalse(read.retryRequired)
                assertEquals(BigDecimal(expected),read.days.single().sum)
                assertEquals(0,read.exclusions.excluded);assertTrue(read.exclusions.complete)
                assertEquals(0,repeated)
            }
            checkDecember("60")
            fun stamp(scoped:Boolean)=data.streamingProjectionStamp(december.from,december.until,setOf("HeartRateRecord"),scopedCorrections=scoped) {}
            val beforeGlobal=stamp(false);val beforeScoped=stamp(true)
            val excluded=HealthEpisodes.points(VersionedHealthRecord("synthetic",a)).single {it.evidence.normalizedValue==BigDecimal("120")}
            data.correct(HealthCorrection.exclude(excluded))
            assertNotEquals(beforeGlobal,stamp(false));assertEquals(beforeScoped,stamp(true))
            checkDecember("60") // a correction in January cannot force a December source reread
            folded=0;val corrected=read()
            assertEquals(3L,corrected.days.sumOf {it.count});assertEquals(BigDecimal("204"),corrected.days.fold(BigDecimal.ZERO) {sum,d->sum+d.sum})
            assertEquals(1,corrected.exclusions.excluded);assertEquals(1,folded)
            put(data,listOf(heart("SYNTHETIC-incremental-b",last,listOf(61)).copy(
                provenance=b.provenance.copy(modifiedAt="2026-10-12T00:00:00Z"),sourceChangedAt="2026-10-12T00:00:00Z")))
            folded=0;val revised=read()
            assertEquals(BigDecimal("205"),revised.days.fold(BigDecimal.ZERO) {sum,d->sum+d.sum})
            assertEquals(1,revised.exclusions.excluded);assertEquals(1,folded)
            checkDecember("61")
            assertEquals(a,data.current(first.atStartOfDay(zone).toInstant(),first.plusDays(1).atStartOfDay(zone).toInstant()).records.single().raw)
        } finally {db.close()}
    }

    @Test fun intervalHistoryOnlyUsesCoveredNonOverlappingSourceDaysIncludingDst()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase);val day=LocalDate.of(2025,10,26)
            fun steps(id:String,d:LocalDate,full:Boolean)=record(id,d,"StepsRecord",buildJsonObject {
                put("count",buildJsonObject {put("value",1234);put("unit","count")})
            },fullDay=full)
            val full=steps("SYNTHETIC-full",day,true);val partial=steps("SYNTHETIC-partial",day.plusDays(1),false)
            put(data,listOf(full,partial))
            val selected=HealthDashboard.values(VersionedHealthRecord("synthetic",full)).single().let {SeriesKey(it.metric,it.unit,it.sourceKey)}
            val daily=(readHealthHistory2027(data,selected,day,day.plusDays(2),HistoryResolution.DAY,zone) as HistoryRead.Ready).buckets
            assertEquals(2,daily.size) // missing day stays absent, never zero
            assertEquals(BigDecimal("1234"),daily.single {it.from==day}.verifiedTotal)
            assertEquals(1,daily.single {it.from==day}.verifiedDays)
            assertNull(daily.single {it.from==day.plusDays(1)}.verifiedTotal)
            val monthly=(readHealthHistory2027(data,selected,day,day.plusDays(2),HistoryResolution.MONTH,zone) as HistoryRead.Ready).buckets.single()
            assertNull(monthly.verifiedTotal) // no complete-looking total from a partial day
            put(data,listOf(full.copy(key=full.key.copy(externalId="SYNTHETIC-overlap"))))
            val overlapping=(readHealthHistory2027(data,selected,day,day,HistoryResolution.DAY,zone) as HistoryRead.Ready).buckets.single()
            assertNull(overlapping.verifiedTotal)
            assertEquals(2L,overlapping.count)
        } finally {db.close()}
    }
    @Test fun aSpanBeyondTheSummaryBudgetIsTooDenseWhileAChangedStampStaysRefused()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase)
            val day=LocalDate.of(2024,6,1)
            val raw=heart("SYNTHETIC-budget",day,listOf(70))
            put(data,listOf(raw))
            val dense=readHealthHistory2027(data,key(raw),day,day.plusDays(36601),HistoryResolution.YEAR,zone)
            assertSame(HistoryRead.TooDense,dense)
            var changed=false
            val refused=readHealthHistory2027(data,key(raw),day,day,HistoryResolution.DAY,zone) {
                if(!changed) {changed=true;put(data,listOf(heart("SYNTHETIC-budget-late",day,listOf(71))))}
            }
            assertTrue(changed)
            assertSame(HistoryRead.Refused,refused)
        } finally {db.close()}
    }
    @Test fun revisionDuringReadRefusesWholeResultAndCancellationPropagates()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase);val day=LocalDate.of(2025,1,1);val raw=heart("SYNTHETIC-change",day,listOf(60))
            put(data,listOf(raw));var changed=false
            val refused=readHealthHistory2027(data,key(raw),day,day,HistoryResolution.DAY,zone) {
                if(!changed) {changed=true;put(data,listOf(heart("SYNTHETIC-late",day,listOf(80))))}
            }
            assertTrue(changed);assertSame(HistoryRead.Refused,refused)
            // Use a new period to prevent a warm summary cache from skipping progress.
            try {
                readHealthHistory2027(data,key(raw),day.minusDays(1),day,HistoryResolution.DAY,zone) {throw CancellationException("SYNTHETIC-cancel")}
                fail("a cancelled read cannot publish Ready")
            } catch(expected:CancellationException) {assertEquals("SYNTHETIC-cancel",expected.message)}
        } finally {db.close()}
    }
    @Test fun fiveSyntheticYearsExposeCompleteCoarseHistoryAndBoundedDailyDetail()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase);val from=LocalDate.of(2021,1,1);val through=LocalDate.of(2025,12,31)
            val records=(0L until 60L).map {month->
                val raw=heart("SYNTHETIC-scale-$month",from.plusMonths(month),(0 until 300).map {60+it%20})
                raw.copy(time=raw.time.copy(end=from.plusMonths(month).atTime(10,0).atZone(zone).toInstant().plusSeconds(301).toString()))
            }
            put(data,records);val selected=key(records.first())
            val measurements=buildJsonArray {
                for(resolution in HistoryResolution.entries.reversed()) {
                    val start=if(resolution==HistoryResolution.DAY)LocalDate.of(2025,12,1) else from
                    val beforeHeap=Runtime.getRuntime().let {it.totalMemory()-it.freeMemory()};val before=System.nanoTime()
                    val read=readHealthHistory2027(data,selected,start,through,resolution,zone) as HistoryRead.Ready
                    val ms=(System.nanoTime()-before)/1e6
                    assertEquals(if(resolution==HistoryResolution.DAY)300L else 18000L,read.buckets.sumOf {it.count})
                    assertEquals(when(resolution) {HistoryResolution.YEAR->5;HistoryResolution.MONTH->60;HistoryResolution.DAY->1},read.buckets.size)
                    assertTrue(read.buckets.all {it.min==BigDecimal("60") && it.max==BigDecimal("79")})
                    add(buildJsonObject {
                        put("resolution",resolution.name);put("from",start.toString());put("through",through.toString())
                        put("elapsedMs",ms);put("usedHeapBeforeBytes",beforeHeap)
                        put("usedHeapAfterBytes",Runtime.getRuntime().let {it.totalMemory()-it.freeMemory()})
                        put("buckets",read.buckets.size);put("observations",read.buckets.sumOf {it.count})
                    })
                }
            }
            File("build/reports/experience-2027-native/history-scale.json").also {it.parentFile.mkdirs()}.writeText(buildJsonObject {
                put("runtime","SYNTHETIC Robolectric SDK34 native Framework SQLite; not SQLCipher/Galaxy")
                put("method","one pass YEAR, MONTH, last MONTH as DAY; cache warming included; heap endpoints are not peak memory")
                put("records",records.size);put("finePoints",18000);put("calendarYears",5);put("readings",measurements)
            }.toString())
            assertEquals(records.toSet(),data.current(from.atStartOfDay(zone).toInstant(),through.plusDays(1).atStartOfDay(zone).toInstant()).records.map {it.raw}.toSet())
        } finally {db.close()}
    }
    @Test fun aggregationSpansKeepEachSourceAndDoNotFillAMissingDay()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase)
            val first=LocalDate.of(2024,1,31);val secondDay=first.plusDays(1)
            val missing=LocalDate.of(2024,2,2);val third=LocalDate.of(2024,3,31)
            val original=heart("SYNTHETIC-a",first,listOf(80,90))
            val samples=original.fields.getValue("samples").jsonArray
            val secondAt=secondDay.atTime(10,0).atZone(zone).toInstant().plusNanos(123456789)
            val raw=original.copy(time=original.time.copy(end=secondAt.plusSeconds(1).toString()),fields=JsonObject(
                original.fields+("samples" to JsonArray(listOf(samples[0],JsonObject(samples[1].jsonObject+("time" to JsonPrimitive(secondAt.toString()))))))))
            val later=heart("SYNTHETIC-c",third,listOf(70))
            val other=heart("SYNTHETIC-b",first,listOf(200),"OTHER")
            put(data,listOf(raw,later,other))
            val selected=key(raw);val otherKey=key(other)
            val range=HealthMetricRange(first.atStartOfDay(zone).toInstant(),third.plusDays(1).atStartOfDay(zone).toInstant())
            val mine=readHealthMetricAggregation(data,"heart_rate","bpm",selected.sourceKey,range,zone)
            assertFalse(mine.limited)
            assertEquals(listOf(first,secondDay,third),mine.days.map {it.day})
            assertEquals(3L,mine.days.sumOf {it.count})
            val second=readHealthMetricAggregation(data,"heart_rate","bpm",otherKey.sourceKey,range,zone)
            assertFalse(second.limited)
            assertEquals(listOf(first),second.days.map {it.day})
            assertEquals(1L,second.days.sumOf {it.count})
            assertTrue(mine.days.none {it.day==missing} && second.days.none {it.day==missing})
            val history=(readHealthHistory2027(data,selected,first,third,HistoryResolution.DAY,zone) as HistoryRead.Ready).buckets
            assertTrue(history.none {it.from==missing})
            assertEquals(3L,history.filter {it.series==selected}.sumOf {it.count})
            assertEquals(1L,history.filter {it.series==otherKey}.sumOf {it.count})
            val point=HealthEpisodes.points(VersionedHealthRecord("synthetic",raw)).single {it.start==secondAt}
            data.correct(HealthCorrection.exclude(point))
            // Rebuild the same crossing record in a cold batch with a correction already
            // present, then prove its exclusion belongs to February alone after reopening.
            listOf("health_fine_cache_a","health_fine_cache_b","health_fine_cache_c").forEach {data.setting(it,"")}
            val corrected=readHealthMetricAggregation(HealthDataStore(db.writableDatabase),"heart_rate","bpm",selected.sourceKey,range,zone)
            assertFalse(corrected.limited);assertEquals(2L,corrected.days.sumOf {it.count})
            assertEquals(1,corrected.exclusions.excluded)
            for((day,count,excluded) in listOf(Triple(first,1L,0),Triple(secondDay,0L,1),Triple(third,1L,0))) {
                val month=day.withDayOfMonth(1)
                val part=HealthMetricRange(month.atStartOfDay(zone).toInstant(),month.plusMonths(1).atStartOfDay(zone).toInstant())
                val result=readHealthMetricAggregation(HealthDataStore(db.writableDatabase),"heart_rate","bpm",selected.sourceKey,part,zone)
                assertFalse(result.limited);assertTrue(result.exclusions.complete)
                assertEquals(count,result.days.sumOf {it.count});assertEquals(excluded,result.exclusions.excluded)
                if(day==third)assertEquals(23*3600,Duration.between(result.days.single().from,result.days.single().until).seconds.toInt())
            }
            assertEquals(raw,data.current(range.from,range.until).records.single {it.raw.key==raw.key}.raw)
        } finally {db.close()}
    }
    @Test fun correctionDuringAggregationRefusesTheWholePassAndLeavesTheOriginal()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase)
            val day=LocalDate.of(2024,2,1);val next=day.plusDays(1)
            val raw=heart("SYNTHETIC-change",day,listOf(60,61));val later=heart("SYNTHETIC-next",next,listOf(62))
            put(data,listOf(raw,later))
            val selected=key(raw)
            val range=HealthMetricRange(day.atStartOfDay(zone).toInstant(),day.plusMonths(3).atStartOfDay(zone).toInstant())
            var changed=false
            val refused=readHealthMetricAggregation(data,"heart_rate","bpm",selected.sourceKey,range,zone) {
                if(!changed) {
                    changed=true
                    data.correct(HealthCorrection.exclude(HealthEpisodes.points(VersionedHealthRecord("synthetic",raw)).first()))
                }
            }
            assertTrue(changed);assertTrue(refused.limited);assertTrue(refused.retryRequired)
            val after=readHealthMetricAggregation(data,"heart_rate","bpm",selected.sourceKey,range,zone)
            assertFalse(after.limited)
            assertEquals(2L,after.days.sumOf {it.count})
            assertEquals(raw,data.current(range.from,range.until).records.single {it.raw.key==raw.key}.raw)
        } finally {db.close()}
    }
    @Test fun cancelledAggregationPublishesNothingAndTheNextReadStaysComplete()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase)
            val day=LocalDate.of(2024,3,1);val next=day.plusDays(1)
            val raw=heart("SYNTHETIC-cancel",day,listOf(60,61));val later=heart("SYNTHETIC-cancel-next",next,listOf(62))
            put(data,listOf(raw,later))
            val selected=key(raw)
            val range=HealthMetricRange(day.atStartOfDay(zone).toInstant(),day.plusMonths(3).atStartOfDay(zone).toInstant())
            try {
                readHealthMetricAggregation(data,"heart_rate","bpm",selected.sourceKey,range,zone) {throw CancellationException("SYNTHETIC-agg-cancel")}
                fail("a cancelled aggregation cannot publish")
            } catch(expected:CancellationException) {assertEquals("SYNTHETIC-agg-cancel",expected.message)}
            val after=readHealthMetricAggregation(data,"heart_rate","bpm",selected.sourceKey,range,zone)
            assertFalse(after.limited)
            assertEquals(3L,after.days.sumOf {it.count})
            assertEquals(raw,data.current(range.from,range.until).records.single {it.raw.key==raw.key}.raw)
        } finally {db.close()}
    }
}
