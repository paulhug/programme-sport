package com.programmesport.adaptive

import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class TimelineP5ContinuityTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val first=LocalDate.of(2020,1,1)
    private val last=LocalDate.of(2024,12,31)
    private val now=last.plusDays(1).atStartOfDay(zone).toInstant()
    @Test fun fiveYearsTwoSourcesKeepCivilDaysZeroHolesAndWarmReopen()=runBlocking {
        HealthFactDatabase().use { db ->
            val records=buildList {
                var day=first
                while(day<=last) {
                    for(source in 0..1) {
                        if(day.dayOfMonth!=15) {
                            val a=day.atStartOfDay(zone).toInstant();val b=day.plusDays(1).atStartOfDay(zone).toInstant()
                            add(HealthFactFixture.record("$source-$day",a,b,if(day.dayOfMonth==1)0 else 100+source,producer="SYNTHETIC.P5.$source"))
                        }
                    }
                    day=day.plusDays(1)
                }
            }
            HealthFactFixture.put(db.data,records)
            val initial=db.data.changes.value
            val start=System.nanoTime()
            val cold=readTimelineHealth(db.data,last,zone,now,from=first)
            val coldMs=(System.nanoTime()-start)/1_000_000
            val warmStart=System.nanoTime()
            val warm=readTimelineHealth(db.data,last,zone,now,from=first)
            val warmMs=(System.nanoTime()-warmStart)/1_000_000
            db.reset()
            val reopenStart=System.nanoTime()
            val reopened=readTimelineHealth(HealthDataStore(db.db),last,zone,now,from=first)
            val reopenMs=(System.nanoTime()-reopenStart)/1_000_000
            assertEquals(0,db.rawReads) // encrypted derived months survive a new reader, no source-page decode
            assertEquals(cold,warm);assertEquals(cold,reopened)
            assertEquals(2,cold.scenes.size)
            val days=java.time.temporal.ChronoUnit.DAYS.between(first,last).toInt()+1
            assertTrue(cold.scenes.all {it.slots.size==days})
            assertTrue(cold.scenes.all {s -> s.slots.filterIsInstance<DaySlot.Present>().any {it.value.signum()==0}})
            assertTrue(cold.scenes.all {s -> s.slots.filterIsInstance<DaySlot.Absent>().size==60})
            assertEquals(2,cold.scenes.map {it.key.sourceKey}.distinct().size)
            assertEquals(initial,db.data.changes.value) // index/cache writes are not source invalidations
            assertTrue(cold.scenes.flatMap {it.slots}.filterIsInstance<DaySlot.Present>().all {it.evidenceRevision.isNotBlank()})
            println("P5_SYNTHETIC_FIVE_YEAR coldMs=$coldMs warmMs=$warmMs reopenMs=$reopenMs days=$days sources=2; FrameworkSQLite, not ART")
        }
    }
    @Test fun selectedWindowReadsHrvRestingAndSleepWithoutInventingMissingMetrics()=runBlocking {
        HealthFactDatabase().use {db ->
            val day=LocalDate.of(2024,10,27)
            val a=day.atStartOfDay(zone).toInstant();val b=day.plusDays(1).atStartOfDay(zone).toInstant()
            val rows=listOf(Triple("RestingHeartRateRecord","beatsPerMinute","bpm"),
                Triple("HeartRateVariabilityRmssdRecord","heartRateVariabilityMillis","ms"),Triple("SleepSessionRecord","duration","s"))
            HealthFactFixture.put(db.data,rows.mapIndexed {i,(type,field,unit)->
                HealthFactFixture.record("metric-$i",a,b,type=type,fields=buildJsonObject {
                    put(field,buildJsonObject {put("value",if(unit=="s")90000 else 42);put("unit",unit)})
                })
            })
            val result=readTimelineHealth(db.data,day,zone,now,from=day)
            assertEquals(setOf("resting_heart_rate","hrv_rmssd","sleep_duration"),result.scenes.map {it.key.metric}.toSet())
            assertTrue(result.scenes.all {it.slots.size==1})
            assertEquals(25,Duration.between(a,b).toHours().toInt())
            assertFalse(result.scenes.any {it.key.metric=="steps"})
        }
    }
    @Test fun committedDeletionInvalidatesAndDeniedWindowDoesNoSql()=runBlocking {
        HealthFactDatabase().use { db ->
            val a=first.atStartOfDay(zone).toInstant();val b=first.plusDays(1).atStartOfDay(zone).toInstant()
            HealthFactFixture.put(db.data,listOf(HealthFactFixture.record("a",a,b)))
            assertFalse(readTimelineHealth(db.data,first,zone,now,from=first).scenes.isEmpty())
            val previous=db.data.changes.value
            db.data.clear(true)
            assertTrue(db.data.changes.value>previous)
            assertTrue(readTimelineHealth(db.data,first,zone,now,from=first).scenes.isEmpty())
            db.reset()
            assertTrue(readTimelineHealth(db.data,last,zone,now,allowed=false,from=first).scenes.isEmpty())
            assertEquals(0,db.queries)
        }
    }
    @Test fun sourceExclusionInvalidatesTheWarmProofAndRejectedWritesDoNotNotify()=runBlocking {
        HealthFactDatabase().use {db ->
            val a=first.atStartOfDay(zone).toInstant();val b=first.plusDays(1).atStartOfDay(zone).toInstant()
            val raw=HealthFactFixture.record("correction",a,b)
            HealthFactFixture.put(db.data,listOf(raw))
            val before=readTimelineHealth(db.data,first.plusDays(30),zone,now,from=first)
            assertTrue(before.scenes.isNotEmpty())
            val generation=db.data.changes.value
            try {db.data.clear(false);fail("confirmation required")} catch(expected:IllegalArgumentException) {}
            assertEquals(generation,db.data.changes.value)
            db.data.setting("personal_corrections","[]")
            assertTrue(db.data.changes.value>generation)
            // Corrupt optional derived state cannot replace facts or create a successful partial read.
            for(name in listOf("health_fine_cache_a","health_fine_cache_b","health_fine_cache_c"))db.data.setting(name,"SYNTHETIC-invalid-cache")
            val recovered=readTimelineHealth(HealthDataStore(db.db),first.plusDays(30),zone,now,from=first)
            assertEquals(before,recovered)
            val revision=db.data.current(a,b).records.single().revision
            val correction=HealthCorrection.exclude(HealthEpisodes.points(db.data.source(revision)!!).single())
            val old=db.data.changes.value
            db.data.correct(correction)
            assertTrue(db.data.changes.value>old)
            assertTrue(readTimelineHealth(db.data,first.plusDays(30),zone,now,from=first).scenes.isEmpty())
        }
    }

    @Test fun duplicateIntervalsStayUnverifiedAcrossTheEncryptedProjectionCache()=runBlocking {
        HealthFactDatabase().use {db ->
            val a=first.atStartOfDay(zone).toInstant();val b=first.plusDays(1).atStartOfDay(zone).toInstant()
            HealthFactFixture.put(db.data,listOf(HealthFactFixture.record("duplicate-a",a,b),HealthFactFixture.record("duplicate-b",a,b)))
            val cold=readTimelineHealth(db.data,first.plusDays(30),zone,now,from=first)
            val slot=cold.scenes.single().slots.filterIsInstance<DaySlot.Present>().single()
            assertEquals(DayValueKind.RECEIVED_UNVERIFIED,slot.kind)
            assertTrue(slot.partial)
            assertTrue(HealthQuantityIssue.DUPLICATE_INTERVAL in slot.quantity!!.issues)
            assertNull(slot.quantity!!.verifiedTotal)
            db.reset()
            assertEquals(cold,readTimelineHealth(HealthDataStore(db.db),first.plusDays(30),zone,now,from=first))
            assertEquals(0,db.rawReads)
        }
    }

    @Test fun structuredHrvReferencesAreDiscoveredWithoutAssumingTheRecordType()=runBlocking {
        HealthFactDatabase().use {db ->
            val a=first.atStartOfDay(zone).toInstant();val b=first.plusDays(1).atStartOfDay(zone).toInstant()
            HealthFactFixture.put(db.data,listOf("ExerciseType","HeartRateRecord").mapIndexed {i,type ->
                HealthFactFixture.record("nested-$i",a,b,type=type,producer="SYNTHETIC.nested.$i",fields=buildJsonObject {
                    put("log",buildJsonArray {add(buildJsonObject {
                        put("time",a.toString());put("endTime",b.toString())
                        put("heartRateVariabilityMillis",buildJsonObject {put("value",50+i);put("unit","ms")})
                    })})
                })
            })
            val result=readTimelineHealth(db.data,first.plusDays(30),zone,now,from=first)
            assertEquals(2,result.scenes.size)
            assertEquals(setOf("50","51"),result.scenes.flatMap {it.slots}.filterIsInstance<DaySlot.Present>().map {it.value.stripTrailingZeros().toPlainString()}.toSet())
            assertEquals(result,readTimelineHealth(HealthDataStore(db.db),first.plusDays(30),zone,now,from=first))
        }
    }

    @Test fun dailyRestingReferenceKeepsTheLatestDeclaredValueInsteadOfInventingAMean()=runBlocking {
        HealthFactDatabase().use {db ->
            val a=first.atStartOfDay(zone).toInstant()
            HealthFactFixture.put(db.data,listOf(40,60).mapIndexed {i,v ->
                HealthFactFixture.record("rest-$i",a.plusSeconds(i*3600L),b=null,type="RestingHeartRateRecord",fields=buildJsonObject {
                    put("beatsPerMinute",buildJsonObject {put("value",v);put("unit","bpm")})
                })
            })
            val scene=readTimelineHealth(db.data,first,zone,now,from=first).scenes.single()
            val slot=scene.slots.filterIsInstance<DaySlot.Present>().single()
            assertEquals("60",slot.value.stripTrailingZeros().toPlainString())
            assertEquals(DayValueKind.LATEST_OF_DAY,slot.kind)
            assertEquals(2L,slot.count)
        }
    }

    @Test fun anIntervalStartingBeforeTheWindowKeepsItsSourceButNeverInventsDailyTotals()=runBlocking {
        HealthFactDatabase().use {db ->
            val a=first.atStartOfDay(zone).toInstant();val b=first.plusDays(5).atStartOfDay(zone).toInstant()
            HealthFactFixture.put(db.data,listOf(HealthFactFixture.record("cross-window",a,b)))
            val result=readTimelineHealth(db.data,first.plusDays(3),zone,now,from=first.plusDays(1))
            val scene=result.scenes.single()
            assertEquals(3,scene.slots.filterIsInstance<DaySlot.Absent>().size)
            assertTrue(scene.slots.none {it is DaySlot.Present})
            assertNotEquals("Source inconnue",scene.sourceFr)
            assertTrue(result.status.contains("sans valeur quotidienne déductible"))
            db.reset()
            assertEquals(result,readTimelineHealth(HealthDataStore(db.db),first.plusDays(3),zone,now,from=first.plusDays(1)))
            assertEquals(0,db.rawReads)
        }
    }

    @Test fun absenceFromTheDiscoverySampleDoesNotHideAnExistingCanonicalHrvReference()=runBlocking {
        HealthFactDatabase().use {db ->
            val a=first.atStartOfDay(zone).toInstant()
            val raw=HealthFactFixture.record("late-hrv",a,a.plusSeconds(60),type="HeartRateVariabilityRmssdRecord",fields=buildJsonObject {
                put("samples",buildJsonArray {for(i in 0..16)add(buildJsonObject {
                    put("time",a.plusSeconds(i.toLong()).toString())
                    put(if(i==16)"heartRateVariabilityMillis" else "beatsPerMinute",buildJsonObject {
                        put("value",if(i==16)47 else 60);put("unit",if(i==16)"ms" else "bpm")
                    })
                })})
            })
            assertTrue(HealthMetricExplorer.catalog(raw).none {(it as JsonObject)["metric"]?.jsonPrimitive?.content=="hrv_rmssd"})
            HealthFactFixture.put(db.data,listOf(raw))
            val scene=readTimelineHealth(db.data,first,zone,now,from=first).scenes.single()
            assertEquals("hrv_rmssd",scene.key.metric)
            assertEquals("47",scene.slots.filterIsInstance<DaySlot.Present>().single().value.stripTrailingZeros().toPlainString())
        }
    }

}
