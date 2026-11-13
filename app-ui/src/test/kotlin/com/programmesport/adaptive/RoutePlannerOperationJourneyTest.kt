package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import java.net.URLDecoder
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual planner controls, RAM draft and controller. Synthetic transport; no map/GPS device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class RoutePlannerOperationJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val a=GeoPoint(44.66,6.77)
    private val b=RouteMath.destination(a,400.0,90.0)
    private val c=RouteMath.destination(a,600.0,180.0)
    private val d=RouteMath.destination(a,500.0,270.0)
    private fun response(from:GeoPoint,to:GeoPoint)="""{"profile":"pedestrian","distance":${RouteMath.distance(from,to)},"geometry":{"type":"LineString","coordinates":[[${from.lon},${from.lat}],[${to.lon},${to.lat}]]}}"""
    private fun request(point:GeoPoint)=RouteRequest(a,shape=RouteShape.POINT_TO_POINT,waypoints=listOf(RouteWaypoint("arrival","Arrival",point)))

    @Test fun anOldVisibleCancelCannotStopTheNewCalculationAndRotationKeepsTheNewJobUntilItsExactResultReturns() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        val pending=mutableListOf<Triple<GeoPoint,GeoPoint,Continuation<String>>>()
        val controller=RouteController(scope,RouteService {url->
            if("altimetrie" in url)throw java.io.IOException("SYNTHETIC relief unavailable")
            val decoded=URLDecoder.decode(url,"UTF-8")
            fun point(key:String):GeoPoint {
                val xy=Regex("[?&]$key=([^&]+)").find(decoded)!!.groupValues[1].split(',').map(String::toDouble)
                return GeoPoint(xy[1],xy[0])
            }
            val from=point("start");val to=point("end")
            suspendCoroutine {pending+=Triple(from,to,it)}
        })
        val restoration=StateRestorationTester(compose)
        try {
            compose.repositoryFixture {vm.repo.reset()}
            compose.runOnIdle {controller.calculate(request(b))}
            restoration.setContent {MaterialTheme {Surface {RoutePlannerScreen(vm,Snapshot(emptyList(),true),null,"Retour",{},controller)}}}
            compose.onNodeWithTag("outdoor-primary").performClick()
            compose.onNodeWithText("Arrêter la recherche").performScrollTo()
            val oldCancel=compose.onNodeWithText("Arrêter la recherche").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            var current:RouteOperation?=null
            compose.runOnIdle {
                assertEquals(1,pending.size)
                controller.calculate(request(c));current=controller.state.value.operation
                oldCancel.invoke()
                assertTrue(controller.state.value.loading)
                assertSame(current,controller.state.value.operation)
                assertEquals(2,pending.size)
            }
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle {
                assertSame(current,controller.state.value.operation)
                assertTrue(controller.state.value.loading);assertEquals(2,pending.size)
                val(_,_,reply)=pending[1];reply.resume(response(a,c))
            }
            compose.waitUntil(5000){!controller.state.value.loading && controller.plannedRequest()==request(c)}
            val selected=controller.state.value.selected!!
            compose.runOnIdle {
                pending[0].third.resume(response(a,b))
                assertEquals(selected,controller.state.value.selected)
                assertEquals(c,selected.waypoints.single().point)
            }
        } finally {
            pending.forEach {(from,to,reply)->runCatching {reply.resume(response(from,to))}}
            controller.cancel();scope.cancel()
        }
    }

    @Test fun aStaleRemoveCannotOverwriteACorrectedViaAndUndoDoesNotRestoreAnOldPaceEstimateAfterPaceEditing() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService {error("No route calculation requested by this editing journey")})
        val fields=vm.routePlannerPrivateDraft.current
        val stops=listOf(RouteWaypoint("via","Via B",b),RouteWaypoint("arrival","Arrival C",c))
        try {
            compose.repositoryFixture {vm.repo.reset()}
            compose.runOnIdle {
                fields.seed(Settings(departure=a));fields.stopsJson.value=Codec.json.encodeToString(stops)
            }
            compose.setContent {MaterialTheme {Surface {RoutePlannerScreen(vm,Snapshot(emptyList(),true),null,"Retour",{},controller)}}}
            openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("route-shape-ORDERED").performScrollTo().performClick()
            val route=RunningRoute("synthetic-route","Synthetic old pace",a,listOf(a,b,c),
                RouteMath.distance(a,b)+RouteMath.distance(b,c),null,480,mode=RunMode.EASY,computedAt=1,
                shape=RouteShape.ORDERED,waypoints=stops)
            compose.runOnIdle {controller.showSaved(route)}
            compose.onNodeWithContentDescription("Supprimer l’étape 1").performScrollTo()
            val oldRemove=compose.onNodeWithContentDescription("Supprimer l’étape 1").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            val correction=RouteWaypointEdits.replace(stops,"via","Corrected via D",d)
            compose.runOnIdle {
                assertTrue(fields.commitStops(correction));controller.invalidate()
                oldRemove.invoke()
                assertEquals(correction.after,Codec.json.decodeFromString<List<RouteWaypoint>>(fields.stopsJson.value))
                controller.showSaved(route.copy(points=listOf(a,d,c),waypoints=correction.after))
            }
            compose.onNodeWithContentDescription("Supprimer l’étape 1").performScrollTo().performClick()
            val pace=compose.onNode(hasSetTextAction() and hasText("Allure prévue (min/km)"))
            pace.performScrollTo()
            val original=pace.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
            val oldSeconds=runCatching {PaceInput.parseMinutes(original,TravelMode.RUN)}.getOrNull()
            pace.performTextReplacement(if(oldSeconds==420)"8" else "7")
            compose.onNodeWithTag("route-undo-waypoints").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(correction.after,Codec.json.decodeFromString<List<RouteWaypoint>>(fields.stopsJson.value))
                assertTrue("The former 480-second estimate is not a result for the changed pace",controller.state.value.routes.isEmpty())
                assertNull(controller.state.value.selected)
                assertEquals(a.lat.toString(),fields.lat.value)
                assertFalse(fields.originFromGps.value)
            }
        } finally {controller.cancel();scope.cancel()}
    }
}
