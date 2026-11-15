package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class AtlasActivityJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun savedReliefOpensItsOwnRouteAndActivitySpecificAtlasWithoutWritingJournal() {
        val models=ViewModelStore();val vm=AppModel(ApplicationProvider.getApplicationContext<Application>());models.put("atlas",vm)
        try {
            val points=listOf(GeoPoint(48.0,2.0,100.0),GeoPoint(48.003,2.0,130.0),GeoPoint(48.006,2.0,140.0))
            val routes=TravelMode.entries.map { mode -> RunningRoute("atlas-$mode","Profil $mode",points.first(),points,667.0,null,null,
                mode=RunMode.EASY,computedAt=1,source="GPX synthétique",imported=true,travel=mode) }
            val snapshot=compose.repositoryFixture {
                vm.repo.reset();routes.forEach {vm.repo.put("route",it.id,Codec.json.encodeToString(it))}
                Snapshot(vm.repo.current(),true)
            }
            val selected=mutableStateOf(routes.first().id)
            compose.setContent {MaterialTheme {RoutePlannerScreen(vm,snapshot,null,"Retour",{},openSavedRouteId=selected.value)}}
            // Entrer dans le panneau réel : agrandissement poignée + section avancée
            // « Circuit ou aller-retour », où vivent le ruban de terrain et l'analyse Atlas.
            openOutdoorPlannerForTest(compose)
            routes.forEach { route ->
                compose.runOnIdle {selected.value=route.id}
                // Le nom du parcours sélectionné n'est rendu que par le ruban de terrain du
                // panneau avancé (« ATLAS · … », en majuscules) : l'attendre là.
                compose.awaitOrDump("itinéraire sélectionné") {
                    compose.onAllNodesWithText(route.name.uppercase(java.util.Locale.FRENCH), substring = true).fetchSemanticsNodes().isNotEmpty()
                }
                val label="Analyse Atlas · ${when(route.travel) {TravelMode.RUN->"course";TravelMode.WALK->"marche";TravelMode.BIKE->"vélo"}}"
                compose.awaitOrDump("Atlas ${route.travel}") {compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()}
                compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("terrain-ribbon").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("terrain-summary").assertTextContains("Trop peu de points précis pour juger", substring=true)
            }
            assertEquals(snapshot.entries,compose.repositoryFixture {vm.repo.current()})
        } finally {compose.runOnIdle {models.clear()}}
    }
}
