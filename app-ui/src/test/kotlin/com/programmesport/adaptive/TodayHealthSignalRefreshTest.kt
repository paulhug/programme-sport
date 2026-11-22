package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import java.time.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class TodayHealthSignalRefreshTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aMountedJourReadReceivesNewlyImportedSignalsAndDropsConfirmedClearedFacts() {
        HealthFactDatabase().use { database ->
            val now = Instant.parse("2026-10-09T12:00:00Z")
            val zone = ZoneId.of("UTC")
            val clock = CivilClockReading(now.toEpochMilli(), zone, now.atZone(zone).toLocalDate())
            fun steps(id: String, minutesAgo: Long, count: Int) = HealthFactFixture.record(id = id,
                a = now.minusSeconds(minutesAgo * 60), b = now.minusSeconds((minutesAgo - 1) * 60), v = count)
            HealthFactFixture.put(database.data, listOf(steps("SYNTHETIC-first", 60, 111)))
            var observed: Computed<List<TodayHealthSignal>> = Computed()
            compose.setContent {
                val read = rememberTodayHealthSignalRead(clock, dataOverride = database.data)
                SideEffect { observed = read }
            }
            compose.waitUntil(15_000) { observed.value?.any { "111" in it.value } == true }
            compose.runOnIdle { HealthFactFixture.put(database.data, listOf(steps("SYNTHETIC-new", 30, 222))) }
            compose.waitUntil(15_000) { observed.value?.any { "222" in it.value } == true }
            compose.runOnIdle { database.data.clear(userConfirmed = true) }
            compose.waitUntil(15_000) { observed.value?.isEmpty() == true }
            compose.runOnIdle { assertNull(observed.error) }
        }
    }
}
