package com.programmesport.adaptive

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.programmesport.TravelMode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import org.junit.Before
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

/** Synthetic public coordinates and disposable Room only; no permission or journal import. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class GpxImportOwnershipTest {
    // Compose v2 uses a virtual Main in its own fixture. Use this Android looper explicitly
    // so these provider tests do not inherit a scheduler from a preceding Compose case.
    @Before fun mainOwner() { Dispatchers.setMain(android.os.Handler(android.os.Looper.getMainLooper()).asCoroutineDispatcher()) }
    @After fun clearMainOwner() { Dispatchers.resetMain() }
    private class DelayedGpxProvider : ContentProvider() {
        val opened=CountDownLatch(1)
        val release=CountDownLatch(1)
        val finished=CountDownLatch(1)
        override fun onCreate()=true
        override fun getType(uri:Uri)="application/gpx+xml"
        override fun query(uri:Uri,projection:Array<out String>?,selection:String?,args:Array<out String>?,order:String?):Cursor?=null
        override fun insert(uri:Uri,values:ContentValues?):Uri?=null
        override fun delete(uri:Uri,selection:String?,args:Array<out String>?)=0
        override fun update(uri:Uri,values:ContentValues?,selection:String?,args:Array<out String>?)=0
        override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
            val pipe=ParcelFileDescriptor.createPipe()
            kotlin.concurrent.thread {
                try {
                    opened.countDown()
                    check(release.await(10,TimeUnit.SECONDS))
                    ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use {
                        it.write("""<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>Demonstration</name><trkseg><trkpt lat="45" lon="6"/><trkpt lat="45.001" lon="6.001"/></trkseg></trk></gpx>""".toByteArray())
                    }
                } finally { finished.countDown() }
            }
            return pipe[0]
        }
    }
    private fun settleUntil(diagnostic:()->String={ "Operation did not settle" }, condition:()->Boolean) {
        val deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10)
        while(!condition() && System.nanoTime()<deadline) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(diagnostic(),condition())
    }
    @Test fun invalidatedPlannerNeverReceivesTheLateFileOrSuccessMessage() {
        val provider=DelayedGpxProvider()
        provider.attachInfo(ApplicationProvider.getApplicationContext(),android.content.pm.ProviderInfo().apply { authority="synthetic-gpx" })
        ShadowContentResolver.registerProviderInternal("synthetic-gpx",provider)
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val owner=androidx.lifecycle.ViewModelStore().also {it.put("fixture",vm)}
        try {
            vm.importGpx(Uri.parse("content://synthetic-gpx/fixture"),TravelMode.WALK)
            settleUntil({ "Provider unopened: busy=${vm.busy.value}, message=${vm.message.value}" }) { provider.opened.count==0L }
            vm.routeController.invalidate()
            val previousMessage=vm.message.value
            provider.release.countDown()
            settleUntil { provider.finished.count==0L }
            // Wait for the legacy import to finish too, rather than asserting before publication.
            settleUntil { !vm.busy.value && !vm.routeController.state.value.loading }
            repeat(10) { shadowOf(android.os.Looper.getMainLooper()).idle();Thread.sleep(10) }
            assertTrue("Retired file republished a route",vm.routeController.state.value.routes.isEmpty())
            assertEquals("Retired file published a success message",previousMessage,vm.message.value)
        } finally { provider.release.countDown();owner.clear() }
    }
    @Test fun acceptedImportKeepsTheRequestedTravelAndWritesNoCanonicalActivity() {
        val provider=DelayedGpxProvider()
        provider.attachInfo(ApplicationProvider.getApplicationContext(),android.content.pm.ProviderInfo().apply { authority="synthetic-gpx" })
        ShadowContentResolver.registerProviderInternal("synthetic-gpx",provider)
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val owner=androidx.lifecycle.ViewModelStore().also {it.put("fixture",vm)}
        try {
            provider.release.countDown()
            vm.importGpx(Uri.parse("content://synthetic-gpx/fixture"),TravelMode.WALK)
            settleUntil { vm.routeController.state.value.routes.isNotEmpty() }
            assertEquals(TravelMode.WALK,vm.routeController.state.value.selected!!.travel)
            assertTrue(kotlinx.coroutines.runBlocking { vm.repo.current() }.none { it.kind in setOf("route","activity","session") })
        } finally { provider.release.countDown();owner.clear() }
    }
}
