package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.programmesport.AssistantGateway
import com.programmesport.ChatConversation
import com.programmesport.LocalModels
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Synthetic byte-sized SAF streams only. Never downloads or runs a model/native backend. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class LocalModelInstallOwnershipTest {
    private suspend fun fixture(block:suspend(Context,LocalAssistantRuntime,File)->Unit) {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val root=Files.createTempDirectory("SYNTHETIC-install-owner-").toFile()
        check(root.parentFile.canonicalFile==File(System.getProperty("java.io.tmpdir")).canonicalFile)
        check(!Files.isSymbolicLink(root.toPath()))
        val context=object:ContextWrapper(app) {
            override fun getApplicationContext():Context=this
            override fun getNoBackupFilesDir()=File(root,"no-backup").apply {mkdirs()}
        }
        val runtime=LocalAssistantRuntime(context)
        try {runtime.select(LocalModels.QWEN3_0_6B);block(context,runtime,assistantModelDirectory(context))}
        finally {runtime.pauseInstall();runtime.releaseEngine();root.deleteRecursively()}
    }
    private fun job(runtime:LocalAssistantRuntime)=LocalAssistantRuntime::class.java.getDeclaredField("installJob")
        .apply {isAccessible=true}.get(runtime) as Job
    private class BlockedInput(private val fail:Boolean):InputStream() {
        val entered=CountDownLatch(1);val release=CountDownLatch(1);val closed=AtomicBoolean()
        private var sent=false
        override fun read():Int=error("Use the bounded bulk path")
        override fun read(buffer:ByteArray,offset:Int,length:Int):Int {
            entered.countDown();check(release.await(10,TimeUnit.SECONDS))
            if(fail)throw IOException("SYNTHETIC_PRIVATE_PROVIDER_URI_TOKEN")
            if(sent)return -1
            sent=true;buffer[offset]=1;return 1
        }
        override fun close() {closed.set(true)}
    }

    @Test fun lateSafFailureCannotOverwriteStatusAfterSelectingAThenBThenA()=runBlocking<Unit> {
        fixture {context,runtime,directory->
            val input=BlockedInput(true);val uri=Uri.parse("content://synthetic-install/old")
            shadowOf(context.contentResolver).registerInputStream(uri,input)
            try {
                val first=runtime.card
                runtime.startImport(uri);val old=job(runtime)
                assertTrue(input.entered.await(10,TimeUnit.SECONDS))
                runtime.pauseInstall();runtime.select(LocalModels.GEMMA_E2B);runtime.select(first)
                val current=runtime.downloadStage.value
                input.release.countDown();withTimeout(10_000) {old.join()}
                assertEquals(current,runtime.downloadStage.value)
                assertNull(runtime.installError.value);assertNull(runtime.pendingDigest.value)
                assertFalse(runtime.installed());assertTrue(input.closed.get())
                assertFalse(File(directory,"install.tmp").exists())
                assertFalse(assistantReceiptFile(context,first).exists())
            } finally {input.release.countDown()}
        }
    }

    @Test fun aCancelledNonCooperativeSafReadCannotPublishProgressOrAnActivation()=runBlocking<Unit> {
        fixture {context,runtime,directory->
            val input=BlockedInput(false);val uri=Uri.parse("content://synthetic-install/cancelled")
            shadowOf(context.contentResolver).registerInputStream(uri,input)
            try {
                runtime.startImport(uri);val old=job(runtime)
                assertTrue(input.entered.await(10,TimeUnit.SECONDS))
                runtime.pauseInstall();val stage=runtime.downloadStage.value
                input.release.countDown();withTimeout(10_000) {old.join()}
                assertEquals(stage,runtime.downloadStage.value)
                assertNull(runtime.pendingDigest.value);assertNull(runtime.installError.value)
                assertFalse(runtime.installed());assertTrue(input.closed.get())
                assertFalse(assistantPendingFile(context,runtime.card).exists())
                assertFalse(File(directory,"install.tmp").exists())
            } finally {input.release.countDown()}
        }
    }

    @Test fun gpsEngineReleaseDoesNotLetTransferCompletionReviveInferenceOrARequestCapturedBeforeRelease()=runBlocking<Unit> {
        fixture {context,runtime,_->
            val input=BlockedInput(false);val uri=Uri.parse("content://synthetic-install/gps")
            shadowOf(context.contentResolver).registerInputStream(uri,input)
            try {
                val beforeGps=runtime.requestGeneration()
                runtime.startImport(uri);val transfer=job(runtime)
                assertTrue(input.entered.await(10,TimeUnit.SECONDS))
                runtime.releaseEngine()
                input.release.countDown();withTimeout(10_000) {transfer.join()}
                assertEquals("awaiting-confirmation",runtime.downloadStage.value)
                assertNotNull(runtime.pendingDigest.value);assertFalse(runtime.installed())
                assertFalse(runtime.runtimeEvidence.value.modelLoaded)
                assertFalse(runtime.runtimeEvidence.value.inferenceOperational)
                assertEquals("",runtime.activeBackend.value)
                assertThrows(CancellationException::class.java) {runBlocking {
                    runtime.backendForGeneration(beforeGps).chat(ChatConversation("SYNTHETIC","",emptyList(),0),"SYNTHETIC") {}
                }}
            } finally {input.release.countDown()}
        }
    }

    @Test fun anOldOwnerCannotPublishAfterEpochAbaOrIntoAnotherManagerAndFreshEvidenceStillWorks() {
        val epoch=AtomicLong(1);var selected="A";val gate=Any()
        val owner=LocalModelInstallOwner(epoch::get,{selected},gate)
        val job=Job();val old=owner.capture("A",job);var status="initial"
        synchronized(gate) {epoch.incrementAndGet();selected="B";epoch.incrementAndGet();selected="A"}
        assertFalse(owner.ifCurrent(old) {status="retired"})
        assertThrows(CancellationException::class.java) {owner.current(old) {status="retired"}}
        val fresh=owner.capture("A",job)
        owner.current(fresh) {status="fresh"};assertEquals("fresh",status)
        val other=LocalModelInstallOwner(epoch::get,{selected},Any())
        assertFalse(other.ifCurrent(fresh) {status="foreign"})
        job.cancel();assertFalse(owner.ifCurrent(fresh) {status="cancelled"})
        assertEquals("fresh",status)
    }

    @Test fun digestConfirmationQueuedBeforeModelSelectionAbaCannotWriteAnOldActivationReceipt()=runBlocking<Unit> {
        fixture {context,runtime,directory->
            val bytes=byteArrayOf(8,9);val digest=AssistantGateway.digest(bytes)
            val file=File(directory,"$digest.litertlm").apply {writeBytes(bytes)}
            assistantPendingFile(context,runtime.card).writeText("$digest:${bytes.size}")
            runtime.refreshStage();val selected=runtime.card
            val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            val lock=async(Dispatchers.IO) {withModelPublicationLock(file) {entered.complete(Unit);release.await()}}
            var confirmation:Deferred<Boolean>?=null
            try {
                entered.await()
                val pending=async(start=CoroutineStart.UNDISPATCHED) {runtime.confirmPendingDigest(selected.id,digest)}
                confirmation=pending
                runtime.select(LocalModels.GEMMA_E2B);runtime.select(selected)
                release.complete(Unit);lock.await()
                assertFalse(withTimeout(10_000) {pending.await()})
                assertFalse(assistantReceiptFile(context,selected).exists())
                assertEquals(digest,runtime.pendingDigest.value)
                assertTrue(runtime.confirmPendingDigest(selected.id,digest))
                assertTrue(runtime.installed())
            } finally {release.complete(Unit);lock.cancelAndJoin();confirmation?.cancelAndJoin()}
        }
    }

    @Test fun retirementAfterHashButBeforeAtomicPublicationPreservesTheExistingTargetAndReceipt()=runBlocking<Unit> {
        fixture {_,_,directory->
            val old=byteArrayOf(1,2);val incoming=byteArrayOf(3,4)
            val source=File(directory,"SYNTHETIC-source").apply {writeBytes(incoming)}
            val target=File(directory,"SYNTHETIC-target").apply {writeBytes(old)}
            val receipt=File(directory,"SYNTHETIC-receipt").apply {writeText("SYNTHETIC-original")}
            val epoch=AtomicLong(1);val gate=Any()
            val owner=LocalModelInstallOwner(epoch::get,{"A"},gate)
            val entered=CountDownLatch(1);val release=CountDownLatch(1)
            val task=async(Dispatchers.IO) {
                val ticket=owner.capture("A",currentCoroutineContext()[Job])
                adoptModelPayload(target,source,2,AssistantGateway.digest(incoming),receipt=receipt,
                    checkActive={owner.requireCurrent(ticket)},publish={action->
                        entered.countDown();check(release.await(10,TimeUnit.SECONDS));owner.current(ticket,action)
                    })
            }
            try {
                assertTrue(entered.await(10,TimeUnit.SECONDS))
                synchronized(gate) {epoch.incrementAndGet()}
                release.countDown()
                assertThrows(CancellationException::class.java) {runBlocking {withTimeout(10_000) {task.await()}}}
                assertArrayEquals(old,target.readBytes());assertEquals("SYNTHETIC-original",receipt.readText())
                assertTrue(source.exists())
            } finally {release.countDown();task.cancelAndJoin()}
        }
    }

    @Test fun aPublicationAlreadyAdmittedCompletesBeforeRetirementSoDeletionCannotBeUndoneByItsRename()=runBlocking<Unit> {
        fixture {_,_,directory->
            val bytes=byteArrayOf(5,6);val source=File(directory,"SYNTHETIC-source").apply {writeBytes(bytes)}
            val target=File(directory,"SYNTHETIC-target");val receipt=File(directory,"SYNTHETIC-receipt")
            val epoch=AtomicLong(1);val gate=Any();val owner=LocalModelInstallOwner(epoch::get,{"A"},gate)
            val entered=CountDownLatch(1);val release=CountDownLatch(1)
            val publication=async(Dispatchers.IO) {
                val ticket=owner.capture("A",currentCoroutineContext()[Job])
                adoptModelPayload(target,source,2,AssistantGateway.digest(bytes),receipt=receipt,
                    checkActive={owner.requireCurrent(ticket)},publish={action->owner.current(ticket) {
                        action();entered.countDown();check(release.await(10,TimeUnit.SECONDS))
                    }})
            }
            var removal:Deferred<Unit>?=null
            try {
                assertTrue(entered.await(10,TimeUnit.SECONDS))
                val attempted=CompletableDeferred<Unit>()
                val pendingRemoval=async(Dispatchers.IO) {
                    attempted.complete(Unit)
                    synchronized(gate) {epoch.incrementAndGet()}
                    target.delete();receipt.delete();Unit
                }
                removal=pendingRemoval
                attempted.await();assertFalse(pendingRemoval.isCompleted)
                release.countDown();withTimeout(10_000) {publication.await();pendingRemoval.await()}
                assertFalse(target.exists());assertFalse(receipt.exists())
            } finally {release.countDown();publication.cancelAndJoin();removal?.cancelAndJoin()}
        }
    }
}
