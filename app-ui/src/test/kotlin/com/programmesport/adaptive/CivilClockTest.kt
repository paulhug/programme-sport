package com.programmesport.adaptive

import android.content.Intent
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Settings
import java.time.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class CivilClockTest {
    @get:Rule val compose = createComposeRule()
    private fun ms(value: String) = Instant.parse(value).toEpochMilli()

    @Test fun configuredZoneWinsAndNextTickFollowsTheActualCivilMidnight() {
        val settings = Settings(timeZoneId = "Europe/Paris")
        val reading = CivilClock.reading(settings, ms("2026-10-25T22:59:59Z"), ZoneId.of("UTC"))
        assertEquals(LocalDate.of(2026, 10, 25), reading.day)
        assertEquals(ms("2026-10-25T23:00:00Z"), CivilClock.nextTick(reading))
        val after = CivilClock.reading(settings, CivilClock.nextTick(reading))
        assertEquals(LocalDate.of(2026, 10, 26), after.day)
        assertEquals(ZoneId.of("Pacific/Honolulu"), CivilClock.reading(Settings(timeZoneId = "invalid"),
            reading.now, ZoneId.of("Pacific/Honolulu")).zone)
    }

    @Test fun resumeAndTimezoneBroadcastRefreshWithoutWaitingForTheMinuteTimer() {
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        owner.registry.currentState = Lifecycle.State.RESUMED
        var now = ms("2026-11-13T22:59:00Z")
        var deviceZone = ZoneId.of("Europe/Paris")
        var observed: CivilClockReading? = null
        var beforeBroadcast = 0L
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                val clock = rememberCivilClock(Settings(), { now }, { deviceZone })
                SideEffect { observed = clock }
            }
        }
        compose.runOnIdle {
            assertEquals(LocalDate.of(2026, 11, 13), observed!!.day)
            owner.registry.currentState = Lifecycle.State.STARTED
        }
        compose.runOnIdle {
            now = ms("2026-11-13T23:01:00Z")
            owner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.runOnIdle {
            assertEquals(LocalDate.of(2026, 11, 14), observed!!.day)
            beforeBroadcast = observed!!.refresh
            deviceZone = ZoneId.of("Pacific/Honolulu")
            ApplicationProvider.getApplicationContext<android.content.Context>()
                .sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        compose.waitUntil(10_000) { observed?.zone == ZoneId.of("Pacific/Honolulu") }
        compose.runOnIdle {
            assertEquals(LocalDate.of(2026, 11, 13), observed!!.day)
            assertTrue(observed!!.refresh > beforeBroadcast)
        }
    }
}
