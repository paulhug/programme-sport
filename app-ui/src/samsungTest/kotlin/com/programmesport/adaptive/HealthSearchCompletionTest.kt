package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthSearchCompletionTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val first=LocalDate.of(2014,1,1)
    private val last=LocalDate.of(2026,10,1)
    private fun record(id:Int,day:LocalDate=first,value:Int=97)=
        EpisodeFixtures.record(id,"OxygenSaturationRecord",buildJsonObject {
            put("percentage",buildJsonObject {put("value",value);put("unit","%")})
        }).copy(time=MeasureTime(day.atStartOfDay(zone).toInstant().plusSeconds(id.toLong()%86400).toString()))

    @Test fun denseSearchReturnsExactCountAndOriginalLastValueInsteadOfRejectingWholeArchive()=runBlocking {
        val phaseStart=System.nanoTime()
        fun phase(name:String) { println("HEALTH_DENSE_PHASE $name elapsed_ms=${(System.nanoTime()-phaseStart)/1_000_000}") }
        phase("startfixture")
        val db=SyntheticHealthDatabase();val data=db.data
        val raws=(0 until 20160).map {record(it)}+record(30000,last,99)
        val staged=EpisodeFixtures.put(data,raws)
        phase("putdone")
        data.confirm(staged.id,true)
        phase("confirmdone")
        try {
            val started=System.nanoTime()
            val read=HealthReading2027.search(data,"saturation",first to last,zone)
            phase("searchdone")
            assertFalse(read.limited);assertEquals(1,read.series.size)
            val row=read.series.single()
            assertEquals(20161L,row.count);assertEquals(first,row.first.at.atZone(zone).toLocalDate())
            assertEquals(raws.last(),data.source(row.latest.revision)!!.raw)
            assertEquals("99",row.latest.value.toPlainString())
            assertEquals("HealthSearchRead(REDACTED)",read.toString())
            val ms=(System.nanoTime()-started)/1_000_000
            java.io.File("build/recipe/health-search-completion-host.json").apply {parentFile.mkdirs();writeText(
                """{"level":"Robolectric API34 Framework SQLite, not SQLCipher ART/Galaxy","observations":20161,"retained_series":1,"elapsed_ms":$ms}""")}
            // Existing whole-overview safety remains: this result is a search projection, not 20161 UI points.
            assertTrue(readDashboard(data,first,first,zone).limited)
            phase("dashboarddone")
            val dated=HealthReading2027.search(data,"saturation 2026",first to last,zone)
            phase("dateddone")
            assertFalse(dated.limited);assertEquals(1L,dated.series.single().count)
        } finally {db.helper.close()}
    }
    @Test fun aPublishedWindowIsReadableBeforeUnrelatedZoneMigrationFinishes() {
        val db=SyntheticHealthDatabase()
        val migrationZone=if(ZoneId.systemDefault().normalized()==zone.normalized()) ZoneId.of("UTC") else zone
        val day=LocalDate.of(2026,9,1)
        val raws=(0 until 8).map { i->record(i,day.plusDays(i/4L)).copy(
            time=MeasureTime(day.plusDays(i/4L).atStartOfDay(migrationZone).toInstant().plusSeconds(i%4L).toString())) }
        try {
            db.data.confirm(EpisodeFixtures.put(db.data,raws).id,true)
            assertTrue("A second civil day still needs its own migration",db.data.prepareDashboardProjection(migrationZone,maxRecords=4))
            val actual=db.helper.writableDatabase
            var archiveReads=0
            val reader=HealthDataStore(object:androidx.sqlite.db.SupportSQLiteDatabase by actual {
                override fun query(query:androidx.sqlite.db.SupportSQLiteQuery):android.database.Cursor {
                    if(query.sql.contains("FROM pages")) {
                        archiveReads++
                        error("A published window must not open raw archive pages")
                    }
                    return actual.query(query)
                }
            })
            assertNull("Never present the other pending day as complete",reader.dashboardProjection(day,day.plusDays(1),migrationZone))
            val known=requireNotNull(reader.dashboardProjection(day,day,migrationZone)) {
                "The persisted first day must stay available while another day is still migrating"
            }
            assertTrue(known.complete)
            assertEquals(4,known.values.size)
            assertEquals(4L,known.days.sumOf {it.count})
            // Oxygen saturation is a scalar header, not a fine-series descriptor.
            val series=known.values.map(HealthSeriesId::of).distinct().single()
            assertEquals("oxygen",series.metric)
            val aggregate=requireNotNull(reader.dashboardAggregateProjection(day,day,migrationZone,series))
            assertTrue(aggregate.complete)
            assertEquals(4L,aggregate.days.sumOf {it.count})
            assertEquals(0,archiveReads)
            assertNull("Reading the first day did not consume the pending migration",reader.dashboardProjection(day,day.plusDays(1),migrationZone))
        } finally {db.helper.close()}
    }

    @Test fun aHomeKeepsPublishedDaysWhileOneDayIsStillMigrating()=runBlocking {
        val db=SyntheticHealthDatabase()
        val migrationZone=if(ZoneId.systemDefault().normalized()==zone.normalized())ZoneId.of("UTC") else zone
        val day=LocalDate.of(2026,9,1)
        val through=day.plusDays(34)
        val raws=(0 until 140).map {i->record(i,day.plusDays(i/4L)).copy(
            time=MeasureTime(day.plusDays(i/4L).atStartOfDay(migrationZone).toInstant().plusSeconds(i%4L).toString()))}
        try {
            db.data.confirm(EpisodeFixtures.put(db.data,raws).id,true)
            repeat(17) {assertTrue(db.data.prepareDashboardProjection(migrationZone,maxRecords=8))}
            val actual=db.helper.writableDatabase
            // Migration batches are ordered by opaque recordKey, not by measurement date.
            // Derive the unavailable day from the actual pending identities, independently
            // of the published-day getters and of the home merge under test.
            val pendingKeys=actual.query(androidx.sqlite.db.SimpleSQLiteQuery(
                "SELECT recordKey FROM health_home_pending WHERE zone=?",arrayOf(migrationZone.normalized().id))).use { cursor ->
                buildSet {while(cursor.moveToNext())add(Json.decodeFromString(RecordKey.serializer(),cursor.getString(0)))}
            }
            assertEquals(4,pendingKeys.size)
            val dirtyDays=raws.filter {it.key in pendingKeys}.map {Instant.parse(it.time.start).atZone(migrationZone).toLocalDate()}.toSet()
            val publishedRaws=raws.filterNot {it.key in pendingKeys}
            val publishedDays=publishedRaws.map {Instant.parse(it.time.start).atZone(migrationZone).toLocalDate()}.toSet()
            assertEquals(1,dirtyDays.size)
            assertEquals(34,publishedDays.size)
            assertTrue(publishedDays.intersect(dirtyDays).isEmpty())
            var archiveReads=0
            val reader=HealthDataStore(object:androidx.sqlite.db.SupportSQLiteDatabase by actual {
                override fun query(query:androidx.sqlite.db.SupportSQLiteQuery):android.database.Cursor {
                    if(query.sql.contains("FROM pages")) {archiveReads++;error("The home must use published facts without archive I/O")}
                    return actual.query(query)
                }
            })
            assertNull(reader.dashboardProjection(day,through,migrationZone))
            val home=HealthReading2027.universe(reader,day,through,migrationZone,prepareMissing=false)
            assertEquals("All 34 published days must be visible while one day is still migrating",136,home.values.size)
            assertTrue("The missing day must never be presented as complete",home.limited)
            assertEquals(publishedDays,home.values.map {it.at.atZone(migrationZone).toLocalDate()}.toSet())
            assertEquals(publishedRaws.map {it.key}.toSet(),home.values.map {it.recordKey}.toSet())
            assertTrue(home.values.none {it.at.atZone(migrationZone).toLocalDate() in dirtyDays})
            val series=home.values.map(HealthSeriesId::of).distinct().single()
            assertNull(reader.dashboardAggregateProjection(day,through,migrationZone,series))
            dirtyDays.forEach {dirty->assertNull(reader.dashboardProjection(dirty,dirty,migrationZone))}
            assertEquals(0,archiveReads)
        } finally {db.helper.close()}
    }

    @Test fun zoneMigrationPublishesEachCompleteDayOnceAcrossReopenWithoutPartialFacts() {
        val db=SyntheticHealthDatabase()
        val migrationZone=if(ZoneId.systemDefault().normalized()==zone.normalized()) ZoneId.of("UTC") else zone
        val day=LocalDate.of(2026,9,1)
        val raws=(0 until 8).map {i->record(i,day.plusDays(i/4L)).copy(
            time=MeasureTime(day.plusDays(i/4L).atStartOfDay(migrationZone).toInstant().plusSeconds(i%4L).toString()))}
        val initial=db.data
        initial.confirm(EpisodeFixtures.put(initial,raws).id,true)
        var builds=0;var decodedContributions=0
        fun measured():HealthDataStore {
            val actual=db.helper.writableDatabase
            return HealthDataStore(object:androidx.sqlite.db.SupportSQLiteDatabase by actual {
                override fun query(query:androidx.sqlite.db.SupportSQLiteQuery):android.database.Cursor {
                    val cursor=actual.query(query)
                    if(query.sql.startsWith("SELECT c.payload FROM health_home_records")) {
                        builds++;decodedContributions+=cursor.count
                    }
                    return cursor
                }
            })
        }
        try {
            var data=measured()
            assertTrue(data.prepareDashboardProjection(migrationZone,maxRecords=2))
            assertNull("Pending zone never publishes a partial home",data.dashboardProjection(day,day.plusDays(1),migrationZone))
            assertEquals("Do not rebuild a day while more of its records are pending",0,builds)
            db.reopen();data=measured()
            assertTrue(data.prepareDashboardProjection(migrationZone,maxRecords=2))
            assertEquals("The first complete day is published once",1,builds)
            assertNull(data.dashboardProjection(day,day.plusDays(1),migrationZone))
            assertTrue(data.prepareDashboardProjection(migrationZone,maxRecords=2))
            assertEquals("The second day is still pending",1,builds)
            db.reopen();data=measured()
            assertTrue(data.prepareDashboardProjection(migrationZone,maxRecords=2))
            assertFalse(data.prepareDashboardProjection(migrationZone,maxRecords=2))
            assertEquals("Two days require exactly two folds, including across process recreation",2,builds)
            assertEquals("Each immutable contribution is decoded once, not once per growing batch",8,decodedContributions)
            val known=requireNotNull(data.dashboardProjection(day,day.plusDays(1),migrationZone))
            assertTrue(known.complete);assertEquals(8,known.values.size)
            assertEquals(listOf(4L,4L),known.days.sortedBy {it.day}.map {it.count})
            val firstValue=known.values.first()
            val original=requireNotNull(data.source(firstValue.revision))
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(original).single()))
            db.reopen();data=measured()
            val corrected=requireNotNull(data.dashboardProjection(day,day.plusDays(1),migrationZone))
            assertTrue(corrected.complete);assertTrue(corrected.generation>known.generation)
            assertEquals(7L,corrected.days.sumOf {it.count})
            val originalZone=requireNotNull(data.dashboardProjection(day.minusDays(1),day.plusDays(2),ZoneId.systemDefault()))
            assertTrue(originalZone.complete);assertEquals(7L,originalZone.days.sumOf {it.count})
            assertEquals(original.raw,requireNotNull(data.source(firstValue.revision)).raw)
        } finally {db.helper.close()}
    }

    @Test fun legacyMigrationDirtyDaySurvivesReopenWhenRemainingHeadsAreDeleted() {
        val db=SyntheticHealthDatabase()
        val migrationZone=if(ZoneId.systemDefault().normalized()==zone.normalized()) ZoneId.of("UTC") else zone
        val day=LocalDate.of(2026,9,1)
        val raws=(0 until 4).map {i->record(i,day).copy(
            time=MeasureTime(day.atStartOfDay(migrationZone).toInstant().plusSeconds(i.toLong()).toString()))}
        val initial=db.data
        initial.confirm(EpisodeFixtures.put(initial,raws).id,true)
        // Synthetic legacy database: retain every original page/head, remove only
        // the rebuildable home projection which did not exist in that version.
        listOf("health_home_days","health_home_pending","health_home_contributions",
            "health_home_records","health_home_zones","health_home_meta").forEach {
            db.helper.writableDatabase.execSQL("DROP TABLE $it")
        }
        try {
            var data=db.data
            assertTrue(data.prepareDashboardProjection(migrationZone,maxRecords=2))
            assertNull(data.dashboardProjection(day,day,migrationZone))
            db.reopen();data=db.data
            val deletions=raws.drop(2).map {RawDeletion(it.key,"2026-10-02T00:00:00Z","2026-10-02T00:00:00Z")}
            data.confirm(EpisodeFixtures.put(data,emptyList(),ImportMode.ORDERED_CHANGES,deletions).id,true)
            assertFalse(data.prepareDashboardProjection(migrationZone,maxRecords=2))
            db.reopen();data=db.data
            val known=requireNotNull(data.dashboardProjection(day,day,migrationZone))
            assertTrue(known.complete);assertEquals(2,known.values.size)
            assertEquals(2L,known.days.sumOf {it.count})
            assertEquals(raws.take(2).toSet(),known.values.map {requireNotNull(data.source(it.revision)).raw}.toSet())
            assertEquals(raws.last(),requireNotNull(data.source(data.historyRevisions(raws.last().key).single())).raw)
        } finally {db.helper.close()}
    }

    @Test fun interleavedZoneMigrationChecksOnlyDaysTouchedByEachBatch() {
        fun migrate(dayCount:Int):Pair<Int,Int> {
            val db=SyntheticHealthDatabase()
            val migrationZone=if(ZoneId.systemDefault().normalized()==zone.normalized()) ZoneId.of("UTC") else zone
            val day=LocalDate.of(2026,9,1)
            val raws=(0 until dayCount*2).map {i->record(i,day).let {raw->raw.copy(
                key=raw.key.copy(externalId="INTERLEAVED-${i.toString().padStart(3,'0')}"),
                time=MeasureTime(day.plusDays((i%dayCount).toLong()).atStartOfDay(migrationZone).toInstant()
                    .plusSeconds((i/dayCount).toLong()).toString()))}}
            val initial=db.data
            initial.confirm(EpisodeFixtures.put(initial,raws).id,true)
            var checks=0;var recoveries=0
            val actual=db.helper.writableDatabase
            val data=HealthDataStore(object:androidx.sqlite.db.SupportSQLiteDatabase by actual {
                override fun query(query:androidx.sqlite.db.SupportSQLiteQuery):android.database.Cursor {
                    if(query.sql.startsWith("SELECT 1 FROM health_home_pending p JOIN heads"))checks++
                    if(query.sql.startsWith("SELECT zone,day FROM health_home_days"))recoveries++
                    return actual.query(query)
                }
            })
            try {
                while(data.prepareDashboardProjection(migrationZone,maxRecords=2)) {
                    assertTrue("Each bounded batch must consume pending sources",checks<=1000)
                }
                val known=requireNotNull(data.dashboardProjection(day,day.plusDays(dayCount-1L),migrationZone))
                assertTrue(known.complete);assertEquals(raws.size,known.values.size)
                assertEquals(List(dayCount) {2L},known.days.sortedBy {it.day}.map {it.count})
                return checks to recoveries
            } finally {db.helper.close()}
        }
        val four=migrate(4);val eight=migrate(8)
        assertTrue("At most one overlap check per admitted point: D4=$four, D8=$eight",
            four.first<=8 && eight.first<=16)
        assertEquals("Persisted dirty days are reconciled once after all batches",1,four.second)
        assertEquals("Doubling the history must not rescan the durable queue per batch",1,eight.second)
    }

    @Test fun correctionAndProviderRevisionRefreshCountsAndOriginalsWithoutMergingSources()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val a=record(1,last,0);val b=record(2,last,95).copy(provenance=a.provenance.copy(application="OTHER_SYNTHETIC"))
        data.confirm(EpisodeFixtures.put(data,listOf(a,b)).id,true)
        try {
            val before=HealthReading2027.search(data,"saturation",first to last,zone)
            assertEquals(2,before.series.size);assertTrue(before.series.any {it.latest.value.signum()==0})
            val zero=before.series.single {it.latest.value.signum()==0}.latest
            val original=data.source(zero.revision)!!
            val point=HealthEpisodes.points(original).single()
            data.correct(HealthCorrection.exclude(point))
            val excluded=HealthReading2027.search(data,"saturation",first to last,zone)
            assertEquals(1,excluded.series.size);assertEquals(1L,excluded.excludedScalarHeaders)
            val other=data.source(excluded.series.single().latest.revision)!!
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(other).single()))
            val none=HealthReading2027.search(data,"saturation",first to last,zone)
            assertFalse(none.limited);assertTrue(none.series.isEmpty());assertEquals(2L,none.excludedScalarHeaders)
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(other).single(),restore=true))
            data.correct(HealthCorrection.exclude(point,restore=true))
            val revision=a.copy(provenance=a.provenance.copy(clientRecordVersion=2,modifiedAt="2026-10-02T12:00:00Z"),sourceChangedAt="2026-10-02T12:00:00Z",fields=buildJsonObject {put("percentage",buildJsonObject {put("value",98);put("unit","%")})})
            data.confirm(EpisodeFixtures.put(data,listOf(revision)).id,true)
            val after=HealthReading2027.search(data,"saturation",first to last,zone)
            assertEquals(2,after.series.size);assertEquals(2L,after.series.sumOf {it.count})
            assertEquals(a,data.source(zero.revision)!!.raw)
            assertTrue(after.series.any {data.source(it.latest.revision)!!.raw==revision})
            assertTrue(HealthReading2027.search(data,"inexistante",first to last,zone).series.isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun queryIsPartOfSummaryReceiptAndConcurrentCorrectionRefusesEveryResult()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val raws=(0 until 777).map {record(it,last)}
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            val range=HealthMetricRange(first.atStartOfDay(zone).toInstant(),last.plusDays(1).atStartOfDay(zone).toInstant())
            assertFalse(readHealthSummary(data,range,zone,HealthSummaryResolution.YEAR,query="saturation").limited)
            assertTrue(readHealthSummary(data,range,zone,HealthSummaryResolution.YEAR,query="poids").buckets.isEmpty())
            val latest=HealthReading2027.search(data,"saturation",first to last,zone).series.single().latest
            var changed=false
            val result=readHealthSummary(data,range,zone,HealthSummaryResolution.MONTH,query="saturation") {
                if(!changed) {changed=true
                    val current=data.source(latest.revision)!!
                    data.correct(HealthCorrection.exclude(HealthEpisodes.points(current).single()))
                }
            }
            assertTrue(result.limited);assertTrue(result.buckets.isEmpty());assertTrue(result.episodes.isEmpty())
        } finally {db.helper.close()}
    }
}
