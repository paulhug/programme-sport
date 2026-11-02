package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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

    @After fun close() {
        controller?.cancel()
        scope?.cancel()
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

    private fun open(body: (String) -> String) {
        urls.clear()
        app = AppModel(ApplicationProvider.getApplicationContext())
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        controller = RouteController(scope!!, RouteService(body))
        val snapshot = runBlocking {
            app.repo.reset()
            app.repo.put("settings", "preferences", Codec.json.encodeToString(Settings()))
            Snapshot(app.repo.current(), true)
        }
        val routeController = controller!!
        compose.setContent { MaterialTheme { Surface { RoutePlannerScreen(app, snapshot, null, "Retour", {}, routeController) } } }
        openOutdoorPlannerForTest(compose)
    }

    private fun feature(name: String, city: String, lon: Double, lat: Double, type: String, category: String?): String {
        val cats = if (category == null) "" else ""","category":["$category"]"""
        return """{"features":[{"geometry":{"type":"Point","coordinates":[$lon,$lat]},"properties":{"name":"$name","city":"$city","type":"$type","_type":"poi"$cats}}]}"""
    }
}
