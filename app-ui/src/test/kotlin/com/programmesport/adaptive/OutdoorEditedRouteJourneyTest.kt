package com.programmesport.adaptive

import android.os.Looper
import org.robolectric.Shadows.shadowOf
import androidx.compose.material3.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.net.URLDecoder
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual planner/editor/save/open/outing surfaces, synthetic provider and Canvas accessibility.
 * MapLibre's real long-press projection is a separate device proof, never inferred here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
class OutdoorEditedRouteJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun orderedRouteCanBeEditedConfirmedRecalculatedSavedReopenedAndFollowedWithoutRecomputingUntouchedLegs() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val calls=mutableListOf<Pair<GeoPoint,GeoPoint>>()
        val points=listOf(GeoPoint(45.0,6.0),GeoPoint(45.004,6.002),GeoPoint(45.008,6.004),GeoPoint(45.012,6.006))
        fun geometry(a:GeoPoint,b:GeoPoint)=buildJsonObject {
            put("profile","pedestrian");put("distance",RouteMath.distance(a,b))
            putJsonObject("geometry") {put("type","LineString");putJsonArray("coordinates") {
                listOf(a,b).forEach { p->addJsonArray {add(p.lon);add(p.lat)} }
            }}
        }.toString()
        val controller=RouteController(scope,RouteService { url->
            val decoded=URLDecoder.decode(url,"UTF-8")
            when {
                "altimetrie" in url -> throw java.io.IOException("SYNTHETIC optional relief unavailable")
                "geocodage" in url -> {
                    val i=(0..3).first { "Lieu$it" in decoded }
                    """{"features":[{"geometry":{"type":"Point","coordinates":[${points[i].lon},${points[i].lat}]},"properties":{"name":"Lieu$i","city":"Ceillac","_type":"housenumber"}}]}"""
                }
                else -> {
                    fun point(key:String):GeoPoint {
                        val pair=Regex("[?&]$key=([^&]+)").find(decoded)!!.groupValues[1].split(',').map(String::toDouble)
                        return GeoPoint(pair[1],pair[0])
                    }
                    val a=point("start");val b=point("end");calls+=a to b;geometry(a,b)
                }
            }
        })
        val snapshot=runBlocking { vm.repo.reset();Snapshot(vm.repo.current(),true) }
        fun tap(text:String) { compose.onNodeWithText(text).performScrollTo().performClick() }
        fun search(i:Int,action:String) {
            compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse"))
                .performScrollTo().performTextReplacement("Lieu$i")
            tap(action);compose.onNodeWithTag(("outdoor-place-" + PlaceSearchSelection.key(PlaceResult("Lieu$i — Ceillac, France", points[i], "Ceillac", "housenumber")))).performScrollTo().performClick()
            compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        }
        fun calculate():RunningRoute {
            tap("Calculer ce parcours par étapes")
            compose.waitUntil(15_000) { !controller.state.value.loading && controller.state.value.selected!=null }
            val result=controller.state.value
            assertNull(result.error);assertEquals(RouteProposalKind.CURRENT,result.kind(result.selected!!))
            compose.waitForIdle()
            openOutdoorPlannerForTest(compose)
            return result.selected!!
        }
        try {
            compose.setContent { MaterialTheme { Surface { RoutePlannerScreen(vm,snapshot,null,"Retour",{},controller) } } }
            openOutdoorPlannerForTest(compose)
            search(0,"Rechercher le départ")
            compose.onNodeWithTag("route-shape-ORDERED").performScrollTo().performClick()
            for(i in 1..3) {
                tap(if(i==1) "Ajouter l’arrivée" else "Ajouter une destination ou étape")
                search(i,if(i==1) "Rechercher l’arrivée" else "Rechercher cette étape")
            }
            val before=calculate();val original=before.waypoints
            assertEquals(3,calls.size)
            compose.onNodeWithTag("outdoor-panel-close").performClick()
            fun preview() {
                val actions=compose.onNodeWithTag("map-gestures").fetchSemanticsNode().config[SemanticsActions.CustomActions]
                compose.runOnIdle { assertTrue(actions.single { it.label=="Déplacer ${original.last().label} au centre de la carte" }.action()) }
                compose.onNodeWithText("Confirmer").performScrollTo().assertIsDisplayed()
                assertEquals(before,controller.state.value.selected)
            }
            preview();compose.onNodeWithText("Annuler").performClick()
            assertEquals(before,controller.state.value.selected)
            preview();compose.onNodeWithText("Confirmer").performClick()
            compose.runOnIdle { assertNull(controller.state.value.selected) }
            openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("route-undo-waypoints").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(before, controller.state.value.selected) }
            compose.onNodeWithTag("outdoor-panel-close").performClick()
            preview();compose.onNodeWithText("Confirmer").performClick()
            openOutdoorPlannerForTest(compose)
            val updated=calculate()
            assertEquals(original.map { it.id },updated.waypoints.map { it.id })
            assertEquals(original.dropLast(1),updated.waypoints.dropLast(1))
            assertNotEquals(original.last().point,updated.waypoints.last().point)
            assertEquals("only the affected final leg is requested again",4,calls.size)
            assertEquals(1,calls.count { it==(points[0] to points[1]) })
            compose.onNodeWithTag("route-selection-identity").performScrollTo().assertTextContains("Nouveau parcours complet sélectionné",substring=true)
            compose.onNodeWithTag("outdoor-save").performScrollTo().performClick()
            compose.waitUntil(15_000) { runBlocking(Dispatchers.IO) {vm.repo.route(updated.id)}!=null }
            val savedLabel="${updated.name} · ${number(updated.distanceM/1000)} km"
            compose.awaitOrDump("saved route published in the actual list",15_000) {
                compose.onAllNodesWithText(savedLabel).fetchSemanticsNodes().isNotEmpty()
            }
            tap(savedLabel)
            try {
                compose.waitUntil(15_000) {
                    // Room resumes the real Main dispatcher, outside Compose's frame clock.
                    // The existing OutdoorUserJourneyTest uses the same paused-looper pump.
                    shadowOf(Looper.getMainLooper()).idle()
                    !controller.state.value.loading && controller.state.value.selected==updated && !controller.state.value.requestActive
                }
            } catch (t: Throwable) {
                val held=controller.state.value
                throw AssertionError("Reopen: loading=${held.loading}, error=${held.error}, id=${held.selected?.id}, same=${held.selected==updated}, requestActive=${held.requestActive}, persisted=${runBlocking(Dispatchers.IO) { vm.repo.route(updated.id)==updated }}, startSheet=${compose.onAllNodesWithTag("outing-start").fetchSemanticsNodes().isNotEmpty()}",t)
            }
            compose.onNodeWithTag("recording-start").performClick()
            compose.onNodeWithTag("outing-start-follow").performScrollTo().performClick()
            compose.onNodeWithTag("outing").assertExists()
            assertEquals(updated,controller.state.value.selected)
            assertTrue(runBlocking {vm.repo.current()}.none {it.kind=="activity"})
        } finally { controller.cancel();scope.cancel() }
    }
    @Test fun aRetainedRouteKeepsItsOwnActionsAndAFailedReplacementLegCannotBeUsedAsTheCompleteOuting() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val a=GeoPoint(45.0,6.0);val b=GeoPoint(45.004,6.002);val c=GeoPoint(45.008,6.004)
        val previous=RunningRoute("SYNTHETIC-retained", "Ancien parcours synthétique", a, listOf(a,c),
            RouteMath.distance(a,c), null, null, mode=RunMode.EASY, computedAt=1,
            shape=RouteShape.POINT_TO_POINT, waypoints=listOf(RouteWaypoint("c","C",c)))
        val controller=RouteController(scope,RouteService { url ->
            val decoded=URLDecoder.decode(url,"UTF-8")
            if ("altimetrie" in url || "start=${a.lon},${a.lat}" in decoded) throw java.io.IOException("SYNTHETIC missing leg")
            """{"profile":"pedestrian","distance":${RouteMath.distance(b,c)},"geometry":{"type":"LineString","coordinates":[[${b.lon},${b.lat}],[${c.lon},${c.lat}]]}}"""
        })
        val snapshot=runBlocking { vm.repo.reset();Snapshot(vm.repo.current(),true) }
        try {
            compose.setContent { MaterialTheme { Surface { RoutePlannerScreen(vm,snapshot,null,"Retour",{},controller) } } }
            compose.runOnIdle {
                controller.showSaved(previous)
                controller.calculate(RouteRequest(a,shape=RouteShape.ORDERED,waypoints=listOf(RouteWaypoint("b","B",b),RouteWaypoint("c","C",c))))
            }
            compose.waitUntil(15_000) { !controller.state.value.loading && controller.state.value.error!=null }
            compose.waitForIdle();openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("route-selection-identity").performScrollTo().assertTextEquals("Tracé précédent sélectionné : ${previous.name}.")
            compose.onNodeWithTag("outdoor-action-target").performScrollTo().assertTextContains("ancien tracé conservé",substring=true)
            compose.onNodeWithTag("outdoor-save").assertExists()
            compose.onNodeWithTag("outdoor-export").assertExists()
            compose.onNodeWithTag("outdoor-legs").assertDoesNotExist()
            compose.onNode(hasClickAction() and hasText("tronçon uniquement",substring=true)).performScrollTo().performClick()
            compose.waitForIdle();openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("route-selection-identity").performScrollTo().assertTextEquals("Parcours partiel sélectionné : ${controller.state.value.selected!!.name}.")
            compose.onNodeWithTag("outdoor-save").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-export").assertDoesNotExist()
            compose.onNodeWithTag("recording-start").assertIsNotEnabled()
        } finally { controller.cancel();scope.cancel() }
    }

}
