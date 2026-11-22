package com.programmesport.adaptive

import android.os.Looper
import com.programmesport.anatomy.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Public atlas work only: scoped reuse, cancellation and exact geometry keys; no journal cache. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BodyFigureGeometryTest {
    private val taxonomy = AnatomyV2.default.taxonomy
    private val box get() = compileHolo(emptyList()).viewBox
    @Test fun equalAtlasAndModelBoundsReuseOneWorkerAndChangingEitherRecompilesTheExactGeometry() = runBlocking {
        val parent = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val calls = AtomicInteger()
        val memory = BodyFigureGeometryMemory(parent) { atlas, bounds ->
            assertNotSame(Looper.getMainLooper(), Looper.myLooper())
            calls.incrementAndGet(); compileBodyFigureGeometry(atlas, bounds)
        }
        try {
            val bounds = box
            val first = memory.request(taxonomy, bounds)
            val geometry = first.await()
            assertTrue(geometry.selections.isNotEmpty())
            assertSame("An already known atlas is available synchronously without another loading frame", geometry, memory.peek(taxonomy, bounds))
            assertSame(first, memory.request(taxonomy, bounds.copy()))
            assertEquals(1, calls.get())
            val resizedModel = memory.request(taxonomy, bounds.copy(right = bounds.right + 20f))
            assertNotSame(first, resizedModel)
            resizedModel.await()
            assertEquals(2, calls.get())
            val replacementAtlas = AnatomyTaxonomy(taxonomy.structures.toList())
            memory.request(replacementAtlas, bounds.copy(right = bounds.right + 20f)).await()
            assertEquals(3, calls.get())
        } finally { memory.close(); parent.coroutineContext.job.cancelAndJoin() }
    }
    @Test fun cancellingAWaitingWorldDoesNotCancelOrDuplicateItsUnchangedAtlasWorker() = runBlocking {
        val parent = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val calls = AtomicInteger()
        val memory = BodyFigureGeometryMemory(parent) { atlas, bounds ->
            calls.incrementAndGet(); entered.countDown(); check(release.await(20, TimeUnit.SECONDS))
            compileBodyFigureGeometry(atlas, bounds)
        }
        try {
            val bounds = box
            val worker = memory.request(taxonomy, bounds)
            val oldWorld = parent.async { worker.await() }
            withTimeout(10_000) { while (entered.count != 0L) delay(10) }
            oldWorld.cancelAndJoin()
            assertTrue("Only the waiting world was retired", worker.isActive)
            val nextWorld = memory.request(taxonomy, bounds)
            assertSame(worker, nextWorld)
            release.countDown()
            assertTrue(nextWorld.await().selections.isNotEmpty())
            assertEquals(1, calls.get())
        } finally { release.countDown(); memory.close(); parent.coroutineContext.job.cancelAndJoin() }
    }
    @Test fun failedPreparationCanBeExplicitlyRetriedWithoutCancellingTheScreenOwner() = runBlocking {
        val parent = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val calls = AtomicInteger()
        val memory = BodyFigureGeometryMemory(parent) { atlas, bounds ->
            if (calls.incrementAndGet() == 1) error("SYNTHETIC atlas preparation failure")
            compileBodyFigureGeometry(atlas, bounds)
        }
        try {
            val bounds = box
            val first = memory.request(taxonomy, bounds)
            assertTrue(runCatching { first.await() }.isFailure)
            assertTrue(parent.isActive)
            val retry = memory.request(taxonomy, bounds)
            assertNotSame(first, retry)
            assertTrue(retry.await().selections.isNotEmpty())
            assertEquals(2, calls.get())
        } finally { memory.close(); parent.coroutineContext.job.cancelAndJoin() }
    }
}
