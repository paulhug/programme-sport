package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import java.time.ZoneId

/**
 * Health's pinned implementation captures the device zone on mount. Remount its transient reads
 * after an actual device-zone change while preserving its own navigation IDs, periods and dates.
 */
@Composable
internal fun HealthCivilZoneHost(
    clock: CivilClockReading,
    deviceZone: () -> ZoneId = ZoneId::systemDefault,
    content: @Composable () -> Unit,
) {
    val deviceZoneId = remember(clock.refresh, clock.resumed) { deviceZone().id }
    val navigation = rememberSaveableStateHolder()
    // Unmount the old zone first so its navigation is saved, then remount on the next frame:
    // a same-frame remount would read the saved state before the old content saved it.
    var mountedZone by remember { mutableStateOf(deviceZoneId) }
    // No group key here: a varying key would change the saved-state identity of every inner field.
    if (mountedZone != deviceZoneId) SideEffect { mountedZone = deviceZoneId }
    else navigation.SaveableStateProvider("health-navigation") { content() }
}
