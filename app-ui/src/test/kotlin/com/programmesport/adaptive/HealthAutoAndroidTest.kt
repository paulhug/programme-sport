package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.programmesport.*
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35, 36], application = TestSportApplication::class)
class HealthAutoAndroidTest {
    @Test fun aForegroundReturnWaitsForCancelledProviderCleanupEvenWhenBackgroundSyncIsDisabled() = runBlocking {
        resetPreferences()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val db=androidx.room.Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        var checkpoint=HealthSyncCheckpoint("start",HealthSyncState());var revision=0
        val pending=object:HealthSyncStore {
            override suspend fun load()=checkpoint
            override suspend fun save(expectedRevision:String,state:HealthSyncState):HealthSyncCheckpoint {
                check(expectedRevision==checkpoint.revision)
                return HealthSyncCheckpoint("revision-${++revision}",state).also {checkpoint=it}
            }
            override suspend fun clear()=Unit
        }
        val entered=CompletableDeferred<Unit>();val cleanup=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val reads=java.util.concurrent.atomic.AtomicInteger()
        val gateway=object:HealthGateway {
            override suspend fun access()=this@HealthAutoAndroidTest.access()
            override suspend fun changesToken(category:HealthCategory)="SYNTHETIC-token"
            override suspend fun changes(category:HealthCategory,token:String,window:HealthWindow,knownSources:Set<String>)=
                HealthChangesPage(emptyList(),"SYNTHETIC-next",false)
            override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow):HealthReadResult {
                if(reads.incrementAndGet()==1) {
                    entered.complete(Unit)
                    try {awaitCancellation()} finally {withContext(NonCancellable) {cleanup.complete(Unit);release.await()}}
                }
                return HealthReadResult(emptyList())
            }
            override suspend fun disconnect()=Unit
        }
        val controller=HealthAutoController(context,gateway,Repository(db),pending,kotlinx.coroutines.sync.Mutex())
        controller.preferences.save("initial",enabled().copy(config=HealthAutoConfig(true,false,setOf(HealthCategory.WEIGHT))))
        try {
            controller.onVisible()
            withTimeout(10_000) {entered.await()}
            controller.onHidden()
            withTimeout(10_000) {cleanup.await()}
            controller.onVisible();controller.readNow()
            // Give the queued foreground attempt a chance to encounter the still-owned gate.
            delay(200)
            assertEquals(1,reads.get())
            controller.onHidden();controller.onVisible();controller.readNow()
            delay(200)
            assertEquals(1,reads.get())
            release.complete(Unit)
            withTimeout(10_000) {controller.reader.completed.first {it>=2}}
            assertEquals(2,reads.get())
            assertEquals(HealthAutoStatus.NO_CHANGES,controller.preferences.load().status)
            assertNull(controller.error.value)
        } finally {release.complete(Unit);controller.onHidden();controller.disable();db.close();resetPreferences()}
    }

    @Test
    fun statusRefreshWaitsForAConsistentCheckpointWithoutReplacingAnOngoingRead() = runBlocking {
        resetPreferences()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        val db =
            androidx.room.Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db)
        val gate = kotlinx.coroutines.sync.Mutex(locked = true)
        var loads = 0
        val pending =
            object : HealthSyncStore {
                override suspend fun load(): HealthSyncCheckpoint {
                    loads++
                    return HealthSyncCheckpoint("empty", HealthSyncState())
                }

                override suspend fun save(
                    expectedRevision: String,
                    state: HealthSyncState,
                ): HealthSyncCheckpoint = error("No checkpoint write expected")

                override suspend fun clear() = error("No clear expected")
            }
        val gateway =
            object : HealthGateway {
                override suspend fun access() =
                    HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.WEIGHT))

                override suspend fun read(
                    categories: Set<HealthCategory>,
                    window: HealthWindow,
                ): HealthReadResult = error("No provider read expected")

                override suspend fun disconnect() = error("No disconnect expected")
            }
        val controller = HealthAutoController(context, gateway, repo, pending, gate)
        val before =
            enabled()
                .copy(
                    status = HealthAutoStatus.NEEDS_REVIEW,
                    pendingCount = 3,
                    lastSuccess = now - 1000,
                    lastAttempt = now - 500,
                )
        controller.preferences.save("initial", before)
        try {
            controller.refresh()
            assertEquals(0, loads)
            assertEquals(before, controller.preferences.load())
            gate.unlock()
            controller.refresh()
            assertEquals(1, loads)
            assertEquals(0, controller.preferences.load().pendingCount)
            assertEquals(before.lastSuccess, controller.preferences.load().lastSuccess)
            controller.disable()
            assertEquals(before.lastAttempt, controller.preferences.load().lastAttempt)
            assertEquals(before.lastSuccess, controller.preferences.load().lastSuccess)
            assertEquals(HealthAutoStatus.DISABLED, controller.preferences.load().status)
        } finally {
            if (gate.isLocked) gate.unlock()
            db.close()
            resetPreferences()
        }
    }

    @Test
    fun encryptedAutomaticPreviewNeverMutatesActiveSessionOrConfirmedJournal() = runBlocking {
        resetPreferences()
        val db =
            androidx.room.Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val repo = Repository(db)
        val key = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val pending = EncryptedHealthSyncStore(repo, HealthSyncCipher { key })
        val prefs = HealthAutoPreferences(context)
        prefs.save("initial", enabled())
        val observation =
            HealthImport.observation(
                HealthCategory.WEIGHT,
                "record/weight-auto-test",
                "weight",
                80.0,
                "kg",
                now - 1000,
                "UTC",
                "scale",
                now,
            )
        val gateway =
            object : HealthGateway {
                override suspend fun access() = this@HealthAutoAndroidTest.access()

                override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow) =
                    HealthReadResult(listOf(observation))

                override suspend fun changesToken(category: HealthCategory) = "private-test-cursor"

                override suspend fun changes(
                    category: HealthCategory,
                    token: String,
                    window: HealthWindow,
                    knownSources: Set<String>,
                ) = HealthChangesPage(emptyList(), "private-next-cursor", false)

                override suspend fun disconnect() {}
            }
        try {
            val session =
                SessionReducer.start(
                    "ongoing-session",
                    ContentPack.load().templates.first(),
                    now - 2000,
                )
            repo.put(
                "session",
                session.id,
                Codec.json.encodeToString(Session.serializer(), session),
                session.started,
            )
            val before = repo.backup()
            assertEquals(
                HealthAutoResult.DONE,
                HealthAutoReader(
                        gateway,
                        prefs,
                        pending,
                        repo::healthSnapshot,
                        kotlinx.coroutines.sync.Mutex(),
                    )
                    .run("test-generation", true, now, "UTC"),
            )
            assertEquals(before.entries, repo.backup().entries)
            assertEquals(
                listOf(observation),
                EncryptedHealthSyncStore(repo, HealthSyncCipher { key }).load().state.records,
            )
            val encrypted = repo.healthCheckpoint().encrypted!!
            assertFalse(encrypted.contains("private-next-cursor"))
            assertFalse(encrypted.contains("record/weight-auto-test"))
            val backup = Codec.json.encodeToString(Backup.serializer(), repo.backup())
            assertFalse(backup.contains("private-next-cursor"))
            assertFalse(backup.contains("record/weight-auto-test"))
        } finally {
            db.close()
            resetPreferences()
        }
    }

    private val context
        get() = ApplicationProvider.getApplicationContext<Context>()

    private val now = Instant.parse("2026-09-16T12:00:00Z").toEpochMilli()

    private fun enabled() =
        HealthAutoState(
            generation = "test-generation",
            config = HealthAutoConfig(true, true, setOf(HealthCategory.WEIGHT)),
        )

    private fun access() =
        HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.WEIGHT), true, true)

    private fun resetPreferences() {
        context.getSharedPreferences("health-auto-v1", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test @Config(sdk=[34])
    fun archivePeriodHasOneDurableWorkWithOnlyOpaqueInputAndCanBeCancelled()=runBlocking {
        resetPreferences()
        WorkManagerTestInitHelper.initializeTestWorkManager(context,Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val prefs=HealthAutoPreferences(context)
        assertTrue(prefs.save("initial",enabled()))
        val jobs=HealthAutoWork(context,prefs)
        try {
            val token="a".repeat(64)
            repeat(3) {HealthAutoWork(context,HealthAutoPreferences(context)).archive(token,"test-generation")}
            val wm=WorkManager.getInstance(context)
            val queued=wm.getWorkInfosForUniqueWork("health-archive-$token").get(10,TimeUnit.SECONDS)
            assertEquals(1,queued.size);assertEquals(WorkInfo.State.ENQUEUED,queued.single().state)
            val spec=(wm as androidx.work.impl.WorkManagerImpl).workDatabase.workSpecDao().getWorkSpec(queued.single().id.toString())!!
            assertEquals(HealthAutoWorker::class.java.name,spec.workerClassName)
            assertEquals(setOf("generation","archive"),spec.input.keyValueMap.keys)
            jobs.archive("b".repeat(64),"obsolete-generation")
            assertEquals(1,wm.getWorkInfosByTag("health-archive").get().size)
            jobs.reconcile(access().copy(backgroundGranted=false),now,"UTC")
            assertTrue(wm.getWorkInfosByTag("health-archive").get().all {it.state==WorkInfo.State.CANCELLED})
        } finally {jobs.cancel();resetPreferences()}
    }

    @Test
    fun scheduleSurvivesRecreationAndDoesNotMultiplyOnRepeatedOpen() = runBlocking {
        resetPreferences()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        val prefs = HealthAutoPreferences(context)
        assertTrue(prefs.save("initial", enabled()))
        val jobs = HealthAutoWork(context, prefs)
        try {
            jobs.reconcile(access(), now, "Europe/Paris")
            val wm = WorkManager.getInstance(context)
            val first = wm.getWorkInfosByTag(HealthAutoWork.TAG).get(10, TimeUnit.SECONDS)
            assertEquals(2, first.size)
            assertTrue(first.all { it.state == WorkInfo.State.ENQUEUED })
            repeat(3) {
                HealthAutoWork(context, HealthAutoPreferences(context))
                    .reconcile(access(), now + 1000, "Europe/Paris")
            }
            val same = wm.getWorkInfosByTag(HealthAutoWork.TAG).get(10, TimeUnit.SECONDS)
            assertEquals(first.map { it.id }.toSet(), same.map { it.id }.toSet())
            jobs.successor("test-generation", 0, now + 3_600_000, "Europe/Paris")
            jobs.successor("test-generation", 0, now + 3_600_000, "Europe/Paris")
            assertEquals(3, wm.getWorkInfosByTag(HealthAutoWork.TAG).get(10, TimeUnit.SECONDS).size)
            jobs.reconcile(access().copy(backgroundGranted = false), now, "Europe/Paris")
            assertTrue(
                wm.getWorkInfosByTag(HealthAutoWork.TAG).get(10, TimeUnit.SECONDS).all {
                    it.state.isFinished
                }
            )
        } finally {
            jobs.cancel()
            resetPreferences()
        }
    }

    @Test
    fun noJobsWithoutOptInAndLateWorkerCannotOverwriteDisabledSettings() = runBlocking {
        resetPreferences()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        val prefs = HealthAutoPreferences(context)
        val jobs = HealthAutoWork(context, prefs)
        jobs.reconcile(access(), now, "UTC")
        assertTrue(
            WorkManager.getInstance(context).getWorkInfosByTag(HealthAutoWork.TAG).get().isEmpty()
        )
        assertTrue(prefs.save("initial", enabled()))
        val changed = enabled().copy(generation = "disabled", config = HealthAutoConfig())
        assertTrue(prefs.save("test-generation", changed))
        assertFalse(prefs.save("test-generation", enabled()))
        assertEquals(changed, HealthAutoPreferences(context).load())
        jobs.successor("test-generation", 0, now, "UTC")
        assertTrue(
            WorkManager.getInstance(context).getWorkInfosByTag(HealthAutoWork.TAG).get().isEmpty()
        )
        resetPreferences()
    }

    @Test
    fun invalidSettingsFailClosedAndWorkDataContainNoHealthPayload() {
        resetPreferences()
        context
            .getSharedPreferences("health-auto-v1", Context.MODE_PRIVATE)
            .edit()
            .putString("state", "{\"config\":{\"enabled\":true}}")
            .commit()
        assertFalse(HealthAutoPreferences(context).load().config.enabled)
        val request = HealthAutoWork.request(enabled(), 0, now, "UTC", 60000)
        assertEquals(setOf("generation", "slot", "at"), request.workSpec.input.keyValueMap.keys)
        assertEquals(30L * 60_000, request.workSpec.backoffDelayDuration)
        assertEquals(
            androidx.work.NetworkType.NOT_REQUIRED,
            request.workSpec.constraints.requiredNetworkType,
        )
        assertTrue(request.workSpec.constraints.requiresBatteryNotLow())
        resetPreferences()
    }
}
