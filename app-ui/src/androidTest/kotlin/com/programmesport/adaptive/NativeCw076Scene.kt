package com.programmesport.adaptive

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ActivityScenario
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.FutureTask

/** NativeMapScene's frame-clock driver, with the existing test-manifest activity instead of MainActivity. */
internal class NativeCw076Scene(private val compose: ComposeTestRule) : AutoCloseable {
    private val worker = Executors.newSingleThreadExecutor()
    private val scenario: ActivityScenario<ComponentActivity> = try {
        invoke { ActivityScenario.launch(ComponentActivity::class.java) }
    } catch (failure: Throwable) { worker.shutdownNow(); throw failure }

    private fun <T> invoke(action: () -> T): T {
        val task = FutureTask(action)
        worker.execute(task)
        val deadline = SystemClock.elapsedRealtime() + 30_000
        while (!task.isDone) {
            if (SystemClock.elapsedRealtime() >= deadline) {
                task.cancel(true)
                error("CW076_SCENE_DRIVER_TIMEOUT")
            }
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(16)
        }
        return try { task.get() } catch (failure: ExecutionException) { throw (failure.cause ?: failure) }
    }
    fun onActivity(action: (ComponentActivity) -> Unit) { invoke { scenario.onActivity { action(it) } } }
    override fun close() {
        try { invoke { scenario.close() } } finally {
            worker.shutdownNow()
            check(worker.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)) { "CW076_SCENE_WORKER_NOT_STOPPED" }
        }
    }
}
