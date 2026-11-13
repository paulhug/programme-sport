package com.programmesport.adaptive

import android.content.Context
import androidx.work.*
import com.google.common.util.concurrent.ListenableFuture
import com.programmesport.*
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private suspend fun <T> ListenableFuture<T>.healthAwait(): T =
    suspendCancellableCoroutine { continuation ->
        addListener(
            {
                try {
                    if (continuation.isActive) continuation.resume(get())
                } catch (e: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
            },
            { it.run() },
        )
        continuation.invokeOnCancellation { cancel(true) }
    }

/** Work input contains scheduling metadata only. Records/tokens stay in encrypted staging. */
class HealthAutoWork(private val context: Context, private val preferences: HealthAutoStore) {
    private val gate = Mutex()
    private val work
        get() = WorkManager.getInstance(context)

    suspend fun cancel() = gate.withLock {
        work.cancelAllWorkByTag(TAG).result.healthAwait()
        Unit
    }

    suspend fun reconcile(access: HealthAccess, now: Long, zone: String) = gate.withLock {
        val state = preferences.load()
        if (!allowed(state, access)) {
            work.cancelAllWorkByTag(TAG).result.healthAwait()
            return@withLock
        }
        for (slot in state.config.windows.indices) {
            val jobs = work.getWorkInfosByTag(slotTag(slot)).healthAwait()
            val active = jobs.filter { !it.state.isFinished }
            val wanted = "generation:${state.generation}:$zone"
            val opportunity="opportunity:${nextHealthWindow(state.config.windows[slot],now,zone)}"
            // Generation and zone alone cannot detect a clock rollback across an opportunity.
            // Keep the current running owner; queued opportunities must match the new clock.
            fun retained(info:WorkInfo)=wanted in info.tags &&
                (info.state==WorkInfo.State.RUNNING || opportunity in info.tags)
            active.filterNot(::retained).forEach {work.cancelWorkById(it.id).result.healthAwait()}
            if(active.none(::retained))enqueueWindow(state,slot,now,zone)
        }
    }

    suspend fun trigger(access: HealthAccess) = trigger(access,null)

    /** An old inspection cannot admit work under a newly selected source generation. */
    internal suspend fun trigger(access: HealthAccess,expectedGeneration:String?) = gate.withLock {
        val state = preferences.load()
        if (expectedGeneration!=null && state.generation!=expectedGeneration || !allowed(state, access)) return@withLock
        work
            .enqueueUniqueWork(
                "health-auto-trigger-${state.generation}",
                ExistingWorkPolicy.KEEP,
                request(state, -1, 0, ZoneId.systemDefault().id, 0),
            )
            .result
            .healthAwait()
    }

    /** Period identity is opaque; health choices and dates stay in the encrypted archive. */
    internal suspend fun archive(token: String, generation: String) = gate.withLock {
        require(token.matches(Regex("[a-f0-9]{64}")))
        val state=preferences.load()
        if(state.generation != generation || !state.config.enabled || !state.config.background)return@withLock
        work.enqueueUniqueWork("health-archive-$token", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<HealthAutoWorker>()
                .setInputData(workDataOf("generation" to generation,"archive" to token))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .addTag(TAG).addTag("health-archive").build()).result.healthAwait()
    }

    /** Enqueue the successor before reading. Replays use the same unique name after a crash. */
    suspend fun successor(generation: String, slot: Int, now: Long, zone: String) = gate.withLock {
        val state = preferences.load()
        if (
            state.generation != generation ||
                !state.config.enabled ||
                !state.config.background ||
                slot !in state.config.windows.indices
        )
            return@withLock
        enqueueWindow(state, slot, now, zone)
    }

    private suspend fun enqueueWindow(state: HealthAutoState, slot: Int, now: Long, zone: String) {
        val at = nextHealthWindow(state.config.windows[slot], now, zone)
        work
            .enqueueUniqueWork(
                "health-auto-${state.generation}-$slot-$at",
                ExistingWorkPolicy.KEEP,
                request(state, slot, at, zone, (at - now).coerceAtLeast(0)),
            )
            .result
            .healthAwait()
    }

    companion object {
        const val TAG = "health-auto"

        fun slotTag(slot: Int) = "health-auto-window-$slot"

        fun allowed(state: HealthAutoState, access: HealthAccess) =
            state.config.enabled &&
                state.config.background &&
                access.availability == HealthAvailability.AVAILABLE &&
                access.backgroundAvailable &&
                access.backgroundGranted &&
                access.granted.containsAll(state.config.categories)

        fun request(
            state: HealthAutoState,
            slot: Int,
            at: Long,
            zone: String,
            delay: Long,
        ): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<HealthAutoWorker>()
                .setInputData(
                    workDataOf("generation" to state.generation, "slot" to slot, "at" to at)
                )
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .addTag(TAG)
                .addTag(slotTag(slot))
                .addTag("generation:${state.generation}:$zone")
                .addTag("opportunity:$at")
                .build()
    }
}

class HealthAutoWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SportApplication
        val generation = inputData.getString("generation") ?: return Result.failure()
        val current = app.healthAuto.preferences.load()
        if (
            current.generation != generation ||
                !current.config.enabled ||
                !current.config.background
        )
            return Result.success()
        inputData.getString("archive")?.let { token ->
            if(!token.matches(Regex("[a-f0-9]{64}")))return Result.failure()
            return try {
                val done=app.healthAuto.archiveBackfill(generation).execute(token,generation)
                if(done)Result.success() else if(runAttemptCount<3)Result.retry() else Result.failure()
            } catch(c: kotlinx.coroutines.CancellationException) {throw c}
            catch(_: Exception) {if(runAttemptCount<3)Result.retry() else Result.failure()}
        }
        val slot = inputData.getInt("slot", -2)
        if (slot !in -1..1) return Result.failure()
        if(slot>=0 && "generation:$generation:${ZoneId.systemDefault().id}" !in tags)return Result.success()
        return try {
            // A delayed/retired slot never creates another day's work or reads data.
            val access = app.healthAuto.inspectAccess()
            if (slot >= 0 && HealthAutoWork.allowed(current, access)) {
                if (slot !in current.config.windows.indices) return Result.success()
                app.healthAuto.work.successor(
                    generation,
                    slot,
                    maxOf(System.currentTimeMillis(), inputData.getLong("at", 0)),
                    ZoneId.systemDefault().id,
                )
            }
            when (
                app.healthAuto.reader.run(
                    generation,
                    true,
                    System.currentTimeMillis(),
                    ZoneId.systemDefault().id,
                )
            ) {
                HealthAutoResult.RETRY,
                HealthAutoResult.BUSY ->
                    if (runAttemptCount < 3) Result.retry() else Result.success()
                else -> Result.success()
            }
        } catch (e: Exception) {
            if(e is HealthAutoCalendarChanged)return if(runAttemptCount<3)Result.retry() else Result.success()
            if (e is kotlinx.coroutines.CancellationException) throw e
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
