package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class RouteItineraryJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun ceillacStopsReorderSurviveRestoreAndCanBecomeOneWayDestination() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService { url->
            val anne=url.contains("Anne")
            """{"features":[{"geometry":{"type":"Point","coordinates":[${if(anne)"6.8117,44.6168" else "6.8055,44.6265"}]},"properties":{"name":"${if(anne)"Lac Sainte-Anne" else "Lac Miroir"}","city":"Ceillac","_type":"poi"}}]}"""
        })
        val snapshot=runBlocking {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(departure=GeoPoint(44.668,6.777),departureLabel="Ceillac")))
            Snapshot(vm.repo.current(),true)
        }
        val restore=StateRestorationTester(compose)
        try {
            restore.setContent { MaterialTheme { Surface { RoutePlannerScreen(vm,snapshot,null,"Retour",{},controller) } } }
        openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("route-shape-ORDERED").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Circuit et aller-retour").performScrollTo().performClick()
            compose.onNodeWithTag("route-shape-CIRCUIT").performScrollTo().performClick()
            fun fixtureTag(name: String): String {
                val point = when (name) {
                    "Lac Sainte-Anne" -> GeoPoint(44.6168,6.8117)
                    "Lac Miroir" -> GeoPoint(44.6265,6.8055)
                    else -> error("Unknown exact synthetic place: $name")
                }
                return "outdoor-place-" + PlaceSearchSelection.key(PlaceResult("$name — Ceillac, France", point, "Ceillac", "poi"))
            }
            fun add(name:String,first:Boolean=false) {
                compose.onNodeWithText(if(first) "Ajouter l’arrivée" else "Ajouter une destination ou étape").performScrollTo().performClick()
                compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse")).performScrollTo().performTextReplacement(name)
                compose.onNodeWithText("Rechercher cette étape").performScrollTo().performClick()
                compose.onNodeWithTag(fixtureTag(name)).performScrollTo().performClick()
                compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
            }
            add("Lac Sainte-Anne",first=true);add("Lac Miroir")
            fun ids()=compose.onAllNodes(SemanticsMatcher("waypoint IDs") {
                it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("waypoint-")==true
            }).fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag] }.toSet()
            val originalIds=ids();assertEquals(2,originalIds.size)
            compose.onNodeWithText("1. Lac Sainte-Anne — Ceillac, France").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Modifier l’étape 1").performScrollTo().performClick()
            restore.emulateSavedInstanceStateRestore()
            compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse")).assertTextContains("Lac Sainte-Anne",substring=true)
            compose.onNodeWithText("Revenir au point de départ").performScrollTo().performClick()
            assertEquals(originalIds,ids())
            compose.onNodeWithText("1. Lac Sainte-Anne — Ceillac, France").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Modifier l’étape 1").performScrollTo().performClick()
            compose.onNode(hasSetTextAction() and hasText("Commune, lac, sommet, refuge ou adresse")).performScrollTo().performTextReplacement("Lac Miroir")
            compose.onNodeWithText("Rechercher cette étape").performScrollTo().performClick()
            compose.onNodeWithTag(fixtureTag("Lac Miroir")).performScrollTo().performClick()
            compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
            compose.onNodeWithText("1. Lac Miroir — Ceillac, France").performScrollTo().assertIsDisplayed()
            restore.emulateSavedInstanceStateRestore()
            assertEquals(originalIds,ids())
            compose.onNodeWithTag("route-undo-waypoints").performScrollTo().performClick()
            compose.onNodeWithText("1. Lac Sainte-Anne — Ceillac, France").performScrollTo().assertIsDisplayed()
            val reorder = compose.onNodeWithContentDescription("Maintenir puis glisser l’étape 2").performScrollTo()
                .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.CustomActions]
            compose.runOnIdle { assertTrue(reorder.single { it.label == "Déplacer avant" }.action()) }
            compose.onNodeWithText("1. Lac Miroir — Ceillac, France").performScrollTo().assertIsDisplayed()
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithText("1. Lac Miroir — Ceillac, France").performScrollTo().assertIsDisplayed()
            assertEquals(originalIds,ids())
            compose.onNodeWithContentDescription("Supprimer l’étape 1").performScrollTo().performClick()
            assertEquals(1,ids().size)
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("route-undo-waypoints").performScrollTo().performClick()
            assertEquals(originalIds,ids())
            compose.onNodeWithContentDescription("Supprimer l’étape 1").performScrollTo().performClick()
            compose.onNodeWithTag("route-shape-ORDERED").performScrollTo().performClick()
            compose.onNodeWithText("1. Lac Sainte-Anne — Ceillac, France").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("La dernière étape est l’arrivée.",substring=true).assertExists()
            assertTrue(runBlocking { vm.repo.current() }.none { it.kind in setOf("route","activity","session") })
        } finally { controller.cancel();scope.cancel() }
    }
}
