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

/** A real controller disable must not be followed by publication from its previous generation. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthAutoRefreshGenerationTest {
    @Test fun anOlderAccessRefreshCannotReplaceTheObservationMadeWhileDisablingAutomaticReads() = runBlocking {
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
        val denied = HealthAccess(HealthAvailability.AVAILABLE, emptySet())
        val gateway = object : HealthGateway {
            override suspend fun access(): HealthAccess {
                if (calls.incrementAndGet() == 1) {
                    val observed = HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.WEIGHT))
                    started.complete(Unit)
                    release.await()
                    return observed
                }
                return denied
            }
            override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow): HealthReadResult =
                error("A status refresh or disable must never read source records")
            override suspend fun disconnect() = error("Disabling automatic reads does not revoke OS permissions")
        }
        val controller = HealthAutoController(context, gateway, repo, pending, Mutex())
        var refresh: Deferred<Unit>? = null
        try {
            val initial = controller.preferences.load()
            check(controller.preferences.save(initial.generation, initial.copy(generation = "SYNTHETIC-enabled",
                config = HealthAutoConfig(true, false, setOf(HealthCategory.WEIGHT)), status = HealthAutoStatus.READY)))
            val before = pending.load()
            refresh = async(Dispatchers.Default) { controller.refresh() }
            withTimeout(10_000) { started.await() }
            controller.disable()
            val disabled = controller.preferences.load()
            assertFalse(disabled.config.enabled)
            assertEquals(HealthAutoStatus.DISABLED, disabled.status)
            assertEquals(denied, controller.access.value)
            assertEquals(2, calls.get())
            release.complete(Unit)
            withTimeout(10_000) { refresh.await() }
            assertEquals("An old generation cannot replace the access observation made by disable's refresh", denied, controller.access.value)
            assertEquals(disabled, controller.preferences.load())
            assertEquals(before, pending.load())
        } finally {
            release.complete(Unit)
            try { refresh?.cancelAndJoin(); controller.onHidden() }
            finally { try { db.close() } finally { check(prefs.edit().clear().commit()) } }
        }
    }
}
