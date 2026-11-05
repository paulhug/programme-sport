package com.programmesport.adaptive

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Lifecycle
import org.json.JSONObject
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.maps.MapView

/** Callback smoke only: no tile, pixel, offline reuse or performance admission. */
internal object NativeMapReadySmokeReceipt {
    @Volatile var startNanos = 0L
    @Volatile var callbackNanos = 0L
    val stages = java.util.concurrent.CopyOnWriteArrayList<String>()
    @Volatile var stage = "NOT_STARTED"
        set(value) { field=value; stages.add("$value:${SystemClock.elapsedRealtimeNanos()-startNanos}:${Thread.currentThread().name}") }
    @Volatile var done = CountDownLatch(1)
    val failure = AtomicReference<Throwable?>()
    @Volatile var controller: NativeMapReadySmokeController? = null
    @Volatile var terminalJava = "UNKNOWN_MAIN_NOT_RESPONDING"
    @Volatile var mainPid = 0
    @Volatile var created = 0
    @Volatile var destroyed = 0
    @Volatile var lifecycle = "NOT_CREATED"
}

internal class NativeMapReadySmokeController(private val host: ComponentActivity) : DefaultLifecycleObserver {
    private var map: MapView? = null
    private var resources: GuardedMapResources.View? = null
    private val lifetime = NativeMapLifecycle()
    private var bound = false
    internal fun terminal(): String {
        fun texture(view: View): TextureView? {
            if (view is TextureView) return view
            if (view is ViewGroup) for (i in 0 until view.childCount) texture(view.getChildAt(i))?.let { return it }
            return null
        }
        val view = map
        val texture = view?.let(::texture)
        return JSONObject().put("attached",view?.isAttachedToWindow ?: JSONObject.NULL)
            .put("shown",view?.isShown ?: JSONObject.NULL).put("width",view?.width ?: JSONObject.NULL)
            .put("height",view?.height ?: JSONObject.NULL).put("hardware",view?.isHardwareAccelerated ?: JSONObject.NULL)
            .put("texturePresent",texture != null).put("textureAvailable",texture?.isAvailable ?: JSONObject.NULL)
            .put("surfaceTexturePresent",texture?.let { it.surfaceTexture != null } ?: JSONObject.NULL)
            .put("lifetimeAlive",lifetime.alive).toString()
    }
    fun initialize() {
        val receipt = NativeMapReadySmokeReceipt
        receipt.controller = this
        receipt.mainPid=android.os.Process.myPid()
        check(android.os.Process.myUid()==host.applicationInfo.uid) { "TARGET_HOST_UID_REQUIRED" }
        receipt.lifecycle = "CREATED"
        try {
            receipt.stage = "SDK_SCOPE_INITIALIZATION"
            // The real production initialization path must participate in this smoke.
            check(nativeMapSupported(InstrumentationRegistry.getInstrumentation().targetContext))
            receipt.stage="SDK_SCOPE_INITIALIZED"
            receipt.stage = "OPEN_VIEW"
            resources = GuardedMapResources.openView()
            receipt.stage="OPEN_VIEW_RETURNED"
            receipt.stage = "MAP_VIEW_CONSTRUCTION"
            val view = MapView(host, MapLibreMapOptions()
                .camera(CameraPosition.Builder().target(LatLng(0.0,0.0)).zoom(14.0).bearing(0.0).tilt(0.0).build())
                .textureMode(true).logoEnabled(false).attributionEnabled(false)
                .compassEnabled(true).zoomGesturesEnabled(true).scrollGesturesEnabled(true)
                .rotateGesturesEnabled(true).tiltGesturesEnabled(false)
                .setPrefetchesTiles(true).setPrefetchZoomDelta(1).actionJournalEnabled(false))
            map = view
            receipt.stage="MAP_VIEW_CONSTRUCTED"
            receipt.stage="ON_CREATE"
            view.onCreate(Bundle())
            receipt.stage="ON_CREATE_RETURNED"
            receipt.created++
            lifetime.bind(view::onStart,view::onResume,view::onPause,view::onStop,
                {view.onDestroy();receipt.destroyed++},view::onLowMemory)
            bound=true
            host.setContentView(view)
            receipt.stage = "GET_MAP_ASYNC"
            view.getMapAsync {
                receipt.callbackNanos = SystemClock.elapsedRealtimeNanos()
                receipt.stage = "CALLBACK"
                receipt.done.countDown()
            }
            if(receipt.callbackNanos==0L) receipt.stage="GET_MAP_ASYNC_REGISTERED"
            // LifecycleRegistry replays START/RESUME for the already resumed target host.
            host.lifecycle.addObserver(this)
        } catch (failure: Throwable) {
            receipt.failure.set(failure)
            receipt.done.countDown()
        }
    }
    override fun onStart(owner: LifecycleOwner) { NativeMapReadySmokeReceipt.lifecycle="STARTED"; if(bound) lifetime.event(Lifecycle.Event.ON_START) }
    override fun onResume(owner: LifecycleOwner) { NativeMapReadySmokeReceipt.lifecycle="RESUMED"; if(bound) lifetime.event(Lifecycle.Event.ON_RESUME) }
    override fun onPause(owner: LifecycleOwner) { if(bound) lifetime.event(Lifecycle.Event.ON_PAUSE); NativeMapReadySmokeReceipt.lifecycle="PAUSED" }
    override fun onStop(owner: LifecycleOwner) { if(bound) lifetime.event(Lifecycle.Event.ON_STOP); NativeMapReadySmokeReceipt.lifecycle="STOPPED" }
    override fun onDestroy(owner: LifecycleOwner) { dispose() }
    fun dispose() {
        try { resources?.close() }
        finally {
            try { host.lifecycle.removeObserver(this) }
            finally { lifetime.destroy(); NativeMapReadySmokeReceipt.lifecycle="DESTROYED" }
        }
    }
}

@RunWith(AndroidJUnit4::class)
class NativeMapReadySmokeTest {
    @Test fun productionSdkScopeReachesMapReadyWithinFiveSeconds() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        check(InstrumentationRegistry.getArguments().getString("nativeMapReadySmoke") == "true")
        check(instrumentation.targetContext.packageName.endsWith(".debug") || instrumentation.targetContext.packageName==D20FixturePolicy.APP)
        if(instrumentation.targetContext.packageName==D20FixturePolicy.APP) requireNativeD20Fixture()
        else check(java.io.File(instrumentation.targetContext.noBackupFilesDir,"native-durability-disposable").let { it.isFile && it.readText()=="fixture-only" })
        // Host acquisition may wait for idleness, but occurs strictly BEFORE SDK/clock start.
        val host = AtomicReference<ComponentActivity>()
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        scenario.onActivity { host.set(it) }
        checkNotNull(host.get())
        check(host.get().packageName == instrumentation.targetContext.packageName) { "TARGET_HOST_PACKAGE_REQUIRED" }
        val receipt = NativeMapReadySmokeReceipt
        receipt.done = CountDownLatch(1)
        receipt.failure.set(null)
        receipt.callbackNanos = 0L
        receipt.stages.clear()
        receipt.controller=null
        receipt.created=0;receipt.destroyed=0;receipt.mainPid=0
        receipt.terminalJava="UNKNOWN_MAIN_NOT_RESPONDING"
        receipt.startNanos = SystemClock.elapsedRealtimeNanos()
        receipt.stage = "INITIALIZATION_POSTED"
        // No runOnMainSync/ActivityScenario idle barrier before the measured callback.
        Handler(Looper.getMainLooper()).post {
            try {
                NativeMapReadySmokeController(host.get()).initialize()
            } catch (failure: Throwable) {
                receipt.failure.set(failure)
                receipt.done.countDown()
            }
        }
        val completed = receipt.done.await(5, TimeUnit.SECONDS)
        val stageAtDeadline=receipt.stage
        val callbackAtDeadline=receipt.callbackNanos
        val elapsed = callbackAtDeadline - receipt.startNanos
        // Terminal-only Java diagnostics: never replace TextureView listeners or create a Surface.
        val terminal = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {
            try { receipt.terminalJava=receipt.controller?.terminal() ?: "UNKNOWN_NO_ACTIVITY" }
            finally { terminal.countDown() }
        }
        terminal.await(250,TimeUnit.MILLISECONDS)
        val deliveredReceipt = JSONObject().put("completedWithinWait",completed).put("stageAtDeadline",stageAtDeadline).put("stageAtDiagnostic",receipt.stage).put("callbackElapsedNs",if(callbackAtDeadline>0) elapsed else JSONObject.NULL)
            .put("stages",org.json.JSONArray(receipt.stages.toList())).put("testPid",android.os.Process.myPid()).put("mainPid",receipt.mainPid).put("targetHostPackageMatches",host.get().packageName==instrumentation.targetContext.packageName).put("diagnosticThread",Thread.currentThread().name).put("created",receipt.created).put("destroyed",receipt.destroyed).put("lifecycle",receipt.lifecycle).put("javaTerminal",receipt.terminalJava).toString()
        println("MAP_READY_SMOKE "+deliveredReceipt)
        instrumentation.sendStatus(0, Bundle().apply { putString("nativeMapReadySmokeReceipt",deliveredReceipt) })
        // Never scenario.close(): it can wait forever for a deadlocked target Main.
        // Verdict/diagnostics above are published before this best-effort asynchronous cleanup.
        Handler(Looper.getMainLooper()).post {
            try { receipt.controller?.dispose() } finally { host.get().finish() }
        }
        assertTrue("MAP_READY stage=${receipt.stage} failure=${receipt.failure.get()?.javaClass?.simpleName}",
            completed && receipt.mainPid==android.os.Process.myPid() && receipt.failure.get() == null && callbackAtDeadline > 0L && elapsed < 5_000_000_000L)
    }
}
