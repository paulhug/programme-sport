package com.programmesport

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Synthetic stored routes; exercises the real controller's publication boundary. */
class SavedRouteLoadingTest {
    private fun route(id:String)=RunningRoute(id,"SYNTHETIC $id",GeoPoint(44.0,6.0),
        listOf(GeoPoint(44.0,6.0),GeoPoint(44.01,6.0)),1110.0,null,null,mode=RunMode.TRAIL,computedAt=1)
    @Test fun aLateUncooperativeReadCannotReplaceANewerSelectionOrPopulateItsForm()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val controller=RouteController(scope,RouteService {error("Network forbidden")})
        val started=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>();val ended=CompletableDeferred<Unit>()
        val accepted=java.util.concurrent.CopyOnWriteArrayList<String>()
        try {
            controller.loadSaved({withContext(NonCancellable) {started.complete(Unit);release.await();ended.complete(Unit);route("old")}}) {accepted+=it.id}
            withTimeout(5000) {started.await()}
            controller.loadSaved({route("current")}) {accepted+=it.id}
            withTimeout(5000) {while(controller.state.value.selected?.id!="current" || controller.state.value.loading)delay(5)}
            release.complete(Unit);withTimeout(5000) {ended.await()}
            delay(30)
            assertEquals("current",controller.state.value.selected!!.id)
            assertEquals(listOf("current"),accepted.toList())
        } finally {release.complete(Unit);scope.cancel()}
    }
    @Test fun unavailableCanonicalIdNeverLeavesAnotherRouteDisplayed()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val controller=RouteController(scope,RouteService {error("Network forbidden")})
        try {
            controller.showSaved(route("another"))
            controller.loadSaved({error("Ce parcours n’est plus disponible.")}) {fail("No form on failure")}
            withTimeout(5000) {while(controller.state.value.loading)delay(5)}
            assertNull(controller.state.value.selected)
            assertTrue(controller.state.value.routes.isEmpty())
            assertEquals("Ce parcours n’est plus disponible.",controller.state.value.error)
        } finally {scope.cancel()}
    }
}
