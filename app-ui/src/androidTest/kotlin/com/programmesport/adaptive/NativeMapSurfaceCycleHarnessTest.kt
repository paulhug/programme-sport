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
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.GeoPoint
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.AssumptionViolatedException
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.maps.MapView

/** Hypothesis #3359 only. No pixel/cache admission, no change to product rendering or lifecycle. */
@RunWith(AndroidJUnit4::class)
class NativeMapSurfaceCycleHarnessTest {
    @Test fun sameProductionViewCyclesBeforeReadyWithZeroDelay() = cycle(0L)
    @Test fun sameProductionViewCyclesBeforeReadyWithTwentyFiveMillisecondDelay() = cycle(25L)

    private fun cycle(delay:Long) {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val args=InstrumentationRegistry.getArguments()
        check(args.getString("nativeMapSurfaceCycle")=="true")
        // An argument is only an opt-in, NOT authentication of the prerequisite. See protocol.
        check(args.getString("surfaceCycleApi35Prerequisite")=="ROOT_AUTHENTICATED_FOUR_COMPOSE_PASSES")
        check(android.os.Build.VERSION.SDK_INT==35) {"SURFACE_CYCLE_REQUIRES_API35"}
        check(android.os.Build.HARDWARE in setOf("ranchu","goldfish") &&
            android.os.Build.SUPPORTED_ABIS.contains("x86_64")) {"SURFACE_CYCLE_REQUIRES_QEMU_X86_64"}
        val qemuProperty=ProcessBuilder("/system/bin/getprop","ro.kernel.qemu").start()
        try {
            check(qemuProperty.waitFor(1,TimeUnit.SECONDS)) {"SURFACE_CYCLE_QEMU_PROPERTY_TIMEOUT"}
            check(qemuProperty.exitValue()==0 && qemuProperty.inputStream.use {it.readNBytes(64).toString(Charsets.UTF_8).trim()}=="1") {"SURFACE_CYCLE_REQUIRES_QEMU_PROPERTY"}
        } finally {
            try {qemuProperty.inputStream.close()} finally {
                try {qemuProperty.errorStream.close()} finally {
                    try {qemuProperty.outputStream.close()} finally {qemuProperty.destroy()}
                }
            }
        }
        val context=instrumentation.targetContext
        check(context.packageName.endsWith(".debug") || context.packageName==D20FixturePolicy.APP)
        if(context.packageName==D20FixturePolicy.APP)requireNativeD20Fixture()
        else check(java.io.File(context.noBackupFilesDir,"native-durability-disposable")
            .let {it.isFile && it.readText()=="fixture-only"})
        val createdBefore=NativeMapDiagnostics.created.get()
        val destroyedBefore=NativeMapDiagnostics.destroyed.get()
        val holder=AtomicReference<ComponentActivity>()
        val scenario=ActivityScenario.launch(ComponentActivity::class.java)
        scenario.onActivity {
            check(it.packageName==context.packageName && it.applicationInfo.uid==android.os.Process.myUid())
            check(findMap(it.window.decorView)==null && !GuardedMapResources.hasViews())
            holder.set(it)
        }
        val activity=checkNotNull(holder.get())
        val handler=Handler(Looper.getMainLooper())
        val done=CountDownLatch(1)
        val stopped=AtomicBoolean(false)
        val viewRef=AtomicReference<MapView?>()
        val failure=AtomicReference<Throwable?>()
        val setup=AtomicReference<String?>(null)
        val events=java.util.Collections.synchronizedList(mutableListOf<JSONObject>())
        val harnessAt=java.util.concurrent.atomic.AtomicLong(0)
        val mainPid=java.util.concurrent.atomic.AtomicInteger(0)
        val cycles=java.util.concurrent.atomic.AtomicInteger(0)
        val firstCycleAt=java.util.concurrent.atomic.AtomicLong(0)
        val parentRef=AtomicReference<ViewGroup?>()
        val start=SystemClock.elapsedRealtimeNanos()
        fun record(stage:String,view:MapView) {
            val texture=findTexture(view)
            check(events.size<16) {"SURFACE_CYCLE_TRACE_LIMIT"}
            events.add(JSONObject().put("stage",stage).put("elapsedNs",SystemClock.elapsedRealtimeNanos()-start)
                .put("view",System.identityHashCode(view)).put("parent",view.parent?.let {System.identityHashCode(it)} ?: JSONObject.NULL)
                .put("attached",view.isAttachedToWindow).put("shown",view.isShown)
                .put("width",view.width).put("height",view.height).put("hardware",view.isHardwareAccelerated)
                .put("textureAvailable",texture?.isAvailable ?: JSONObject.NULL)
                .put("lifecycle",activity.lifecycle.currentState.name))
        }
        fun inconclusive(reason:String) {setup.compareAndSet(null,reason);done.countDown()}
        fun detachAndReattach(view:MapView,second:Boolean) {
            if(stopped.get())return
            if(harnessAt.get()!=0L) {inconclusive("READY_BEFORE_REQUIRED_CYCLE");return}
            val parent=view.parent as? ViewGroup ?: run {inconclusive("PARENT_ABSENT");return}
            if(second && (parent!==parentRef.get() || SystemClock.elapsedRealtimeNanos()-firstCycleAt.get()>50_000_000L)) {
                inconclusive("SECOND_CYCLE_OUTSIDE_0_TO_50_MS_OR_PARENT_CHANGED");return
            }
            if(!second) {parentRef.set(parent);firstCycleAt.set(SystemClock.elapsedRealtimeNanos())}
            val index=parent.indexOfChild(view)
            if(index<0 || !view.isAttachedToWindow) {inconclusive("VIEW_NOT_ATTACHED");return}
            record(if(second)"SECOND_BEFORE_DETACH" else "FIRST_BEFORE_DETACH",view)
            val params=view.layoutParams
            parent.removeView(view)
            record(if(second)"SECOND_DETACHED" else "FIRST_DETACHED",view)
            parent.addView(view,index,params)
            record(if(second)"SECOND_REATTACHED" else "FIRST_REATTACHED",view)
            cycles.incrementAndGet()
            if(second) {
                if(harnessAt.get()!=0L)inconclusive("READY_DURING_REQUIRED_CYCLE")
            } else handler.postDelayed({
                if(!stopped.get())try {detachAndReattach(view,true)}catch(error:Throwable){failure.compareAndSet(null,error);done.countDown()}
            },delay)
        }
        val discover=object:Runnable {
            override fun run() {
                if(stopped.get() || done.count==0L)return
                try {
                    val view=findMap(activity.window.decorView)
                    if(view==null || !view.isAttachedToWindow || view.width<=0 || view.height<=0) {handler.postDelayed(this,1);return}
                    if(!view.isHardwareAccelerated || findTexture(view)==null) {inconclusive("TEXTURE_HARDWARE_SETUP_ABSENT");return}
                    viewRef.set(view)
                    record("PRODUCTION_VIEW_FOUND",view)
                    record("HARNESS_GET_MAP_ASYNC_ENTER",view)
                    view.getMapAsync {
                        if(stopped.get() || SystemClock.elapsedRealtimeNanos()-start>=5_000_000_000L)return@getMapAsync
                        try {
                            check(view===viewRef.get() && view===findMap(activity.window.decorView) &&
                                (parentRef.get()==null || view.parent===parentRef.get()) &&
                                view.isAttachedToWindow && view.isShown && view.width>0 && view.height>0 &&
                                !activity.isDestroyed && !activity.isFinishing &&
                                activity.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                                "SURFACE_CYCLE_CALLBACK_OWNER_RETIRED"
                            }
                            record("HARNESS_MAP_READY_CALLBACK",view)
                            harnessAt.compareAndSet(0,SystemClock.elapsedRealtimeNanos())
                            if(cycles.get()!=2)inconclusive("HARNESS_READY_BEFORE_REQUIRED_CYCLES")
                            else done.countDown()
                        } catch(error:Throwable) {failure.compareAndSet(null,error);done.countDown()}
                    }
                    record("HARNESS_GET_MAP_ASYNC_RETURN",view)
                    if(done.count!=0L)detachAndReattach(view,false)
                } catch(error:Throwable){failure.set(error);done.countDown()}
            }
        }
        handler.post {
            if(stopped.get())return@post
            try {
                mainPid.set(android.os.Process.myPid())
                activity.setContent {MaterialTheme {
                    NativeRouteMap(GeoPoint(0.0,0.0),null,null,online=false,modifier=Modifier.fillMaxSize(),bare=true,
                        controls=androidx.compose.runtime.remember {OutdoorMapControls()},initialLayer=MapLayer.OSM)
                }}
                handler.post(discover)
            } catch(error:Throwable){failure.set(error);done.countDown()}
        }
        val completed=done.await(5,TimeUnit.SECONDS)
        stopped.set(true)
        val harness=harnessAt.get();val cycleCount=cycles.get()

        val valid=setup.get()==null && failure.get()==null && cycleCount==2 && mainPid.get()==android.os.Process.myPid() &&
            NativeMapDiagnostics.created.get()-createdBefore==1 && NativeMapDiagnostics.destroyed.get()-destroyedBefore==0
        val passed=valid && completed && harness>0 && harness-start in 0 until 5_000_000_000L
        val classification=when {setup.get()!=null->"INCONCLUSIVE";!valid->"INFRA";passed->"NON_REPRODUCTION";else->"CANDIDATE_RED_REQUIRES_REVIEW"}
        val json=JSONObject().put("qemuPropertyVerified",true).put("api",android.os.Build.VERSION.SDK_INT)
            .put("hardware",android.os.Build.HARDWARE).put("abi",org.json.JSONArray(android.os.Build.SUPPORTED_ABIS.toList()))
            .put("classification",classification).put("delayMs",delay).put("cycleCount",cycleCount)
            .put("setup",setup.get() ?: JSONObject.NULL).put("failureClass",failure.get()?.javaClass?.simpleName ?: JSONObject.NULL)
            .put("productionCallbackSeparatelyObserved",false).put("appCallbackObservation","UNKNOWN")
            .put("appCallbackElapsedNs",JSONObject.NULL)
            .put("harnessCallbackElapsedNs",harness.takeIf {it>0}?.minus(start) ?: JSONObject.NULL)
            .put("testPid",android.os.Process.myPid()).put("mainPid",mainPid.get())
            .put("events",JSONArray(synchronized(events){events.toList()}))
            .put("createdDelta",NativeMapDiagnostics.created.get()-createdBefore)
            .put("destroyedDelta",NativeMapDiagnostics.destroyed.get()-destroyedBefore).toString()
        println("MAP_SURFACE_CYCLE "+json)
        instrumentation.sendStatus(0,Bundle().apply {putString("nativeMapSurfaceCycleReceipt",json)})
        // Emit evidence before best-effort cleanup. Never wait for Main after a failed deadline.
        handler.post {try {activity.setContent {}}finally {activity.finish()}}
        if(classification=="INCONCLUSIVE")throw AssumptionViolatedException(setup.get())
        check(valid) {"SURFACE_CYCLE_INFRA"}
        assertTrue("SURFACE_CYCLE_$classification",passed)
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
