package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.search.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlobalSearchIntegrationJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun ready():AppModel {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {vm.repo.reset()}
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Today prêt") {vm.state.value.loaded && compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("find-feature").performClick()
        compose.awaitOrDump("recherche globale") {compose.onAllNodesWithTag("global-search").fetchSemanticsNodes().isNotEmpty()}
        return vm
    }
    private fun type(query:String)=compose.onNode(hasText("Que cherches-tu ?") and hasSetTextAction()).performTextReplacement(query)
    @Test fun backupSearchOpensTheCombinedEntryAndKeepsSeparateExportsFolded() {
        val vm=ready()
        type("sauvegarde")
        compose.awaitOrDump("entrée unique de sauvegarde trouvée") {
            compose.onAllNodesWithTag("global-search-hit-feature-backup").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("global-search-hit-feature-backup").performScrollTo().performClick()
        compose.onNodeWithText("Journal et Santé réunis").assertIsDisplayed()
        compose.onNodeWithTag("unified-backup-create").assertIsDisplayed()
        compose.onNodeWithTag("unified-backup-restore").assertIsDisplayed()
        compose.onNodeWithText("Journal uniquement").assertDoesNotExist()
        compose.onNodeWithText("Santé uniquement").assertDoesNotExist()
        compose.onNodeWithTag("unified-backup-more").performScrollTo().performClick()
        compose.onNodeWithText("Journal uniquement").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Santé uniquement").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("retour à la recherche sauvegarde") {
            compose.onAllNodesWithTag("global-search-hit-feature-backup").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("sauvegarde",vm.globalSearchContext.query)
    }
    @Test fun realExerciseOpensAndBackPreservesTheSearchAndItsFocusContext() {
        val vm=ready();assertFalse(vm.globalSearchContext.personal)
        type("tractions")
        compose.awaitOrDump("traction réelle") {compose.onAllNodesWithTag("global-search-hit-exercise-pullup").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search-hit-exercise-pullup").performScrollTo().performClick()
        compose.awaitOrDump("fiche canonique") {compose.onAllNodesWithTag("global-search").fetchSemanticsNodes().isEmpty() && compose.onAllNodesWithTag("exercise-sheet").fetchSemanticsNodes().isNotEmpty()}
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("retour au contexte") {compose.onAllNodesWithTag("global-search-hit-exercise-pullup").fetchSemanticsNodes().isNotEmpty()}
        assertEquals("tractions",vm.globalSearchContext.query)
        type("développée coucher")
        compose.awaitOrDump("faute proche") {compose.onAllNodesWithTag("global-search-hit-exercise-bench").fetchSemanticsNodes().isNotEmpty()}
        type("programmes")
        compose.awaitOrDump("destination programmes") {compose.onAllNodesWithTag("global-search-hit-feature-programs").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search-hit-feature-programs").performScrollTo().performClick()
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("hub programmes") {compose.onAllNodesWithTag("program-catalog-open-pullup_max").fetchSemanticsNodes().isNotEmpty()}
        compose.openCatalogEntry("pullup_max")
        compose.onNodeWithTag("program-test-pullup_max").performScrollTo().performClick()
        compose.awaitOrDump("test depuis programmes") {compose.onAllNodesWithText("Retour à Programmes").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Voir l’exercice en détail").performScrollTo().performClick()
        compose.awaitOrDump("détail depuis le test") {compose.onAllNodesWithTag("exercise-sheet").fetchSemanticsNodes().isNotEmpty()}
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("retour au test avant le hub") {compose.onAllNodesWithText("Retour à Programmes").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search").assertDoesNotExist()
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("retour au hub avant recherche") {compose.onAllNodesWithTag("space-tab-programs").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search").assertDoesNotExist()
        // Programmes est un sous-onglet de l'espace Entraîner : plus de bouton « Retour », c'est le
        // retour système qui ferme le hub, comme le faisait le bouton.
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("requête programmes conservée") {compose.onAllNodesWithTag("global-search-hit-feature-programs").fetchSemanticsNodes().isNotEmpty()}
        assertEquals("programmes",vm.globalSearchContext.query)
        type("centre synchronisation")
        compose.awaitOrDump("destination synchronisation") {compose.onAllNodesWithTag("global-search-hit-feature-sync").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search-hit-feature-sync").performScrollTo().performClick()
        compose.awaitOrDump("centre ouvert") {compose.onAllNodesWithTag("global-search").fetchSemanticsNodes().isEmpty()}
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("retour de synchronisation") {compose.onAllNodesWithTag("global-search-hit-feature-sync").fetchSemanticsNodes().isNotEmpty()}
        assertEquals("centre synchronisation",vm.globalSearchContext.query)
    }
    @Test fun explicitScopeFreshTombstonesAndSavedRouteOpenTheExactObject() {
        val vm=ready()
        val a=GeoPoint(44.66,6.77)
        val route=RunningRoute("SEARCH_ROUTE_SYNTHETIC","Boucle synthétique des étangs",a,listOf(a,RouteMath.destination(a,400.0,90.0)),400.0,null,null,mode=RunMode.TRAIL,computedAt=1,closed=false,shape=RouteShape.ORDERED)
        compose.repositoryFixture {vm.repo.put("route",route.id,Codec.json.encodeToString(route))}
        type("étangs")
        compose.onNodeWithTag("global-search-hit-route-${route.id}").assertDoesNotExist()
        compose.onNodeWithTag("global-search-personal").performClick()
        compose.awaitOrDump("scope activé") {compose.onAllNodesWithTag("global-search-hit-route-${route.id}").fetchSemanticsNodes().isNotEmpty()}
        val hit=SearchHit(SearchItem(SearchKind.ROUTE,route.id,"Old name",""),0,null,null)
        compose.onNodeWithTag("global-search-hit-route-${route.id}").performScrollTo().performClick()
        compose.awaitOrDump("parcours enregistré exact") {vm.routeController.state.value.selected?.id==route.id}
        assertEquals(route,vm.routeController.state.value.selected)
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("retour de carte à recherche") {compose.onAllNodesWithTag("global-search-hit-route-${route.id}").fetchSemanticsNodes().isNotEmpty()}
        val updated=route.copy(name="Boucle synthétique des étangs révisée",distanceM=700.0,
            points=listOf(a,RouteMath.destination(a,700.0,90.0)))
        compose.repositoryFixture {vm.repo.put("route",route.id,Codec.json.encodeToString(updated))}
        compose.awaitOrDump("nom révisé") {compose.onAllNodesWithText(updated.name).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search-hit-route-${route.id}").performScrollTo().performClick()
        compose.awaitOrDump("même ID, nouvelle tête") {vm.routeController.state.value.selected==updated}
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("retour après révision") {compose.onAllNodesWithTag("global-search-hit-route-${route.id}").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {vm.repo.delete("route",route.id)}
        compose.awaitOrDump("suppression reflétée") {compose.onAllNodesWithTag("global-search-hit-route-${route.id}").fetchSemanticsNodes().isEmpty()}
        assertNull(compose.repositoryFixture {vm.objectSearch.resolveGlobal(vm.pack,hit,true)})
        compose.onNodeWithTag("global-search-personal").performClick()
        assertFalse(vm.globalSearchContext.personal)
        assertNull(compose.repositoryFixture {vm.objectSearch.resolveGlobal(vm.pack,hit,false)})
    }
    @Test fun backFromASavedRouteRestoresThatSearchHit() {
        val vm=ready()
        val a=GeoPoint(44.66,6.77)
        val route=RunningRoute("SEARCH_ROUTE_BACK","Sentier du contre-test",a,listOf(a,RouteMath.destination(a,400.0,90.0)),400.0,null,null,mode=RunMode.TRAIL,computedAt=1,closed=false,shape=RouteShape.ORDERED)
        compose.repositoryFixture {vm.repo.put("route",route.id,Codec.json.encodeToString(route))}
        type("contre-test")
        compose.onNodeWithTag("global-search-personal").performClick()
        compose.awaitOrDump("parcours dans la recherche") {compose.onAllNodesWithTag("global-search-hit-route-${route.id}").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("global-search-hit-route-${route.id}").performScrollTo().performClick()
        compose.awaitOrDump("carte du parcours") {
            vm.routeController.state.value.selected?.id==route.id &&
                compose.onAllNodesWithTag("global-search").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("outdoor-map-screen").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.awaitOrDump("même résultat de recherche") {
            compose.onAllNodesWithTag("global-search-hit-route-${route.id}").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("outdoor-map-screen").fetchSemanticsNodes().isEmpty()
        }
        assertEquals("contre-test",vm.globalSearchContext.query)
        assertTrue(vm.globalSearchContext.personal)
    }
}
