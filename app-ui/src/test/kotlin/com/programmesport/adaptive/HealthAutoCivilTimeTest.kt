package com.programmesport.adaptive

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.programmesport.*
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthAutoCivilTimeTest {
    @Test fun aTimezoneChangeRetiresTheSuspendedForegroundReadAndRestartsWithTheNewCivilWindow() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("health-auto-v1", Context.MODE_PRIVATE)
        check(prefs.edit().clear().commit())
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val beforeZone = TimeZone.getDefault()
        var checkpoint = HealthSyncCheckpoint("SYNTHETIC-start", HealthSyncState())
        var revision = 0
        val pending = object : HealthSyncStore {
            override suspend fun load() = checkpoint
            override suspend fun save(expectedRevision: String, state: HealthSyncState): HealthSyncCheckpoint {
                check(checkpoint.revision == expectedRevision)
                return HealthSyncCheckpoint("SYNTHETIC-${++revision}", state).also { checkpoint = it }
            }
            override suspend fun clear() = Unit
        }
        val first = CompletableDeferred<HealthWindow>()
        val second = CompletableDeferred<HealthWindow>()
        val reads = AtomicInteger()
        val gateway = object : HealthGateway {
            override suspend fun access() = HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.WEIGHT))
            override suspend fun changesToken(category: HealthCategory) = "SYNTHETIC-token"
            override suspend fun changes(category: HealthCategory, token: String, window: HealthWindow, knownSources: Set<String>) =
                HealthChangesPage(emptyList(), "SYNTHETIC-next", false)
            override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow): HealthReadResult {
                if (reads.incrementAndGet() == 1) { first.complete(window); awaitCancellation() }
                second.complete(window)
                return HealthReadResult(emptyList())
            }
            override suspend fun disconnect() = Unit
        }
        val controller = HealthAutoController(context, gateway, Repository(db), pending, Mutex())
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"))
            val initial = controller.preferences.load()
            check(controller.preferences.save(initial.generation, initial.copy(generation = "SYNTHETIC-enabled",
                config = HealthAutoConfig(true, false, setOf(HealthCategory.WEIGHT)), status = HealthAutoStatus.READY)))
            controller.onVisible()
            assertEquals("Europe/Paris", withTimeout(10_000) { first.await() }.zone)
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Honolulu"))
            context.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("Pacific/Honolulu", withTimeout(10_000) { second.await() }.zone)
            assertEquals(2, reads.get())
        } finally {
            controller.onHidden()
            controller.disable()
            TimeZone.setDefault(beforeZone)
            db.close()
            check(prefs.edit().clear().commit())
        }
    }
}
