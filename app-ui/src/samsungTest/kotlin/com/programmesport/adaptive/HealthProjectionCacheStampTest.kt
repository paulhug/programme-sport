package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real production projection/cache/stamp interleavings on private synthetic SQLite only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthProjectionCacheStampTest {
    private val range=HealthMetricRange(Instant.parse("2026-09-01T00:00:00Z"),Instant.parse("2026-11-01T00:00:00Z"))
    private val types=setOf("HeartRateType","HeartRateRecord","ExerciseType")
    private val caches=setOf("health_fine_cache_a","health_fine_cache_b","health_fine_cache_c")
    private fun raw(id:Int=991)=EpisodeFixtures.record(id,"HeartRateRecord",buildJsonObject {
        putJsonArray("samples") {add(buildJsonObject {
            put("time",EpisodeFixtures.t.plusSeconds(60).toString())
            putJsonObject("beatsPerMinute") {put("value",70);put("unit","bpm")}
        })}
    }).copy(time=MeasureTime(EpisodeFixtures.t.toString(),EpisodeFixtures.t.plusSeconds(1800).toString()))
    private fun fixture(body:(HealthDataStore,RawHealthRecord)->Unit) {
        val db=SyntheticHealthDatabase();val data=db.data;val original=raw()
        try {data.confirm(EpisodeFixtures.put(data,listOf(original)).id,true);body(data,original)}
        finally {db.helper.close()}
    }
    private fun stamp(data:HealthDataStore,progress:(Long)->Unit={}):String?=
        data.streamingProjectionStamp(range.from,range.until,types,progress=progress,checkActive={})
    private fun project(data:HealthDataStore,raw:RawHealthRecord)=runBlocking {
        readHealthMetricAggregation(data,"heart_rate","bpm",HealthMetricExplorer.sourceKey(raw),range,ZoneOffset.UTC)
            .also {assertFalse(it.limited);assertFalse(it.retryRequired)}
    }

    @Test fun browseIndexMaterializationCannotRefuseAnUnchangedWarmStamp()=fixture {data,_->
        val originals=data.current(range.from,range.until).records
        val corrections=data.corrections().history
        val before=stamp(data);assertNotNull(before)
        var indexed=0;var ran=false
        val during=stamp(data) {if(!ran) {
            ran=true;data.prepareDashboardIndex()
            indexed=data.indexBrowsePages(range.from,range.until)
        }}
        assertTrue(ran);assertTrue("The real browse index producer must write a source page",indexed>0)
        assertEquals(before,during)
        assertEquals(originals,data.current(range.from,range.until).records)
        assertEquals(corrections,data.corrections().history)
        assertEquals(before,stamp(data))
    }

    @Test fun browseIndexFromAnotherStoreCannotRefuseAnUnchangedColdStamp() {
        val db=SyntheticHealthDatabase();val data=db.data;val producer=db.data;val original=raw()
        try {
            data.confirm(EpisodeFixtures.put(data,listOf(original)).id,true)
            val before=stamp(data);assertNotNull(before)
            // Different range key forces a real scan; the same source IDs imply the same digest.
            val cold=range.copy(until=range.until.plusSeconds(1))
            var indexed=0;var ran=false
            val during=data.streamingProjectionStamp(cold.from,cold.until,types,progress={if(!ran) {
                ran=true;producer.prepareDashboardIndex()
                indexed=producer.indexBrowsePages(cold.from,cold.until)
            }},checkActive={})
            assertTrue(ran);assertTrue(indexed>0);assertEquals(before,during)
            assertEquals(listOf(original),data.current(range.from,range.until).records.map {it.raw})
            assertTrue(data.corrections().history.isEmpty())
        } finally {db.helper.close()}
    }

    @Test fun consentChangedInsideTheBrowseProducerStillInvalidatesTheStamp()=fixture {data,_->
        assertNotNull(stamp(data));var produced=false;var changed=false
        val value=EpisodeFixtures.choice().copy(automatic=true).json().toString()
        val during=stamp(data) {if(!produced) {
            produced=true;data.prepareDashboardIndex()
            assertTrue(data.indexBrowsePages(range.from,range.until,checkActive={if(!changed) {
                changed=true;data.setting("auto_choice",value)
            }})>0)
        }}
        assertTrue(produced);assertTrue(changed);assertNull(during)
        assertEquals(value,data.setting("auto_choice"))
    }

    @Test fun anotherConnectionCanonicalWriteStillInvalidatesTheWarmMemo() {
        for(reviseSource in listOf(false,true)) {
            val name="x-${java.util.UUID.randomUUID().toString().take(8)}.db"
            val db=SyntheticHealthDatabase(name);val other=SyntheticHealthDatabase(name)
            try {
                val data=db.data;val original=raw()
                data.confirm(EpisodeFixtures.put(data,listOf(original)).id,true)
                val external=other.data
                assertNotNull(stamp(data));var changed=false
                val during=stamp(data) {if(!changed) {
                    changed=true
                    if(reviseSource)assertEquals(1,external.confirm(EpisodeFixtures.put(external,listOf(raw(992))).id,true).newRecords)
                    else external.setting("auto_choice",EpisodeFixtures.choice().copy(automatic=true).json().toString())
                }}
                assertTrue(changed);assertNull(during)
                assertEquals(if(reviseSource)2 else 1,data.current(range.from,range.until).records.size)
            } finally {other.helper.close();db.helper.close()}
        }
    }

    @Test fun realCacheProducerCannotInvalidateTheSourceStampAndCanPersistAfterwards()=fixture {data,raw->
        val originals=data.current(range.from,range.until).records
        val corrections=data.corrections().history
        val before=stamp(data);assertNotNull(before)
        var ran=false
        val during=stamp(data) {if(!ran) {ran=true;project(data,raw)}}
        assertTrue(ran);assertEquals(before,during)
        assertTrue("Optional persistence is skipped while the outer stamp owns its read",data.settingsSnapshot(caches).isEmpty())
        assertEquals(originals,data.current(range.from,range.until).records)
        assertEquals(corrections,data.corrections().history)
        assertEquals(before,stamp(data))
        // A different window bypasses the in-memory entry and persists the real cache normally.
        runBlocking {readHealthMetricAggregation(data,"heart_rate","bpm",HealthMetricExplorer.sourceKey(raw),
            range.copy(until=range.until.plusSeconds(86400)),ZoneOffset.UTC).also {
                assertFalse(it.limited);assertFalse(it.retryRequired)
            }}
        assertFalse(data.settingsSnapshot(caches).isEmpty())
    }

    @Test fun realImportAndProviderSourceRevisionStillRefuseTheWarmRead() {
        for(revision in listOf(false,true))fixture {data,original->
            val before=stamp(data);assertNotNull(before);var changed=false
            val next=if(revision)original.copy(
                provenance=original.provenance.copy(deviceId="SYNTHETIC-CHANGED",
                    modifiedAt=EpisodeFixtures.t.plusSeconds(3600).toString()),
                importedAt=EpisodeFixtures.t.plusSeconds(3600).toString()) else raw(992)
            val during=stamp(data) {if(!changed) {changed=true;val report=data.confirm(EpisodeFixtures.put(data,listOf(next)).id,true);
                if(revision)assertEquals(1,report.updates) else assertEquals(1,report.newRecords)}}
            assertTrue(changed);assertNull(during)
            assertNotEquals(before,stamp(data))
            assertTrue(data.current(range.from,range.until).records.any {it.raw==next})
        }
    }

    @Test fun aRealPersonalCorrectionStillRefusesEvenWithUnchangedOriginalBytes()=fixture {data,raw->
        val originals=data.current(range.from,range.until).records.map {it.raw}
        val point=HealthEpisodes.points(data.history(raw.key).single()).first()
        val before=stamp(data);assertNotNull(before);var changed=false
        assertNull(stamp(data) {if(!changed) {changed=true;data.correct(HealthCorrection.exclude(point))}})
        assertTrue(changed);assertNotEquals(before,stamp(data))
        assertEquals(originals,data.current(range.from,range.until).records.map {it.raw})
        assertEquals(1,data.corrections().history.size)
    }

    @Test fun consentAndSourceSelectionSettingsAreNeverSkippedOrExempted() {
        for(name in listOf("auto_choice","hc_auto_choice"))fixture {data,_->
            assertNotNull(stamp(data));var changed=false
            val value=if(name=="auto_choice")EpisodeFixtures.choice().copy(automatic=true).json().toString()
                else HealthConnectImportChoice("2026-09-01","2026-11-01","UTC",listOf("HeartRateRecord"),automatic=true).json().toString()
            assertNull(stamp(data) {if(!changed) {changed=true;data.setting(name,value)}})
            assertTrue(changed);assertEquals(value,data.setting(name))
        }
    }

    @Test fun cancellationAndFailureReleaseTheCacheAdmission() {
        for(cancel in listOf(true,false))fixture {data,raw->
            assertNotNull(stamp(data))
            try {
                stamp(data) {if(cancel)throw CancellationException("SYNTHETIC cancel") else error("SYNTHETIC failure")}
                fail("The read must propagate its failure")
            } catch(expected:RuntimeException) {
                if(cancel)assertTrue(expected is CancellationException) else assertEquals("SYNTHETIC failure",expected.message)
            }
            project(data,raw)
            assertFalse("No stamp admission may leak after failure",data.settingsSnapshot(caches).isEmpty())
        }
    }

    @Test fun aNestedStampCannotReleaseTheOuterStampAdmission()=fixture {data,raw->
        val before=stamp(data);assertNotNull(before);var ran=false
        assertEquals(before,stamp(data) {if(!ran) {
            ran=true
            assertEquals(before,stamp(data) {project(data,raw)})
            assertFalse(data.trySaveFineProjectionCache("health_fine_cache_a","SYNTHETIC optional cache"))
        }})
        assertTrue(ran);assertTrue(data.settingsSnapshot(caches).isEmpty())
        assertTrue(data.trySaveFineProjectionCache("health_fine_cache_a","SYNTHETIC optional cache"))
    }

    @Test fun onlyTheThreeDisposableCacheKeysMayUseTheOptionalWritePath()=fixture {data,_->
        for(name in listOf("personal_corrections","auto_choice","hc_auto_choice","health_fine_cache_other"))
            assertThrows(IllegalArgumentException::class.java) {data.trySaveFineProjectionCache(name,"SYNTHETIC")}
    }
}
