package com.programmesport.adaptive

import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class LocalInferenceWorkOwnerTest {
    @Test fun idleReleaseStartsOnlyAfterTheLastNarrationOrPreparationOwnerFinishes() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val released = CompletableDeferred<Unit>()
        val owner = LocalInferenceWorkOwner(scope, 25) { released.complete(Unit) }
        try {
            val preparation = owner.begin(); val narration = owner.begin()
            owner.finish(preparation)
            assertNull(withTimeoutOrNull(75) { released.await() })
            owner.finish(narration)
            withTimeout(2000) { released.await() }
        } finally { scope.cancel() }
    }

    @Test fun retiringGpsWorkCancelsItsTicketsAndAnOldCompletionCannotReleaseAFreshOwner() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val releases = AtomicInteger()
        val owner = LocalInferenceWorkOwner(scope, 25) { releases.incrementAndGet() }
        try {
            val old = owner.begin()
            owner.retire {}
            assertFalse(owner.isCurrent(old))
            try { owner.requireCurrent(old); fail("Retired work cannot register a transport") }
            catch (_: CancellationException) { }
            val fresh = owner.begin()
            owner.finish(old)
            delay(75)
            assertEquals(0, releases.get())
            assertTrue(owner.isCurrent(fresh))
            owner.retire {}
        } finally { scope.cancel() }
    }

    @Test fun freshWorkCannotRegisterHalfwayThroughDetachingThePreviousTransport() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val owner = LocalInferenceWorkOwner(scope, release = {})
        val entered = CompletableDeferred<Unit>(); val detach = CountDownLatch(1)
        val retired = async(Dispatchers.Default) { owner.retire { entered.complete(Unit); detach.await() } }
        try {
            entered.await()
            val fresh = async(Dispatchers.Default) { owner.begin() }
            delay(50)
            assertFalse(fresh.isCompleted)
            detach.countDown()
            retired.await()
            assertTrue(owner.isCurrent(withTimeout(2000) { fresh.await() }))
        } finally { detach.countDown(); scope.cancel() }
    }

    @Test fun aLateCancellationCannotClaimTheEvidenceOfANewerRequest() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val owner = LocalInferenceWorkOwner(scope, release = {})
        try {
            val old = owner.begin(); val fresh = owner.begin()
            assertFalse(owner.isLatest(old)); assertTrue(owner.isLatest(fresh))
            owner.finish(fresh)
            assertFalse(owner.isLatest(old))
            owner.retire {}
        } finally { scope.cancel() }
    }
    @Test fun aWokenOldIdleTimerCannotReleaseTheModelUsedByANewerFinishedRequest() {
        val queued=java.util.concurrent.LinkedBlockingQueue<Runnable>()
        val dispatcher=object:CoroutineDispatcher() {
            override fun dispatch(context:kotlin.coroutines.CoroutineContext,block:Runnable) {queued.add(block)}
        }
        val scope=CoroutineScope(SupervisorJob()+dispatcher)
        val releases=AtomicInteger()
        val owner=LocalInferenceWorkOwner(scope,0) {releases.incrementAndGet()}
        val field=LocalInferenceWorkOwner::class.java.getDeclaredField("gate").apply {isAccessible=true}
        val gate=field.get(owner)
        var oldTimer:Thread?=null
        try {
            synchronized(gate) {
                owner.finish(owner.begin())
                val work=requireNotNull(queued.poll(2,java.util.concurrent.TimeUnit.SECONDS))
                oldTimer=Thread(work,"SYNTHETIC-old-idle").apply {isDaemon=true;start()}
                val until=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(2)
                while(oldTimer!!.state!=Thread.State.BLOCKED && System.nanoTime()<until)Thread.yield()
                assertEquals("The old delay already ended and is waiting for publication ownership",Thread.State.BLOCKED,oldTimer!!.state)
                owner.finish(owner.begin())
            }
            oldTimer!!.join(2000)
            assertFalse(oldTimer!!.isAlive)
            assertEquals("Finishing new work must start its own idle interval",0,releases.get())
            requireNotNull(queued.poll(2,java.util.concurrent.TimeUnit.SECONDS)).run()
            assertEquals(1,releases.get())
        } finally {scope.cancel();oldTimer?.join(2000)}
    }

    @Test fun aBackendCapturedBeforeGpsReleaseCannotRegisterAfterASuspendedContextRead() {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val owner=LocalInferenceWorkOwner(scope,release={})
        try {
            val beforeContextRead=owner.generation()
            owner.retire {}
            val fresh=owner.begin()
            assertThrows(CancellationException::class.java) {owner.begin(beforeContextRead)}
            assertTrue(owner.isCurrent(fresh));assertTrue(owner.isLatest(fresh))
            var forgotten=0
            owner.ifGeneration(beforeContextRead) {forgotten++}
            assertEquals(0,forgotten)
            owner.ifGeneration(owner.generation()) {forgotten++}
            assertEquals(1,forgotten)
            owner.retire {}
        } finally {scope.cancel()}
    }

}
