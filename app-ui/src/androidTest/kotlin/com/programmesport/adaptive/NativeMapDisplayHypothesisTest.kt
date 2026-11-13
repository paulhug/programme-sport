package com.programmesport.adaptive

import android.app.KeyguardManager
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.maps.MapView

/** CI hypothesis only. Never run display controls on a D20 build or a physical device. */
@RunWith(AndroidJUnit4::class)
class NativeMapDisplayHypothesisTest {
    @Test fun sameSdkMapCallbackAcrossVirtualDisplaySleepAndWake() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val arguments=InstrumentationRegistry.getArguments()
        // These local guards precede even the read-only qemu property query.
        check(arguments.getString("nativeMapDisplayHypothesis")=="true" && arguments.getString("emulatorCiOnly")=="true")
        check(context.packageName=="com.programmesport.adaptive.debug") {"DEBUG_TARGET_ONLY"}
        check(context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE!=0) {"DEBUGGABLE_TARGET_ONLY"}
        check(java.io.File(context.noBackupFilesDir,"native-durability-disposable")
            .let {it.isFile && it.readText()=="fixture-only"}) {"DISPOSABLE_MARKER_REQUIRED"}
        val workers=Executors.newCachedThreadPool {task->Thread(task,"display-hypothesis-shell").apply {isDaemon=true}}
        fun command(value:String,timeoutMs:Long=4_000):String {
            val descriptor=AtomicReference<ParcelFileDescriptor?>()
            val task=workers.submit<String> {
                val fd=instrumentation.uiAutomation.executeShellCommand(value)
                descriptor.set(fd)
                ParcelFileDescriptor.AutoCloseInputStream(fd).use {input->
                    val buffer=ByteArray(512)
                    val count=input.read(buffer)
                    if(count>0)String(buffer,0,count,Charsets.UTF_8).trim() else ""
                }
            }
            return try {task.get(timeoutMs,TimeUnit.MILLISECONDS)} finally {
                descriptor.getAndSet(null)?.close()
                if(!task.isDone)task.cancel(true)
            }
        }
        val handler=Handler(Looper.getMainLooper())
        val host=AtomicReference<ComponentActivity?>()
        val ownedController=AtomicReference<NativeMapReadySmokeController?>()
        val screenTouched=AtomicBoolean(false)
        val restored=AtomicBoolean(false)
        val cleanupFailure=AtomicReference<String?>()
        var verdict="INCONCLUSIVE_NOT_STARTED"
        var result=JSONObject().put("hypothesisOnly",true).put("productAdmission",false)
        try {
            check(command("/system/bin/getprop ro.kernel.qemu")=="1" &&
                Build.HARDWARE in setOf("ranchu","goldfish")) {"VERIFIED_QEMU_AVD_ONLY"}
            val power=checkNotNull(context.getSystemService(PowerManager::class.java))
            val keyguard=checkNotNull(context.getSystemService(KeyguardManager::class.java))
            check(!keyguard.isDeviceSecure && !keyguard.isKeyguardSecure) {"NONSECURE_DISPOSABLE_AVD_ONLY"}
            check(power.isInteractive && !keyguard.isKeyguardLocked) {"INITIAL_DISPLAY_MUST_BE_AWAKE_AND_UNLOCKED"}
            // No SDK/view/controller initialization before the measured map setup.
            val scenario=ActivityScenario.launch(ComponentActivity::class.java)
            scenario.onActivity {activity->
                check(activity.packageName==context.packageName && activity.applicationInfo.uid==android.os.Process.myUid())
                check(!activity.isDestroyed && !activity.isFinishing && findMap(activity.window.decorView)==null && !GuardedMapResources.hasViews())
                host.set(activity)
            }
            val activity=checkNotNull(host.get())
            // The remote command itself is bounded by toybox; the reader has its own bound.
            screenTouched.set(true)
            command("/system/bin/toybox timeout 2 /system/bin/input keyevent KEYCODE_SLEEP")
            val sleepDeadline=SystemClock.elapsedRealtime()+3_000
            while(power.isInteractive && SystemClock.elapsedRealtime()<sleepDeadline)Thread.sleep(25)
            check(!power.isInteractive) {"VIRTUAL_DISPLAY_DID_NOT_SLEEP"}
            val receipt=NativeMapReadySmokeReceipt
            receipt.done=CountDownLatch(1);receipt.failure.set(null);receipt.callbackNanos=0
            receipt.stages.clear();receipt.controller=null;receipt.created=0;receipt.destroyed=0;receipt.mainPid=0
            receipt.lifecycle="NOT_CREATED";receipt.terminalJava="UNKNOWN_MAIN_NOT_RESPONDING"
            val offView=AtomicReference<MapView?>()
            val offState=AtomicReference("UNKNOWN_NO_OFF_MAIN_SNAPSHOT")
            val offInteractiveSeen=AtomicBoolean(false)
            val offStart=SystemClock.elapsedRealtimeNanos()
            receipt.startNanos=offStart;receipt.stage="DISPLAY_OFF_INITIALIZATION_POSTED"
            handler.post {
                try {
                    NativeMapReadySmokeController(activity).also {ownedController.set(it)}.initialize()
                    // The actual view must be found while the display is still off.
                    if(!power.isInteractive) {
                        offView.set(findMap(activity.window.decorView))
                        offState.set(snapshot(activity,receipt,power,keyguard))
                    }
                } catch(error:Throwable) {receipt.failure.compareAndSet(null,error);receipt.done.countDown()}
            }
            // OFF is an observation window, not a requirement that callbacks be suppressed.
            while(SystemClock.elapsedRealtimeNanos()-offStart<OFF_WINDOW_NS) {
                if(power.isInteractive)offInteractiveSeen.set(true)
                Thread.sleep(25)
            }
            val offEnd=SystemClock.elapsedRealtimeNanos()
            val callbackAtOffEnd=receipt.callbackNanos
            val offPowerConfirmed=!power.isInteractive && !offInteractiveSeen.get()
            val controller=receipt.controller
            val callbackBeforeWake=receipt.callbackNanos
            val wakeStart=SystemClock.elapsedRealtimeNanos()
            var wakeControlFailure:String?=null
            fun wakeCommand(value:String) {
                val remainingMs=TimeUnit.NANOSECONDS.toMillis(WAKE_WINDOW_NS-(SystemClock.elapsedRealtimeNanos()-wakeStart))
                if(remainingMs<=0)throw java.util.concurrent.TimeoutException("WAKE_WINDOW_EXHAUSTED")
                command(value,remainingMs.coerceAtMost(4_000))
            }
            try {
                wakeCommand("/system/bin/toybox timeout 2 /system/bin/input keyevent KEYCODE_WAKEUP")
                wakeCommand("/system/bin/toybox timeout 2 /system/bin/wm dismiss-keyguard")
            } catch(error:Exception) {wakeControlFailure=error.javaClass.simpleName}
            while(SystemClock.elapsedRealtimeNanos()-wakeStart<WAKE_WINDOW_NS &&
                (receipt.callbackNanos==0L || !power.isInteractive || keyguard.isKeyguardLocked) && receipt.failure.get()==null)Thread.sleep(25)
            val callbackAtWakeEnd=receipt.callbackNanos
            val awake=power.isInteractive && !keyguard.isKeyguardLocked
            val sameView=AtomicBoolean(false)
            val wakeState=AtomicReference("UNKNOWN_MAIN_NOT_RESPONDING")
            val inspected=CountDownLatch(1)
            // Post-window identity evidence only. Unknown never supports the mechanism.
            handler.post {
                try {
                    val current=findMap(activity.window.decorView)
                    sameView.set(current!=null && offView.get()!=null && current===offView.get() && receipt.controller===controller &&
                        receipt.created==1 && receipt.destroyed==0 && current.isAttachedToWindow)
                    wakeState.set(snapshot(activity,receipt,power,keyguard))
                } catch(error:Throwable) {wakeState.set("UNKNOWN_TERMINAL_"+error.javaClass.simpleName)}
                finally {inspected.countDown()}
            }
            inspected.await(250,TimeUnit.MILLISECONDS)
            verdict=when {
                !offPowerConfirmed->"INCONCLUSIVE_DISPLAY_NOT_HELD_OFF"
                callbackBeforeWake>0->"NOT_REPRODUCED_CALLBACK_WHILE_OFF"
                receipt.failure.get()!=null->"INCONCLUSIVE_SETUP_FAILURE"
                wakeControlFailure!=null->"INCONCLUSIVE_WAKE_CONTROL_FAILURE"
                offView.get()==null->"INCONCLUSIVE_NO_MAP_VIEW_OBSERVED_OFF"
                awake && sameView.get() && callbackAtWakeEnd>=wakeStart && callbackAtWakeEnd-wakeStart<WAKE_WINDOW_NS->"SUPPORTED_DISPLAY_MECHANISM_SAME_VIEW"
                else->"INCONCLUSIVE_NO_CONFIRMED_SAME_VIEW_CALLBACK_AFTER_WAKE"
            }
            result.put("offWindowNs",OFF_WINDOW_NS).put("wakeWindowNs",WAKE_WINDOW_NS)
                .put("offObservedElapsedNs",offEnd-offStart).put("offPowerConfirmed",offPowerConfirmed)
                .put("callbackAtOffEndNs",callbackAtOffEnd.takeIf {it>0}?.minus(offStart) ?: JSONObject.NULL)
                .put("callbackBeforeWake",callbackBeforeWake>0)
                .put("callbackAfterWakeNs",callbackAtWakeEnd.takeIf {it>=wakeStart}?.minus(wakeStart) ?: JSONObject.NULL)
                .put("offViewFound",offView.get()!=null).put("sameViewConfirmed",sameView.get())
                .put("wakeControlFailureClass",wakeControlFailure ?: JSONObject.NULL)
                .put("awakeAndUnlocked",awake).put("offJava",offState.get()).put("wakeJava",wakeState.get())
                .put("failureClass",receipt.failure.get()?.javaClass?.simpleName ?: JSONObject.NULL)
        } finally {
            // Even a timed-out sleep command may have changed the display. Restore on every admitted exit.
            if(screenTouched.get()) {
                try {
                    command("/system/bin/toybox timeout 2 /system/bin/input keyevent KEYCODE_WAKEUP")
                    command("/system/bin/toybox timeout 2 /system/bin/wm dismiss-keyguard")
                    val deadline=SystemClock.elapsedRealtime()+3_000
                    val power=context.getSystemService(PowerManager::class.java)
                    val keyguard=context.getSystemService(KeyguardManager::class.java)
                    while(SystemClock.elapsedRealtime()<deadline &&
                        (power?.isInteractive!=true || keyguard?.isKeyguardLocked!=false))Thread.sleep(25)
                    restored.set(power?.isInteractive==true && keyguard?.isKeyguardLocked==false)
                } catch(error:Throwable) {cleanupFailure.set(error.javaClass.simpleName)}
            }
            handler.post {try {ownedController.get()?.dispose()} finally {host.get()?.finish()}}
            workers.shutdownNow()
            println("MAP_DISPLAY_HYPOTHESIS "+result.put("classification",verdict)
                .put("screenControlAttempted",screenTouched.get()).put("displayRestored",restored.get())
                .put("cleanupFailureClass",cleanupFailure.get() ?: JSONObject.NULL))
            // Restoration is infrastructure hygiene, never a product/native readiness oracle.
            if(screenTouched.get())assertTrue("Disposable AVD display restoration failed",restored.get())
        }
    }
    private fun snapshot(host:ComponentActivity,receipt:NativeMapReadySmokeReceipt,power:PowerManager,keyguard:KeyguardManager)=
        JSONObject().put("interactive",power.isInteractive).put("keyguardLocked",keyguard.isKeyguardLocked)
            .put("lifecycle",host.lifecycle.currentState.name).put("resumed",host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
            .put("viewFound",findMap(host.window.decorView)!=null).put("created",receipt.created).put("destroyed",receipt.destroyed)
            .put("java",receipt.controller?.terminal() ?: "UNKNOWN_NO_CONTROLLER").toString()
    private fun findMap(view:View):MapView? {
        if(view is MapView)return view
        if(view is ViewGroup)for(index in 0 until view.childCount)findMap(view.getChildAt(index))?.let {return it}
        return null
    }
    companion object {private const val OFF_WINDOW_NS=5_000_000_000L;private const val WAKE_WINDOW_NS=5_000_000_000L}
}
