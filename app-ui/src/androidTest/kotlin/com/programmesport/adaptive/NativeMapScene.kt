package com.programmesport.adaptive

import android.os.SystemClock
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.FutureTask

/** Drive Compose's test frame clock while ActivityScenario waits for Android idleness.
 * SDK/JNI frames, locations and elapsed timings remain real; no renderer is substituted.
 * Only the disposable instrumentation fixture uses this adapter. */
internal class NativeMapScene(private val compose: ComposeTestRule) : AutoCloseable {
    private val worker=Executors.newSingleThreadExecutor()
    private val scenario:ActivityScenario<MainActivity> = try {
        invoke {ActivityScenario.launch(MainActivity::class.java)}
    } catch(error:Throwable) {worker.shutdownNow();throw error}

    private fun <T> invoke(observeWhileWaiting:(()->Unit)?=null,action:()->T):T {
        val task=FutureTask(action)
        worker.execute(task)
        val deadline=SystemClock.elapsedRealtime()+120_000
        try {
            while(!task.isDone) {
                if(SystemClock.elapsedRealtime()>=deadline)error("NATIVE_MAP_SCENE_DRIVER_TIMEOUT")
                if(observeWhileWaiting==null)compose.mainClock.advanceTimeByFrame() else observeWhileWaiting()
                Thread.sleep(16)
            }
            return try {task.get()} catch(error:ExecutionException) {throw (error.cause ?: error)}
        } finally {
            // Cancel this worker task when observation fails before the command returns.
            if(!task.isDone)task.cancel(true)
        }
    }
    fun onActivity(action:(MainActivity)->Unit) {invoke {scenario.onActivity {action(it)}}}
    fun moveToState(state:Lifecycle.State,observeWhileWaiting:(()->Unit)?=null) {
        invoke(observeWhileWaiting) {scenario.moveToState(state)}
    }
    override fun close() {
        try {invoke {scenario.close()}} finally {worker.shutdownNow()}
    }
}
