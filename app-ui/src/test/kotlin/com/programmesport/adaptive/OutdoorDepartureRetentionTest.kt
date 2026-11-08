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
    private val urls = mutableListOf<String>()
    private val externalMaps = mutableListOf<String>()

    @After fun close() {
        controller?.cancel()
        scope?.cancel()
    }

    @Test fun theMainItineraryPanelStartsWithTwoFieldsInsteadOfTheAdvancedTools() {
        open(withPlanner = false) { "{}" }
        compose.onNodeWithTag("outdoor-primary").performClick()
        // Exercise the real default panel, without the compatibility helper for advanced journeys.
        compose.onNodeWithText("Expéditions et carnet").assertDoesNotExist()
        compose.onNodeWithText("Importer un fichier GPX").assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasText("Départ")).assertIsDisplayed()
        compose.onNode(hasSetTextAction() and hasText("Arrivée")).assertIsDisplayed()
        compose.onNodeWithText("+ Ajouter une étape").assertExists()
        compose.onNodeWithText("À pied").assertExists()
        compose.onNodeWithText("Commencer").assertExists()
        compose.onNodeWithText("Enregistrer").assertExists()
        compose.onNodeWithContentDescription("Plus d’options d’itinéraire").performClick()
        compose.onNodeWithText("Circuit ou aller-retour").assertExists()
        compose.onNodeWithText("Préparer la carte sans réseau").assertExists()
        compose.onNodeWithText("Importer un parcours").assertExists()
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
        compose.onNode(rows and hasText("Guillestre", substring = false)).performClick()
        compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
        assertTrue(controller!!.state.value.routes.isEmpty())
        assertTrue(urls.none { it.contains("itineraire") })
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
        compose.onNodeWithTag("outdoor-place-place-0").performScrollTo().performClick()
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
        compose.onNodeWithTag("outdoor-place-place-0").performScrollTo().performClick()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        compose.onNodeWithTag("route-shape-POINT_TO_POINT").performScrollTo().performClick()
        compose.onNodeWithTag("route-departure-line").performScrollTo().assertTextContains("12 rue de la Gare", substring = true)
        compose.onNodeWithText("Ajouter l’arrivée").performScrollTo().performClick()
        search("Mairie", "Rechercher l’arrivée")
        compose.onNodeWithTag("outdoor-place-place-0").performScrollTo().performClick()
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

    @Test fun usingASearchedCommuneAsDepartureStillRequiresAManualPoint() {
        open(withPlanner=false) { """{"status":"OK","results":[{"x":5.3698,"y":43.2965,"fulltext":"Marseille","city":"Marseille","country":"PositionOfInterest","kind":"commune","poiType":["commune"]}]}""" }
        val before=compose.repositoryFixture {app.repo.backup().entries}
        compose.onNodeWithTag("outdoor-search").performClick()
        compose.onNodeWithTag("outdoor-search-field").performTextInput("Marseille")
        val result=hasText("Marseille",substring=true) and hasClickAction() and hasAnyAncestor(hasTestTag("outdoor-search-results"))
        compose.awaitOrDump("actual commune search result") {compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(result).performClick()
        compose.onNodeWithTag("outdoor-search-place-start").performClick()
        compose.onNodeWithText("Touche la carte pour placer le point").assertExists()
        compose.onNodeWithTag("outdoor-sheet").assertDoesNotExist()
        assertEquals(before,compose.repositoryFixture {app.repo.backup().entries})
        compose.onNodeWithTag("map-gestures").performTouchInput {click(center)}
        compose.onNodeWithText("Confirmer").performClick()
        compose.onNodeWithTag("retained-departure").performScrollTo().assertTextContains("Marseille",substring=true)
        assertTrue(controller!!.state.value.routes.isEmpty())
        assertEquals(before,compose.repositoryFixture {app.repo.backup().entries})
    }

    @Test fun anImpreciseCommuneIsNotStoredAsTheDeparture() {
        open { feature("Annecy", "Annecy", 6.13, 45.9, "municipality", "commune") }
        search("Annecy", "Rechercher le départ")
        compose.onNodeWithTag("outdoor-place-place-0").performScrollTo().performClick()
        compose.onNodeWithTag("place-confirm").assertDoesNotExist()
        compose.onNodeWithTag("place-on-map").assertExists()
        compose.onNodeWithTag("retained-departure").performScrollTo().assertTextEquals("Aucun départ retenu")
    }

    private lateinit var app: AppModel

    private fun search(query: String, action: String) {
        compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse")).performScrollTo().performTextReplacement(query)
        compose.onNodeWithText(action).performScrollTo().performClick()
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
        }) { MaterialTheme { Surface { RoutePlannerScreen(app, snapshot, null, "Retour", {}, routeController) } } } }
        if(withPlanner) openOutdoorPlannerForTest(compose)
    }

    private fun feature(name: String, city: String, lon: Double, lat: Double, type: String, category: String?): String {
        val cats = if (category == null) "" else ""","category":["$category"]"""
        return """{"features":[{"geometry":{"type":"Point","coordinates":[$lon,$lat]},"properties":{"name":"$name","city":"$city","type":"$type","_type":"poi"$cats}}]}"""
    }
}
