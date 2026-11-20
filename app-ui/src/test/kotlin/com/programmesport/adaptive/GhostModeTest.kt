package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.outdoor.*
import com.programmesport.outing.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mode fantôme : le bouton de la fiche, la référence en mémoire, l'écart affiché pendant la sortie. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1400dp",application=RecordingTestApplication::class)
class GhostModeTest {
    @get:Rule val compose=createComposeRule()
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()

    private fun saved():Activity=compose.repositoryFixture {
        app.outdoorRecording.start(OutdoorKind.RUN,"SYNTHETIC sortie fantôme",3000.0,"SYNTHETIC-plan",true,true)
        app.outdoorRecording.finish()
        val id=requireNotNull(app.outdoorRecording.state.value.metadata).id
        requireNotNull(app.repo.confirmOutdoor(app.outdoorRecording.publication(id)).activity)
    }
    private fun timedTrace(id:String,count:Int=40) = (0 until count).forEach { i ->
        app.outdoorRecording.store.appendJournal(id,GpsSample(45.0+i*0.0001,6.0,1_790_000_000_000L+i*5_000L,5.0,null,SampleUse.ACCEPTED))
    }
    private fun navigation(received:MutableList<GhostReplayPlan>,dismissed:()->Unit={}) =
        ActivityRecordNavigation(correct={},remove={_,done->done()},openTrace={_,_,done->done()},restoreTrace={},
            ghostReplay={_,plan,done->received+=plan;done();dismissed()})

    @Test fun theGhostButtonOpensThePlannerWithTheTraceAndKeepsTheReferenceInMemoryOnly() {
        val activity=saved();val id=requireNotNull(outdoorTraceIdentity(activity));timedTrace(id)
        val before=compose.repositoryFixture {app.repo.current()}
        val received=mutableListOf<GhostReplayPlan>();var dismissed=0
        compose.setContent {CompositionLocalProvider(LocalActivityRecordNavigation provides navigation(received) {dismissed++}) {
            MaterialTheme {ActivityRecordDetails(activity,dismiss={})}
        }}
        compose.awaitOrDump("bouton fantôme",20000) {compose.onAllNodesWithTag("ghost-replay").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("ghost-replay").performScrollTo().assertTextEquals("Refaire avec le fantôme").performClick()
        compose.awaitOrDump("tracé du fantôme remis au planificateur",20000) {received.isNotEmpty()}
        val plan=received.single()
        assertEquals("ghost-$id",plan.route.id)
        assertTrue(plan.route.imported);assertTrue(RouteMath.valid(plan.route))
        assertTrue(plan.reference.samples.size>=2)
        assertEquals(1,dismissed)
        // En mémoire seulement : le journal sportif n'a pas bougé.
        assertEquals(before,compose.repositoryFixture {app.repo.current()})
        val session=GhostSession();assertNull(session.current.value)
        session.hold(plan);assertEquals("ghost-$id",session.current.value!!.routeId)
        session.clear();assertNull(session.current.value)
    }

    @Test fun aTraceWithoutTimedPointsSaysSoAndOpensNothing() {
        val activity=saved();val received=mutableListOf<GhostReplayPlan>()
        compose.setContent {CompositionLocalProvider(LocalActivityRecordNavigation provides navigation(received)) {
            MaterialTheme {ActivityRecordDetails(activity,dismiss={})}
        }}
        compose.awaitOrDump("bouton fantôme",20000) {compose.onAllNodesWithTag("ghost-replay").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("ghost-replay").performScrollTo().performClick()
        compose.awaitOrDump("message sans fantôme",20000) {compose.onAllNodesWithTag("ghost-replay-error").fetchSemanticsNodes().isNotEmpty()}
        assertTrue(received.isEmpty())
    }

    @Test fun withoutAHostThereIsNoGhostButton() {
        // La fiche se rend sans hôte de navigation : aucun bouton qui ne mènerait nulle part.
        val activity=saved()
        compose.setContent {MaterialTheme {ActivityRecordDetails(activity,dismiss={})}}
        compose.awaitOrDump("fiche",20000) {compose.onAllNodesWithTag("activity-sheet-title").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("ghost-replay").assertDoesNotExist()
    }

    private fun outing(ghost:GhostReading?) {
        val a=GeoPoint(45.0,6.0)
        val route=RunningRoute("synthetic-ghost","Parcours synthétique",a,listOf(a,a.copy(lat=45.01)),1112.0,null,null,
            mode=RunMode.EASY,computedAt=1L)
        val fix=OutdoorLocationFix(a.copy(lat=45.006),3.0,1_000_000_000L)
        val progress=OutdoorProgress.calculate(route,fix,1_000_000_001L,OutdoorLocationPermission.PRECISE)
        val scene=OutdoorOuting.scene(OutdoorInputs(route,tracking=true,
            location=OutdoorLocationState(OutdoorLocationStatus.ACTIVE,OutdoorLocationPermission.PRECISE,fix),progress=progress))
        compose.setContent {MaterialTheme {OutdoorOuting2027(scene,{},{},ghost=ghost,map={Box(it)})}}
    }
    private fun reading(delta:Long)=GhostReading(delta,GeoPoint(45.0,6.0),100.0,100.0,false)

    @Test fun theOutingShowsWhenYouAreAheadOfTheGhost() {
        outing(reading(12))
        compose.onNodeWithTag("ghost-delta").performScrollTo().assertTextEquals("Fantôme : +12 s")
        assertEquals("En avance sur le fantôme",compose.onNodeWithTag("ghost-delta").fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }
    @Test fun theOutingShowsWhenYouAreBehindTheGhost() {
        outing(reading(-7))
        compose.onNodeWithTag("ghost-delta").performScrollTo().assertTextEquals("Fantôme : −7 s")
        assertEquals("En retard sur le fantôme",compose.onNodeWithTag("ghost-delta").fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }
    @Test fun withoutAGhostTheOutingShowsNoGap() {
        outing(null)
        compose.onNodeWithTag("ghost-delta").assertDoesNotExist()
    }

    private fun view(routeId:String?,phase:OutdoorRecordingPhase,distance:Double,movingMs:Long)=OutdoorRecordedView(
        metadata=OutingMetadata("o-1",OutdoorKind.RUN,"Sortie",0L,routeId=routeId),phase=phase,
        report=RecordingRecovery.Report("o-1",distance,movingMs,null,null,null,null,null,null,null,emptySet()))
    private fun held(routeId:String="ghost-x"):GhostSession.Held {
        val samples=(0..10).map {GhostSample(it*30_000L,GeoPoint(45.0+it*0.0009,6.0))}
        return GhostSession.Held(routeId,GhostRace(samples))
    }

    @Test fun theLiveReadingUsesTheDistanceAndTheActiveTimeOfTheRecording() {
        val h=held()
        val total=h.race.totalDistanceM()
        val ahead=ghostReadingFor(h,view("ghost-x",OutdoorRecordingPhase.RECORDING,total/2,150_000L-20_000L))!!
        assertTrue(ahead.deltaSeconds>0)
        val behind=ghostReadingFor(h,view("ghost-x",OutdoorRecordingPhase.PAUSED,total/2,150_000L+20_000L))!!
        assertTrue(behind.deltaSeconds<0)
        assertTrue(behind.ghostPoint.valid())
    }
    @Test fun noGhostReadingOutsideTheGhostOutingOrWhenNotRecording() {
        val h=held()
        assertNull(ghostReadingFor(null,view("ghost-x",OutdoorRecordingPhase.RECORDING,100.0,10_000L)))
        assertNull(ghostReadingFor(h,view("autre-parcours",OutdoorRecordingPhase.RECORDING,100.0,10_000L)))
        assertNull(ghostReadingFor(h,view(null,OutdoorRecordingPhase.RECORDING,100.0,10_000L)))
        assertNull(ghostReadingFor(h,view("ghost-x",OutdoorRecordingPhase.FINISHED,100.0,10_000L)))
        assertNull(ghostReadingFor(h,OutdoorRecordedView()))
    }

    @Test fun theMapStyleHasAnEmptyGreyGhostPointSourceUpdatedLikeTheCommuneOutline() {
        val style=Codec.json.parseToJsonElement(routeMapStyle(emptyList(),null,emptyList(),null,null,emptyList(),null,false)).jsonObject
        val source=style.getValue("sources").jsonObject.getValue("ghost-point").jsonObject
        assertEquals("geojson",source.getValue("type").jsonPrimitive.content)
        assertTrue(source.getValue("data").jsonObject.getValue("features").jsonArray.isEmpty())
        val layer=style.getValue("layers").jsonArray.map {it.jsonObject}.single {it["id"]?.jsonPrimitive?.content=="ghost-point-marker"}
        assertEquals("ghost-point",layer.getValue("source").jsonPrimitive.content)
        assertEquals("#8A8F98",layer.getValue("paint").jsonObject.getValue("circle-color").jsonPrimitive.content)
        // Le point fantôme se publie comme les autres points de la carte, sans autre donnée.
        assertEquals("Point",Codec.json.parseToJsonElement(mapPointsJson(listOf(GeoPoint(45.0,6.0)))).jsonObject
            .getValue("features").jsonArray.single().jsonObject.getValue("geometry").jsonObject.getValue("type").jsonPrimitive.content)
    }
}
