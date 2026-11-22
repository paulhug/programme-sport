package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.programmesport.ScreenFailures
import com.programmesport.healtharchive.HealthDataFiles
import com.programmesport.healtharchive.HealthDataStore
import java.time.Instant
import kotlinx.coroutines.*

/** All Jour surfaces share the same invalidation boundary: archive publication, civil day and resume. */
@Composable internal fun rememberTodayHealthSignalRead(clock: CivilClockReading, retry: Int = 0,
    dataOverride: HealthDataStore? = null): Computed<List<TodayHealthSignal>> {
    val context = LocalContext.current
    var data by remember(dataOverride) { mutableStateOf(dataOverride) }
    var openingFailed by remember(dataOverride, retry) { mutableStateOf(false) }
    LaunchedEffect(dataOverride, retry, clock.resumed) {
        if (!clock.resumed || data != null) return@LaunchedEffect
        try { data = withContext(Dispatchers.IO) { HealthDataFiles.open(context) } }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Throwable) { if (ScreenFailures.fatal(failure)) throw failure; openingFailed = true }
    }
    val epoch = data?.presentationEpoch?.collectAsState()?.value ?: 0L
    val revision = data?.changes?.collectAsState()?.value ?: 0L
    var result by remember(data, epoch, revision, clock.day, clock.zone, clock.refresh, retry) {
        mutableStateOf(Computed<List<TodayHealthSignal>>())
    }
    LaunchedEffect(data, epoch, revision, clock.day, clock.zone, clock.refresh, retry, clock.resumed) {
        val store = data ?: return@LaunchedEffect
        if (!clock.resumed) return@LaunchedEffect
        result = Computed()
        try {
            val read = readTodayHealthSignals(store, Instant.ofEpochMilli(clock.now), clock.zone)
            ensureActive()
            if (store.presentationEpoch.value == epoch && store.changes.value == revision) result = Computed(value = read)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Throwable) {
            if (ScreenFailures.fatal(failure)) throw failure
            result = Computed(error = "La lecture des signaux doit être réessayée.")
        }
    }
    return if (openingFailed) Computed(error = "La lecture des signaux doit être réessayée.") else result
}
