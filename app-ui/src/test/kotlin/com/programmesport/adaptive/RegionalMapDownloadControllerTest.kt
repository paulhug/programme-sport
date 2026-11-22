package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.regional.*
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class RegionalMapDownloadControllerTest {
    @Test fun preparationNeverFetchesAndExplicitDownloadSelectsOnlyCompleteArchive() = fixture { root, regions, store ->
        val calls=AtomicInteger()
        val download=RegionalMapDownloadController(regions) { tile,limit ->
            calls.incrementAndGet()
            val bytes=payload(tile)
            assertTrue(bytes.size<=limit)
            RegionalVectorDownloader.FetchedTile(bytes,bytes.size)
        }
        download.prepare(2.350,48.850,2.351,48.851)
        val plan=requireNotNull(download.state.value.plan)
        assertTrue(plan.maximumNoticeFr.contains("50 Mo"))
        assertEquals(0,calls.get())
        assertTrue(store.readySlugs().isEmpty())
        download.startExplicit(plan,"SYNTHETIC zone")
        withTimeout(10_000) {download.state.first {!it.busy}}
        val state=download.state.value
        assertNull(state.error)
        val opened=requireNotNull(state.opened)
        assertTrue(state.enabled)
        assertEquals(opened.card.slug,state.selected)
        assertEquals(plan.tileCount,calls.get())
        assertEquals(RegionalMapStore.Presence.READY,store.presence(opened.card.slug))
        assertEquals("source-date-unknown",opened.card.dataDateKind)
        assertNull(state.plan)
        assertTrue(File(root,"cache/regional-download-staging").listFiles().orEmpty().isEmpty())
    }

    @Test fun cancellationStopsSuspendedTransportAndNeverPublishesPartialArchive() = fixture { root, regions, store ->
        val entered=CompletableDeferred<Unit>()
        val stopped=CompletableDeferred<Unit>()
        val download=RegionalMapDownloadController(regions) { _,_ ->
            entered.complete(Unit)
            try {awaitCancellation()} finally {stopped.complete(Unit)}
        }
        download.prepare(2.350,48.850,2.351,48.851)
        download.startExplicit(requireNotNull(download.state.value.plan),"SYNTHETIC cancelled")
        withTimeout(10_000) {entered.await()}
        assertTrue(download.state.value.busy)
        download.cancel()
        withTimeout(10_000) {stopped.await(); download.state.first {!it.busy}}
        assertFalse(download.state.value.publishing)
        assertTrue(store.readySlugs().isEmpty())
        assertNull(download.state.value.opened)
        assertTrue(File(root,"cache/regional-download-staging").listFiles().orEmpty().isEmpty())
    }

    @Test fun busyOwnerRejectsSecondStartAndPrivateTransportFailureStaysPrivate() = fixture { _, regions, store ->
        val entered=CompletableDeferred<Unit>()
        val release=CompletableDeferred<Unit>()
        val calls=AtomicInteger()
        val download=RegionalMapDownloadController(regions) { _,_ ->
            calls.incrementAndGet(); entered.complete(Unit); release.await()
            error("PRIVATE-token-123 https://private.invalid/device")
        }
        download.prepare(2.350,48.850,2.351,48.851)
        val firstPlan=requireNotNull(download.state.value.plan)
        download.startExplicit(firstPlan,"SYNTHETIC failure")
        withTimeout(10_000) {entered.await()}
        download.prepare(0.0,0.0,0.001,0.001)
        download.startExplicit(firstPlan,"SYNTHETIC overlap")
        regions.delete("synthetic-existing")
        assertSame(firstPlan,download.state.value.plan)
        release.complete(Unit)
        withTimeout(10_000) {download.state.first {!it.busy}}
        assertEquals(1,calls.get())
        assertFalse(download.state.value.error.orEmpty().contains("PRIVATE"))
        assertFalse(download.state.value.error.orEmpty().contains("private.invalid"))
        assertNotNull(download.state.value.error)
        assertTrue(store.readySlugs().isEmpty())
    }

    @Test fun aStaleReviewedPlanCannotStartItsReplacementBeforeTheFirstFetch() = fixture { _, regions, store ->
        val calls=AtomicInteger()
        val download=RegionalMapDownloadController(regions) { tile,_ ->
            calls.incrementAndGet()
            val bytes=payload(tile)
            RegionalVectorDownloader.FetchedTile(bytes,bytes.size)
        }
        download.prepare(2.350,48.850,2.351,48.851)
        val reviewed=requireNotNull(download.state.value.plan)
        download.prepare(2.360,48.860,2.361,48.861)
        val replacement=requireNotNull(download.state.value.plan)
        assertNotSame(reviewed,replacement)
        download.startExplicit(reviewed,"SYNTHETIC stale review")
        assertEquals(0,calls.get())
        assertFalse(download.state.value.busy)
        assertSame(replacement,download.state.value.plan)
        assertEquals("La zone a changé. Relis la proposition avant de télécharger.",download.state.value.error)
        assertTrue(store.readySlugs().isEmpty())
        assertNull(download.state.value.opened)
    }

    private fun payload(t:RegionalVectorDownloadPlan.Tile)=VectorTile.encode(t.z,t.x,t.y,
        listOf(VectorTile.Line("transportation","primary","SYNTHETIC",
            listOf(48.850 to 2.350,48.851 to 2.351))),emptyList())

    private fun fixture(test:suspend (File,RegionalMapController,RegionalMapStore)->Unit)=runBlocking {
        val root=Files.createTempDirectory("SYNTHETIC-download-controller-").toFile()
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val context=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getCacheDir()=File(root,"cache").apply {mkdirs()}
        }
        context.getSharedPreferences("regional-map-selection",Context.MODE_PRIVATE).edit().clear().commit()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val store=RegionalMapStore(File(root,"maps"))
        val regions=RegionalMapController(context,scope,store)
        try {
            withTimeout(10_000) {regions.state.first {it.revision>0}}
            test(root,regions,store)
        } finally {
            regions.stopAndJoin(); scope.cancel(); root.deleteRecursively()
        }
    }
}
