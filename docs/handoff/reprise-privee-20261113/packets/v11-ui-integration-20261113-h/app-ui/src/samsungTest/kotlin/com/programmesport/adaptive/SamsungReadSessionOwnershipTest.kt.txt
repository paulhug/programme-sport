package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.data.HealthDataPoint
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.ReadDataRequest
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Genuine Samsung request/models, exact session and encrypted temporary archive; only the
 * existing transport is synthetic. Written for SDK CI, never run as a local app/JVM clone. */
class SamsungReadSessionOwnershipTest {
    private val plan=SamsungReadPlan("RECORD:HEART_RATE","2026-10-24","2026-10-26","Europe/Paris")
    private val secret="SYNTHETIC_PRIVATE_SDK_NOTE_CURSOR_49163"
    private inner class Fixture:AutoCloseable {
        private val root=Files.createTempDirectory("SYNTHETIC-samsung-owner-").toFile()
        private val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        val blockKey=AtomicBoolean(false);val keyEntered=CountDownLatch(1);val keyRelease=CountDownLatch(1)
        val archive=ReviewedHealthPages(root) {
            if(blockKey.compareAndSet(true,false)) {keyEntered.countDown();check(keyRelease.await(15,TimeUnit.SECONDS))}
            key
        }
        val permissions=AtomicInteger();val reads=AtomicInteger()
        @Volatile var permission:suspend(Set<Permission>,Int)->Set<Permission> = {required,_->required}
        @Volatile var records:suspend()->SamsungPage<HealthDataPoint> = {
            SamsungPage(listOf(SamsungFixtures.point("SYNTHETIC-${reads.incrementAndGet()}")),null)
        }
        private val base=SyntheticSamsungTransport()
        val transport=object:SamsungReadTransport by base {
            override fun observed(trace:SamsungReadTrace)=this
            override suspend fun granted(required:Set<Permission>)=permission(required,permissions.incrementAndGet())
            override suspend fun records(request:ReadDataRequest<HealthDataPoint>)=this@Fixture.records()
        }
        val session=SamsungReadSession(plan,transport,archive)
        override fun close() {keyRelease.countDown();root.deleteRecursively()}
    }
    private suspend fun waitFor(signal:CompletableDeferred<Unit>)=withTimeout(10_000) {signal.await()}
    private suspend fun retired(work:Deferred<*>) {
        try {work.await();fail("Retired Samsung response was accepted")}
        catch(_:CancellationException) { }
    }

    @Test fun pauseDiscardWhileFinalPermissionAwaitsCannotReinstallThePreview()=runBlocking<Unit> {
        Fixture().use {f->
            val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            f.permission={required,n->if(n==4) {reached.complete(Unit);release.await()};required}
            val before=f.session.cursor;val old=async(Dispatchers.Default) {f.session.preview()}
            try {
                waitFor(reached);f.session.discardPreview();release.complete(Unit);retired(old)
                assertNull(f.session.pending);assertEquals(before,f.session.cursor);assertFalse(f.archive.hasData())
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun oldPermissionRefusalCannotEraseTheNewOwnersAlreadyCheckedPreview()=runBlocking<Unit> {
        Fixture().use {f->
            f.session.preview()
            val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            f.permission={required,n->if(n==5) {reached.complete(Unit);release.await();emptySet()} else required}
            val old=async(Dispatchers.Default) {f.session.checkPermission()}
            try {
                waitFor(reached);val current=f.session.preview()
                release.complete(Unit);retired(old)
                assertSame(current,f.session.pending);assertEquals("SYNTHETIC-2",current.upserts.single().key.externalId)
                val receipt=f.session.confirm();assertEquals(1,receipt.pages);assertEquals(1,receipt.records)
                assertEquals(receipt.cursor,f.session.cursor);assertNull(f.session.pending)
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun overlappingOldPreviewCannotReplaceTheNewPreviewAtTheSameCursor()=runBlocking<Unit> {
        Fixture().use {f->
            val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            f.permission={required,n->if(n==4) {reached.complete(Unit);release.await()};required}
            val old=async(Dispatchers.Default) {f.session.preview()}
            try {
                waitFor(reached);val current=f.session.preview();release.complete(Unit);retired(old)
                assertSame(current,f.session.pending);assertEquals("SYNTHETIC-2",current.upserts.single().key.externalId)
                assertFalse(f.archive.hasData())
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun revokeThenReconnectOfTheSamePlanCannotReviveAnEarlierGrantedPreview()=runBlocking<Unit> {
        Fixture().use {f->
            val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            f.permission={required,n->
                if(n==4) {reached.complete(Unit);release.await()}
                if(n==5)emptySet() else required
            }
            val old=async(Dispatchers.Default) {f.session.preview()}
            try {
                waitFor(reached)
                assertFalse(f.session.checkPermission());assertTrue(f.session.checkPermission())
                release.complete(Unit);retired(old);assertNull(f.session.pending)
                val current=f.session.preview();assertSame(current,f.session.pending)
                assertEquals(1,f.session.confirm().pages)
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun anOldSdkFailureAfterDiscardIsRetiredRatherThanAttributedToTheNewSelection()=runBlocking<Unit> {
        Fixture().use {f->
            val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            f.records={reached.complete(Unit);release.await();throw IllegalArgumentException(secret)}
            val old=async(Dispatchers.Default) {f.session.preview()}
            try {
                waitFor(reached);f.session.discardPreview();release.complete(Unit);retired(old)
                assertNull(f.session.pending);assertFalse(f.archive.hasData())
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun currentSdkFailureRetainsUsefulClosedStageAndCodeWithoutPayloadCauseOrFrame()=runBlocking<Unit> {
        Fixture().use {f->
            f.records={throw IllegalArgumentException(secret).apply {
                initCause(IllegalStateException("$secret-cause"))
                stackTrace=arrayOf(StackTraceElement("com.programmesport.$secret",secret,"/$secret.kt",49163))
            }}
            val error=try {f.session.preview();error("Expected synthetic source fault")} catch(e:HealthImportFailure) {e}
            assertEquals(HealthImportStage.SDK_READ,error.fault.stage)
            assertEquals(HealthImportCode.SAMSUNG_SDK_READ_ERROR,error.fault.code)
            assertEquals(HealthFailureReason.INVALID_ARGUMENT,error.fault.reason)
            assertNull(error.cause);assertFalse(error.toString().contains(secret));assertFalse(samsungError(error).contains(secret))
            assertNull(f.session.pending);assertFalse(f.archive.hasData())
        }
    }
    @Test fun aConfirmationWaitingForPermissionCannotWriteAfterItsPreviewWasDiscarded()=runBlocking<Unit> {
        Fixture().use {f->
            f.session.preview()
            val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            f.permission={required,n->if(n==5) {reached.complete(Unit);release.await()};required}
            val old=async(Dispatchers.Default) {f.session.confirm()}
            try {
                waitFor(reached);f.session.discardPreview();release.complete(Unit);retired(old)
                assertFalse(f.archive.hasData());assertNull(f.session.pending);assertEquals(0,f.session.cursor.page)
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun cancelledJobWithANonCooperativeFinalPermissionCannotPublishItsPreview()=runBlocking<Unit> {
        Fixture().use {f->
            val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            f.permission={required,n->if(n==4) {reached.complete(Unit);withContext(NonCancellable) {release.await()}};required}
            val old=async(Dispatchers.Default) {f.session.preview()}
            try {
                waitFor(reached);old.cancel();release.complete(Unit);retired(old);old.join()
                assertNull(f.session.pending);assertFalse(f.archive.hasData())
            } finally {release.complete(Unit);old.cancelAndJoin()}
        }
    }
    @Test fun admittedConfirmationAdvancesCanonicalCursorEvenWhenItsUiContinuationIsCancelled()=runBlocking<Unit> {
        Fixture().use {f->
            f.session.preview();f.blockKey.set(true)
            val work=async(Dispatchers.Default) {f.session.confirm()}
            try {
                withTimeout(10_000) {while(f.keyEntered.count!=0L)delay(5)}
                // No lock on the native/file operation may block UI retirement.
                f.session.discardPreview();work.cancel()
                try {f.session.preview();fail("A new preview overtook the admitted confirmation")}
                catch(e:IllegalStateException) {assertEquals("SAMSUNG_CONFIRMATION_IN_PROGRESS",e.message)}
                f.keyRelease.countDown();retired(work);work.join()
                val receipt=requireNotNull(f.archive.read(f.session.id))
                assertEquals(1,receipt.pages);assertEquals(1,receipt.records)
                assertEquals(receipt.cursor,f.session.cursor);assertNull(f.session.pending)
            } finally {f.keyRelease.countDown();work.cancelAndJoin()}
        }
    }
    @Test fun fatalFailureKeepsItsIdentityEvenAfterTheReadOwnerWasRetired()=runBlocking<Unit> {
        Fixture().use {f->
            val reached=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            val fatal=OutOfMemoryError("SYNTHETIC-fatal")
            f.records={reached.complete(Unit);release.await();throw fatal}
            val work=async(Dispatchers.Default) {try {f.session.preview();null} catch(error:Throwable) {error}}
            try {
                waitFor(reached);f.session.discardPreview();release.complete(Unit)
                assertSame(fatal,work.await());assertNull(f.session.pending);assertFalse(f.archive.hasData())
            } finally {release.complete(Unit);work.cancelAndJoin()}
        }
    }
}
