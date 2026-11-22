package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.*
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.programmesport.*
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual controller/preferences/WorkManager and Room, synthetic provider failures only. SDK CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthAutoFailureOwnershipTest {
    private val secret="SYNTHETIC_PRIVATE_PROVIDER_NOTE_CURSOR_59371"
    private val access=HealthAccess(HealthAvailability.AVAILABLE,setOf(HealthCategory.WEIGHT),true,true)
    private class Fixture(readAccess:suspend()->HealthAccess):AutoCloseable {
        val context=ApplicationProvider.getApplicationContext<Context>()
        init {
            context.getSharedPreferences("health-auto-v1",Context.MODE_PRIVATE).edit().clear().commit()
            WorkManagerTestInitHelper.initializeTestWorkManager(context,Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        }
        val db=androidx.room.Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        val gate=Mutex(locked=true)
        private val pending=object:HealthSyncStore {
            override suspend fun load()=HealthSyncCheckpoint("SYNTHETIC-empty",HealthSyncState())
            override suspend fun save(expectedRevision:String,state:HealthSyncState):HealthSyncCheckpoint=error("Unexpected checkpoint write")
            override suspend fun clear()=Unit
        }
        private val gateway=object:HealthGateway {
            override suspend fun access()=readAccess()
            override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow):HealthReadResult=error("Unexpected provider read")
            override suspend fun disconnect()=Unit
        }
        val controller=HealthAutoController(context,gateway,Repository(db),pending,gate)
        fun enable(background:Boolean=false):HealthAutoState {
            val old=controller.preferences.load()
            val next=old.copy(generation="SYNTHETIC-enabled",config=HealthAutoConfig(true,background,setOf(HealthCategory.WEIGHT)),status=HealthAutoStatus.READY)
            check(controller.preferences.save(old.generation,next));return next
        }
        fun replace(enabled:Boolean):HealthAutoState {
            // The same persisted preference API used by another live settings/controller owner.
            val other=HealthAutoPreferences(context);val old=other.load()
            val next=old.copy(generation="SYNTHETIC-replacement",config=old.config.copy(enabled=enabled,background=enabled && old.config.background),
                status=if(enabled)HealthAutoStatus.READY else HealthAutoStatus.DISABLED)
            check(other.save(old.generation,next));return next
        }
        fun activeWork()=WorkManager.getInstance(context).getWorkInfosByTag(HealthAutoWork.TAG).get(10,TimeUnit.SECONDS).filterNot {it.state.isFinished}
        override fun close() {
            val old=controller.preferences.load()
            controller.preferences.save(old.generation,old.copy(generation="SYNTHETIC-closed",config=HealthAutoConfig()))
            controller.onHidden();runBlocking {controller.work.cancel()};db.close()
            context.getSharedPreferences("health-auto-v1",Context.MODE_PRIVATE).edit().clear().commit()
        }
    }
    private suspend fun waitFor(signal:CompletableDeferred<Unit>)=withTimeout(10_000) {signal.await()}

    @Test fun anOldAccessRefreshFailureCannotBelongToTheDisabledGeneration()=runBlocking<Unit> {
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        Fixture {entered.complete(Unit);release.await();throw IllegalStateException(secret)}.use {f->
            f.enable();val old=async(Dispatchers.Default) {f.controller.refresh()}
            try {
                waitFor(entered);val current=f.replace(false);release.complete(Unit);old.await()
                assertNull(f.controller.error.value);assertEquals(current,f.controller.preferences.load())
                assertTrue(f.activeWork().isEmpty())
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun aNewEnabledSourceAlsoRejectsTheOldSourcesFailure()=runBlocking<Unit> {
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        Fixture {entered.complete(Unit);release.await();throw SecurityException(secret)}.use {f->
            f.enable(true);val old=async(Dispatchers.Default) {f.controller.refresh()}
            try {
                waitFor(entered);val current=f.replace(true);release.complete(Unit);old.await()
                assertNull(f.controller.error.value);assertEquals(current,f.controller.preferences.load())
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun theCurrentOwnersFailureStillAppearsWithoutProviderPayload()=runBlocking<Unit> {
        Fixture {throw IllegalArgumentException(secret)}.use {f->
            f.enable();f.controller.refresh()
            val message=requireNotNull(f.controller.error.value)
            assertTrue(message.contains("Synchronisation indisponible"));assertFalse(message.contains(secret))
        }
    }
    @Test fun cancelledForegroundBusyRetryCannotPublishANonCooperativeLateFailure()=runBlocking<Unit> {
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        val calls=AtomicInteger();val owner=AtomicReference<Job>()
        Fixture {
            if(calls.incrementAndGet()==2) {
                owner.set(currentCoroutineContext()[Job]);entered.complete(Unit)
                withContext(NonCancellable) {release.await();throw IllegalStateException(secret)}
            }
            access
        }.use {f->
            f.enable(false)
            try {
                f.controller.onVisible();waitFor(entered);f.controller.onHidden();release.complete(Unit)
                withTimeout(10_000) {requireNotNull(owner.get()).join()}
                assertNull(f.controller.error.value);assertTrue(f.activeWork().isEmpty())
            } finally {release.complete(Unit)}
        }
    }
    @Test fun backgroundFailureAfterSourceReplacementCannotPoisonTheNewSource()=runBlocking<Unit> {
        backgroundRetirement(fail=true)
    }
    @Test fun backgroundSuccessAfterSourceReplacementCannotAdmitWorkForTheNewGeneration()=runBlocking<Unit> {
        backgroundRetirement(fail=false)
    }
    private suspend fun backgroundRetirement(fail:Boolean) {
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>();val owner=AtomicReference<Job>()
        Fixture {
            owner.set(currentCoroutineContext()[Job]);entered.complete(Unit)
            release.await();if(fail)throw IllegalStateException(secret)
            access
        }.use {f->
            f.enable(true)
            try {
                f.controller.afterSession();waitFor(entered);val current=f.replace(true);release.complete(Unit)
                withTimeout(10_000) {requireNotNull(owner.get()).join()}
                assertNull(f.controller.error.value);assertTrue(f.activeWork().isEmpty())
                assertEquals(current,f.controller.preferences.load())
            } finally {release.complete(Unit)}
        }
    }
    @Test fun triggerAdmissionRejectsTheOldGenerationButCurrentExplicitTriggerStillWorks()=runBlocking<Unit> {
        Fixture {access}.use {f->
            val old=f.enable(true);val current=f.replace(true)
            f.controller.work.trigger(access,old.generation);assertTrue(f.activeWork().isEmpty())
            f.controller.work.trigger(access,current.generation)
            val first=f.activeWork();assertEquals(1,first.size)
            f.controller.work.trigger(access,current.generation)
            assertEquals(first.map {it.id},f.activeWork().map {it.id})
        }
    }
}
