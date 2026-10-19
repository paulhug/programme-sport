package com.programmesport.adaptive

import com.programmesport.experience.health.*
import com.programmesport.healtharchive.HealthDataStore
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Synthetic SQLite host evidence; not SQLCipher or provider/Galaxy evidence. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class HealthBackfillHostTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val horizon = LocalDate.now(zone).minusDays(90)
    private suspend fun HealthDataStore.slice(channel: BackfillChannel = BackfillChannel.SAMSUNG_DIRECT,
        launch: Boolean = true, selection: String = "Europe/Paris|weight", phase: BackfillPhase = BackfillPhase.RECENT) = prepareBackfill(
        channel, horizon, zone, null, horizon, true, null, launch, selection, phase)

    @Test fun reopeningRetriesThePendingWindowAndOnlyAnExactConfirmationAdvances() = runBlocking {
        HealthFactDatabase().use { fixture ->
            val initial = fixture.data.slice(launch = false)
            assertNull(HealthSync.decodeBackfill(fixture.data.setting("auto_backfill")).pendingFrom)
            val started = fixture.data.slice()
            val reopened = HealthDataStore(fixture.db)
            assertNull(reopened.slice().from) // même tentative, moins de quinze minutes
            assertEquals(started.from, reopened.slice(launch = false).from)
            reopened.confirmBackfill(BackfillChannel.SAMSUNG_DIRECT, started.from!!.minusDays(1), started.untilExclusive!!, "Europe/Paris|weight")
            assertNull(HealthSync.decodeBackfill(reopened.setting("auto_backfill")).confirmedFrom)
            reopened.confirmBackfill(BackfillChannel.SAMSUNG_DIRECT, started.from, started.untilExclusive, "Europe/Paris|weight")
            val next = reopened.slice(launch = false, phase = BackfillPhase.HISTORY)
            assertEquals(BackfillKind.OLDER, next.plan.kind)
            assertEquals(initial.from, next.untilExclusive)
            assertEquals(started.from, next.plan.treatedFrom)
        }
    }

    @Test fun changingFamiliesNeverClaimsTheyWereReadWithThePreviousSelection() = runBlocking {
        HealthFactDatabase().use { fixture ->
            val started = fixture.data.slice()
            fixture.data.confirmBackfill(BackfillChannel.SAMSUNG_DIRECT, started.from!!, started.untilExclusive!!, "Europe/Paris|weight")
            assertNotNull(fixture.data.slice(launch = false).plan.treatedFrom)
            val changed = fixture.data.slice(launch = false, selection = "Europe/Paris|sleep,weight")
            assertNull(changed.plan.treatedFrom)
            assertEquals(BackfillKind.FRESHNESS, changed.plan.kind)
        }
    }

    @Test fun channelsKeepIndependentProgressAndAnEmptyConfirmedWindowCreatesNoFacts() = runBlocking {
        HealthFactDatabase().use { fixture ->
            val samsung = fixture.data.slice()
            fixture.data.confirmBackfill(BackfillChannel.SAMSUNG_DIRECT, samsung.from!!, samsung.untilExclusive!!, "Europe/Paris|weight")
            val hc = fixture.data.slice(BackfillChannel.HEALTH_CONNECT, launch = false)
            assertNull(hc.plan.treatedFrom)
            assertNotNull(fixture.data.slice(launch = false).plan.treatedFrom)
            assertTrue(fixture.data.runs().isEmpty())
        }
    }
}
