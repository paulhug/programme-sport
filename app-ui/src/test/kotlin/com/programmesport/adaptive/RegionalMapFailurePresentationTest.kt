package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.GeoPoint
import com.programmesport.OfflineMapLimits
import com.programmesport.regional.RegionalAtlas
import com.programmesport.regional.RegionalMapStore
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RegionalMapFailurePresentationTest {
    @get:Rule val compose=createComposeRule()

    @Test fun aPrivateProviderFailureKeepsTheSelectedArchiveAndAllowsExplicitReimport() = importAndRetry(false)

    @Test fun theRealSharedCapacityRefusalKeepsItsPublicActionAndAllowsExplicitReimport() = importAndRetry(true)

    private fun importAndRetry(capacityRefusal:Boolean) {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val root=Files.createTempDirectory("SYNTHETIC-regional-message-").toFile()
        check(root.parentFile.canonicalFile==File(System.getProperty("java.io.tmpdir")).canonicalFile)
        check(!Files.isSymbolicLink(root.toPath()))
        val context=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getNoBackupFilesDir()=File(root,"no-backup").apply {mkdirs()}
            override fun getCacheDir()=File(root,"cache").apply {mkdirs()}
        }
        var externalBytes=0L
        val store=RegionalMapStore(File(root,"regions"),OfflineMapLimits.PACKAGE_BYTES,OfflineMapLimits.TOTAL_BYTES,
            externalBytes={externalBytes})
        val card=RegionalAtlas.Card("synthetic-test-region","SYNTHETIC initiale",6.96,45.79,6.99,45.82,
            "ODbL","SYNTHETIC attribution","2026-10-01","SYNTHETIC fixture")
        val line=RegionalAtlas.Line("roads","residential","SYNTHETIC voie",
            listOf(GeoPoint(45.800,6.970),GeoPoint(45.801,6.972)))
        fun bytes(title:String)=RegionalAtlas.build(card.copy(titleFr=title),listOf(line),emptyList(),12..12)
        val original=store.publish(bytes(card.titleFr),card)
        val next=bytes("SYNTHETIC remplacee")
        val nextHash=RegionalMapStore.sha256(next)
        assertNotEquals(original.card.sha256,nextHash)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RegionalMapController(context,scope,store)
        val opens=AtomicInteger()
        val uri=Uri.parse("content://synthetic-regional/reimport")
        val privateDiagnostic="C:\\private\\SYNTHETIC-regional-provider\\private-marker.pmtiles?token=PRIVATE-CONTENT-"+ "x".repeat(260)
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            val attempt=opens.incrementAndGet()
            if(!capacityRefusal && attempt==1)throw IllegalStateException(privateDiagnostic)
            ByteArrayInputStream(next)
        }
        try {
            // A small root pumps Android Main; the public controller state is the subject.
            compose.setContent { Text("SYNTHETIC document import") }
            compose.awaitOrDump("inventaire regional initial") {controller.state.value.revision>0}
            compose.runOnIdle {controller.select(card.slug)}
            compose.awaitOrDump("archive selectionnee avant refus") {!controller.state.value.busy && controller.state.value.opened?.card?.sha256==original.card.sha256}
            if(capacityRefusal)externalBytes=OfflineMapLimits.TOTAL_BYTES
            compose.runOnIdle {controller.importDocument(uri)}
            compose.awaitOrDump("refus reel de l'import regional") {!controller.state.value.busy && controller.state.value.error!=null}
            assertEquals(1,opens.get())
            // Accents are kept exact below, without dependence on terminal encoding.
            val publicMessage=if(capacityRefusal)
                "Stockage cartographique plein. L\u2019ancienne archive est conserv\u00e9e ; retirez une zone avant de r\u00e9essayer."
            else "Archive refus\u00e9e ; l'ancienne archive reste disponible."
            assertEquals(publicMessage,controller.state.value.error)
            assertTrue(controller.state.value.error!!.length<=220)
            assertFalse(controller.state.value.error!!.contains("PRIVATE-CONTENT"))
            assertFalse(controller.state.value.error!!.contains("private-marker"))
            assertEquals(original.card.sha256,controller.state.value.opened?.card?.sha256)
            assertEquals(card.slug,controller.state.value.selected)
            assertEquals(RegionalMapStore.Presence.READY,store.presence(card.slug))
            assertFalse(controller.state.value.publishing)

            // The same explicit import entry point reads the document again; no automatic retry.
            externalBytes=0L
            compose.runOnIdle {controller.importDocument(uri)}
            compose.awaitOrDump("reimport regional explicite termine") {!controller.state.value.busy && controller.state.value.opened?.card?.sha256==nextHash}
            assertEquals(2,opens.get())
            assertNull(controller.state.value.error)
            assertEquals(card.slug,controller.state.value.selected)
            assertEquals(nextHash,store.open(card.slug)?.card?.sha256)
            assertEquals(RegionalMapStore.Presence.READY,store.presence(card.slug))
        } finally {
            runBlocking {controller.stopAndJoin();scope.coroutineContext[Job]?.cancelAndJoin()}
            root.deleteRecursively()
        }
    }
}
