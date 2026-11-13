package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HealthCivilZoneHostTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aDeviceZoneChangeRemountsCapturedReadsAndPreservesTheSelectedMetricAndCivilDate() {
        var deviceZone = ZoneId.of("Europe/Paris")
        var refresh by mutableLongStateOf(0)
        var mounts = 0
        val now = Instant.parse("2026-11-13T00:30:00Z").toEpochMilli()
        compose.setContent { MaterialTheme {
            // The configured sport zone is deliberately fixed: Health follows the device zone.
            val clock = CivilClockReading(now, ZoneId.of("UTC"), LocalDate.of(2026, 11, 13), refresh)
            HealthCivilZoneHost(clock, deviceZone = { deviceZone }) {
                val capturedZone = remember { mounts++; deviceZone.id }
                var selected by rememberSaveable { mutableStateOf("home") }
                var day by rememberSaveable { mutableStateOf("2026-11-12") }
                Column {
                    Text(capturedZone, Modifier.testTag("captured-health-zone"))
                    Text("$selected:$day", Modifier.testTag("health-navigation"))
                    TextButton({ selected = "synthetic-metric-id"; day = "2026-11-10" }, Modifier.testTag("select-health-date")) { Text("Select") }
                }
            }
        } }
        compose.onNodeWithTag("select-health-date").performClick()
        compose.runOnIdle { refresh++ }
        compose.onNodeWithTag("captured-health-zone").assertTextEquals("Europe/Paris")
        assertEquals(1, mounts)
        compose.runOnIdle { deviceZone = ZoneId.of("America/Los_Angeles"); refresh++ }
        compose.onNodeWithTag("captured-health-zone").assertTextEquals("America/Los_Angeles")
        compose.onNodeWithTag("health-navigation").assertTextEquals("synthetic-metric-id:2026-11-10")
        assertEquals(2, mounts)
    }
}
