package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Codec
import com.programmesport.GeoPoint
import com.programmesport.RouteController
import com.programmesport.RouteService
import com.programmesport.Settings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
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
 * Chaîne visible : recherche, choix, confirmation, étape.
 * Robolectric. Ni GPS, ni tuile, ni fournisseur réel.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class RoutePlaceChainJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aBlankSearchDoesNotCallTheProvider() {
        var calls = 0
        open({ calls++; error("fournisseur") })
        compose.onNodeWithText("Rechercher le départ").performScrollTo().performClick()
        compose.onNodeWithText("Recherche vide : aucun lieu n’est proposé.").assertExists()
        assertEquals(0, calls)
    }

    @Test fun homonymCommunesStayUnchosenAndAClickDoesNotCreateAStage() {
        open {
            listOf(
                feature("Annecy", "Annecy", 6.13, 45.9, "municipality", "poi", "commune"),
                feature("Annecy", "Nouvelle-Écosse", -63.6, 44.7, "municipality", "poi", "commune"),
            ).joinToString(",")
        }
        search("Annecy")
        compose.onNodeWithTag("place-homonyms").assertExists()
        compose.onNodeWithTag(exactPlaceFixtureTag("""{"features":[${feature("Annecy", "Annecy", 6.13, 45.9, "municipality", "poi", "commune")}]}""")).assertTextContains("Annecy").performScrollTo().performClick()
        compose.onNodeWithTag("place-confirm").assertDoesNotExist()
        compose.onNodeWithText("Ce résultat est imprécis.", substring = true).assertExists()
        compose.onNodeWithText("1. Annecy", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("place-cancel").performScrollTo().performClick()
        compose.onNodeWithText("1. Annecy", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("place-admission").assertDoesNotExist()
    }

    @Test fun anAddressBecomesAStageOnlyAfterConfirmationAndCanBeEdited() {
        open { feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", "address", null) }
        compose.onNodeWithTag("route-shape-POINT_TO_POINT").performScrollTo().performClick()
        compose.onNodeWithText("Ajouter l’arrivée").performScrollTo().performClick()
        searchStep("12 rue de la Gare")
        compose.onNodeWithTag(exactPlaceFixtureTag("""{"features":[${feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", "address", null)}]}""")).performScrollTo().performClick()
        compose.onNodeWithText("1. 12 rue de la Gare", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
        compose.onNodeWithText("1. 12 rue de la Gare — Ceillac, France").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Modifier l’étape 1").performScrollTo().performClick()
        compose.onNodeWithText("Revenir au point de départ").performScrollTo().performClick()
        compose.onNodeWithText("1. 12 rue de la Gare — Ceillac, France").assertExists()
    }

    @Test fun returningToDepartureRetiresArrivalResultsAndTheirRetry() {
        var calls = 0
        open { calls++; feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", "address", null) }
        compose.onNodeWithTag("route-shape-POINT_TO_POINT").performScrollTo().performClick()
        compose.onNodeWithText("Ajouter l’arrivée").performScrollTo().performClick()
        searchStep("12 rue de la Gare")
        compose.onNodeWithTag(exactPlaceFixtureTag("""{"features":[${feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", "address", null)}]}""")).performScrollTo().performClick()
        compose.onNodeWithTag("place-confirm").assertExists()
        compose.onNodeWithText("Revenir au point de départ").performScrollTo().performClick()
        // The old arrival must not become a confirmable departure or a retryable search.
        compose.onNodeWithTag("place-confirm").assertDoesNotExist()
        compose.onNodeWithTag(exactPlaceFixtureTag("""{"features":[${feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", "address", null)}]}""")).assertDoesNotExist()
        compose.onNodeWithTag("route-departure-line").assertTextEquals("Départ · Ceillac")
        compose.runOnIdle { controller!!.retry() }
        compose.runOnIdle { assertEquals(1, calls) }
        assertTrue(runBlocking { app.repo.current() }.none { it.kind in setOf("route", "activity", "session") })
    }

    @Test fun returningToDepartureDiscardsALateArrivalReply() {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        open {
            calls++
            entered.complete(Unit)
            withContext(NonCancellable) { release.await() }
            feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", "address", null)
        }
        try {
            compose.onNodeWithTag("route-shape-POINT_TO_POINT").performScrollTo().performClick()
            compose.onNodeWithText("Ajouter l’arrivée").performScrollTo().performClick()
            searchStep("12 rue de la Gare")
            compose.runOnIdle { assertTrue(entered.isCompleted) }
            compose.onNodeWithText("Revenir au point de départ").performScrollTo().performClick()
        } finally {
            release.complete(Unit)
        }
        compose.waitForIdle()
        compose.onNodeWithTag(exactPlaceFixtureTag("""{"features":[${feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", "address", null)}]}""")).assertDoesNotExist()
        compose.onNodeWithTag("route-departure-line").assertTextEquals("Départ · Ceillac")
        compose.runOnIdle {
            assertTrue(controller!!.state.value.places.isEmpty())
            assertTrue(!controller!!.state.value.loading)
            assertTrue(!controller!!.state.value.canRetry)
            controller!!.retry()
            assertEquals(1, calls)
        }
    }

    @Test fun dismissingPlacesPreservesTheSelectedGeometry() {
        val owner = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var calls = 0
        val routeController = RouteController(owner, RouteService {
            if (it.contains("photon.komoot.io")) return@RouteService """{"features":[]}"""
            calls++
            """{"features":[${feature("12 rue de la Gare", "Ceillac", 6.78, 44.66, "housenumber", "address", null)}]}"""
        })
        val origin = GeoPoint(44.668, 6.777)
        val end = GeoPoint(44.669, 6.778)
        val route = com.programmesport.RunningRoute("retained-route", "Synthetic selected route", origin,
            listOf(origin, end), com.programmesport.RouteMath.distance(origin, end), null, null,
            mode = com.programmesport.RunMode.EASY, computedAt = 1)
        try {
            routeController.showSaved(route)
            routeController.search("12 rue de la Gare", false)
            assertTrue(routeController.state.value.places.isNotEmpty())
            assertTrue(routeController.state.value.canRetry)
            routeController.dismissPlaces()
            assertEquals(route, routeController.state.value.selected)
            assertEquals(listOf(route), routeController.state.value.routes)
            assertTrue(routeController.state.value.places.isEmpty())
            assertTrue(!routeController.state.value.canRetry)
            routeController.retry()
            assertEquals(1, calls)
        } finally { owner.cancel() }
    }

    @Test fun aLakeIsNotTurnedIntoAnExactStageAndCancelCreatesNothing() {
        open { feature("Lac Sainte-Anne", "Ceillac", 6.8117, 44.6168, "poi", "poi", "lac") }
        compose.onNodeWithTag("route-shape-POINT_TO_POINT").performScrollTo().performClick()
        compose.onNodeWithText("Ajouter l’arrivée").performScrollTo().performClick()
        searchStep("Lac Sainte-Anne")
        compose.onNodeWithTag(exactPlaceFixtureTag("""{"features":[${feature("Lac Sainte-Anne", "Ceillac", 6.8117, 44.6168, "poi", "poi", "lac")}]}""")).performScrollTo().performClick()
        compose.onNodeWithText("Ce lieu est une étendue d’eau. Choisis un point de départ sur la rive.").assertExists()
        compose.onNodeWithTag("place-confirm").assertDoesNotExist()
        compose.onNodeWithText("1. Lac Sainte-Anne", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("place-on-map").performScrollTo().performClick()
        compose.onNodeWithText("Touche la carte pour placer", substring = true).assertExists()
        compose.onNodeWithText("1. Lac Sainte-Anne", substring = true).assertDoesNotExist()
        // Nouvelle interface : la pose sur carte ferme le panneau ; on annule d'abord la pose
        // (bouton du bandeau), puis la recherche entière par son bouton réel.
        compose.onNodeWithText("Annuler", substring=false).performClick()
        compose.onNodeWithTag("place-cancel").performScrollTo().performClick()
        compose.onNodeWithTag("place-cancel").assertDoesNotExist()
        compose.onNodeWithText("1. Lac Sainte-Anne", substring = true).assertDoesNotExist()
        assertTrue(runBlocking { app.repo.current() }.none { it.kind in setOf("route", "activity", "session") })
    }

    private lateinit var app: AppModel
    private var scope: CoroutineScope? = null
    private var controller: RouteController? = null

    @After fun close() {
        controller?.cancel()
        scope?.cancel()
    }

    private fun search(query: String) {
        compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse")).performScrollTo().performTextReplacement(query)
        compose.onNodeWithText("Rechercher le départ").performScrollTo().performClick()
    }

    private fun searchStep(query: String) {
        compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse")).performScrollTo().performTextReplacement(query)
        compose.onNodeWithText("Rechercher l’arrivée").performScrollTo().performClick()
    }

    private fun open(body: suspend (String) -> String) {
        app = AppModel(ApplicationProvider.getApplicationContext())
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        // La recherche mondiale part en parallèle de l'IGN : elle ne répond rien ici et ne compte pas comme appel IGN.
        controller = RouteController(scope!!, RouteService { url -> if (url.contains("photon.komoot.io")) """{"features":[]}""" else """{"features":[${body(url)}]}""" })
        val snapshot = runBlocking {
            app.repo.reset()
            app.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(departure = GeoPoint(44.668, 6.777), departureLabel = "Ceillac")))
            Snapshot(app.repo.current(), true)
        }
        val routeController = controller!!
        compose.setContent { MaterialTheme { Surface { RoutePlannerScreen(app, snapshot, null, "Retour", {}, routeController) } } }
        openOutdoorPlannerForTest(compose)
    }

    private fun feature(name: String, city: String, lon: Double, lat: Double, type: String, kind: String, category: String?): String {
        val cats = if (category == null) "" else ""","category":["$category"]"""
        return """{"geometry":{"type":"Point","coordinates":[$lon,$lat]},"properties":{"name":"$name","city":"$city","type":"$type","_type":"$kind"$cats}}"""
    }
}
