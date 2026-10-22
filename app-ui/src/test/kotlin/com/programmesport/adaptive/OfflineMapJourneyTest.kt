package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.programmesport.*
import java.io.File
import java.net.URLDecoder
import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineMapJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val a=GeoPoint(44.66,6.77,1500.0)
    private val b=RouteMath.destination(a,400.0,90.0).copy(elevation=1520.0)
    private val route=RunningRoute("SYNTHETIC-route","SYNTHETIC Ceillac",a,listOf(a,b),400.0,null,null,mode=RunMode.TRAIL,
        computedAt=1,closed=false,shape=RouteShape.ORDERED,elevationProfile=listOf(a,b))
    private fun response(url:String):String {
        val u=URLDecoder.decode(url,"UTF-8")
        val road=u.contains("TYPENAMES=BDTOPO_V3:troncon_de_route")
        val poi=u.contains("TYPENAMES=BDTOPO_V3:detail_hydrographique")
        val f=if(road)"""{"id":"SYNTHETIC-road","properties":{"nature":"Sentier"},"geometry":{"type":"LineString","coordinates":[[${a.lon},${a.lat},1500],[${b.lon},${b.lat},1520]]}}"""
            else if(poi)"""{"id":"SYNTHETIC-source","properties":{"toponyme":"SYNTHETIC source","nature":"Source","altitude":1500},"geometry":{"type":"Point","coordinates":[${(a.lon+b.lon)/2},${(a.lat+b.lat)/2}]}}""" else ""
        return """{"type":"FeatureCollection","numberMatched":${if(f.isEmpty())0 else 1},"numberReturned":${if(f.isEmpty())0 else 1},"features":[$f]}"""
    }
    @Test fun downloadCloseDisableNetworkReopenAndZoomThePersistedZoneFromItsHub() {
        val dir=Files.createTempDirectory("SYNTHETIC-map-ui").toFile()
        val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        var scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        var saves=0;var calls=0
        fun create(network:Boolean)=OfflineRouteController(scope,OfflineMapStore(dir) {key},OfflineMapService(get={url->
            calls++;check(network) {"Network forbidden after reopen"};response(url)
        })) {saved->assertEquals(route,saved);saves++}
        var controller by mutableStateOf(create(true))
        val restore=StateRestorationTester(compose)
        try {
            restore.setContent {
                val c=controller
                val state by c.state.collectAsState()
                LaunchedEffect(c) {c.select(route)}
                MaterialTheme { Surface { Page("SYNTHETIC Outdoor","Recette hors ligne") {
                    NativeRouteMap(route.origin,route,null,false,offlineManifest=state.manifest,offlineView=state.viewport,onOfflineViewport=c::viewport)
                    OfflineMapPanel(state,c) {c.select(it)}
                } } }
            }
            // Une condition StateFlow seule ne synchronise pas les continuations Android Main
            // sous Robolectric ; même frontière que les autres phases du parcours.
            compose.awaitOrDump("Initialisation locale du contrôleur hors ligne",15000) {!controller.state.value.busy && controller.state.value.route!=null}
            compose.onNodeWithTag("offline-estimate").performScrollTo().performClick()
            compose.awaitOrDump("Estimation ou erreur hors ligne",15000) {controller.state.value.estimate!=null || controller.state.value.error!=null}
            assertNull(controller.state.value.error)
            compose.onNodeWithTag("offline-estimate-size").performScrollTo().assertTextContains("À télécharger : environ",substring=true)
            compose.onNodeWithTag("offline-estimate-size").assertTextContains("1 zone(s) le long du parcours",substring=true)
            compose.onNodeWithTag("offline-download").performScrollTo().performClick()
            compose.awaitOrDump("Paquet prêt ou erreur hors ligne",15000) {!controller.state.value.busy && (controller.state.value.manifest!=null || controller.state.value.error!=null)}
            assertNull(controller.state.value.error)
            assertEquals(1,saves);assertEquals(24,calls)
            compose.onNodeWithTag("offline-ready").performScrollTo().assertIsDisplayed()
            // Destroy controller/store and composition; all new HTTP calls now throw.
            val previousController=controller
            val previousScope=scope
            compose.repositoryFixture {
                withContext(Dispatchers.Main.immediate) {
                    previousController.stopAndJoin()
                    previousScope.cancel()
                    previousScope.coroutineContext[Job]!!.join()
                }
            }
            compose.runOnIdle {scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate);controller=create(false)}
            restore.emulateSavedInstanceStateRestore()
            compose.awaitOrDump("Paquet chiffré relu sans réseau après réouverture",15000) {controller.state.value.manifest!=null && controller.state.value.summaries.size==1}
            compose.onNodeWithTag("offline-open-SYNTHETIC-route").performScrollTo().performClick()
            compose.onNodeWithTag("offline-map-active").performScrollTo().assertIsDisplayed()
            val oldView=controller.state.value.viewport
            compose.onNodeWithText("+").performScrollTo().performClick()
            compose.awaitOrDump("Détail relu après zoom",15000) {controller.state.value.viewport!==oldView && controller.state.value.viewport?.features?.isNotEmpty()==true}
            compose.onNodeWithText("Voir les lieux de la zone affichée (1)").performScrollTo().performClick()
            compose.onNodeWithText("SYNTHETIC source").performScrollTo().assertIsDisplayed()
            assertEquals(24,calls);assertEquals(1,saves)
            assertNull(controller.state.value.error)
            // Modifier le tracé invalide sa couverture, sans télécharger ni effacer la carte précédente.
            val changed = route.copy(points = listOf(a, RouteMath.destination(a, 2500.0, 90.0)))
            compose.runOnIdle { controller.select(changed) }
            compose.awaitOrDump("Ancienne carte reconnue après modification",15000) { !controller.state.value.busy && controller.state.value.outdated }
            compose.onNodeWithTag("offline-update").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("offline-open-original").performScrollTo().performClick()
            compose.awaitOrDump("Retour volontaire au tracé réellement conservé",15000) { !controller.state.value.busy && controller.state.value.route == route && !controller.state.value.outdated }
            assertEquals(route, controller.state.value.manifest!!.route)
            assertEquals(24,calls);assertEquals(1,saves)
            // La confirmation vise les cartes seulement, jamais une sortie mesurée ou le parcours prévu.
            compose.onNodeWithText("Supprimer la zone SYNTHETIC Ceillac").performScrollTo().performClick()
            compose.onNodeWithText("Le parcours prévu conservé dans Mes parcours reste disponible. La carte devra être téléchargée à nouveau.").assertIsDisplayed()
            compose.onNodeWithText("Conserver").performClick()
            assertEquals(route, controller.state.value.route)
            assertEquals(route, controller.state.value.manifest!!.route)
            assertEquals(24,calls);assertEquals(1,saves)
            compose.onNodeWithTag("route-map").performScrollTo()
            val out=File("/tmp/ps-run51-offline-map.png")
            out.outputStream().use {compose.onNodeWithTag("route-map").captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        } finally {
            val closingController=controller
            val closingScope=scope
            try {
                compose.repositoryFixture {
                    withContext(Dispatchers.Main.immediate) {
                        closingController.stopAndJoin()
                        closingScope.cancel()
                        closingScope.coroutineContext[Job]!!.join()
                    }
                }
            } finally {dir.deleteRecursively()}
        }
    }
}
