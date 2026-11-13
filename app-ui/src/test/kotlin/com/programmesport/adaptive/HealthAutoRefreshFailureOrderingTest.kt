package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.programmesport.*
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual controller, preferences and encrypted checkpoint; a failed old source finishes after a healthy refresh. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthAutoRefreshFailureOrderingTest {
    @Test fun aLateFailedRefreshCannotAnnounceFailureAfterANewerHealthyObservation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("health-auto-v1", Context.MODE_PRIVATE)
        check(prefs.edit().clear().commit())
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db)
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val pending = EncryptedHealthSyncStore(repo, HealthSyncCipher { key })
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        val granted = HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.WEIGHT))
        var latest = granted
        var failure: Throwable? = null
        val gateway = object : HealthGateway {
            override suspend fun access(): HealthAccess {
                if (calls.incrementAndGet() == 1) {
                    started.complete(Unit)
                    release.await()
                    throw java.io.IOException("SYNTHETIC obsolete provider failure")
                }
                failure?.let { throw it }
                return latest
            }
            override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow): HealthReadResult =
                error("Access refresh must not read health records")
            override suspend fun disconnect() = error("No source disconnect or configuration change is requested")
        }
        val controller = HealthAutoController(context, gateway, repo, pending, Mutex())
        var older: Deferred<Unit>? = null
        try {
            val initial = controller.preferences.load()
            assertEquals("initial", initial.generation)
            val before = pending.load()
            older = async(Dispatchers.Default) { controller.refresh() }
            withTimeout(10_000) { started.await() }
            controller.refresh()
            assertEquals(2, calls.get())
            assertEquals(granted, controller.access.value)
            assertNull(controller.error.value)
            assertEquals(initial, controller.preferences.load())
            assertTrue(older.isActive)
            release.complete(Unit)
            withTimeout(10_000) { older.await() }
            assertEquals(granted, controller.access.value)
            assertNull("An obsolete provider failure must not replace the newer successful access observation with a failure notice", controller.error.value)
            assertEquals(initial, controller.preferences.load())
            assertEquals(before, pending.load())

            // A failure of the latest refresh still reports the established public error.
            failure = java.io.IOException("SYNTHETIC current provider failure")
            controller.refresh()
            assertEquals(3, calls.get())
            assertEquals("Synchronisation indisponible pour le moment. Les séances et la saisie manuelle restent accessibles.", controller.error.value)
            assertEquals(granted, controller.access.value)
            assertEquals(initial, controller.preferences.load())
            assertEquals(before, pending.load())
            // A successful refresh must not clear a message owned by another controller operation.
            failure = null
            controller.error.value = "SYNTHETIC current import failure"
            controller.refresh()
            assertEquals(4, calls.get())
            assertEquals("SYNTHETIC current import failure", controller.error.value)
        } finally {
            release.complete(Unit)
            try { older?.cancelAndJoin(); controller.onHidden() }
            finally { try { db.close() } finally { check(prefs.edit().clear().commit()) } }
        }
    }
}
