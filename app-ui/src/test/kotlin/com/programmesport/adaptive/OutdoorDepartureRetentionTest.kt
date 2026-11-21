package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Codec
import com.programmesport.RouteController
import com.programmesport.RouteService
import com.programmesport.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A selected place must remain visible as the departure. Robolectric draws the canvas map;
 * the Galaxy uses MapLibre, so this does not claim a physical tile inspection.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class OutdoorDepartureRetentionTest {
    @get:Rule val compose = createComposeRule()
    private var scope: CoroutineScope? = null
    private var controller: RouteController? = null
    private lateinit var back: androidx.activity.OnBackPressedDispatcher
    private val urls = mutableListOf<String>()
    private val externalMaps = mutableListOf<String>()

    @After fun close() {
        controller?.cancel()
        scope?.cancel()
    }

    @Test fun theMainItineraryPanelStartsWithTwoFieldsInsteadOfTheAdvancedTools() {
        open(withPlanner = false) { "{}" }
        compose.outdoorPrimary().performClick()
        // Exercise the real default panel, without the compatibility helper for advanced journeys.
        compose.onNodeWithText("Expéditions et carnet").assertDoesNotExist()
        compose.onNodeWithText("Importer un fichier GPX").assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasText("Départ")).assertIsDisplayed()
        compose.onNode(hasSetTextAction() and hasText("Arrivée")).assertIsDisplayed()
        compose.onNodeWithText("+ Ajouter une étape").assertExists()
        compose.onNodeWithText("À pied").assertExists()
        compose.onNodeWithText("Sortie libre").assertExists()
        // b0c66c7d7 : sans parcours calculé, plus de bouton « Enregistrer » grisé ; il n'apparaît qu'avec un parcours.
        compose.onNodeWithText("Enregistrer").assertDoesNotExist()
        compose.onNodeWithContentDescription("Plus d’options d’itinéraire").performClick()
        compose.onNodeWithText("Circuit ou aller-retour").assertExists()
        compose.onNodeWithText("Préparer la carte sans réseau").assertExists()
        compose.onNodeWithText("Importer un parcours").assertExists()
    }

    @Test fun theItineraryPanelCanAlwaysBeReducedBackToTheFreeMap() {
        open(withPlanner = false) { "{}" }
        compose.outdoorPrimary().performClick()
        compose.onNodeWithTag("outdoor-panel-close").assertExists()
        compose.onNodeWithTag("outdoor-panel-minimize").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("outdoor-panel-close").assertDoesNotExist()
        compose.outdoorPrimary().assertExists()
    }

    @Test fun placeSearchShowsAtMostFiveRealPlacesWithOneGuillestreBeforeStreets() {
        val completions = listOf(
            "rue des Écoles, Guillestre" to 6.648,
            "Guillestre, 05600 Guillestre — Guillestre, 05600, France" to 6.649,
            "Guillestre, Hautes-Alpes, France" to 6.64901,
            "Guillestre" to 6.64902,
            "Ceillac" to 6.77,
            "Embrun" to 6.50,
            "Briançon" to 6.64,
            "Gap" to 6.08,
        ).mapIndexed { i, (name, x) ->
            val city = if (i < 4) "Guillestre" else name
            val kind = if (i == 0) "rue" else "commune"
            """{"x":$x,"y":44.66,"fulltext":"$name","city":"$city","country":"PositionOfInterest","kind":"$kind","poiType":["$kind"]}"""
        }.joinToString(",")
        open(withPlanner = false) { url -> urls += url; """{"status":"OK","results":[$completions]}""" }
        compose.onNodeWithTag("outdoor-search").performClick()
        compose.onNodeWithTag("outdoor-search-field").performTextInput("guillestre")
        compose.awaitOrDump("the actual provider results have reached the host") { controller!!.state.value.places.size >= 6 }
        val rows = hasClickAction() and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        val actual = compose.onAllNodes(rows).fetchSemanticsNodes()
        assertTrue("Five real places at most, not ${actual.size} duplicated provider rows", actual.size <= 5)
        compose.onAllNodes(rows and hasText("Guillestre", substring = false)).assertCountEquals(1)
        val first = actual.minByOrNull { it.boundsInRoot.top }!!
        assertTrue("The commune leads the real displayed list", first.config[androidx.compose.ui.semantics.SemanticsProperties.Text].any { it.text == "Guillestre" })
        compose.onNode(rows and hasText("Ceillac", substring = false)).performClick()
        compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-search").performClick()
        val recent = compose.onAllNodes(rows).fetchSemanticsNodes().minByOrNull { it.boundsInRoot.top }!!
        assertTrue("The last chosen place leads the next list", recent.config[androidx.compose.ui.semantics.SemanticsProperties.Text].any { it.text == "Ceillac" })
        compose.onNodeWithTag("outdoor-search-close").performClick()
        assertTrue(controller!!.state.value.routes.isEmpty())
        assertTrue(urls.none { it.contains("itineraire") })
    }

    @Test fun reopeningAKnownGpsRouteAfterAManualDepartureDoesNotSendGpsToAutocomplete() {
        val application=ApplicationProvider.getApplicationContext<TestSportApplication>()
        org.robolectric.Shadows.shadowOf(application).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION)
        val providers=org.robolectric.Shadows.shadowOf(application.getSystemService(android.location.LocationManager::class.java))
        providers.setLocationEnabled(true)
        providers.setProviderEnabled(android.location.LocationManager.GPS_PROVIDER,true)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
        val gps=com.programmesport.GeoPoint(45.0,6.0)
        val manual=com.programmesport.GeoPoint(45.004,6.002)
        val edited=com.programmesport.GeoPoint(45.008,6.004)
        open(withPlanner=false) {url->
            urls+=url
            val decoded=java.net.URLDecoder.decode(url,"UTF-8")
            when {
                "geocodage" in url -> {
                    val name=if("RueC" in decoded)"RueC" else "RueB"
                    val point=if(name=="RueC")edited else manual
                    """{"status":"OK","results":[{"x":${point.lon},"y":${point.lat},"fulltext":"$name","city":"Ceillac","type":"housenumber","kind":"adresse"}]}"""
                }
                "altimetrie" in url -> throw java.io.IOException("SYNTHETIC optional relief absent")
                else -> {
                    fun point(key:String):com.programmesport.GeoPoint {
                        val pair=Regex("[?&]$key=([^&]+)").find(decoded)!!.groupValues[1].split(',').map(String::toDouble)
                        return com.programmesport.GeoPoint(pair[1],pair[0])
                    }
                    val a=point("start");val b=point("end")
                    """{"profile":"pedestrian","distance":${com.programmesport.RouteMath.distance(a,b)},"geometry":{"type":"LineString","coordinates":[[${a.lon},${a.lat}],[${b.lon},${b.lat}]]}}"""
                }
            }
        }
        compose.onNodeWithTag("outdoor-locate").performClick()
        compose.awaitOrDump("the real location session is subscribed") {providers.requestLocationUpdateListeners.isNotEmpty()}
        compose.runOnIdle {providers.simulateLocation(android.location.LocationManager.GPS_PROVIDER,
            android.location.Location(android.location.LocationManager.GPS_PROVIDER).apply {
                latitude=gps.lat;longitude=gps.lon;accuracy=5f;time=System.currentTimeMillis()
                elapsedRealtimeNanos=android.os.SystemClock.elapsedRealtimeNanos()
            })}
        compose.outdoorPrimary().performClick()
        compose.awaitOrDump("a real fresh GPS fix populates the departure") {
            compose.onAllNodes(hasTestTag("route-departure-field") and hasText("Ma position",substring=true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("route-arrival-field").performScrollTo().performTextReplacement("RueB")
        val result=hasClickAction() and hasText("RueB") and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("the real public address completion is available") {compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(result).performClick()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        fun awaitRoute(origin:com.programmesport.GeoPoint) {
            compose.awaitOrDump("the actual itinerary has the expected departure") {
                val selected=controller!!.state.value.selected
                !controller!!.state.value.loading && selected!=null && selected.origin==origin && selected.waypoints.lastOrNull()?.point==manual
            }
        }
        awaitRoute(gps)
        val saved=controller!!.state.value.selected!!
        compose.onNodeWithTag("outdoor-save").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("the GPS-origin itinerary is committed") {
            !app.busy.value && runBlocking(Dispatchers.IO) {app.repo.route(saved.id)}!=null
        }
        compose.onNodeWithTag("route-departure-field").performScrollTo().performTextReplacement("RueC")
        val editedResult=hasClickAction() and hasText("RueC") and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("the new departure is a real public address") {compose.onAllNodes(editedResult).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(editedResult).performClick()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        awaitRoute(edited)
        compose.onNodeWithContentDescription("Plus d’options d’itinéraire").performClick()
        compose.onNodeWithText("Circuit ou aller-retour").performClick()
        compose.onNodeWithText("${saved.name} · ${com.programmesport.number(saved.distanceM/1000)} km").performScrollTo().performClick()
        awaitRoute(gps)
        compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse"))
            .performScrollTo().performTextReplacement("ProbeSavedGps")
        // Selecting a public result closes its overlay and disables suggestions.
        // Opt in again through the advanced editor's actual Switch, not its text label.
        val suggestionLabel=compose.onNodeWithText("Suggestions en ligne pendant la saisie")
            .performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val suggestionSwitch=isToggleable() and SemanticsMatcher("switch beside the suggestions label") {node->
            val bounds=node.boundsInRoot
            bounds.top<suggestionLabel.bottom && bounds.bottom>suggestionLabel.top
        }
        compose.onNode(suggestionSwitch).assertIsOff().performClick()
        compose.onNode(suggestionSwitch).assertIsOn()
        compose.awaitOrDump("the actual post-reopen autocomplete request") {
            urls.any {"text=ProbeSavedGps" in java.net.URLDecoder.decode(it,"UTF-8")}
        }
        val request=urls.last {"text=ProbeSavedGps" in java.net.URLDecoder.decode(it,"UTF-8")}
        assertTrue("Reopening a known GPS-origin route must not publish its coordinates as autocomplete bias",
            !java.net.URLDecoder.decode(request,"UTF-8").contains("lonlat="))
    }

    @Test fun reversingAGpsDepartureUsesTheManualBiasAndDoubleReverseStillProtectsGps() {
        val application=ApplicationProvider.getApplicationContext<TestSportApplication>()
        org.robolectric.Shadows.shadowOf(application).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION)
        val providers=org.robolectric.Shadows.shadowOf(application.getSystemService(android.location.LocationManager::class.java))
        providers.setLocationEnabled(true)
        providers.setProviderEnabled(android.location.LocationManager.GPS_PROVIDER,true)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
        val gps=com.programmesport.GeoPoint(45.0,6.0)
        val manual=com.programmesport.GeoPoint(45.004,6.002)
        open(withPlanner=false) {url->
            urls+=url
            val decoded=java.net.URLDecoder.decode(url,"UTF-8")
            when {
                "geocodage" in url -> """{"status":"OK","results":[{"x":${manual.lon},"y":${manual.lat},"fulltext":"RueB","city":"Ceillac","type":"housenumber","kind":"adresse"}]}"""
                "altimetrie" in url -> throw java.io.IOException("SYNTHETIC optional relief absent")
                else -> {
                    fun point(key:String):com.programmesport.GeoPoint {
                        val pair=Regex("[?&]$key=([^&]+)").find(decoded)!!.groupValues[1].split(',').map(String::toDouble)
                        return com.programmesport.GeoPoint(pair[1],pair[0])
                    }
                    val a=point("start");val b=point("end")
                    """{"profile":"pedestrian","distance":${com.programmesport.RouteMath.distance(a,b)},"geometry":{"type":"LineString","coordinates":[[${a.lon},${a.lat}],[${b.lon},${b.lat}]]}}"""
                }
            }
        }
        compose.onNodeWithTag("outdoor-locate").performClick()
        compose.awaitOrDump("the real location session is subscribed") {providers.requestLocationUpdateListeners.isNotEmpty()}
        compose.runOnIdle {providers.simulateLocation(android.location.LocationManager.GPS_PROVIDER,
            android.location.Location(android.location.LocationManager.GPS_PROVIDER).apply {
                latitude=gps.lat;longitude=gps.lon;accuracy=5f;time=System.currentTimeMillis()
                elapsedRealtimeNanos=android.os.SystemClock.elapsedRealtimeNanos()
            })}
        compose.outdoorPrimary().performClick()
        compose.awaitOrDump("a real fresh GPS fix populates the departure") {
            compose.onAllNodes(hasTestTag("route-departure-field") and hasText("Ma position",substring=true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("route-arrival-field").performScrollTo().performTextReplacement("RueB")
        val result=hasClickAction() and hasText("RueB") and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("the real public address completion is available") {compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(result).performClick()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        fun awaitRoute(a:com.programmesport.GeoPoint,b:com.programmesport.GeoPoint) {
            compose.awaitOrDump("the route has the actual displayed endpoints") {
                val selected=controller!!.state.value.selected
                !controller!!.state.value.loading && selected?.origin==a && selected.waypoints.lastOrNull()?.point==b
            }
        }
        fun completion(query:String):String {
            compose.onNodeWithTag("route-departure-field").performScrollTo().performTextReplacement(query)
            compose.awaitOrDump("actual autocomplete request $query") {urls.any {"text=$query" in java.net.URLDecoder.decode(it,"UTF-8")}}
            return urls.last {"text=$query" in java.net.URLDecoder.decode(it,"UTF-8")}.let {java.net.URLDecoder.decode(it,"UTF-8")}
        }
        awaitRoute(gps,manual)
        compose.onNodeWithTag("route-reverse").performScrollTo().performClick()
        awaitRoute(manual,gps)
        assertTrue("The manually selected new departure must bias autocomplete",completion("ProbeOne").contains("lonlat=${manual.lon},${manual.lat}"))
        compose.onNodeWithTag("outdoor-search-close").performClick()
        compose.onNodeWithTag("route-reverse").performScrollTo().performClick()
        awaitRoute(gps,manual)
        assertTrue("A double inversion must not send the original GPS point as search bias",!completion("ProbeTwo").contains("lonlat="))
    }

    @Test fun simpleItineraryCanBeEnteredReversedEditedAndClearedWithoutMovingTheSheet() {
        val points = mapOf("RueA" to com.programmesport.GeoPoint(45.0, 6.0),
            "RueB" to com.programmesport.GeoPoint(45.004, 6.002), "RueC" to com.programmesport.GeoPoint(45.008, 6.004))
        val requests = mutableListOf<Pair<com.programmesport.GeoPoint, com.programmesport.GeoPoint>>()
        open(withPlanner = false) { url ->
            val decoded = java.net.URLDecoder.decode(url, "UTF-8")
            when {
                "geocodage" in url -> {
                    val name = points.keys.first { it in decoded }; val point = points.getValue(name)
                    """{"status":"OK","results":[{"x":${point.lon},"y":${point.lat},"fulltext":"$name","city":"Ceillac","type":"housenumber","kind":"adresse"}]}"""
                }
                "altimetrie" in url -> throw java.io.IOException("SYNTHETIC optional relief absent")
                else -> {
                    fun point(key: String): com.programmesport.GeoPoint {
                        val pair = Regex("[?&]$key=([^&]+)").find(decoded)!!.groupValues[1].split(',').map(String::toDouble)
                        return com.programmesport.GeoPoint(pair[1], pair[0])
                    }
                    val from = point("start"); val to = point("end"); requests += from to to
                    """{"profile":"pedestrian","distance":${com.programmesport.RouteMath.distance(from,to)},"geometry":{"type":"LineString","coordinates":[[${from.lon},${from.lat}],[${to.lon},${to.lat}]]}}"""
                }
            }
        }
        compose.outdoorPrimary().performClick()
        fun choose(field: String, name: String) {
            compose.onNodeWithTag(field).performScrollTo().performTextReplacement(name)
            val hit = hasClickAction() and hasText(name) and hasAnyAncestor(hasTestTag("outdoor-search-results"))
            compose.awaitOrDump("real address completion $name") { compose.onAllNodes(hit).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hit).performClick()
            compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        }
        choose("route-departure-field", "RueA")
        assertTrue("A departure alone never calculates a route", requests.isEmpty())
        val panelTop = compose.onNodeWithTag("outdoor-sheet").fetchSemanticsNode().boundsInRoot.top
        choose("route-arrival-field", "RueB")
        compose.awaitOrDump("the explicit two-address itinerary is complete") {
            !controller!!.state.value.loading && controller!!.state.value.selected?.waypoints?.lastOrNull()?.point == points.getValue("RueB")
        }
        assertEquals(panelTop.toDouble(), compose.onNodeWithTag("outdoor-sheet").fetchSemanticsNode().boundsInRoot.top.toDouble(), 1.0)
        compose.onNodeWithTag("route-simple-result").performScrollTo().assertTextContains("km", substring = true)
        compose.onNodeWithTag("recording-start").performClick()
        compose.onNodeWithTag("outing-start").assertExists()
        assertTrue("Commencer still requires the existing explicit confirmation", controller!!.state.value.selected != null)
        compose.onNodeWithTag("outing-start-cancel").performScrollTo().performClick()
        compose.onNodeWithTag("outing-start").assertDoesNotExist()
        assertEquals(panelTop.toDouble(), compose.onNodeWithTag("outdoor-sheet").fetchSemanticsNode().boundsInRoot.top.toDouble(), 1.0)
        compose.onNodeWithTag("route-reverse").performScrollTo().performClick()
        compose.awaitOrDump("the reversed route uses the displayed endpoints") {
            val route = controller!!.state.value.selected
            !controller!!.state.value.loading && route != null && route.origin == points.getValue("RueB") && route.waypoints.lastOrNull()?.point == points.getValue("RueA")
        }
        compose.onNodeWithContentDescription("Effacer arrivée").performScrollTo().performClick()
        compose.awaitOrDump("the unsaved itinerary clears with one gesture") { controller!!.state.value.selected == null }
        compose.onNodeWithText("Supprimer ce parcours enregistré ?", useUnmergedTree = true).assertDoesNotExist()
        choose("route-arrival-field", "RueA")
        compose.awaitOrDump("the arrival can be entered again") { !controller!!.state.value.loading && controller!!.state.value.selected != null }
        compose.onNodeWithText("+ Ajouter une étape").performScrollTo().performClick()
        compose.onNodeWithTag("outdoor-search-field").performTextReplacement("RueC")
        val stage = hasClickAction() and hasText("RueC") and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("the intermediate address is received") { compose.onAllNodes(stage).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(stage).performClick()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        compose.awaitOrDump("the intermediate stage precedes the retained arrival") {
            !controller!!.state.value.loading && controller!!.state.value.selected?.waypoints?.map { it.point } == listOf(points.getValue("RueC"), points.getValue("RueA"))
        }
        compose.onAllNodesWithText("Monter").assertCountEquals(0)
        compose.onAllNodesWithText("Descendre").assertCountEquals(0)
        compose.onNodeWithContentDescription("Supprimer l’étape 1").performScrollTo().performClick()
        compose.awaitOrDump("removing a stage retains the actual arrival") {
            !controller!!.state.value.loading && controller!!.state.value.selected?.waypoints?.map { it.point } == listOf(points.getValue("RueA"))
        }
        val retained = controller!!.state.value.selected!!
        compose.onNodeWithTag("outdoor-save").performClick()
        compose.awaitOrDump("the real route save has committed and its operation has finished") {
            !app.busy.value && runBlocking(Dispatchers.IO) { app.repo.route(retained.id) } != null
        }
        fun askToClearSavedRoute() {
            compose.onNodeWithContentDescription("Effacer arrivée").performScrollTo().assertIsEnabled().performClick()
            compose.awaitOrDump("the actual saved-route read offers its confirmation") {
                assertEquals("The saved route must remain selected until confirmation", retained, controller!!.state.value.selected)
                compose.onAllNodesWithText("Supprimer ce parcours enregistré ?", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Supprimer ce parcours enregistré ?", useUnmergedTree = true).assertExists()
        }
        askToClearSavedRoute()
        assertEquals(retained, controller!!.state.value.selected)
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(retained, controller!!.state.value.selected)
        askToClearSavedRoute()
        compose.onNodeWithText("Supprimer", substring = false).assertIsEnabled().performClick()
        compose.awaitOrDump("one confirmation clears the saved itinerary") {
            !app.busy.value && controller!!.state.value.selected == null && runBlocking(Dispatchers.IO) { app.repo.route(retained.id) } == null
        }
        assertEquals("", compose.onNodeWithTag("route-arrival-field").performScrollTo().fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
        assertTrue(runBlocking(Dispatchers.IO) { app.repo.current() }.none { it.kind in setOf("activity", "session") })
    }

    @Test fun confirmedAddressStaysVisibleAndTheLoopRequestUsesIt() {
        open { url ->
            urls += url
            when {
                url.contains("geocodage") -> feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", null)
                else -> "{}"
            }
        }
        compose.onNodeWithTag("retained-departure").performScrollTo().assertTextEquals("Aucun départ retenu")
        search("12 rue de la Gare", "Rechercher le départ")
        compose.onNodeWithTag(exactPlaceFixtureTag(feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", null))).performScrollTo().performClick()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        compose.onNodeWithTag("retained-departure").performScrollTo().assertTextContains("12 rue de la Gare", substring = true)
        compose.onNodeWithTag("route-departure-line").performScrollTo().assertTextContains("12 rue de la Gare", substring = true)
        compose.onNodeWithText("3 · Générer la boucle").performScrollTo().performClick()
        compose.onNodeWithText("Renseigne une distance en kilomètres").assertExists()
        assertTrue(urls.none { it.contains("itineraire") })
        compose.onNode(hasSetTextAction() and hasText("Distance souhaitée (km)")).performScrollTo().performTextReplacement("5")
        compose.onNodeWithText("3 · Générer la boucle").performScrollTo().performClick()
        compose.waitUntil(15_000) { urls.any { it.contains("itineraire") && it.contains("6.78") && it.contains("44.66") } }
        assertTrue(runBlocking { app.repo.current() }.none { it.kind in setOf("route", "activity", "session") })
    }

    @Test fun aMapTapRetainsTheDepartureOnThePlanner() {
        open { "{}" }
        compose.onNodeWithText("Placer le départ").performScrollTo().performClick()
        compose.onNodeWithTag("map-gestures").performTouchInput {
            click(Offset(width * .45f, height * .5f))
        }
        compose.onNodeWithText("Confirmer").performClick()
        compose.onNodeWithTag("retained-departure").performScrollTo().assertTextContains("Départ choisi sur la carte", substring = true)
        compose.onNodeWithText("Choisis ton départ", substring = true).assertDoesNotExist()
    }

    @Test fun pointToPointAndTrekKeepTheConfirmedDepartureAndTheirStage() {
        open { url ->
            when {
                url.contains("Gare") -> feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", null)
                url.contains("Mairie") -> feature("Mairie", "Ceillac", 6.79, 44.67, "poi", "mairie")
                else -> """{"features":[]}"""
            }
        }
        search("12 rue de la Gare", "Rechercher le départ")
        compose.onNodeWithTag(exactPlaceFixtureTag(feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", null))).performScrollTo().performClick()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        compose.onNodeWithTag("route-shape-POINT_TO_POINT").performScrollTo().performClick()
        compose.onNodeWithTag("route-departure-line").performScrollTo().assertTextContains("12 rue de la Gare", substring = true)
        compose.onNodeWithText("Ajouter l’arrivée").performScrollTo().performClick()
        search("Mairie", "Rechercher l’arrivée")
        compose.onNodeWithTag(exactPlaceFixtureTag(feature("Mairie", "Ceillac", 6.79, 44.67, "poi", "mairie"))).performScrollTo().performClick()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        compose.onNodeWithText("1. Mairie", substring = true).performScrollTo().assertExists()
        compose.onNodeWithTag("retained-departure").performScrollTo().assertTextContains("12 rue de la Gare", substring = true)
        compose.onNodeWithTag("route-shape-ORDERED").performScrollTo().performClick()
        compose.onNodeWithText("1. Mairie", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("La dernière étape est l’arrivée.", substring = true).assertExists()
        compose.onNodeWithTag("route-departure-line").assertTextContains("12 rue de la Gare", substring = true)
    }

    @Test fun placeSearchCentersTheMapWithoutOpeningThePlannerOrChangingDeparture() {
        open(withPlanner=false) { url ->
            urls += url
            if(url.contains("/geocodage/completion/")) """{"status":"OK","results":[{"x":5.3698,"y":43.2965,"fulltext":"Marseille","city":"Marseille","country":"PositionOfInterest","kind":"commune","poiType":["commune"]}]}""" else "{}"
        }
        val before=compose.repositoryFixture {app.repo.backup().entries}
        compose.onNodeWithTag("outdoor-search").performClick()
        compose.onNodeWithTag("outdoor-search-field").performTextInput("Marseille")
        val result=hasText("Marseille",substring=true) and hasClickAction() and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("actual place search result") {compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(result).performClick()
        compose.onNodeWithTag("outdoor-search-overlay").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
        compose.onNodeWithTag("outing").assertDoesNotExist()
        assertTrue(controller!!.state.value.routes.isEmpty())
        org.junit.Assert.assertNull(controller!!.state.value.selected)
        org.junit.Assert.assertNull(org.robolectric.Shadows.shadowOf(app.getApplication<android.app.Application>()).nextStartedService)
        assertTrue(urls.none {it.contains("itineraire")})
        assertEquals(before,compose.repositoryFixture {app.repo.backup().entries})

        // Read the real map camera through its existing external-viewer action. No
        // test camera/renderer or retained departure is substituted for the selected city.
        compose.onNodeWithTag("outdoor-layers-button").performClick()
        compose.onNodeWithTag("map-about").performScrollTo().performClick()
        compose.onNodeWithText("Topo 25 · ouvrir chez IGN ↗").performScrollTo().performClick()
        compose.awaitOrDump("external viewer receives the searched map center") {externalMaps.isNotEmpty()}
        val center=android.net.Uri.parse(externalMaps.last()).getQueryParameter("c")!!.split(',').map(String::toDouble)
        assertEquals(5.3698,center[0],0.000001)
        assertEquals(43.2965,center[1],0.000001)
    }

    @Test fun aSearchedPlaceClosesFourWaysAndReopensFromItsRetainedMarker() {
        open(withPlanner = false) { url ->
            urls += url
            if (url.contains("/geocodage/completion/"))
                """{"status":"OK","results":[{"x":4.8357,"y":45.764,"fulltext":"Lyon","city":"Lyon","country":"PositionOfInterest","kind":"commune","poiType":["commune"]}]}"""
            else "{}"
        }
        val before = compose.repositoryFixture { app.repo.backup().entries }
        fun chooseLyon() {
            compose.onNodeWithTag("outdoor-search").performClick()
            compose.onNodeWithTag("outdoor-search-field").performTextInput("Lyon")
            val result = hasText("Lyon", substring = true) and hasClickAction() and
                hasAnyAncestor(hasTestTag("outdoor-search-results"))
            compose.awaitOrDump("the searched city is selectable") {
                compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNode(result).performClick()
            compose.onNodeWithTag("outdoor-search-place").performScrollTo().assertIsDisplayed()
        }
        fun reopenFromTheMarker() {
            compose.onNodeWithTag("outdoor-search-place").assertDoesNotExist()
            compose.onNodeWithTag("outdoor-search-marker").performScrollTo().assertIsDisplayed()
                .performTouchInput { click(center) }
            compose.onNodeWithTag("outdoor-search-place").performScrollTo().assertIsDisplayed()
        }
        chooseLyon()
        val card = compose.onNodeWithTag("outdoor-search-place").fetchSemanticsNode().boundsInRoot
        val map = compose.onNodeWithTag("map-gestures").fetchSemanticsNode().boundsInRoot
        // L'action du bas telle qu'elle est affichée : l'action principale, ou le bouton rond replié qui la porte.
        val primary = (if (compose.onAllNodesWithTag("outdoor-primary").fetchSemanticsNodes().isNotEmpty()) compose.onNodeWithTag("outdoor-primary")
            else compose.onNodeWithTag("outdoor-more")).fetchSemanticsNode().boundsInRoot
        assertTrue("The place notice sits at the bottom of the map", card.top > map.center.y)
        assertTrue("The place notice does not cover the route action", card.bottom <= primary.top)
        val route = compose.onNodeWithTag("outdoor-search-place-route").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val start = compose.onNodeWithTag("outdoor-search-place-start").performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("The two actions share a single row", kotlin.math.abs(route.top-start.top) < 2f)
        compose.onNodeWithTag("outdoor-search-place-point").assertDoesNotExist()
        compose.onNodeWithTag("map-gestures").performTouchInput {
            click(Offset(width*.1f, height*.35f))
        }
        reopenFromTheMarker()
        compose.onNodeWithTag("map-gestures").performTouchInput {
            swipe(Offset(width*.2f, height*.35f), Offset(width*.4f, height*.35f), durationMillis=300)
        }
        reopenFromTheMarker()
        compose.runOnIdle { back.onBackPressed() }
        reopenFromTheMarker()
        compose.onNodeWithTag("outdoor-search-place-dismiss").performClick()
        reopenFromTheMarker()
        compose.onNodeWithTag("outdoor-search-place").performTouchInput {
            swipeUp(startY=height-8f, endY=0f, durationMillis=300)
        }
        reopenFromTheMarker()
        chooseLyon()
        compose.onNodeWithTag("outdoor-search-place-dismiss").performClick()
        compose.onNodeWithTag("outdoor-search-place").assertDoesNotExist()
        compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
        compose.onNodeWithTag("outing").assertDoesNotExist()
        assertTrue(controller!!.state.value.routes.isEmpty())
        org.junit.Assert.assertNull(controller!!.state.value.selected)
        assertTrue(urls.none { it.contains("itineraire") })
        assertEquals(before, compose.repositoryFixture { app.repo.backup().entries })
    }

    @Test fun usingASearchedCommuneAsDepartureStillRequiresAManualPoint() {
        open(withPlanner=false) { """{"status":"OK","results":[{"x":5.3698,"y":43.2965,"fulltext":"Marseille","city":"Marseille","country":"PositionOfInterest","kind":"commune","poiType":["commune"]}]}""" }
        val before=compose.repositoryFixture {app.repo.backup().entries}
        compose.onNodeWithTag("outdoor-search").performClick()
        compose.onNodeWithTag("outdoor-search-field").performTextInput("Marseille")
        val result=hasText("Marseille",substring=true) and hasClickAction() and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("actual commune search result") {compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(result).performClick()
        compose.onNodeWithTag("outdoor-search-place-start").performClick()
        compose.onNodeWithText("« Marseille » désigne une commune entière, pas un point précis. Touche la carte pour placer le départ exact.").assertExists()
        compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
        assertEquals(before,compose.repositoryFixture {app.repo.backup().entries})
        compose.onNodeWithTag("map-gestures").performTouchInput {click(center)}
        compose.onNodeWithText("Confirmer").performClick()
        compose.onNodeWithTag("route-departure-field").performScrollTo().assertTextContains("Marseille",substring=true)
        assertTrue(controller!!.state.value.routes.isEmpty())
        assertEquals(before,compose.repositoryFixture {app.repo.backup().entries})
    }

    @Test fun choosingACommuneInADepartureFieldFramesItsManualPointAtThatCommune() {
        open(withPlanner = false) { url ->
            val lyon = "Lyon" in java.net.URLDecoder.decode(url, "UTF-8")
            val name = if (lyon) "Lyon" else "Marseille"
            val x = if (lyon) 4.8357 else 5.3698; val y = if (lyon) 45.764 else 43.2965
            """{"status":"OK","results":[{"x":$x,"y":$y,"fulltext":"$name","city":"$name","country":"PositionOfInterest","kind":"commune","poiType":["commune"]}]}"""
        }
        val before = compose.repositoryFixture { app.repo.backup().entries }
        // An earlier native journey may have retained Marseille. Establish another real camera first.
        compose.onNodeWithTag("outdoor-search").performClick()
        compose.onNodeWithTag("outdoor-search-field").performTextInput("Lyon")
        val lyon = hasText("Lyon", substring = true) and hasClickAction() and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("the initial distinct camera destination is received") { compose.onAllNodes(lyon).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(lyon).performClick()
        compose.outdoorPrimary().performClick()
        compose.onNodeWithTag("route-departure-field").performTextReplacement("Marseille")
        val result = hasText("Marseille", substring = true) and hasClickAction() and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("the field receives the real commune result") { compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(result).performClick()
        compose.onNodeWithTag("place-confirm").assertDoesNotExist()
        compose.onNodeWithTag("place-on-map").performScrollTo().performClick()
        compose.onNodeWithText("« Marseille » désigne une commune entière, pas un point précis. Touche la carte pour placer le départ exact.").assertExists()
        // Read the actual camera, without admitting the imprecise provider point or substituting a test renderer.
        compose.onNodeWithTag("outdoor-layers-button").performClick()
        compose.onNodeWithTag("map-about").performScrollTo().performClick()
        compose.onNodeWithText("Topo 25 · ouvrir chez IGN ↗").performScrollTo().performClick()
        compose.awaitOrDump("the field choice frames the manual placement camera") { externalMaps.isNotEmpty() }
        val center = android.net.Uri.parse(externalMaps.last()).getQueryParameter("c")!!.split(',').map(String::toDouble)
        assertEquals(5.3698, center[0], 0.000001)
        assertEquals(43.2965, center[1], 0.000001)
        assertTrue(controller!!.state.value.routes.isEmpty())
        assertEquals(before, compose.repositoryFixture { app.repo.backup().entries })
    }

    @Test fun anImpreciseCommuneIsNotStoredAsTheDeparture() {
        open { feature("Annecy", "Annecy", 6.13, 45.9, "municipality", "commune") }
        search("Annecy", "Rechercher le départ")
        compose.onNodeWithTag(exactPlaceFixtureTag(feature("Annecy", "Annecy", 6.13, 45.9, "municipality", "commune"))).performScrollTo().performClick()
        compose.onNodeWithTag("place-confirm").assertDoesNotExist()
        compose.onNodeWithTag("place-on-map").assertExists()
        compose.onNodeWithTag("retained-departure").performScrollTo().assertTextEquals("Aucun départ retenu")
    }

    private lateinit var app: AppModel

    private fun search(query: String, action: String) {
        compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse")).performScrollTo().performTextReplacement(query)
        compose.onNodeWithText(action).performScrollTo().performClick()
    }

    @Test fun aNewResponseWithTheSameNameUsesItsCorrectedCoordinatesInsteadOfTheRecentPlace() {
        var longitude=6.78
        open(withPlanner=false) {feature("Rue du stade","Ceillac",longitude,44.66,"housenumber",null)}
        fun searchAndChoose() {
            compose.onNodeWithTag("outdoor-search").performClick()
            compose.onNodeWithTag("outdoor-search-field").performTextReplacement("stade")
            compose.awaitOrDump("the fresh exact provider point is published") {
                !controller!!.state.value.loading && controller!!.state.value.places.any {it.point.lon==longitude}
            }
            compose.onNode(hasClickAction() and hasText("Rue du stade") and hasAnyAncestor(hasTestTag("outdoor-search-results"))).performClick()
        }
        searchAndChoose()
        assertEquals(6.78,app.routePlannerPrivateDraft.current.map.place.value!!.point.lon,0.0)
        longitude=6.7801 // same received name/group, corrected exact provider position
        searchAndChoose()
        assertEquals(6.7801,app.routePlannerPrivateDraft.current.map.place.value!!.point.lon,0.0)
        compose.onNodeWithTag("outdoor-search-place-start").performClick()
        assertEquals("6.7801",app.routePlannerPrivateDraft.current.lon.value)
        assertTrue(controller!!.state.value.routes.isEmpty())
        assertTrue(externalMaps.isEmpty())
    }

    @Test fun oldResultAndCloseCallbacksCannotChooseOrCloseTheNewSearchEvenWithTheSameLabel() {
        var longitude=6.78
        open(withPlanner=false) {feature("Rue du stade","Ceillac",longitude,44.66,"housenumber",null)}
        compose.onNodeWithTag("outdoor-search").performClick()
        compose.onNodeWithTag("outdoor-search-field").performTextReplacement("stade")
        val row=hasClickAction() and hasText("Rue du stade") and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("the first source row is displayed") {compose.onAllNodes(row).fetchSemanticsNodes().isNotEmpty()}
        val chooseOld=compose.onNode(row).captureApplicationClick()
        val closeOld=compose.onNodeWithTag("outdoor-search-close").captureApplicationClick()
        longitude=6.7801
        compose.onNodeWithTag("outdoor-search-field").performTextReplacement("stade corrigé")
        compose.awaitOrDump("the replacement source has arrived") {
            !controller!!.state.value.loading && controller!!.state.value.places.any {it.point.lon==longitude}
        }
        compose.runOnIdle {chooseOld();closeOld()}
        compose.onNodeWithTag("outdoor-search-overlay").assertExists()
        assertEquals(null,app.routePlannerPrivateDraft.current.map.place.value)
        compose.onNode(row).performClick()
        assertEquals(6.7801,app.routePlannerPrivateDraft.current.map.place.value!!.point.lon,0.0)
        compose.onNodeWithTag("outdoor-search-overlay").assertDoesNotExist()
        assertTrue(controller!!.state.value.routes.isEmpty())
    }

    private fun open(withPlanner:Boolean=true,body: (String) -> String) {
        urls.clear()
        externalMaps.clear()
        app = AppModel(ApplicationProvider.getApplicationContext())
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        controller = RouteController(scope!!, RouteService(body))
        val snapshot = runBlocking {
            app.repo.reset()
            app.repo.put("settings", "preferences", Codec.json.encodeToString(Settings()))
            Snapshot(app.repo.current(), true)
        }
        val routeController = controller!!
        compose.setContent { CompositionLocalProvider(LocalUriHandler provides object:UriHandler {
            override fun openUri(uri:String) {externalMaps += uri}
        }) {
            back = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            MaterialTheme { Surface { RoutePlannerScreen(app, snapshot, null, "Retour", {}, routeController) } } } }
        if(withPlanner) openOutdoorPlannerForTest(compose)
    }

    private fun feature(name: String, city: String, lon: Double, lat: Double, type: String, category: String?): String {
        val cats = if (category == null) "" else ""","category":["$category"]"""
        return """{"features":[{"geometry":{"type":"Point","coordinates":[$lon,$lat]},"properties":{"name":"$name","city":"$city","type":"$type","_type":"poi"$cats}}]}"""
    }
}
