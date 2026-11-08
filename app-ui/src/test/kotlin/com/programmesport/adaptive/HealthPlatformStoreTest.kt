package com.programmesport.adaptive

import android.app.Application
import android.database.Cursor
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.io.*
import java.time.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

internal class HealthFactDatabase : AutoCloseable {
    private companion object {
        // Keep each fixture distinct under the native Windows SQLite path limit.
        val databaseIds=java.util.concurrent.atomic.AtomicLong()
    }
    val helper=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
        .name("f-${databaseIds.incrementAndGet()}.db").callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,old:Int,next:Int)=HealthDataStore.upgradeSchema(db,old,next)
        }).build())
    var queries=0;var rawReads=0;var revisionReads=0
    val db=object:SupportSQLiteDatabase by helper.writableDatabase {
        override fun query(query:SupportSQLiteQuery):Cursor {
            queries++
            if("FROM chunks" in query.sql)rawReads++
            if("SUM(decision='NEWER')" in query.sql)revisionReads++
            return helper.writableDatabase.query(query)
        }
    }
    val data=HealthDataStore(db)
    fun reset() {queries=0;rawReads=0;revisionReads=0}
    override fun close() {helper.close()}
}
internal object HealthFactFixture {
    val t=Instant.parse("2026-10-09T00:00:00Z")
    fun record(id:String="a",a:Instant=t,b:Instant?=t.plusSeconds(3600),v:Int=10,version:Int=1,
        type:String="StepsRecord",producer:String="SYNTHETIC.app",fields:JsonObject?=null)=RawHealthRecord(
        RecordKey("health_connect",type,id),MeasureTime(a.toString(),b?.toString()),
        Provenance(producer,clientRecordId="SYNTHETIC-$id",clientRecordVersion=version.toLong(),modifiedAt=t.plusSeconds(version.toLong()).toString(),sdkVersion="SYNTHETIC"),
        t.plusSeconds(100000).toString(),fields ?: buildJsonObject {put(if(type=="WeightRecord")"weight" else "count",buildJsonObject {put("value",v);put("unit",if(type=="WeightRecord")"kg" else "count")})})
    fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC")}
        val run=data.begin(spec,listOf(HealthImportTask("facts",spec)))
        var cursor=ArchiveCursor("facts",run.id,null)
        val pages=records.chunked(250)
        pages.forEachIndexed {n,page ->
            val end=n==pages.lastIndex
            val next=cursor.copy(page=cursor.page+1,token=if(end)null else "page-$n",complete=end)
            data.append(run.id,"facts",ArchiveBatch(cursor,next,page,requestContext=spec));cursor=next
        }
        data.confirm(run.id,true)
    }
    fun summaries(data:HealthDataStore,from:Instant=t,until:Instant=t.plusSeconds(86400)):HealthRecordWindow {
        data.prepareDashboardIndex()
        var pages=0
        while(data.indexBrowsePage(from,until))check(++pages<=1000)
        return data.overviewRecords(from,until,types=HealthBrowseProjection.dashboardTypes)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPlatformStoreTest {
    private val t=HealthFactFixture.t
    private fun removeOnlySyntheticDerivedProjection(database:SupportSQLiteDatabase) {
        // Simulate a pre-projection installation; canonical archive tables/bytes are untouched.
        listOf("health_home_contributions","health_home_records","health_home_pending","health_home_days","health_home_zones","health_home_meta")
            .forEach {database.execSQL("DROP TABLE $it")}
    }
    @Test fun oneLegacyProjectionBatchDoesNotDecodeTheSameArchivePageForEveryHead() {
        HealthFactDatabase().use {d ->
            val zone=ZoneId.of("UTC");val day=t.atZone(zone).toLocalDate()
            val records=(0 until 16).map {i->HealthFactFixture.record(id="legacy-$i",a=t.plusSeconds(i.toLong()),b=t.plusSeconds(i.toLong()),v=70+i,type="WeightRecord")}
            HealthFactFixture.put(d.data,records)
            assertEquals(1,d.db.query("SELECT COUNT(*) FROM pages").use {it.moveToFirst();it.getInt(0)})
            removeOnlySyntheticDerivedProjection(d.db)
            val legacy=HealthDataStore(d.db)
            d.reset()
            assertTrue(legacy.prepareDashboardProjection(zone,maxRecords=16))
            assertEquals("A bounded migration batch must reuse its one authenticated archive page",1,d.rawReads)
            val known=requireNotNull(legacy.dashboardProjection(day,day,zone))
            assertTrue(known.complete)
            assertEquals(16,known.values.size)
            assertFalse(legacy.prepareDashboardProjection(zone,maxRecords=16))
        }
    }
    @Test fun unchangedHeadsKeepTheirProjectionButUncachedLegacyHeadsStillBuild() {
        HealthFactDatabase().use {d ->
            val zone=ZoneId.of("UTC");val day=t.atZone(zone).toLocalDate()
            val raw=HealthFactFixture.record(id="same-head",a=t,b=t,v=71,type="WeightRecord")
            HealthFactFixture.put(d.data,listOf(raw))
            val revision=d.data.current(t,t.plusSeconds(1)).records.single().revision
            removeOnlySyntheticDerivedProjection(d.db)
            val legacy=HealthDataStore(d.db)
            HealthFactFixture.put(legacy,listOf(raw.copy(importedAt=t.plusSeconds(200_000).toString())))
            val prepared=requireNotNull(legacy.dashboardProjection(day,day,zone))
            assertTrue("An unchanged head still needs its missing legacy projection",prepared.complete)
            assertEquals(listOf("71"),prepared.values.map {it.value.toPlainString()})
            fun dayGeneration()=d.db.query(SimpleSQLiteQuery("SELECT generation FROM health_home_days WHERE day=?",arrayOf(day.toString()))).use {it.moveToFirst();it.getLong(0)}
            val generation=prepared.generation;val unchangedDay=dayGeneration()
            HealthFactFixture.put(legacy,listOf(raw.copy(importedAt=t.plusSeconds(300_000).toString())))
            val repeated=requireNotNull(legacy.dashboardProjection(day,day,zone))
            assertEquals("A repeated source head must not recompute committed aggregates",generation,repeated.generation)
            assertEquals(unchangedDay,dayGeneration())
            assertEquals(prepared.values,repeated.values)
            assertEquals(raw,legacy.source(revision)!!.raw)
        }
    }
    @Test fun aReopenedYearOfHealthShowsKnownRecentGraphsWithoutReadingArchiveHeadsOrChunks() {
        HealthFactDatabase().use { fixture ->
            val zone=ZoneId.of("UTC")
            val through=t.atZone(zone).toLocalDate()
            val from=through.minusDays(34)
            val records=(0L..365L).map { offset ->
                val at=t.minusSeconds(offset*86400)
                HealthFactFixture.record(id="year-weight-$offset",a=at,b=at,v=60+(offset%20).toInt(),type="WeightRecord")
            }
            HealthFactFixture.put(fixture.data,records)
            val first=runBlocking {readDashboard(fixture.data,from,through,zone)}
            assertFalse(first.limited)
            assertEquals(35,first.values.size)
            val known=first.values.map {it.id to it.value}
            // Close the actual SQLite connection as well as discarding the Store/cache owner.
            fixture.helper.close()
            val reopenedDatabase=fixture.helper.writableDatabase
            var archiveReads=0
            val measured=object:SupportSQLiteDatabase by reopenedDatabase {
                override fun query(query:SupportSQLiteQuery):Cursor {
                    if(Regex("""\b(heads|revisions|chunks|browse_records)\b""").containsMatchIn(query.sql)) archiveReads++
                    return reopenedDatabase.query(query)
                }
            }
            val reopened=HealthDataStore(measured)
            val again=runBlocking {readDashboard(reopened,from,through,zone)}
            assertFalse(again.limited)
            assertEquals(known,again.values.map {it.id to it.value})
            assertEquals("A known graph must use its persisted encrypted projection, not reread the archive",0,archiveReads)
        }
    }
    @Test fun confirmedClearCannotResurrectKnownHealthAfterReopenAndLaterImport() = runBlocking {
        HealthFactDatabase().use {d ->
            val zone=ZoneId.of("UTC");val day=t.atZone(zone).toLocalDate()
            val old=HealthFactFixture.record(id="before-clear",a=t,b=t,v=71,type="WeightRecord")
            HealthFactFixture.put(d.data,listOf(old))
            val before=readDashboard(d.data,day,day,zone)
            assertEquals(listOf("71"),before.values.map {it.value.toPlainString()})
            val oldEpoch=d.data.presentationEpoch.value
            d.data.clear(userConfirmed=true) // Only this explicitly synthetic fixture is cleared.
            val clearEpoch=d.data.presentationEpoch.value
            assertTrue(clearEpoch>oldEpoch)
            assertNull(d.data.projectionBounds())
            d.helper.close()
            val reopened=HealthDataStore(d.helper.writableDatabase)
            assertEquals(clearEpoch,reopened.presentationEpoch.value)
            val empty=readDashboard(reopened,day,day,zone)
            assertFalse(empty.limited)
            assertTrue("Confirmed clear must also remove persisted derived values",empty.values.isEmpty())
            assertTrue(empty.descriptors.isEmpty())
            assertTrue(empty.episodes.isEmpty())
            HealthFactFixture.put(reopened,listOf(HealthFactFixture.record(id="after-clear",a=t,b=t,v=73,type="WeightRecord")))
            val after=readDashboard(reopened,day,day,zone)
            assertEquals(listOf("73"),after.values.map {it.value.toPlainString()})
            assertTrue(after.values.none {it.revision in before.values.map {v->v.revision}})
        }
    }
    @Test fun anIncoherentSessionCannotPublishAFineGraphRejectedByTheExistingTimeAudit() = runBlocking {
        HealthFactDatabase().use {d ->
            val zone=ZoneId.of("UTC");val day=t.atZone(zone).toLocalDate()
            val raw=HealthFactFixture.record(id="bad-session-clock",a=t,b=t.plusSeconds(3600),type="ExerciseType",fields=buildJsonObject {
                put("EXERCISE_TYPE","TREADMILL")
                putJsonArray("SESSIONS") {add(buildJsonObject {
                    put("startTime",t.plusSeconds(7200).toString());put("endTime",t.plusSeconds(10800).toString())
                    putJsonArray("log") {add(buildJsonObject {
                        put("timestamp",t.plusSeconds(7300).toString())
                        put("heartRate",buildJsonObject {put("value",123);put("unit","bpm")})
                    })}
                })}
            })
            val issues=HealthTimeAudit.inspect(raw).issues
            assertTrue(issues.contains("SESSION_OUTSIDE_SOURCE_INTERVAL"))
            assertEquals(issues,HealthTimeAudit.inspect(HealthBrowseProjection.compact(raw)).issues)
            val healthy=HealthFactFixture.record(id="healthy-weight",a=t,b=t,v=70,type="WeightRecord")
            HealthFactFixture.put(d.data,listOf(raw,healthy))
            val stored=d.data.current(t,t.plusSeconds(86400)).records.single {it.raw.key==raw.key}
            val points=HealthEpisodes.points(stored).filter {it.metric=="heart_rate"}
            assertEquals(1,points.size)
            assertEquals(day,points.single().start.atZone(zone).toLocalDate()) // Same day: grouping cannot hide it.
            val existing=readHealthMetricAggregation(d.data,"heart_rate","bpm",HealthMetricExplorer.sourceKey(raw),
                HealthMetricRange(t,t.plusSeconds(86400)),zone)
            assertTrue("The existing reader must refuse these contradictory clocks",existing.limited)
            val projection=requireNotNull(d.data.dashboardProjection(day,day,zone))
            assertTrue("Persisted graphs must keep the existing time refusal",projection.days.none {it.latest.metric=="heart_rate"})
            assertTrue("Known local heads are covered even when one source clock is contradictory",projection.complete)
            assertEquals(listOf("70"),projection.values.filter {it.metric=="weight"}.map {it.value.toPlainString()})
            val refusal=projection.timeIssues.single()
            assertEquals(raw.key.type,refusal.recordType)
            assertEquals(HealthMetricExplorer.sourceKey(raw),refusal.sourceKey)
            assertEquals(t,refusal.from);assertEquals(t.plusSeconds(3600),refusal.until)
            assertEquals(issues,refusal.issues)
            assertEquals(raw,d.data.source(stored.revision)!!.raw)
        }
    }
    @Test fun committedFineSamplesRetainTheirDiscoverableMetricSourceAndDateAfterReopen() {
        HealthFactDatabase().use {d ->
            val zone=ZoneId.of("UTC");val day=t.atZone(zone).toLocalDate()
            val raw=HealthFactFixture.record(id="known-heart",a=t,b=t.plusSeconds(60),type="HeartRateRecord",fields=buildJsonObject {
                putJsonArray("samples") {for(i in 1..3)add(buildJsonObject {
                    put("time",t.plusSeconds(i*10L).toString())
                    put("beatsPerMinute",buildJsonObject {put("value",69+i);put("unit","bpm")})
                })}
            })
            HealthFactFixture.put(d.data,listOf(raw))
            val stored=d.data.current(t,t.plusSeconds(60)).records.single()
            d.helper.close()
            val reopened=HealthDataStore(d.helper.writableDatabase)
            val known=requireNotNull(reopened.dashboardProjection(day,day,zone))
            assertTrue(known.complete)
            assertEquals(3L,known.days.sumOf {it.count})
            val descriptor=known.descriptors.single {it.metric=="heart_rate" && it.fine}
            assertEquals("bpm",descriptor.unit)
            assertEquals(HealthMetricExplorer.sourceKey(raw),descriptor.sourceKey)
            assertEquals(stored.revision,descriptor.revision)
            assertEquals(t.plusSeconds(30),descriptor.at)
            assertEquals(raw,reopened.source(stored.revision)!!.raw)
        }
    }
    @Test fun aRolledBackClearKeepsItsFactsAndDoesNotPublishAPresentationEpoch() = runBlocking {
        HealthFactDatabase().use {d ->
            val zone=ZoneId.of("UTC");val day=t.atZone(zone).toLocalDate()
            HealthFactFixture.put(d.data,listOf(HealthFactFixture.record(a=t,b=t,v=71,type="WeightRecord")))
            val before=readDashboard(d.data,day,day,zone)
            val epoch=d.data.presentationEpoch.value
            val generation=d.data.dashboardProjectionGeneration()
            d.db.execSQL("CREATE TRIGGER refuse_clear_receipt BEFORE INSERT ON settings WHEN NEW.name='raw_bytes' BEGIN SELECT RAISE(ABORT,'SYNTHETIC_CLEAR_NOT_COMMITTED'); END")
            try {
                try {d.data.clear(true);fail("The synthetic failure must roll back the whole clear")}
                catch(failure:RuntimeException) {assertTrue(failure.toString(),failure.toString().contains("SYNTHETIC_CLEAR_NOT_COMMITTED"))}
                assertEquals(epoch,d.data.presentationEpoch.value)
                assertEquals(generation,d.data.dashboardProjectionGeneration())
                assertEquals(before.values,readDashboard(d.data,day,day,zone).values)
            } finally {d.db.execSQL("DROP TRIGGER refuse_clear_receipt")}
        }
    }
    @Test fun projectionBoundsUseExactIndexedSourceInstantsWithoutAnArchiveScan() {
        HealthFactDatabase().use {d ->
            val early=t.plusNanos(100_000_000);val late=t.plusNanos(900_000_000)
            HealthFactFixture.put(d.data,listOf(
                HealthFactFixture.record(id="late",a=late,b=late,type="WeightRecord"),
                HealthFactFixture.record(id="early",a=early,b=early,type="WeightRecord")))
            var archiveReads=0
            val measured=object:SupportSQLiteDatabase by d.db {
                override fun query(query:SupportSQLiteQuery):Cursor {
                    if(Regex("""\b(heads|revisions|chunks|browse_records)\b""").containsMatchIn(query.sql))archiveReads++
                    return d.db.query(query)
                }
            }
            assertEquals(early to late,HealthDataStore(measured).projectionBounds())
            assertEquals(0,archiveReads)
        }
    }
    @Test fun importedUpdatesAndPersonalCorrectionsRebuildOnlyTheirKnownDay() {
        HealthFactDatabase().use {d ->
            val zone=ZoneId.of("UTC");val today=t.atZone(zone).toLocalDate();val yesterday=today.minusDays(1)
            val old=HealthFactFixture.record(id="old-weight",a=t.minusSeconds(86400),b=t.minusSeconds(86400),v=70,type="WeightRecord")
            val recent=HealthFactFixture.record(id="recent-weight",a=t,b=t,v=71,type="WeightRecord")
            HealthFactFixture.put(d.data,listOf(old,recent))
            fun oldPayload()=d.db.query(SimpleSQLiteQuery("SELECT payload FROM health_home_days WHERE day=?",arrayOf(yesterday.toString()))).use {it.moveToFirst();it.getBlob(0)}
            val unchanged=oldPayload()
            val initial=requireNotNull(d.data.dashboardProjection(yesterday,today,zone))
            HealthFactFixture.put(d.data,listOf(HealthFactFixture.record(id="recent-weight",a=t,b=t,v=72,version=2,type="WeightRecord")))
            val revised=requireNotNull(d.data.dashboardProjection(yesterday,today,zone))
            assertTrue(revised.generation>initial.generation)
            assertEquals("72",revised.values.single {it.at==t}.value.toPlainString())
            assertArrayEquals("Unchanged day must not be recalculated",unchanged,oldPayload())
            val source=d.data.current(t,t.plusSeconds(1)).records.single()
            // Scalar weights use the same source evidence as HealthDashboard.values,
            // rather than the event/fine-series point visitor (which has no weight point).
            val value=HealthDashboard.values(source).single()
            val evidence=requireNotNull(com.programmesport.healtharchive.presentation.TrustedHealthDisplay.quantity(
                source.raw,value.path,source.raw.fields.getValue("weight").jsonObject))
            val point=EpisodeMetricPoint(source.revision,source.raw.key,value.path,value.metric,value.at,value.until ?: value.at,evidence)
            d.data.correct(HealthCorrection.exclude(point))
            val corrected=requireNotNull(d.data.dashboardProjection(yesterday,today,zone))
            assertTrue(corrected.complete)
            assertTrue(corrected.generation>revised.generation)
            assertEquals(listOf("70"),corrected.values.map {it.value.toPlainString()})
            assertEquals(1,corrected.exclusions.series.sumOf {it.excluded})
            assertArrayEquals(unchanged,oldPayload())
            // Import-status/backup ledgers do not change the facts or invalidate their receipt.
            d.data.setting("synthetic_restore_receipt","SYNTHETIC")
            assertEquals(corrected.generation,requireNotNull(HealthDataStore(d.db).dashboardProjection(yesterday,today,zone)).generation)
        }
    }
    @Test fun derivedRangeIndexIsAdditiveRetryableAndReconstructibleWithoutSourceChanges() {
        HealthFactDatabase().use {d ->
            val raw=HealthFactFixture.record();HealthFactFixture.put(d.data,listOf(raw))
            val current=d.data.current(t,t.plusSeconds(86400)).records.single()
            fun indexed()=d.db.query("SELECT 1 FROM sqlite_master WHERE type='index' AND name='revisions_type_end_time'").use {it.moveToFirst()}
            assertFalse(indexed())
            var reject=true
            val failing=object:SupportSQLiteDatabase by d.db {
                override fun execSQL(sql:String) {
                    if(reject && "CREATE INDEX IF NOT EXISTS revisions_type_end_time" in sql)throw IllegalStateException("SYNTHETIC_INDEX_FAILURE")
                    d.db.execSQL(sql)
                }
            }
            val retryable=HealthDataStore(failing)
            try {retryable.prepareDashboardIndex();fail("failure must propagate")} catch(e:IllegalStateException) {assertEquals("SYNTHETIC_INDEX_FAILURE",e.message)}
            assertFalse(indexed());reject=false;retryable.prepareDashboardIndex();assertTrue(indexed())
            assertEquals(4,d.db.version);assertEquals(current,d.data.source(current.revision))
            d.db.execSQL("DROP INDEX revisions_type_end_time")
            HealthDataStore(d.db).prepareDashboardIndex();assertTrue(indexed())
            assertEquals(current,d.data.source(current.revision))
        }
    }
    @Test fun revisionMarkerIsIndexedAndSeparatesCurrentHistoricalLateAndRepeatedImports() {
        HealthFactDatabase().use { d ->
            val a=HealthFactFixture.record();HealthFactFixture.put(d.data,listOf(a))
            val first=HealthFactFixture.summaries(d.data).records.single()
            assertEquals(HealthRevisionInfo(true,false),first.revisionInfo)
            HealthFactFixture.put(d.data,listOf(a.copy(importedAt=t.plusSeconds(999999).toString())))
            assertEquals(HealthRevisionInfo(true,false),HealthFactFixture.summaries(d.data).records.single().revisionInfo)
            val newer=HealthFactFixture.record(v=20,version=2);HealthFactFixture.put(d.data,listOf(newer))
            d.reset();val current=HealthFactFixture.summaries(d.data).records.single()
            assertEquals(HealthRevisionInfo(true,true),current.revisionInfo)
            assertEquals(HealthRevisionInfo(false,true),d.data.source(first.revision)!!.revisionInfo)
            assertEquals(2,d.revisionReads); // overview batch + explicitly requested old source
            assertEquals(current.revisionInfo,HealthDashboard.values(current).single().revisionInfo)
            HealthFactFixture.put(d.data,listOf(a))
            assertEquals(current.revision,HealthFactFixture.summaries(d.data).records.single().revision)
        }
    }
    @Test fun conflictedAndSourceChangedOnlyVersionsDoNotInventAnAcceptedProviderRevision() {
        HealthFactDatabase().use {d ->
            val a=HealthFactFixture.record();HealthFactFixture.put(d.data,listOf(a))
            val conflict=a.copy(fields=buildJsonObject {put("count",buildJsonObject {put("value",999);put("unit","count")})})
            HealthFactFixture.put(d.data,listOf(conflict))
            assertEquals(false,HealthFactFixture.summaries(d.data).records.single().revisionInfo!!.providerRevised)
            HealthFactFixture.put(d.data,listOf(a.copy(sourceChangedAt=t.plusSeconds(100).toString())))
            assertEquals(false,HealthFactFixture.summaries(d.data).records.single().revisionInfo!!.providerRevised)
            val correction=HealthCorrection.exclude(HealthEpisodes.points(d.data.current(t,t.plusSeconds(86400)).records.single()).single())
            d.data.correct(correction)
            assertEquals(false,HealthFactFixture.summaries(d.data).records.single().revisionInfo!!.providerRevised)
        }
    }
    @Test fun dashboardFactsDetectOverlapAndKeepExistingSourceValues()=runBlocking {
        HealthFactDatabase().use {d ->
            HealthFactFixture.put(d.data,listOf(HealthFactFixture.record("a"),HealthFactFixture.record("b",a=t.plusSeconds(1800),b=t.plusSeconds(5400)),
                HealthFactFixture.record("other",producer="SYNTHETIC.other")))
            val read=readDashboard(d.data,LocalDate.of(2026,10,9),LocalDate.of(2026,10,9),ZoneId.of("UTC"))
            assertFalse(read.limited);assertEquals(3,read.values.size)
            val totals=read.quantityDay(LocalDate.of(2026,10,9),ZoneId.of("UTC")).totals
            assertEquals(2,totals.size);assertEquals(1,totals.count {it.verifiedTotal==null})
            assertEquals(1,totals.count {it.verifiedTotal!=null})
        }
    }
    @Test fun midnightAndDstWindowsStayWholeWithoutProration()=runBlocking {
        HealthFactDatabase().use {d ->
            val zone=ZoneId.of("Europe/Paris");val day=LocalDate.of(2026,10,25)
            val start=day.atStartOfDay(zone).toInstant();val end=day.plusDays(1).atStartOfDay(zone).toInstant()
            HealthFactFixture.put(d.data,listOf(HealthFactFixture.record(a=start.minusSeconds(3600),b=end)))
            val read=readDashboard(d.data,day,day,zone)
            assertTrue(read.values.isEmpty()) // original start-date projection preserved
            val fact=read.quantityDay(day,zone).totals.single()
            assertTrue(HealthQuantityIssue.CROSSES_WINDOW in fact.issues);assertNull(fact.verifiedTotal)
            assertEquals(25L,Duration.between(fact.from,fact.until).toHours())
        }
    }
    @Test fun boundedFineExclusionCountsTrackRevisionAndRestoreWithoutCorrectionPayload()=runBlocking {
        HealthFactDatabase().use {d ->
            val raw=HealthFactFixture.record(type="HeartRateRecord",fields=buildJsonObject {putJsonArray("samples") {
                for(i in 0..2)add(buildJsonObject {put("time",t.plusSeconds(i.toLong()).toString());put("beatsPerMinute",buildJsonObject {put("value",70+i);put("unit","bpm")})})
            }})
            HealthFactFixture.put(d.data,listOf(raw));val original=d.data.current(t,t.plusSeconds(3600)).records.single()
            val point=HealthEpisodes.points(original).first();d.data.correct(HealthCorrection.exclude(point))
            val range=HealthMetricRange(t,t.plusSeconds(3600));val zone=ZoneId.of("UTC")
            val read=readHealthMetricWindow(d.data,range,zone,includeEpisodes=false)
            assertEquals(2,read.values.size);assertEquals(1,read.exclusions.excluded)
            HealthFactFixture.put(d.data,listOf(raw.copy(provenance=raw.provenance.copy(clientRecordVersion=2,modifiedAt=t.plusSeconds(2).toString()))))
            assertEquals(1,readHealthExclusions(d.data,range,zone).excluded)
            d.data.correct(HealthCorrection.exclude(point,true))
            assertEquals(0,readHealthExclusions(d.data,range,zone).excluded)
            assertEquals(1,readHealthExclusions(d.data,range,zone).restored)
            assertTrue(readHealthMetricWindow(d.data,range,zone,includeEpisodes=false).values.all {it.revisionInfo!!.providerRevised==true})
        }
    }
    @Test fun completePersistedIntervalsAndBoundedRawSearchKeepDifferentCompletenessProofs()=runBlocking {
        HealthFactDatabase().use {d ->
            HealthFactFixture.put(d.data,(0..2000).map {HealthFactFixture.record("$it",a=t.plusSeconds(it.toLong()),b=t.plusSeconds(it+1L))})
            val day=LocalDate.of(2026,10,9);val zone=ZoneId.of("UTC")
            d.reset()
            val known=readDashboard(HealthDataStore(d.db),day,day,zone)
            assertFalse(known.limited)
            assertEquals(2001,known.values.map {it.id}.distinct().size)
            assertEquals(0,d.rawReads)
            assertEquals(0,d.revisionReads)
            assertTrue(known.exclusions.complete)
            assertEquals(HealthObservationScope.SCALAR_HEADERS,known.exclusions.scope)
            assertEquals(0,known.exclusions.excluded)
            val quantity=known.quantityDay(day,zone)
            assertTrue(quantity.complete)
            assertEquals(2001,quantity.totals.single().observations)
            assertEquals(java.math.BigDecimal("20010"),quantity.totals.single().verifiedTotal)
            assertFalse("Received intervals are not proof of an entire provider day",quantity.totals.single().receivedIntervalsCoverWindow)
            // An explicit search still uses the existing bounded raw-header path. Its
            // refused 2001-row window must never turn into a reassuring zero or total.
            val read=readDashboard(d.data,day,day,zone,query="pas")
            assertTrue(read.limited);assertTrue(read.values.isEmpty());assertNull(read.exclusions.excluded)
            assertFalse(read.quantityDay(day,zone).complete)
        }
    }
    @Test fun oldCompactSleepIsRebuiltOnceAndWarmReadUsesNoRawChunks()=runBlocking {
        HealthFactDatabase().use {d ->
            val raw=HealthFactFixture.record(type="SleepSessionRecord",fields=buildJsonObject {putJsonArray("stages") {
                repeat(3600) {i ->add(buildJsonObject {put("stage",4);put("startTime",t.plusSeconds(i.toLong()).toString());put("endTime",t.plusSeconds(i+1L).toString())})}
            }})
            HealthFactFixture.put(d.data,listOf(raw));HealthFactFixture.summaries(d.data)
            d.db.execSQL("UPDATE browse_pages SET rule='health-browse-6'")
            d.db.execSQL("DELETE FROM browse_pending")
            val reopened=HealthDataStore(d.db);d.reset()
            val day=LocalDate.of(2026,10,9);val read=readDashboard(reopened,day,day,ZoneId.of("UTC"))
            assertEquals(1,d.rawReads);assertEquals(3600,read.sleepSummaries.single().facts.phaseCount)
            assertEquals("3600.000000000",read.sleepSummaries.single().facts.coveredSeconds)
            d.reset();val warm=readDashboard(reopened,day,day,ZoneId.of("UTC"))
            assertEquals(0,d.rawReads);assertEquals(read.sleepSummaries,warm.sleepSummaries)
            val payload=d.data.overviewRecords(t,t.plusSeconds(86400),types=setOf("SleepSessionRecord")).records.single().raw
            assertFalse("stages" in payload.fields);assertTrue(Json.encodeToString(RawHealthRecord.serializer(),payload).length<2000)
            assertEquals(raw,d.data.source(warm.episodes.single().sourceRevisions.single())!!.raw)
        }
    }
    @Test fun corruptedCompactFactsRemainInvalidInsteadOfAbsent() {
        HealthFactDatabase().use {d ->
            val raw=HealthFactFixture.record(type="SleepSessionRecord",fields=buildJsonObject {putJsonArray("stages") {}})
            HealthFactFixture.put(d.data,listOf(raw));val r=HealthFactFixture.summaries(d.data).records.single()
            val corrupt=r.raw.copy(fields=buildJsonObject {put(HealthSleepSummaries.FIELD,buildJsonObject {put("state","PRESENT");put("phaseCount",1);put("coveredSeconds","999999");put("windowSeconds","3600")})})
            d.db.execSQL("UPDATE browse_records SET payload=? WHERE revision=?",arrayOf(Json.encodeToString(RawHealthRecord.serializer(),corrupt),r.revision))
            assertEquals(SleepPhaseReadState.INVALID,HealthSleepSummaries.source(HealthFactFixture.summaries(d.data).records.single()).state)
        }
    }
    @Test fun portableRestoreRetainsRevisionFactsAndExclusionsAndDoesNotDoubleCount()=runBlocking {
        HealthFactDatabase().use {source ->HealthFactDatabase().use {target ->
            val a=HealthFactFixture.record();HealthFactFixture.put(source.data,listOf(a))
            val p=HealthEpisodes.points(source.data.current(t,t.plusSeconds(3600)).records.single()).single()
            source.data.correct(HealthCorrection.exclude(p))
            HealthFactFixture.put(source.data,listOf(a.copy(provenance=a.provenance.copy(clientRecordVersion=2,modifiedAt=t.plusSeconds(2).toString()))))
            val output=ByteArrayOutputStream();val pass="SYNTHETIC only".toCharArray()
            val spool=File(ApplicationProvider.getApplicationContext<android.content.Context>().noBackupFilesDir,"SYNTHETIC-${UUID.randomUUID()}.parts")
            try {
                HealthPortableStore.export(source.data,output,spool,pass)
                HealthPortableStore.restore(target.data,ByteArrayInputStream(output.toByteArray()),pass,false)
                assertTrue(target.data.current(t,t.plusSeconds(3600)).records.isEmpty())
                repeat(2) {HealthPortableStore.restore(target.data,ByteArrayInputStream(output.toByteArray()),pass,true)}
                val current=HealthFactFixture.summaries(target.data).records.single()
                assertEquals(HealthRevisionInfo(true,true),current.revisionInfo)
                val counts=readHealthExclusions(target.data,HealthMetricRange(t,t.plusSeconds(3600)),ZoneId.of("UTC"))
                assertEquals(1,counts.excluded);assertEquals(1,target.data.corrections().history.size)
                assertEquals(2,target.data.historyRevisions(a.key).size)
            } finally {pass.fill('\u0000');spool.delete()}
        }}
    }
    @Test fun clearAndSourceDeletionRemoveCurrentFactsWithoutResurrection()=runBlocking {
        HealthFactDatabase().use {d ->
            val a=HealthFactFixture.record();HealthFactFixture.put(d.data,listOf(a))
            val p=HealthEpisodes.points(d.data.current(t,t.plusSeconds(3600)).records.single()).single();d.data.correct(HealthCorrection.exclude(p))
            val spec=buildJsonObject {put("legacyArchive","SYNTHETIC deletion")};val run=d.data.begin(spec,listOf(HealthImportTask("delete",spec)))
            val cursor=ArchiveCursor("delete",run.id,null)
            d.data.append(run.id,"delete",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),emptyList(),listOf(RawDeletion(a.key,t.plusSeconds(100).toString(),t.plusSeconds(100).toString())),ImportMode.ORDERED_CHANGES,requestContext=spec))
            d.data.confirm(run.id,true)
            assertTrue(HealthFactFixture.summaries(d.data).records.isEmpty())
            HealthFactFixture.put(d.data,listOf(a));assertTrue(HealthFactFixture.summaries(d.data).records.isEmpty())
            assertEquals(0,readHealthExclusions(d.data,HealthMetricRange(t,t.plusSeconds(3600)),ZoneId.of("UTC")).excluded)
            d.data.clear(true)
            assertTrue(d.data.historyRevisions(a.key).isEmpty());assertTrue(d.data.corrections().history.isEmpty())
            assertTrue(HealthFactFixture.summaries(d.data).records.isEmpty())
        }
    }
    @Test fun cancelledReaderDoesNotReturnPartialFactsOrWriteSourceState()=runBlocking {
        HealthFactDatabase().use {d ->
            HealthFactFixture.put(d.data,listOf(HealthFactFixture.record()))
            val before=d.data.historyRevisions(HealthFactFixture.record().key)
            val result=async(start=CoroutineStart.LAZY) {readDashboard(d.data,LocalDate.of(2026,10,1),LocalDate.of(2026,10,9),ZoneId.of("UTC"))}
            result.cancel()
            try {result.await();fail("cancelled result")} catch(_:CancellationException) {}
            assertEquals(before,d.data.historyRevisions(HealthFactFixture.record().key))
        }
    }
    @Test fun importOrCorrectionDuringMultiDayReadDiscardsTheEntireFactsResult()=runBlocking {
        for(correction in listOf(false,true))HealthFactDatabase().use {d ->
            val a=HealthFactFixture.record();HealthFactFixture.put(d.data,listOf(a))
            val old=d.data.current(t,t.plusSeconds(3600)).records.single()
            var changed=false
            val day=LocalDate.of(2026,10,9)
            val read=readDashboard(d.data,day.minusDays(1),day,ZoneId.of("UTC")) {
                if(!changed) {
                    changed=true
                    if(correction)d.data.correct(HealthCorrection.exclude(HealthEpisodes.points(old).single()))
                    else HealthFactFixture.put(d.data,listOf(HealthFactFixture.record(v=20,version=2)))
                }
            }
            assertTrue(changed);assertTrue(read.limited);assertTrue(read.values.isEmpty());assertNull(read.exclusions.excluded)
            assertFalse(read.quantityDay(day,ZoneId.of("UTC")).complete)
        }
    }
    @Test fun factsOutsideTheReadWindowAreUnreadAndMidReadCancellationReturnsNothing()=runBlocking {
        HealthFactDatabase().use {d ->
            HealthFactFixture.put(d.data,listOf(HealthFactFixture.record()))
            val day=LocalDate.of(2026,10,9)
            val read=readDashboard(d.data,day,day,ZoneId.of("UTC"))
            assertFalse(read.quantityDay(day.minusDays(1),ZoneId.of("UTC")).complete)
            var delivered=false;var progressed=false
            val job=launch {
                readDashboard(d.data,day,day,ZoneId.of("UTC")) {progressed=true;cancel("SYNTHETIC mid-read")}
                delivered=true
            }
            job.join();assertTrue(progressed);assertFalse(delivered)
            assertEquals(1,d.data.historyRevisions(HealthFactFixture.record().key).size)
        }
    }
    @Test fun excessiveConflictedRevisionHistoryHasBoundedUnknownEvidence() {
        HealthFactDatabase().use {d ->
            val raw=HealthFactFixture.record();HealthFactFixture.put(d.data,listOf(raw))
            val current=HealthFactFixture.summaries(d.data).records.single()
            val key=Json.encodeToString(RecordKey.serializer(),raw.key)
            repeat(150) {n ->d.db.execSQL("INSERT INTO revisions VALUES(?,?,?,?,?,?,?,?)",
                arrayOf<Any?>("SYNTHETIC-conflict-$n",key,"SYNTHETIC-index-only",0,t.epochSecond,t.plusSeconds(3600).epochSecond,"CONFLICT",raw.key.type))}
            d.reset();val info=HealthFactFixture.summaries(d.data).records.single().revisionInfo!!
            assertTrue(info.current);assertNull(info.providerRevised);assertEquals(1,d.revisionReads);assertEquals(0,d.rawReads)
            assertEquals(current.revision,HealthFactFixture.summaries(d.data).records.single().revision)
        }
    }
    @Test fun bulkRecordLimitFallsBackToDaysWithoutDroppingValidDenseArchive()=runBlocking {
        HealthFactDatabase().use {d ->
            val raws=(0..1).flatMap {day ->(0 until 1050).map {n ->
                val at=t.plusSeconds(day*86400L+n)
                HealthFactFixture.record("SYNTHETIC-$day-$n",a=at,b=at.plusSeconds(1))
            }}
            HealthFactFixture.put(d.data,raws)
            val day=LocalDate.of(2026,10,9);val read=readDashboard(d.data,day,day.plusDays(1),ZoneId.of("UTC"))
            val old=readDashboardBeforeRelay(d.data,day,day.plusDays(1),ZoneId.of("UTC"))
            assertFalse(read.limited);assertEquals(2100,read.values.size);assertEquals(old.values,read.values)
            val total=read.quantityDay(day,ZoneId.of("UTC")).totals.single()
            assertNotNull(total.verifiedTotal);assertFalse(total.receivedIntervalsCoverWindow)
        }
    }
}
