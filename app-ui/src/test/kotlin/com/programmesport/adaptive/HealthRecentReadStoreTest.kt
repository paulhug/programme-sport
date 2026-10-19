package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthRecentReadStoreTest {
    private val now=Instant.parse("2026-10-19T07:00:00Z")
    private fun request(from:String,until:String,automatic:Boolean=true,type:String="WeightRecord")=buildJsonObject {
        put("hcChoice",buildJsonObject { put("from",from);put("until",until);put("zone","Europe/Paris");put("automatic",automatic);put("types",buildJsonArray {add(type)}) })
        put("hcExpected",buildJsonObject {})
    }
    private fun task(mode:String="snapshot")=HealthImportTask("SYNTHETIC",buildJsonObject {put("channel","health_connect");put("type","WeightRecord");put("mode",mode);if(mode=="changes")put("token","SYNTHETIC")})
    private fun old(data:HealthDataStore,automatic:Boolean=true):HealthImportRun {
        val req=JsonObject(request("2026-08-01","2026-08-29",automatic)+mapOf("hcExpected" to buildJsonObject {put("WeightRecord",JsonNull)}))
        val r=data.begin(req,listOf(task(),task("changes").copy(id="changes")),now,HealthImportSource.HEALTH_CONNECT)
        data.pause(r.id,"HEALTH_CONNECT_SOURCE_ERROR");return data.run(r.id)!!
    }
    @Test fun recentReadBesideAnOldFailureKeepsBothRunsAndDoesNotWriteAChangeToken() {
        HealthFactDatabase().use { f ->
            val old=old(f.data)
            val next=f.data.begin(request("2026-10-17","2026-10-20"),listOf(task()),now,HealthImportSource.HEALTH_CONNECT,recentRefresh=true)
            assertEquals(2,f.data.pendingImports(HealthImportSource.HEALTH_CONNECT).size)
            val before=ArchiveCursor("SYNTHETIC",next.id,null)
            f.data.append(next.id,"SYNTHETIC",ArchiveBatch(before,before.copy(page=1,complete=true),emptyList(),requestContext=next.tasks.single().spec))
            f.data.confirm(next.id,true)
            val reopened=HealthDataStore(f.db)
            assertEquals(old,reopened.run(old.id))
            assertEquals(listOf(old.id),reopened.pendingImports(HealthImportSource.HEALTH_CONNECT).map {it.id})
            assertNull(reopened.healthConnectCheckpoint("WeightRecord"))
        }
    }
    @Test fun manualPendingStillBlocksAutomaticCollection() {
        HealthFactDatabase().use { f ->
            old(f.data,automatic=false)
            assertThrows(IllegalStateException::class.java) { f.data.begin(request("2026-10-17","2026-10-20"),listOf(task()),now,HealthImportSource.HEALTH_CONNECT,true) }
            assertEquals(1,f.data.pendingImports(HealthImportSource.HEALTH_CONNECT).size)
        }
    }
    @Test fun anotherSelectionAndAChangesTaskCannotUseTheRecentException() {
        HealthFactDatabase().use { f ->
            old(f.data)
            assertThrows(IllegalStateException::class.java) { f.data.begin(request("2026-10-17","2026-10-20",type="StepsRecord"),listOf(task()),now,HealthImportSource.HEALTH_CONNECT,true) }
            assertThrows(IllegalArgumentException::class.java) { f.data.begin(request("2026-10-17","2026-10-20"),listOf(task("changes")),now,HealthImportSource.HEALTH_CONNECT,true) }
            assertEquals(1,f.data.pendingImports(HealthImportSource.HEALTH_CONNECT).size)
        }
    }
    @Test fun aSecondPendingRecentReadIsRejectedWithoutDiscardingAnything() {
        HealthFactDatabase().use { f ->
            old(f.data)
            f.data.begin(request("2026-10-17","2026-10-20"),listOf(task()),now,HealthImportSource.HEALTH_CONNECT,true)
            assertThrows(IllegalStateException::class.java) { f.data.begin(request("2026-10-17","2026-10-20"),listOf(task()),now,HealthImportSource.HEALTH_CONNECT,true) }
            assertEquals(2,f.data.pendingImports(HealthImportSource.HEALTH_CONNECT).size)
        }
    }
    @Test fun snapshotOnlyHistoryDoesNotFreezeTheCurrentChangeFeed() {
        HealthFactDatabase().use { f ->
            val old=f.data.begin(request("2026-08-01","2026-08-29"),listOf(task()),now,HealthImportSource.HEALTH_CONNECT)
            f.data.pause(old.id)
            val next=f.data.begin(request("2026-10-17","2026-10-20"),listOf(task(),task("changes").copy(id="current-changes")),now,HealthImportSource.HEALTH_CONNECT,true)
            assertEquals(2,f.data.pendingImports(HealthImportSource.HEALTH_CONNECT).size)
            assertEquals(old.request,f.data.run(old.id)!!.request)
            assertTrue(next.tasks.any { it.spec["mode"]?.jsonPrimitive?.content == "changes" })
        }
    }
}
