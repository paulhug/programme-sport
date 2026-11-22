package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/** Civil-zone/cache receipts only. No global TimeZone mutation, provider or model call. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthDailyCacheZoneJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private class Fixture:AutoCloseable {
        val db=SyntheticHealthDatabase()
        val a=ZoneId.of("Europe/Paris");val b=ZoneId.of("America/New_York")
        val from=LocalDate.of(2026,10,24);val until=from.plusDays(2)
        val now=Instant.parse("2026-11-01T12:00:00Z")
        var calls=0
        val types=listOf("StepsRecord","DistanceRecord")
        val work=ArrayDeque<Pair<String,Int>>()
        val transport=object:HealthConnectArchiveTransport {
            override val supportsDailyTotals=true
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String)="SYNTHETIC-reserved"
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                calls++;return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),emptyList())
            }
            override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next",false,false)
            override suspend fun dailyTotals(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
                calls++;return generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {row(type,it,zone,if(type=="StepsRecord")0.0 else null)}.toList()
            }
        }
        fun row(type:String,on:LocalDate,zone:ZoneId,value:Double?)=HealthConnectDailyTotal(type,on.toString(),zone.id,
            value,if(type=="StepsRecord")"count" else "m",now.toString())
        suspend fun seed() {
            val machine=HealthConnectDurableImport(db.data,transport,{HealthManualAccess.AVAILABLE},
                {token,step,_->work.addLast(token to step);Unit},{now})
            machine.startManual(HealthConnectImportChoice(from.toString(),until.toString(),a.id,types))
            var n=0;while(work.isNotEmpty()) {check(n++<12);val (token,step)=work.removeFirst();machine.execute(token,step)}
            assertEquals(HealthManualImportPhase.SUCCEEDED,HealthConnectDurableImport.latestManual(db.data)!!.phase)
        }
        fun facts(zone:ZoneId)=SyncFacts(SyncAvailability.AVAILABLE,HealthCategory.entries.map {
            SyncCategory(it.title,HealthPermissions.record(it).simpleName in types,true)
        },false,HealthAutoStatus.DISABLED,false,false,false,null,null,0,false,false,null,null,now.toEpochMilli(),zone)
        fun result(zone:ZoneId)=healthSyncResultFacts(db.data,Snapshot(),facts(zone))
        fun family(facts:SyncFacts,type:String)=requireNotNull(facts.result).families.single {it.key=="health_connect:$type"}
        fun writeB(value:Double?) {db.data.putHealthConnectDailyTotals(types.flatMap {type->
            generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {row(type,it,b,if(type=="StepsRecord")value else null)}.toList()
        })}
        override fun close()=db.helper.close()
    }

    @Test fun historicalTotalsInZoneAAreNotRedatedOrCertifiedAsTheSameNamedDaysInZoneBAfterReopen()=runBlocking {
        Fixture().use {f->
            f.seed();val storedA=f.db.data.healthConnectDailyTotals(f.from,f.until,f.a);val calls=f.calls
            f.db.reopen()
            val a=f.result(f.a);val b=f.result(f.b)
            val zero=f.family(a,"StepsRecord");assertTrue(zero.hasData==true);assertTrue(zero.complete)
            assertEquals(f.until.minusDays(1).atStartOfDay(f.a).toInstant().toEpochMilli(),zero.latestAt)
            val unknown=f.family(b,"StepsRecord")
            assertNull(unknown.latestAt);assertNull(unknown.hasData);assertFalse(unknown.complete)
            assertTrue(unknown.reasonFr.orEmpty().contains(f.a.id));assertTrue(unknown.reasonFr.orEmpty().contains("fuseau actuel non vérifiés"))
            assertNull(requireNotNull(b.result).latestAt);assertNotEquals(SyncResultState.CURRENT,HealthSync.result(b).state)
            assertEquals(storedA,f.db.data.healthConnectDailyTotals(f.from,f.until,f.a));assertEquals(calls,f.calls)
        }
    }

    @Test fun aCompleteCacheInBResolvesTheScopeWithoutAddingTheZeroOrRewritingTheHistoricalCacheA()=runBlocking {
        Fixture().use {f->
            f.seed();val a=f.db.data.healthConnectDailyTotals(f.from,f.until,f.a);val calls=f.calls
            f.db.data.putHealthConnectDailyTotals(listOf(f.row("StepsRecord",f.from,f.b,100.0)))
            assertFalse(f.family(f.result(f.b),"StepsRecord").complete)
            f.writeB(100.0);f.db.reopen()
            val result=f.result(f.b);val steps=f.family(result,"StepsRecord")
            assertTrue(steps.complete);assertTrue(steps.hasData==true)
            assertEquals(f.until.minusDays(1).atStartOfDay(f.b).toInstant().toEpochMilli(),steps.latestAt)
            val b=f.db.data.healthConnectDailyTotals(f.from,f.until,f.b)
            assertTrue(b.filter {it.type=="StepsRecord"}.all {it.value==100.0})
            assertEquals(a,f.db.data.healthConnectDailyTotals(f.from,f.until,f.a));assertEquals(calls,f.calls)
        }
    }

    @Test fun verifiedNullRowsInBProveAbsenceAndNeverCreateAZeroOrMeasurementDate()=runBlocking {
        Fixture().use {f->
            f.seed();f.writeB(null)
            val steps=f.family(f.result(f.b),"StepsRecord")
            assertTrue(steps.complete);assertTrue(steps.hasData==false);assertNull(steps.latestAt)
            val read=HealthReading2027.dailyTotals(f.db.data,f.from,f.until.minusDays(1),f.b,{f.b})
            assertTrue(read.knownSource)
            assertTrue(HealthConnectDailyPresentation.labels(read.totals,f.from,f.b).all {it.second=="Non reçu"})
        }
    }

    @Test fun localHealthReadingKeepsKnownHistoryVisibleAsUnknownInBAndStillAllowsExplicitHistoryA()=runBlocking {
        Fixture().use {f->
            f.seed();val calls=f.calls
            val b=HealthReading2027.dailyTotals(f.db.data,f.from,f.until.minusDays(1),f.b,{f.b})
            assertTrue(b.knownSource);assertTrue(b.totals.isEmpty())
            assertTrue(HealthConnectDailyPresentation.labels(b.totals,f.from,f.b).all {it.second=="Non reçu"})
            val a=HealthReading2027.dailyTotals(f.db.data,f.from,f.until.minusDays(1),f.a,{f.b})
            assertEquals(4,a.totals.size);assertEquals(0.0,a.totals.single {it.type=="StepsRecord" && it.day==f.from.toString()}.value!!,0.0)
            assertEquals(calls,f.calls)
        }
    }

    @Test fun aLateCacheReadCannotReturnAfterTheDeviceZoneOrCanonicalLocalRevisionChanged()=runBlocking {
        Fixture().use {f->
            f.seed()
            var n=0
            val moved=runCatching {HealthReading2027.dailyTotals(f.db.data,f.from,f.until.minusDays(1),f.a,
                {if(n++==0)f.a else f.b})}.exceptionOrNull()
            assertEquals("HEALTH_DAILY_READ_RETIRED",moved?.message)
            n=0
            val replaced=runCatching {HealthReading2027.dailyTotals(f.db.data,f.from,f.until.minusDays(1),f.a,{
                if(n++>0)f.db.data.putHealthConnectDailyTotals(listOf(f.row("StepsRecord",f.from,f.a,42.0).copy(
                    readAt=f.now.plusSeconds(1).toString())))
                f.a
            })}.exceptionOrNull()
            assertEquals("HEALTH_DAILY_READ_RETIRED",replaced?.message)
        }
    }

    @Test fun recentAutomaticCacheNeedsNoManualTicketAndIsScopedToTheDeviceDay() {
        Fixture().use {f->
            val today=f.now.atZone(f.b).toLocalDate()
            f.db.data.putHealthConnectDailyTotals(listOf(f.row("StepsRecord",today,f.b,0.0),f.row("DistanceRecord",today,f.b,null)))
            assertNull(HealthConnectDurableImport.latestManual(f.db.data))
            val steps=f.family(f.result(f.b),"StepsRecord")
            assertTrue(steps.hasData==true)
            assertEquals(today.atStartOfDay(f.b).toInstant().toEpochMilli(),steps.latestAt)
            val a=f.family(f.result(f.a),"StepsRecord")
            assertNull(a.latestAt);assertTrue(a.hasData==false)
            assertEquals(0,f.calls)
        }
    }

    @Test fun theHostDropsTheOldZoneSlotImmediatelyAndRefreshesOnACacheWriteWithoutAUserRefresh() {
        Fixture().use {f->
            runBlocking {f.seed()}
            val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
            var clock by mutableStateOf(CivilClockReading(f.now.toEpochMilli(),f.a,f.now.atZone(f.a).toLocalDate()))
            var sportZone by mutableStateOf("Asia/Tokyo")
            val original=f.facts(f.a)
            compose.activity.setContent {
                val settings=Entry("SYNTHETIC-$sportZone","preferences","settings",1,1,"UTC",Codec.json.encodeToString(Settings(timeZoneId=sportZone)))
                val result=rememberHealthSyncResult(vm,Snapshot(listOf(settings),true),original,f.db.data,deviceClock=clock)
                Text("${result.zone.id}|${result.result?.latestAt}",Modifier.testTag("scope-date"))
            }
            val inA=f.until.minusDays(1).atStartOfDay(f.a).toInstant().toEpochMilli()
            compose.awaitOrDump("known total date in original zone") {compose.onAllNodesWithText("${f.a.id}|$inA").fetchSemanticsNodes().isNotEmpty()}
            // Hold the real cache monitor so the new-zone IO cannot finish before the
            // assertion. Clearing the old date must be synchronous, not a lucky fast read.
            val gate=ReflectionHelpers.getField<Any>(f.db.data,"gate")
            val held=CountDownLatch(1);val release=CountDownLatch(1);val executor=Executors.newSingleThreadExecutor()
            val pending=executor.submit {synchronized(gate) {held.countDown();check(release.await(10,TimeUnit.SECONDS))}}
            try {
                assertTrue(held.await(5,TimeUnit.SECONDS))
                compose.runOnIdle {clock=clock.copy(zone=f.b,day=f.now.atZone(f.b).toLocalDate(),refresh=clock.refresh+1)}
                compose.onNodeWithTag("scope-date").assertTextEquals("${f.b.id}|null")
            } finally {
                release.countDown();pending.get(5,TimeUnit.SECONDS);executor.shutdownNow()
            }
            compose.runOnIdle {f.writeB(100.0)}
            val inB=f.until.minusDays(1).atStartOfDay(f.b).toInstant().toEpochMilli()
            compose.awaitOrDump("cache write observed without changing the refresh token") {compose.onAllNodesWithText("${f.b.id}|$inB").fetchSemanticsNodes().isNotEmpty()}
            compose.runOnIdle {sportZone="Europe/London"}
            compose.awaitOrDump("sport zone cannot reinterpret Health day totals") {compose.onAllNodesWithText("${f.b.id}|$inB").fetchSemanticsNodes().isNotEmpty()}
        }
    }
}
