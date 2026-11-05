package com.programmesport.adaptive

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.GeoPoint
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.maps.MapView

/** Production Compose topology; only a map-ready smoke, never a D50 tile/pixel admission. */
@RunWith(AndroidJUnit4::class)
class NativeRouteMapReadySmokeTest {
    @Test fun productionComposeRouteMapReachesMapReadyWithinFiveSeconds() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val arguments=InstrumentationRegistry.getArguments()
        check(arguments.getString("nativeMapReadySmoke")=="true")
        val context=instrumentation.targetContext
        check(context.packageName.endsWith(".debug") || context.packageName==D20FixturePolicy.APP)
        if(context.packageName==D20FixturePolicy.APP)requireNativeD20Fixture()
        else check(java.io.File(context.noBackupFilesDir,"native-durability-disposable")
            .let {it.isFile && it.readText()=="fixture-only"})
        // ActivityScenario can wait for idleness only during preparation, before SDK/clock start.
        val host=AtomicReference<ComponentActivity>()
        val scenario=ActivityScenario.launch(ComponentActivity::class.java)
        scenario.onActivity {activity ->
            check(activity.packageName==context.packageName && activity.applicationInfo.uid==android.os.Process.myUid())
            check(!activity.isDestroyed && !activity.isFinishing)
            check(findMap(activity.window.decorView)==null) {"COMPOSE_SMOKE_EXISTING_MAP_REFUSED"}
            check(!GuardedMapResources.hasViews()) {"COMPOSE_SMOKE_EXISTING_OWNER_REFUSED"}
            host.set(activity)
        }
        val activity=checkNotNull(host.get())
        val handler=Handler(Looper.getMainLooper())
        val done=CountDownLatch(1)
        val failure=AtomicReference<Throwable?>()
        val viewRef=AtomicReference<MapView?>()
        val callbackNanos=java.util.concurrent.atomic.AtomicLong(0)
        val firstViewNanos=java.util.concurrent.atomic.AtomicLong(0)
        val stage=AtomicReference("PREPARED")
        val mainPid=java.util.concurrent.atomic.AtomicInteger(0)
        val createdBefore=NativeMapDiagnostics.created.get()
        val destroyedBefore=NativeMapDiagnostics.destroyed.get()
        val terminal=AtomicReference("UNKNOWN_MAIN_NOT_RESPONDING")
        val stopped=java.util.concurrent.atomic.AtomicBoolean(false)
        val ownerConfirmedAtTerminal=java.util.concurrent.atomic.AtomicBoolean(false)
        val start=SystemClock.elapsedRealtimeNanos()
        fun fail(error:Throwable) {failure.compareAndSet(null,error);done.countDown()}
        val discover=object:Runnable {
            override fun run() {
                if(stopped.get() || SystemClock.elapsedRealtimeNanos()-start>=5_000_000_000L)return
                try {
                    check(!activity.isDestroyed && !activity.isFinishing) {"COMPOSE_SMOKE_HOST_RETIRED"}
                    val view=findMap(activity.window.decorView)
                    if(view!=null) {
                        if(viewRef.compareAndSet(null,view)) {
                            firstViewNanos.set(SystemClock.elapsedRealtimeNanos())
                            stage.set("PRODUCTION_MAP_VIEW_FOUND")
                            view.getMapAsync {
                                try {
                                // Observe the actual composed view, not an isolated SDK substitute.
                                check(view===viewRef.get() && view===findMap(activity.window.decorView) && view.isAttachedToWindow && view.isShown &&
                                    activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {"COMPOSE_SMOKE_CALLBACK_OWNER_RETIRED"}
                                callbackNanos.compareAndSet(0,SystemClock.elapsedRealtimeNanos())
                                stage.set("MAP_READY_CALLBACK")
                                done.countDown()
                                } catch(error:Throwable) {fail(error)}
                            }
                        } else check(view===viewRef.get()) {"COMPOSE_SMOKE_MAP_REPLACED"}
                    }
                    if(done.count!=0L)handler.postDelayed(this,16)
                } catch(error:Throwable) {fail(error)}
            }
        }
        handler.post {
            try {
                mainPid.set(android.os.Process.myPid())
                check(!activity.isDestroyed && !activity.isFinishing) {"COMPOSE_SMOKE_HOST_RETIRED_BEFORE_CONTENT"}
                stage.set("PRODUCTION_COMPOSITION")
                // No nativeMapSupported/openView/MapView construction outside the real product.
                // No ComposeTestRule: use Android's real production frame/lifecycle scheduling.
                activity.setContent {MaterialTheme {
                    NativeRouteMap(GeoPoint(0.0,0.0),null,null,online=false,
                        modifier=Modifier.fillMaxSize(),bare=true,controls=androidx.compose.runtime.remember {OutdoorMapControls()},
                        initialLayer=MapLayer.OSM)
                }}
                handler.post(discover)
            } catch(error:Throwable) {fail(error)}
        }
        val completed=done.await(5,TimeUnit.SECONDS)
        stopped.set(true)
        val callbackAtDeadline=callbackNanos.get()
        val stageAtDeadline=stage.get()
        val failureAtDeadline=failure.get()
        val terminalDone=CountDownLatch(1)
        // Terminal diagnostics only; never replace listeners or manufacture a Surface.
        handler.post {
            try {
                val view=viewRef.get()
                val texture=view?.let(::findTexture)
                ownerConfirmedAtTerminal.set(view!=null && view===findMap(activity.window.decorView) &&
                    view.isAttachedToWindow && view.isShown && !activity.isDestroyed && !activity.isFinishing &&
                    activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && GuardedMapResources.hasViews() &&
                    NativeMapDiagnostics.created.get()-createdBefore==1 && NativeMapDiagnostics.destroyed.get()-destroyedBefore==0)
                terminal.set(JSONObject().put("attached",view?.isAttachedToWindow ?: JSONObject.NULL)
                    .put("shown",view?.isShown ?: JSONObject.NULL).put("width",view?.width ?: JSONObject.NULL)
                    .put("height",view?.height ?: JSONObject.NULL).put("hardware",view?.isHardwareAccelerated ?: JSONObject.NULL)
                    .put("texturePresent",texture!=null).put("textureAvailable",texture?.isAvailable ?: JSONObject.NULL)
                    .put("lifecycle",activity.lifecycle.currentState.name).put("ownerPresent",GuardedMapResources.hasViews())
                    .put("callbackViewStillOwned",ownerConfirmedAtTerminal.get())
                    .put("createdDelta",NativeMapDiagnostics.created.get()-createdBefore)
                    .put("destroyedDelta",NativeMapDiagnostics.destroyed.get()-destroyedBefore).toString())
            } catch(error:Throwable) {
                terminal.set("UNKNOWN_TERMINAL_"+error.javaClass.simpleName)
            } finally {terminalDone.countDown()}
        }
        // Metadata only: an unresponsive terminal probe is UNKNOWN, not a second timing oracle.
        terminalDone.await(250,TimeUnit.MILLISECONDS)
        val deliveredReceipt = JSONObject()
            .put("completedWithinWait",completed).put("stageAtDeadline",stageAtDeadline)
            .put("firstViewElapsedNs",firstViewNanos.get().takeIf {it>0}?.minus(start) ?: JSONObject.NULL)
            .put("callbackElapsedNs",callbackAtDeadline.takeIf {it>0}?.minus(start) ?: JSONObject.NULL)
            .put("failureClass",failureAtDeadline?.javaClass?.simpleName ?: JSONObject.NULL)
            .put("testPid",android.os.Process.myPid()).put("mainPid",mainPid.get())
            .put("javaTerminal",terminal.get()).put("productionCallbackSeparatelyObserved",false).toString()
        println("COMPOSE_MAP_READY_SMOKE "+deliveredReceipt)
        instrumentation.sendStatus(0, Bundle().apply { putString("nativeComposeMapReadySmokeReceipt",deliveredReceipt) })
        // Do not block a failed Main with ActivityScenario.close/idle barriers.
        // Removing the real composition invokes the production DisposableEffect cleanup.
        handler.post {try {activity.setContent {}} finally {activity.finish()}}
        assertTrue("COMPOSE_MAP_READY stage=$stageAtDeadline failure=${failureAtDeadline?.javaClass?.simpleName}",
            completed && failureAtDeadline==null && mainPid.get()==android.os.Process.myPid() &&
                callbackAtDeadline>0 && callbackAtDeadline-start<5_000_000_000L)
    }
    private fun findMap(view:View):MapView? {
        if(view is MapView)return view
        if(view is ViewGroup)for(i in 0 until view.childCount)findMap(view.getChildAt(i))?.let {return it}
        return null
    }
    private fun findTexture(view:View):TextureView? {
        if(view is TextureView)return view
        if(view is ViewGroup)for(i in 0 until view.childCount)findTexture(view.getChildAt(i))?.let {return it}
        return null
    }
}
