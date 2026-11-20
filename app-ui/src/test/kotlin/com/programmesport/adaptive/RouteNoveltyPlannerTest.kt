package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.MeasuredTrace
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Option « Nouveauté » du planificateur : le choix existe, « Découvrir » transmet 0.8, l'historique est borné et mis en cache. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class RouteNoveltyPlannerTest {
    @get:Rule val compose=createComposeRule()

    @Test fun theChoiceExistsAndDiscoverPassesTheNoveltyPreference() {
        val vm=AppModel(ApplicationProvider.getApplicationContext())
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val controller=RouteController(scope,RouteService { error("aucun réseau dans ce test") })
        val snapshot=runBlocking {
            vm.repo.reset()
            Snapshot(vm.repo.current(),true)
        }
        try {
            compose.setContent { MaterialTheme { Surface { RoutePlannerScreen(vm,snapshot,null,"Retour",{},controller) } } }
            openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("route-novelty").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Mes classiques").assertExists()
            compose.onNodeWithText("Découvrir").assertExists()
            // Départ : « Mes classiques », comportement actuel.
            assertEquals(0.0,controller.noveltyPreference,0.0)
            compose.onNodeWithTag("route-novelty-classics").assertIsSelected()
            compose.onNodeWithTag("route-novelty-discover").performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(0.8,controller.noveltyPreference,0.0)
            compose.onNodeWithTag("route-novelty-discover").assertIsSelected()
            compose.onNodeWithTag("route-novelty-classics").performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(0.0,controller.noveltyPreference,0.0)
            compose.onNodeWithTag("route-novelty-classics").assertIsSelected()
            // Aucune lecture, aucun stockage : rien n'a été écrit.
            assertTrue(runBlocking { vm.repo.current() }.none { it.kind in setOf("route","activity","session") })
        } finally { controller.cancel();scope.cancel() }
    }

    private fun drawn(id:String,points:List<GeoPoint>)=MeasuredTrace.Reading(id,MeasuredTrace.Status.DRAWN,listOf(points),emptyList(),0,1000.0,0L,1L,"")
    private fun line(northM:Double)=(0..50).map { RouteMath.destination(RouteMath.destination(GeoPoint(44.66,6.65),northM,0.0),it*20.0,90.0) }

    @Test fun historyIsBoundedTo200TracksCachedAndSkipsUnreadableOnes() = runBlocking {
        val ids=(0 until 250).map { "t$it" }
        val reads=mutableListOf<String>()
        val history=RouteNoveltyHistory(ids={ids},read={ id ->
            reads+=id
            when(id) {
                "t3" -> throw IllegalStateException("trace illisible")
                "t4" -> MeasuredTrace.unavailable(id)
                else -> drawn(id,line(northM=(id.drop(1).toInt()%2)*500.0))
            }
        })
        val index=history.index()
        assertNotNull(index)
        assertEquals("les 200 plus récentes seulement",200,reads.size)
        assertEquals(ids.take(200),reads)
        // Les traces lues sont dans l'index ; la ligne à 500 m au nord aussi.
        assertEquals(0.0,RouteNovelty.newShare(line(0.0),index!!),0.01)
        assertEquals(0.0,RouteNovelty.newShare(line(500.0),index),0.01)
        assertEquals(1.0,RouteNovelty.newShare(line(2000.0),index),0.01)
        // Cache : même liste, aucune relecture ni reconstruction.
        assertSame(index,history.index())
        assertEquals(200,reads.size)
        assertEquals(1,history.builds)
    }

    @Test fun noRecordedTraceMeansNoIndexAndNoFailure() = runBlocking {
        assertNull(RouteNoveltyHistory(ids={emptyList()},read={error("jamais")}).index())
        assertNull(RouteNoveltyHistory(ids={listOf("a")},read={MeasuredTrace.unreadable(it)}).index())
        assertNull(RouteNoveltyHistory(ids={error("journal indisponible")},read={error("jamais")}).index())
    }

    @Test fun labelIsAPercentageWithoutCoordinates() {
        assertEquals("72 % de rues nouvelles",RouteNoveltyHistory.label(0.72))
        assertEquals("0 % de rues nouvelles",RouteNoveltyHistory.label(-1.0))
        assertEquals("100 % de rues nouvelles",RouteNoveltyHistory.label(7.0))
    }
}
