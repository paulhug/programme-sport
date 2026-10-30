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

    private fun <T> invoke(action:()->T):T {
        val task=FutureTask(action)
        worker.execute(task)
        val deadline=SystemClock.elapsedRealtime()+120_000
        while(!task.isDone) {
            if(SystemClock.elapsedRealtime()>=deadline) {task.cancel(true);error("NATIVE_MAP_SCENE_DRIVER_TIMEOUT")}
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(16)
        }
        return try {task.get()} catch(error:ExecutionException) {throw (error.cause ?: error)}
    }
    fun onActivity(action:(MainActivity)->Unit) {invoke {scenario.onActivity {action(it)}}}
    fun moveToState(state:Lifecycle.State) {invoke {scenario.moveToState(state)}}
    override fun close() {
        try {invoke {scenario.close()}} finally {worker.shutdownNow()}
    }
}
