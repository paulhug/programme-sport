package com.programmesport.adaptive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

internal data class CivilClockReading(val now: Long, val zone: ZoneId, val day: LocalDate,
    /** Changes on resume and clock/zone broadcasts, not on the ordinary minute tick. */
    val refresh: Long = 0L, val resumed: Boolean = true)

internal object CivilClock {
    fun reading(settings: Settings, now: Long, deviceZone: ZoneId = ZoneId.systemDefault(), refresh: Long = 0L): CivilClockReading {
        val zone = AmbitionPathFeedClock.presentationZone(settings, deviceZone)
        return CivilClockReading(now, zone, Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), refresh)
    }

    /** Wall-clock minute or the next civil midnight, including 23/25-hour days. */
    fun nextTick(reading: CivilClockReading): Long {
        val midnight = reading.day.plusDays(1).atStartOfDay(reading.zone).toInstant().toEpochMilli()
        val nextMinute = Math.floorDiv(reading.now, 60_000L) * 60_000L + 60_000L
        return minOf(midnight, nextMinute)
    }
}

/** Presentation-only clock. No alarms, background work, journal writes or saved instance state. */
@Composable internal fun rememberCivilClock(settings: Settings, now: () -> Long = System::currentTimeMillis,
    deviceZone: () -> ZoneId = ZoneId::systemDefault): CivilClockReading {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val resumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val currentSettings by rememberUpdatedState(settings)
    val currentNow by rememberUpdatedState(now)
    val currentDeviceZone by rememberUpdatedState(deviceZone)
    var reading by remember(settings.timeZoneId) { mutableStateOf(CivilClock.reading(settings, now(), deviceZone())) }
    fun refresh(event: Boolean) {
        reading = CivilClock.reading(currentSettings, currentNow(), currentDeviceZone(),
            refresh = reading.refresh + if (event) 1L else 0L)
    }
    DisposableEffect(context, lifecycle, settings.timeZoneId) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh(true) }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { refresh(true) }
        }
        lifecycle.addObserver(observer)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { lifecycle.removeObserver(observer); context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(resumed, reading.now, reading.zone) {
        if (resumed) {
            delay((CivilClock.nextTick(reading) - currentNow()).coerceIn(1L, 60_000L))
            refresh(false)
        }
    }
    return reading.copy(resumed = resumed)
}
