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
}
