package com.programmesport

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class RouteImportOwnershipTest {
    private val origin=GeoPoint(45.0,6.0)
    private fun route(id:String)=RunningRoute(id,id,origin,listOf(origin,GeoPoint(45.001,6.001)),150.0,null,60,
        mode=RunMode.ROAD,computedAt=1_790_000_000_000)
    private suspend fun settled(controller:RouteController) = withTimeout(5000) {
        while(controller.state.value.loading)delay(10)
    }
    @Test fun newerFileWinsEvenWhenTheOldReaderIgnoresCancellation()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val controller=RouteController(scope,RouteService { error("No network expected") })
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>();val done=CompletableDeferred<Unit>()
        val oldCallbacks=AtomicInteger();val freshCallbacks=AtomicInteger()
        try {
            controller.loadImported(read={ withContext(NonCancellable) {
                entered.complete(Unit);release.await();done.complete(Unit);listOf(route("retired"))
            } },loaded={oldCallbacks.incrementAndGet()})
            withTimeout(5000){entered.await()}
            controller.loadImported(read={listOf(route("current"))},loaded={freshCallbacks.incrementAndGet()})
            settled(controller)
            release.complete(Unit);withTimeout(5000){done.await()};delay(50)
            assertEquals("current",controller.state.value.selected!!.id)
            assertEquals(0,oldCallbacks.get());assertEquals(1,freshCallbacks.get())
        } finally { release.complete(Unit);scope.cancel() }
    }
    @Test fun cancellationDiscardsFileAndDoesNotPublishCompletion()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val controller=RouteController(scope,RouteService { error("No network expected") })
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>();val callbacks=AtomicInteger()
        try {
            controller.loadImported(read={ entered.complete(Unit);release.await();listOf(route("retired")) },loaded={callbacks.incrementAndGet()})
            withTimeout(5000){entered.await()};controller.cancel();release.complete(Unit);delay(50)
            assertTrue(controller.state.value.routes.isEmpty());assertFalse(controller.state.value.loading)
            assertEquals(0,callbacks.get())
        } finally { release.complete(Unit);scope.cancel() }
    }
    @Test fun callbackInvalidationCannotBeOverwrittenByItsOwnResult()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val controller=RouteController(scope,RouteService { error("No network expected") })
        try {
            controller.loadSaved(read={route("retired")},loaded={controller.invalidate()})
            settled(controller)
            assertTrue(controller.state.value.routes.isEmpty());assertNull(controller.state.value.selected)
        } finally { scope.cancel() }
    }
}
