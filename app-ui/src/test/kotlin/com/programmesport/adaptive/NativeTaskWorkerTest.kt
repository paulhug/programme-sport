package com.programmesport.adaptive

import com.programmesport.AssistantFallbackReason
import com.programmesport.LocalInferenceUnavailable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Controlled blocking calls, not model inference. A latch simulates JNI ignoring cancellation. */
class NativeTaskWorkerTest {
    @Test fun timedOutCallCannotStartAnotherLoadAndClosesOnItsOwnerBeforeRecovery() = runBlocking {
        val executor = Executors.newSingleThreadExecutor()
        val started = CountDownLatch(1); val finish = CountDownLatch(1); val closed = CountDownLatch(1)
        val loads = AtomicInteger(); var owner: Thread? = null; var closeOwner: Thread? = null
        val worker = NativeTaskWorker({ closeOwner = Thread.currentThread(); closed.countDown() }, executor)
        try {
            assertNull(worker.run(100) { owner = Thread.currentThread(); loads.incrementAndGet(); started.countDown(); finish.await(); "late" })
            assertTrue(started.await(2, TimeUnit.SECONDS))
            try { worker.run(100) { loads.incrementAndGet() }; fail("Must not overlap the abandoned call") }
            catch (busy: LocalInferenceUnavailable) {
                assertEquals(AssistantFallbackReason.TIMEOUT, busy.reason)
                assertFalse(busy.message.orEmpty().contains("absent"))
            }
            assertEquals(1, loads.get()); assertEquals(1L, closed.count)
            finish.countDown(); assertTrue(closed.await(2, TimeUnit.SECONDS))
            assertSame(owner, closeOwner)
            // The callback signals entry, before NativeTaskWorker clears quarantine.
            // FIFO on this injected owner proves the whole preceding call has returned.
            executor.submit { }.get(2, TimeUnit.SECONDS)
            assertEquals("recovered", worker.run(2000) { "recovered" })
        } finally { finish.countDown(); executor.shutdownNow() }
    }

    @Test fun cancellationAndLifecycleReleaseDoNotCloseWhileNativeCallStillRuns() = runBlocking {
        val executor = Executors.newSingleThreadExecutor()
        val started = CountDownLatch(1); val finish = CountDownLatch(1); val closed = CountDownLatch(1)
        val cleanupMayReturn = CountDownLatch(1)
        val worker = NativeTaskWorker({ closed.countDown(); cleanupMayReturn.await() }, executor)
        try {
            val request = async(Dispatchers.Default) { worker.run(5000) { started.countDown(); finish.await(); 1 } }
            assertTrue(started.await(2, TimeUnit.SECONDS))
            request.cancelAndJoin(); worker.release()
            assertEquals(1L, closed.count)
            try { worker.run(100) { 2 }; fail("Cancellation does not stop JNI") }
            catch (_: LocalInferenceUnavailable) { }
            finish.countDown(); assertTrue(closed.await(2, TimeUnit.SECONDS))
            // Entering cleanup is not completing it: quarantine must still refuse work.
            try { worker.run(100) { 2 }; fail("Cleanup has not returned yet") }
            catch (_: LocalInferenceUnavailable) { }
            cleanupMayReturn.countDown()
            executor.submit { }.get(2, TimeUnit.SECONDS)
            assertEquals(3, worker.run(2000) { 3 })
        } finally { finish.countDown(); cleanupMayReturn.countDown(); executor.shutdownNow() }
    }

    @Test fun ordinaryFailureDoesNotQuarantineOwnerOrInventSuccess() = runBlocking {
        val executor = Executors.newSingleThreadExecutor(); val worker = NativeTaskWorker({}, executor)
        try {
            try { worker.run(2000) { error("synthetic failure") }; fail() } catch (e: IllegalStateException) { assertEquals("synthetic failure",e.message) }
            assertEquals(7, worker.run(2000) { 7 })
        } finally { executor.shutdownNow() }
    }
    @Test fun lifecycleReleaseDiscardsInFlightSuccessAndSlowCleanupDoesNotBlockCaller()=runBlocking {
        val executor=Executors.newSingleThreadExecutor()
        val started=CountDownLatch(1);val finish=CountDownLatch(1);val closing=CountDownLatch(1);val disposed=CountDownLatch(1)
        val worker=NativeTaskWorker({closing.countDown();disposed.await()},executor)
        try {
            val result=async(Dispatchers.Default) { runCatching {worker.run(5000) {started.countDown();finish.await();"stale backend"}} }
            assertTrue(started.await(2,TimeUnit.SECONDS));worker.release();finish.countDown()
            assertTrue(closing.await(2,TimeUnit.SECONDS))
            // Simulates a lifecycle callback while native close itself is slow.
            withTimeout(1000) {withContext(Dispatchers.Default) {worker.release()}}
            disposed.countDown()
            assertTrue(result.await().exceptionOrNull() is LocalInferenceUnavailable)
            assertEquals("new",worker.run(2000) {"new"})
            worker.close()
            try {worker.run(2000) {"after disposal"};fail()} catch (_:LocalInferenceUnavailable) {}
        } finally {finish.countDown();disposed.countDown();executor.shutdownNow()}
    }

    @Test fun asyncNativeTimeoutKeepsOwnerQuarantinedUntilItsTerminalCallback()=runBlocking {
        val executor=Executors.newSingleThreadExecutor()
        val closes=AtomicInteger();val started=CountDownLatch(1)
        val stop=NativeChatStop();val chunks=mutableListOf<String>()
        val stream=NativeChatStream(stop) {chunks+=it}
        val worker=NativeTaskWorker({closes.incrementAndGet()},executor)
        try {
            val result=worker.run(100) {
                started.countDown();stream.accept("SYNTHETIC before timeout")
                if(!stream.await(10)) {stream.closePublication();stream.awaitQuiescence()}
                throw LocalInferenceUnavailable(AssistantFallbackReason.TIMEOUT,"SYNTHETIC timed out")
            }
            assertNull(result);assertTrue(started.await(2,TimeUnit.SECONDS));assertEquals(0,closes.get())
            try {worker.run(100) {fail("must not start another native call")};fail()}catch(_:LocalInferenceUnavailable){}
            stream.accept("late after deadline");assertEquals(listOf("SYNTHETIC before timeout"),chunks)
            stream.complete(java.util.concurrent.CancellationException("SYNTHETIC timeout acknowledgement"))
            executor.submit {}.get(2,TimeUnit.SECONDS)
            assertEquals(1,closes.get());assertEquals("reopened",worker.run(2000) {"reopened"})
        } finally {stream.complete();executor.shutdownNow()}
    }

    @Test fun cancellationOfAnAlreadyCompletedOldAwaitCannotCloseOrAbandonTheNextNativeOwner()=runBlocking {
        val queued=java.util.concurrent.LinkedBlockingQueue<Runnable>()
        val paused=object:CoroutineDispatcher() {
            override fun dispatch(context:kotlin.coroutines.CoroutineContext,block:Runnable) {queued.add(block)}
        }
        val executor=Executors.newSingleThreadExecutor()
        val closes=AtomicInteger()
        val worker=NativeTaskWorker({closes.incrementAndGet()},executor)
        val freshStarted=CountDownLatch(1);val freshFinish=CountDownLatch(1)
        val oldScope=CoroutineScope(SupervisorJob()+paused)
        val old=oldScope.async(start=CoroutineStart.UNDISPATCHED) {worker.run(5000) {"old completed"}}
        try {
            executor.submit {}.get(2,TimeUnit.SECONDS)
            assertFalse("The old result is complete natively, but its caller continuation is paused",old.isCompleted)
            assertFalse(queued.isEmpty())
            val fresh=async(Dispatchers.Default) {
                worker.run(5000) {freshStarted.countDown();freshFinish.await();"fresh answer"}
            }
            assertTrue(freshStarted.await(2,TimeUnit.SECONDS))
            old.cancel()
            var resumes=0
            while(!old.isCompleted) {
                check(resumes++<8)
                requireNotNull(queued.poll(2,TimeUnit.SECONDS)).run()
            }
            assertEquals("Old cancellation does not close an engine owned by new work",0,closes.get())
            freshFinish.countDown()
            assertEquals("fresh answer",withTimeout(2000) {fresh.await()})
            assertEquals(0,closes.get())
        } finally {
            freshFinish.countDown();oldScope.cancel()
            repeat(8) {queued.poll()?.run()}
            executor.shutdownNow()
        }
    }

}
