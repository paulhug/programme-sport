package com.programmesport.adaptive

import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Métadonnées réelles et SQLite Framework, pas preuve SQLCipher/ART/Samsung. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthHistoryReadingBindingTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-10-19T10:00:00Z")
    private val start=LocalDate.parse("2026-01-01")
    private val end=LocalDate.parse("2026-10-19")
    private val selection="Europe/Paris|WeightRecord"
    private val scope=HealthImportReadingScope(HealthImportSource.HEALTH_CONNECT,setOf("WeightRecord"))
    private fun choice(types:List<String> = listOf("WeightRecord"))=buildJsonObject {
        put("from",start.toString());put("until",end.plusDays(1).toString());put("zone",zone.id);put("automatic",true)
        putJsonArray("types") {types.forEach {add(it)}}
    }.toString()
    private suspend fun prepare(data:HealthDataStore,authorized:Boolean=true,floor:LocalDate?=null) {
        data.setting("hc_auto_choice",choice())
        data.prepareBackfill(BackfillChannel.HEALTH_CONNECT,start,zone,null,null,authorized,floor,false,selection,BackfillPhase.HISTORY,now)
    }
    private fun put(data:HealthDataStore,type:String="WeightRecord",legacy:Boolean=false):Pair<RawHealthRecord,HealthImportRun> {
        val raw=HealthFactFixture.record(id="SYNTHETIC-"+type,type=type)
        val from=LocalDate.parse("2026-10-01");val until=LocalDate.parse("2026-10-10")
        val spec=if(legacy) buildJsonObject {put("legacyArchive","SYNTHETIC")} else buildJsonObject {
            put("channel","health_connect");put("mode","snapshot");put("type",type)
            put("from",from.atStartOfDay(zone).toInstant().toString());put("until",until.atStartOfDay(zone).toInstant().toString())
        }
        val request=if(legacy)spec else buildJsonObject {putJsonObject("hcChoice") {
            put("from",from.toString());put("until",until.toString());put("zone",zone.id);put("automatic",false)
            putJsonArray("types") {add(type)}
        }}
        val imported=data.begin(request,listOf(HealthImportTask("scope-task",spec)),now=now,source=if(legacy)HealthImportSource.LEGACY_ARCHIVE else HealthImportSource.HEALTH_CONNECT)
        val cursor=ArchiveCursor("synthetic-scope",imported.id,null)
        data.append(imported.id,"scope-task",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(raw),requestContext=spec))
        data.confirm(imported.id,true)
        return raw to data.run(imported.id)!!
    }
    @Test fun revisionTaskScopesReadOnlyMetadataAndPreserveTheCanonicalRecord() {
        HealthFactDatabase().use { db ->
            val (raw,imported)=put(db.data)
            val original=db.data.current(Instant.parse(raw.time.start),Instant.parse(raw.time.end)).records.single()
            db.reset()
            val result=db.data.readingScopes(listOf(original.revision))
            assertEquals(scope,result[original.revision]);assertEquals(0,db.rawReads)
            assertTrue("Une requête de localisations et une enveloppe d'import, pas une page brute",db.queries<=2)
            assertEquals(original,db.data.source(original.revision))
            assertEquals(imported,db.data.run(imported.id))
        }
    }
    @Test fun selectedFamiliesAreNotBorrowedFromAnotherMetricOfTheSameProducer()=runBlocking {
        HealthFactDatabase().use { db ->
            val (raw,_)=put(db.data);put(db.data,"StepsRecord");prepare(db.data)
            val key=SeriesKey("weight","kg",HealthMetricExplorer.sourceKey(raw))
            val binding=readHistoryReadingBinding(db.data,key,start to end,zone,now)
            assertEquals(BackfillChannel.HEALTH_CONNECT,binding.channels[key.sourceKey])
            assertTrue(binding.unread.isNotEmpty())
            db.data.setting("hc_auto_choice",choice(listOf("StepsRecord")))
            val changed=readHistoryReadingBinding(db.data,key,start to end,zone,now)
            assertTrue(changed.unread.isEmpty())
            assertTrue(changed.notes.getValue(key.sourceKey).contains("ne relit pas toutes les familles"))
            assertEquals(2,db.data.current(start.atStartOfDay(zone).toInstant(),end.plusDays(1).atStartOfDay(zone).toInstant()).records.size)
        }
    }
    @Test fun aRealConfirmedReadCreatesOnlyItsExactCoverageAndItSurvivesReopeningTheHost()=runBlocking {
        HealthFactDatabase().use { db ->
            prepare(db.data)
            val (raw,imported)=put(db.data)
            assertTrue(db.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,imported,LocalDate.parse("2026-10-01"),LocalDate.parse("2026-10-10"),selection,zone,false))
            val key=SeriesKey("weight","kg",HealthMetricExplorer.sourceKey(raw))
            suspend fun binding(data:HealthDataStore)=readHistoryReadingBinding(data,key,start to end,zone,now)
            val before=binding(db.data)
            assertTrue(before.unread.isNotEmpty())
            assertFalse(before.unread.any { LocalDate.parse("2026-10-05") in it.from..it.through })
            assertTrue(before.unread.any { LocalDate.parse("2026-10-15") in it.from..it.through })
            db.helper.close()
            val reopened=HealthDataStore(db.helper.writableDatabase)
            assertEquals(before,binding(reopened))
            assertEquals(1,reopened.current(start.atStartOfDay(zone).toInstant(),end.plusDays(1).atStartOfDay(zone).toInstant()).records.size)
            assertEquals(imported,reopened.run(imported.id))
        }
    }
    @Test fun permissionFloorIsDatedEvidenceAndNeverADeviceDefaultOrAnAutomaticGrant()=runBlocking {
        HealthFactDatabase().use { db ->
            val floor=LocalDate.parse("2026-09-18");prepare(db.data,false,floor)
            val facts=db.data.historyBackfillFacts(setOf(scope),false,start,end,zone,now)
            val spans=HealthSync.unreadSpans(BackfillChannel.HEALTH_CONNECT,facts.plan!!,"SYNTHETIC-source")
            assertEquals(floor.minusDays(1),spans.single {it.kind==UnreadKind.NOT_AUTHORIZED}.through)
            assertTrue(spans.filter {it.kind==UnreadKind.PENDING}.all {it.from>=floor})
            assertTrue(facts.noteFr!!.contains("2026-10-19"))
            assertFalse(HealthSync.decodeBackfill(db.data.setting("hc_auto_backfill")).historyAuthorized)
            assertEquals(choice(),db.data.setting("hc_auto_choice"))
        }
    }
    @Test fun aPermissionReceiptFromTheFutureOrAnOldUnattestedCursorCannotInventARight()=runBlocking {
        HealthFactDatabase().use { db ->
            prepare(db.data)
            assertNull(db.data.historyBackfillFacts(setOf(scope),false,start,end,zone,now.minusSeconds(1)).plan)
            db.data.setting("hc_auto_choice",choice(listOf("StepsRecord","WeightRecord")))
            assertNull(db.data.historyBackfillFacts(setOf(scope),false,start,end,zone,now).plan)
        }
    }
    @Test fun legacyProviderNamesMixedChannelsAndUnknownOriginsDoNotBorrowACatchUpPlan()=runBlocking {
        HealthFactDatabase().use { db ->
            prepare(db.data)
            val (raw,_)=put(db.data,legacy=true)
            val key=SeriesKey("weight","kg",HealthMetricExplorer.sourceKey(raw))
            val binding=readHistoryReadingBinding(db.data,key,start to end,zone,now)
            assertTrue(binding.unread.isEmpty());assertNull(binding.channels[key.sourceKey])
            assertNull(db.data.historyBackfillFacts(setOf(scope),true,start,end,zone,now).plan)
            assertNull(db.data.historyBackfillFacts(setOf(scope,HealthImportReadingScope(HealthImportSource.SAMSUNG_DIRECT,setOf("RECORD:BODY_COMPOSITION"))),false,start,end,zone,now).channel)
        }
    }
    @Test fun changedZoneOrDamagedLedgerStaysUnknownWithoutChangingTheOriginalSettings()=runBlocking {
        HealthFactDatabase().use { db ->
            prepare(db.data)
            assertNull(db.data.historyBackfillFacts(setOf(scope),false,start,end,ZoneId.of("Asia/Tokyo"),now).plan)
            db.data.setting("hc_auto_backfill","broken")
            // Une copie scoped saine doit rester prioritaire ; aucun effacement de sélection n'est permis.
            assertNotNull(db.data.historyBackfillFacts(setOf(scope),false,start,end,zone,now).plan)
            assertEquals("broken",db.data.setting("hc_auto_backfill"))
            assertEquals(choice(),db.data.setting("hc_auto_choice"))
        }
    }
}
