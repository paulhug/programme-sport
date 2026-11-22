package com.programmesport.adaptive

import android.os.Looper

import androidx.compose.material3.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.compose.setContent
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.rules.ExternalResource
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.net.URLDecoder
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith



/** Native planner recalculation receipt; synthetic provider, disposable debug only. */
@RunWith(androidx.test.ext.junit.runners.AndroidJUnit4::class)
class NativeMapRecalculationDeviceTest {
    @get:Rule(order=0) val fixture=object:ExternalResource() {
        override fun before() {
            check(InstrumentationRegistry.getArguments().getString("nativePlatformFixture")=="true")
            val app=InstrumentationRegistry.getInstrumentation().targetContext
            if (app.packageName == D20FixturePolicy.APP) requireNativeD20Fixture()
            else {
            check(app.packageName=="com.programmesport.adaptive.debug")
            check(File(app.noBackupFilesDir,"native-durability-disposable").readText()=="fixture-only")
            }
        }
    }
    @get:Rule(order=1) val compose=createAndroidComposeRule<MainActivity>()
    @Test fun confirmedPointMoveRecalculatesOnlyTheChangedLeg() {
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
            compose.activityRule.scenario.onActivity { activity -> activity.setContent { MaterialTheme { Surface { RoutePlannerScreen(vm,snapshot,null,"Retour",{},controller) } } } }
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
                compose.onNodeWithText("Confirmer").assertIsDisplayed()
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
        } catch (error: Throwable) {
            compose.onRoot(useUnmergedTree=true).printToLog("D20_MAP_RECALC")
            throw error
        } finally { controller.cancel();scope.cancel() }
    }
    private fun openOutdoorPlannerForTest(rule: androidx.compose.ui.test.junit4.ComposeContentTestRule) {
        // Recette 18/11 : sans sortie en cours, les deux départs attendent derrière le bouton rond.
        if(rule.onAllNodesWithTag("outdoor-primary").fetchSemanticsNodes().isEmpty() && rule.onAllNodesWithTag("outdoor-more").fetchSemanticsNodes().isNotEmpty())
            { rule.onNodeWithTag("outdoor-more").performClick(); rule.waitForIdle() }
        if(rule.onAllNodes(hasTestTag("outdoor-secondary") and hasText("Tracer un parcours")).fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("outdoor-secondary").performClick()
        else if(rule.onAllNodesWithTag("outdoor-primary").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("outdoor-primary").performClick()
        else rule.onNodeWithTag("outdoor-sheet-handle").performClick()
    }
}