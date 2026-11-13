package com.programmesport.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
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
    key(deviceZoneId) {
        navigation.SaveableStateProvider("health-navigation") { content() }
    }
}
