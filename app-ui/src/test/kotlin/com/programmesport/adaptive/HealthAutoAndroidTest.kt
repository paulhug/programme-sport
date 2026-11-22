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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 35, 36], application = TestSportApplication::class)
class HealthAutoAndroidTest {
    @Test fun anExplicitSyncWithoutPermissionSaysSoInsteadOfStayingSilent() = runBlocking {
        resetPreferences()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val db=androidx.room.Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        var checkpoint=HealthSyncCheckpoint("start",HealthSyncState())
        val pending=object:HealthSyncStore {
            override suspend fun load()=checkpoint
            override suspend fun save(expectedRevision:String,state:HealthSyncState)=HealthSyncCheckpoint("next",state).also {checkpoint=it}
            override suspend fun clear()=Unit
        }
        val gateway=object:HealthGateway {
            override suspend fun access()=HealthAccess(HealthAvailability.AVAILABLE, emptySet())
            override suspend fun changesToken(category:HealthCategory)="SYNTHETIC-token"
            override suspend fun changes(category:HealthCategory,token:String,window:HealthWindow,knownSources:Set<String>)=
                HealthChangesPage(emptyList(),"SYNTHETIC-next",false)
            override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow):HealthReadResult = throw SecurityException("SYNTHETIC-denied")
            override suspend fun disconnect()=Unit
        }
        val controller=HealthAutoController(context,gateway,Repository(db),pending,kotlinx.coroutines.sync.Mutex())
        controller.preferences.save("initial",enabled().copy(config=HealthAutoConfig(false,false,setOf(HealthCategory.WEIGHT))))
        try {
            controller.onVisible();controller.readNow()
            assertEquals(HealthAutoController.SYNC_BLOCKED_FR, withTimeout(10_000) {controller.error.first {it!=null}})
            // Passe 2 du S21+ : aucune catégorie choisie, toutes permissions retirées. La lecture ne « réussit » plus à vide.
            controller.onHidden();controller.error.value=null
            assertTrue(controller.preferences.save(controller.preferences.load().generation,
                controller.preferences.load().copy(config=HealthAutoConfig(false,false,emptySet()))))
            controller.onVisible();controller.readNow()
            assertEquals(HealthAutoController.SYNC_BLOCKED_FR, withTimeout(10_000) {controller.error.first {it!=null}})
        } finally {controller.onHidden();controller.disable();db.close();resetPreferences()}
    }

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
    fun anIncompletePersistedConsentCannotAcquireMissingCategoriesOrScheduleDefaults() {
        resetPreferences()
        val complete = Codec.json.parseToJsonElement(Codec.json.encodeToString(enabled())).jsonObject
        val prefs = context.getSharedPreferences("health-auto-v1", Context.MODE_PRIVATE)
        for (field in listOf("enabled", "background", "categories", "days", "windows")) {
            val partial = JsonObject(complete + ("config" to JsonObject(complete.getValue("config").jsonObject - field)))
            prefs.edit().putString("state", partial.toString()).commit()
            assertFalse(field, HealthAutoPreferences(context).load().config.enabled)
        }
        prefs.edit().putString("state", complete.toString()).commit()
        assertEquals(enabled(), HealthAutoPreferences(context).load())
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
    @Test @Config(sdk=[34])
    fun disableRetiresConsentBeforeWaitingForNonCooperativeProviderCleanup()=runBlocking {
        resetPreferences()
        WorkManagerTestInitHelper.initializeTestWorkManager(context,Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val db=androidx.room.Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        val entered=CompletableDeferred<Unit>();val cleanup=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        var checkpoint=HealthSyncCheckpoint("empty",HealthSyncState())
        var sequence=0
        val pending=object:HealthSyncStore {
            override suspend fun load()=checkpoint
            override suspend fun save(expectedRevision:String,state:HealthSyncState):HealthSyncCheckpoint {
                check(expectedRevision==checkpoint.revision)
                assertTrue("No retired provider payload may publish",state.records.isEmpty())
                return HealthSyncCheckpoint("synthetic-${++sequence}",state).also {checkpoint=it}
            }
            override suspend fun clear()=Unit
        }
        val gateway=object:HealthGateway {
            override suspend fun access()=this@HealthAutoAndroidTest.access()
            override suspend fun changesToken(category:HealthCategory)="SYNTHETIC-token"
            override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow):HealthReadResult {
                entered.complete(Unit)
                try {awaitCancellation()} finally {withContext(NonCancellable) {cleanup.complete(Unit);release.await()}}
            }
            override suspend fun disconnect()=Unit
        }
        val controller=HealthAutoController(context,gateway,Repository(db),pending,kotlinx.coroutines.sync.Mutex())
        controller.preferences.save("initial",enabled().copy(config=enabled().config.copy(background=false)))
        var disabling:Job?=null
        try {
            controller.onVisible();withTimeout(10000) {entered.await()}
            val disableJob=launch {controller.disable()}
            disabling=disableJob
            withTimeout(10000) {cleanup.await()}
            assertFalse("Consent must already be withdrawn while the old provider has not returned",controller.preferences.load().config.enabled)
            assertNotEquals("test-generation",controller.preferences.load().generation)
            assertEquals(HealthAutoStatus.DISABLED,controller.preferences.load().status)
            assertTrue(disableJob.isActive)
            release.complete(Unit);withTimeout(10000) {disableJob.join()}
            assertEquals(HealthAutoStatus.DISABLED,controller.preferences.load().status)
        } finally {release.complete(Unit);disabling?.cancelAndJoin();controller.onHidden();db.close();resetPreferences()}
    }

    @Test @Config(sdk=[34])
    fun retiredArchiveWorkerReturnsBeforeCreatingArchiveOrSdkClient()=runBlocking {
        resetPreferences()
        val prefs=HealthAutoPreferences(context)
        val file=java.io.File(context.noBackupFilesDir,"health-data-v1.db")
        assertFalse(file.exists())
        val worker=androidx.work.testing.TestListenableWorkerBuilder<HealthAutoWorker>(context)
            .setInputData(androidx.work.workDataOf("generation" to "retired-generation","archive" to "a".repeat(64))).build()
        assertEquals(androidx.work.ListenableWorker.Result.success(),worker.doWork())
        assertFalse(file.exists())
        assertEquals("initial",prefs.load().generation)
        resetPreferences()
    }

    @Test @Config(sdk=[34])
    fun clockRollbackAcrossTheDstDayReplacesFutureQueuedOpportunitiesWithoutDuplicatingSlots()=runBlocking {
        resetPreferences()
        WorkManagerTestInitHelper.initializeTestWorkManager(context,Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val prefs=HealthAutoPreferences(context)
        val state=enabled().copy(config=enabled().config.copy(windows=listOf("01:30","23:00")))
        assertTrue(prefs.save("initial",state))
        val jobs=HealthAutoWork(context,prefs)
        val zone="America/New_York"
        val later=Instant.parse("2026-11-02T14:00:00Z").toEpochMilli()
        val earlier=Instant.parse("2026-11-01T04:00:00Z").toEpochMilli()
        val wm=WorkManager.getInstance(context)
        try {
            jobs.reconcile(access(),later,zone)
            val stale=wm.getWorkInfosByTag(HealthAutoWork.TAG).get().filter {!it.state.isFinished}
            assertEquals(2,stale.size)
            jobs.reconcile(access(),earlier,zone)
            val all=wm.getWorkInfosByTag(HealthAutoWork.TAG).get()
            assertTrue(all.filter {old->stale.any {it.id==old.id}}.all {it.state.isFinished})
            val fresh=all.filter {!it.state.isFinished}
            assertEquals(2,fresh.size)
            assertTrue(fresh.any {"opportunity:${Instant.parse("2026-11-01T05:30:00Z").toEpochMilli()}" in it.tags})
            assertTrue(fresh.any {"opportunity:${Instant.parse("2026-11-02T04:00:00Z").toEpochMilli()}" in it.tags})
            jobs.reconcile(access(),earlier+1000,zone)
            assertEquals(fresh.map {it.id}.toSet(),wm.getWorkInfosByTag(HealthAutoWork.TAG).get().filter {!it.state.isFinished}.map {it.id}.toSet())
        } finally {jobs.cancel();resetPreferences()}
    }

    @Test @Config(sdk=[34])
    fun anOldZoneSlotReturnsBeforeInspectingTheDeviceProvider()=runBlocking {
        resetPreferences()
        val oldZone=java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"))
        try {
            assertTrue(HealthAutoPreferences(context).save("initial",enabled()))
            val calls=TestHealthGateway.calls.get()
            val worker=androidx.work.testing.TestListenableWorkerBuilder<HealthAutoWorker>(context)
                .setInputData(androidx.work.workDataOf("generation" to "test-generation","slot" to 0,"at" to now))
                .setTags(listOf("generation:test-generation:America/New_York")).build()
            assertEquals(androidx.work.ListenableWorker.Result.success(),worker.doWork())
            assertEquals(calls,TestHealthGateway.calls.get())
        } finally {java.util.TimeZone.setDefault(oldZone);resetPreferences()}
    }

}
