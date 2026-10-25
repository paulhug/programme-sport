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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthBackfillV2PersistenceTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val nine = Instant.parse("2026-10-19T07:00:00Z")
    private val today = LocalDate.parse("2026-10-19")
    private val horizon = LocalDate.parse("2024-01-01")
    private val selection = "Europe/Paris|WeightRecord"
    private suspend fun HealthDataStore.slice(now: Instant, selected: String = selection, channel: BackfillChannel = BackfillChannel.HEALTH_CONNECT) =
        prepareBackfill(channel,horizon,zone,null,null,true,null,true,selected,now=now)
    private fun read(data: HealthDataStore, from: LocalDate = horizon, until: LocalDate = today.plusDays(1), automatic: Boolean = false,
        complete: Boolean = true, confirm: Boolean = true): HealthImportRun {
        val choice = buildJsonObject {
            put("from",from.toString());put("until",until.toString());put("zone",zone.id)
            put("types",buildJsonArray { add("WeightRecord") });put("automatic",automatic)
        }
        val request = buildJsonObject { put("hcChoice",choice);put("hcExpected",buildJsonObject {}) }
        val spec = buildJsonObject { put("channel","health_connect");put("type","WeightRecord");put("mode","snapshot")
            put("from",from.atStartOfDay(zone).toInstant().toString());put("until",until.atStartOfDay(zone).toInstant().toString()) }
        val run = data.begin(request,listOf(HealthImportTask("window",spec)),nine,HealthImportSource.HEALTH_CONNECT)
        val before = ArchiveCursor("SYNTHETIC",run.id,null)
        data.append(run.id,"window",ArchiveBatch(before,before.copy(page=1,complete=complete,token=if(complete)null else "SYNTHETIC-NEXT"),emptyList(),requestContext=spec))
        if(complete && confirm)data.confirm(run.id,true) else if(!complete)data.pause(run.id)
        return data.run(run.id)!!
    }
    @Test fun oneAutomaticPassDrainsYearsAndQuietRecentDoesNotBlockHistory() = runBlocking {
        HealthFactDatabase().use { f ->
            val pass=HealthBackfillPass()
            var windows=0
            for(phase in pass.phases(historyOnly=false,quiet=true)) {
                assertEquals(BackfillPhase.HISTORY,phase)
                val slice=f.data.prepareBackfill(BackfillChannel.HEALTH_CONNECT,horizon,zone,null,null,true,null,true,selection,phase,nine)
                val from=slice.from ?: break
                val until=requireNotNull(slice.untilExclusive)
                assertTrue(pass.accept(phase,from,until))
                val confirmed=read(f.data,from,until,automatic=true)
                assertTrue(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,confirmed,from,until,selection,zone,true))
                windows++
            }
            assertTrue("Several years must not stop after one historical window",windows>12)
            val reopened=HealthDataStore(f.db)
            val remaining=reopened.prepareBackfill(BackfillChannel.HEALTH_CONNECT,horizon,zone,null,null,true,null,false,selection,BackfillPhase.HISTORY,nine)
            assertNull(remaining.from)
            assertEquals(BackfillKind.DONE,remaining.plan.kind)
        }
    }
    @Test fun passStopsRepeatedWindowsAndExplicitOlderRemainsOneWindow() {
        val pass=HealthBackfillPass()
        assertEquals(listOf(BackfillPhase.HISTORY),pass.phases(historyOnly=true,quiet=false).toList())
        assertTrue(pass.accept(BackfillPhase.HISTORY,horizon,today))
        assertFalse(pass.accept(BackfillPhase.HISTORY,horizon,today))
    }
    @Test fun nineThenSixteenRefreshesButFourteenMinutesIsQuiet() = runBlocking {
        HealthFactDatabase().use { f ->
            f.data.slice(nine)
            val run=read(f.data,from=today.minusDays(2))
            assertTrue(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,run,today.minusDays(2),today.plusDays(1),selection,zone,true))
            val reopened=HealthDataStore(f.db)
            assertNull(reopened.slice(nine.plusSeconds(14*60)).from)
            assertEquals(today.minusDays(2),reopened.slice(nine.plusSeconds(16*60)).from)
            assertEquals(today.minusDays(2),reopened.slice(nine.plusSeconds(7*3600)).from)
            val c=HealthSync.decodeBackfill(reopened.setting("hc_auto_backfill"))
            assertEquals(nine,c.recentUntil)
            assertEquals(today,BackfillLedger.ranges(c).single().untilExclusive)
        }
    }
    @Test fun manualYearsSurviveReopenAndDoNotEnableAutomaticConsent() = runBlocking {
        HealthFactDatabase().use { f ->
            val run=read(f.data)
            assertTrue(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,run,horizon,today.plusDays(1),selection,zone,false))
            val reopened=HealthDataStore(f.db)
            val p=reopened.prepareBackfill(BackfillChannel.HEALTH_CONNECT,horizon,zone,null,null,true,null,false,selection,BackfillPhase.HISTORY,nine.plusSeconds(7*3600))
            assertEquals(BackfillKind.DONE,p.plan.kind)
            assertEquals(listOf(BackfillRange(horizon,today)),BackfillLedger.ranges(p.plan.cursor))
            assertNull(reopened.setting("hc_auto_choice"))
            assertTrue(reopened.slice(nine.plusSeconds(7*3600)).plan.missing.isEmpty())
        }
    }
    @Test fun incompleteOrUnconfirmedOrDifferentSelectionNeverConfirmsTheWholePeriod() = runBlocking {
        HealthFactDatabase().use { f ->
            val partial=read(f.data,complete=false)
            assertFalse(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,partial,horizon,today.plusDays(1),selection,zone,false))
            assertTrue(f.data.slice(nine).plan.cursor.coverage.isEmpty())
        }
        HealthFactDatabase().use { f ->
            val run=read(f.data)
            assertFalse(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,run,horizon,today.plusDays(1),"Europe/Paris|StepsRecord",zone,false))
            assertTrue(f.data.slice(nine).plan.cursor.coverage.isEmpty())
        }
    }
    @Test fun aFullyReadButUnconfirmedPreviewDoesNotBecomeCoverage() = runBlocking {
        HealthFactDatabase().use { f ->
            val run=read(f.data,confirm=false)
            assertEquals(HealthImportStatus.REVIEW,run.status)
            assertFalse(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,run,horizon,today.plusDays(1),selection,zone,false))
            assertTrue(BackfillLedger.ranges(f.data.slice(nine).plan.cursor).isEmpty())
        }
    }
    @Test fun aConfirmedPartialImportStillDoesNotClaimItsWholePeriod() = runBlocking {
        HealthFactDatabase().use { f ->
            val end=today.plusDays(1)
            val choice=buildJsonObject { put("from",horizon.toString());put("until",end.toString());put("zone",zone.id);put("types",buildJsonArray {add("WeightRecord")}) }
            fun spec(a:LocalDate,b:LocalDate)=buildJsonObject { put("channel","health_connect");put("type","WeightRecord");put("mode","snapshot")
                put("from",a.atStartOfDay(zone).toInstant().toString());put("until",b.atStartOfDay(zone).toInstant().toString()) }
            val first=spec(horizon,horizon.plusDays(28));val second=spec(horizon.plusDays(28),end)
            val run=f.data.begin(buildJsonObject {put("hcChoice",choice);put("hcExpected",buildJsonObject {})},
                listOf(HealthImportTask("read",first),HealthImportTask("failed",second)),nine,HealthImportSource.HEALTH_CONNECT)
            val before=ArchiveCursor("SYNTHETIC",run.id,null)
            f.data.append(run.id,"read",ArchiveBatch(before,before.copy(page=1,complete=true),emptyList(),requestContext=first))
            f.data.failTask(run.id,HealthTaskDiagnostic("failed",1,fault=HealthImportFault(HealthImportCode.HEALTH_PAGE_VALIDATION_ERROR,HealthImportStage.PAGE_VALIDATION)))
            assertTrue(f.data.run(run.id)!!.partial)
            f.data.confirm(run.id,true)
            val committed=f.data.run(run.id)!!
            assertEquals(HealthImportStatus.CONFIRMED,committed.status)
            assertFalse(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,committed,horizon,end,selection,zone,false))
            assertTrue(BackfillLedger.ranges(f.data.slice(nine).plan.cursor).isEmpty())
        }
    }
    @Test fun channelsAndReturningSelectionsRetainIndependentHistory() = runBlocking {
        HealthFactDatabase().use { f ->
            val run=read(f.data)
            f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,run,horizon,today.plusDays(1),selection,zone,false)
            assertTrue(f.data.slice(nine,channel=BackfillChannel.SAMSUNG_DIRECT).plan.cursor.coverage.isEmpty())
            assertTrue(f.data.slice(nine,selected="Europe/Paris|StepsRecord").plan.cursor.coverage.isEmpty())
            assertEquals(listOf(BackfillRange(horizon,today)),BackfillLedger.ranges(f.data.slice(nine).plan.cursor))
        }
    }
    @Test fun v1MigratesWithoutForgettingHistoryOrClaimingTodayBeyondNine() = runBlocking {
        HealthFactDatabase().use { f ->
            f.data.setting("hc_auto_backfill_selection",selection)
            f.data.setting("hc_auto_backfill","1|2024-01-01|1|2024-01-01|2026-10-20||||".removeSuffix("|"))
            assertTrue(BackfillLedger.ranges(f.data.slice(nine,selected="Europe/Paris|StepsRecord").plan.cursor).isEmpty())
            val p=f.data.prepareBackfill(BackfillChannel.HEALTH_CONNECT,horizon,zone,nine,null,true,null,false,selection,now=nine.plusSeconds(7*3600))
            assertEquals(listOf(BackfillRange(horizon,today)),BackfillLedger.ranges(p.plan.cursor))
            assertEquals(today.minusDays(2),p.from)
            assertTrue(f.data.setting("hc_auto_backfill")!!.startsWith("2|"))
        }
    }
    @Test fun coverageDoesNotGrantConsentAndChangedSelectionIsNotReused() = runBlocking {
        HealthFactDatabase().use { f ->
            val run=read(f.data)
            f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,run,horizon,today.plusDays(1),selection,zone,false)
            assertFalse(f.data.backfillConsentCurrent(BackfillChannel.HEALTH_CONNECT,run.request))
            val original=run.request.getValue("hcChoice") as JsonObject
            f.data.setting("hc_auto_choice",original.toString())
            assertTrue(f.data.backfillConsentCurrent(BackfillChannel.HEALTH_CONNECT,run.request))
            f.data.setting("hc_auto_choice",JsonObject(original+mapOf("types" to buildJsonArray {add("StepsRecord")})).toString())
            assertFalse(f.data.backfillConsentCurrent(BackfillChannel.HEALTH_CONNECT,run.request))
            assertFalse(f.data.backfillConsentCurrent(BackfillChannel.SAMSUNG_DIRECT,run.request))
            assertEquals(listOf(BackfillRange(horizon,today)),BackfillLedger.ranges(f.data.slice(nine).plan.cursor))
        }
    }
    @Test fun restoringSourcesDoesNotEraseTheLocalCursorOrEnableCollection() = runBlocking {
        HealthFactDatabase().use { source -> HealthFactDatabase().use { target ->
            val run=read(target.data)
            target.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,run,horizon,today.plusDays(1),selection,zone,false)
            val before=target.data.slice(nine).plan.cursor
            HealthFactFixture.put(source.data,listOf(HealthFactFixture.record()))
            val out=java.io.ByteArrayOutputStream()
            val pass="SYNTHETIC portable fixture".toCharArray()
            val context=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            val spool=java.io.File(context.noBackupFilesDir,"SYNTHETIC-${java.util.UUID.randomUUID()}.parts")
            try {
                HealthPortableStore.export(source.data,out,spool,pass)
                HealthPortableStore.restore(target.data,java.io.ByteArrayInputStream(out.toByteArray()),pass,false)
                assertEquals(before,target.data.slice(nine).plan.cursor)
                HealthPortableStore.restore(target.data,java.io.ByteArrayInputStream(out.toByteArray()),pass,true)
                assertEquals(before,HealthDataStore(target.db).slice(nine).plan.cursor)
                assertNull(target.data.setting("hc_auto_choice"))
            } finally { pass.fill('\u0000');spool.delete() }
        } }
    }
}
