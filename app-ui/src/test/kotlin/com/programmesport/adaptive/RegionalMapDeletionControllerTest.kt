package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.programmesport.regional.*
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class RegionalMapDeletionControllerTest {
    @Test fun deletingAnArchiveOwnsTheSlotBeforeDiskDispatchAndRejectsCompetingStarts() = fixture { context,regions,store,_ ->
        val slug=install(regions)
        val fetches=AtomicInteger()
        val download=RegionalMapDownloadController(regions) { _,_ ->
            fetches.incrementAndGet()
            error("A competing download must not start")
        }
        download.prepare(2.350,48.850,2.351,48.851)
        val reviewed=requireNotNull(regions.state.value.plan)
        synchronized(RegionalMapFiles.budgetGate) {
            // The actual deletion cannot enter its file operation until this block exits.
            regions.delete(slug)
            assertTrue(regions.state.value.busy)
            assertTrue(regions.state.value.publishing)
            regions.select("another-region")
            download.prepare(0.0,0.0,0.001,0.001)
            download.startExplicit(reviewed,"SYNTHETIC competing")
            regions.importDocument(Uri.parse("content://synthetic.invalid/never-opened"))
            regions.delete("another-region")
            regions.cancel()
            assertEquals(slug,regions.state.value.selected)
            assertSame(reviewed,regions.state.value.plan)
            assertTrue(regions.state.value.busy)
        }
        withTimeout(10_000) {regions.state.first {!it.busy}}
        assertEquals(0,fetches.get())
        assertRemoved(context,regions,store,slug)
    }

    @Test fun stoppingDuringDeletionWaitsForRemovalAndSelectionPublication() = fixture { context,regions,store,_ ->
        val slug=install(regions)
        lateinit var stopping:Deferred<Unit>
        coroutineScope {
            synchronized(RegionalMapFiles.budgetGate) {
                regions.delete(slug)
                stopping=async(start=CoroutineStart.UNDISPATCHED) {regions.stopAndJoin()}
                assertFalse(stopping.isCompleted)
            }
            withTimeout(10_000) {stopping.await()}
        }
        assertRemoved(context,regions,store,slug)
    }

    @Test fun aCancelledOwnerCannotDeleteOrLeaveBusyStuck() = fixture { _,regions,store,scope ->
        val slug=install(regions)
        scope.cancel()
        regions.delete(slug)
        regions.stopAndJoin()
        assertFalse(regions.state.value.busy)
        assertFalse(regions.state.value.publishing)
        assertEquals(slug,regions.state.value.selected)
        assertNotNull(regions.state.value.opened)
        assertEquals(RegionalMapStore.Presence.READY,store.presence(slug))
    }

    @Test fun aFailedPartialRemovalRevalidatesFilesBeforeKeepingAReadySelection() = fixture { context,regions,store,_ ->
        val slug=install(regions)
        val opened=requireNotNull(regions.state.value.opened)
        val obstruction=File(requireNotNull(opened.file.parentFile),"unexpected-nonempty-directory").apply {mkdir()}
        val marker=File(obstruction,"synthetic-only.txt").apply {writeText("SYNTHETIC")}
        // Reproduce an archive member already removed when a later filesystem
        // operation refuses deletion. The displayed snapshot is still the old READY.
        check(opened.file.delete())
        assertNotNull(regions.state.value.opened)
        regions.delete(slug)
        withTimeout(10_000) {regions.state.first {!it.busy}}
        val state=regions.state.value
        assertEquals("La région n’a pas pu être retirée.",state.error)
        assertFalse(state.busy)
        assertFalse(state.publishing)
        assertNull(state.opened)
        assertNull(state.selected)
        assertFalse(state.enabled)
        assertTrue(marker.isFile)
        assertNull(store.open(slug))
        val prefs=context.getSharedPreferences("regional-map-selection",Context.MODE_PRIVATE)
        assertNull(prefs.getString("selected",null))
        assertFalse(prefs.getBoolean("enabled",true))
    }

    @Test fun failedRevalidationCannotKeepADeletedArchiveInTheReadyList() {
        val failReads=AtomicBoolean(false)
        val failedReads=AtomicInteger()
        fixture(failRevalidation={
            if(failReads.get()) {failedReads.incrementAndGet();true} else false
        }) { context,regions,store,_ ->
            val slug=install(regions)
            val opened=requireNotNull(regions.state.value.opened)
            assertEquals(RegionalMapStore.Presence.READY,regions.state.value.regions.single {it.slug==slug}.presence)
            val obstruction=File(requireNotNull(opened.file.parentFile),"unexpected-nonempty-directory").apply {check(mkdir())}
            val marker=File(obstruction,"synthetic-only.txt").apply {writeText("SYNTHETIC")}
            check(opened.file.delete()) // Real partial removal; the displayed READY snapshot has not changed yet.
            failReads.set(true) // Only the following metadata reread fails; file deletion still runs normally.
            regions.delete(slug)
            withTimeout(10_000) {regions.state.first {!it.busy}}
            assertTrue("The actual load() must attempt and fail its summaries read",failedReads.get()>0)
            val state=regions.state.value
            assertEquals("La région n’a pas pu être retirée.",state.error)
            assertFalse(state.busy)
            assertFalse(state.publishing)
            assertNull(state.opened)
            assertNull(state.selected)
            assertFalse(state.enabled)
            assertTrue("Failed reread cannot retain unverified READY summaries",state.regions.none {it.presence==RegionalMapStore.Presence.READY})
            assertTrue(marker.isFile)
            assertNull(store.open(slug))
            val prefs=context.getSharedPreferences("regional-map-selection",Context.MODE_PRIVATE)
            assertNull(prefs.getString("selected",null))
            assertFalse(prefs.getBoolean("enabled",true))
        }
    }

    private fun assertRemoved(context:Context,regions:RegionalMapController,store:RegionalMapStore,slug:String) {
        val state=regions.state.value
        assertFalse(state.busy)
        assertFalse(state.publishing)
        assertNull(state.error)
        assertNull(state.selected)
        assertNull(state.opened)
        assertFalse(state.enabled)
        assertFalse(state.regions.any {it.slug==slug})
        assertEquals(RegionalMapStore.Presence.ABSENT,store.presence(slug))
        val prefs=context.getSharedPreferences("regional-map-selection",Context.MODE_PRIVATE)
        assertNull(prefs.getString("selected",null))
        assertFalse(prefs.getBoolean("enabled",true))
    }

    private suspend fun install(regions:RegionalMapController):String {
        val download=RegionalMapDownloadController(regions) { tile,_ ->
            val bytes=VectorTile.encode(tile.z,tile.x,tile.y,
                listOf(VectorTile.Line("transportation","primary","SYNTHETIC",
                    listOf(48.850 to 2.350,48.851 to 2.351))),emptyList())
            RegionalVectorDownloader.FetchedTile(bytes,bytes.size)
        }
        download.prepare(2.350,48.850,2.351,48.851)
        download.startExplicit(requireNotNull(download.state.value.plan),"SYNTHETIC deletion")
        withTimeout(10_000) {regions.state.first {!it.busy}}
        assertNull(regions.state.value.error)
        return requireNotNull(regions.state.value.opened).card.slug
    }

    private fun fixture(failRevalidation:()->Boolean={false},test:suspend (Context,RegionalMapController,RegionalMapStore,CoroutineScope)->Unit)=runBlocking {
        val root=Files.createTempDirectory("SYNTHETIC-delete-controller-").toFile()
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val context=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getCacheDir()=File(root,"cache").apply {mkdirs()}
        }
        context.getSharedPreferences("regional-map-selection",Context.MODE_PRIVATE).edit().clear().commit()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val maps=object:File(root,"maps") {
            override fun listFiles():Array<File>? {
                if(failRevalidation())throw IOException("SYNTHETIC_REVALIDATION_FAILURE")
                return super.listFiles()
            }
        }
        val store=RegionalMapStore(maps)
        val regions=RegionalMapController(context,scope,store)
        try {
            withTimeout(10_000) {regions.state.first {it.revision>0}}
            test(context,regions,store,scope)
        } finally {
            regions.stopAndJoin();scope.cancel();root.deleteRecursively()
        }
    }
}
