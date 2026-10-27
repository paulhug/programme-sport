package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
class ConvergenceBindingsTest {
    @Test fun planningAdapterKeepsEngineReportAndJournalExactly()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val pack=ContentPack.load();val snapshot=repo.sportSnapshot(pack)
            val now=1793610000000L
            val hypotheses=listOf(UnchangedHypothesis(),FewerConditionalProposalsHypothesis("less","Une de moins",1))
            val before=repo.current()
            val direct=TrajectorySimulator.simulate(pack,SimulationRequest(UserTrajectoryFacts(snapshot.input,snapshot.tests,snapshot.engagements),hypotheses,now,14))
            val bound=TrajectoryBinding.simulate(pack,snapshot,now,hypotheses)
            assertEquals(direct,bound);assertEquals(before,repo.current())
            val futures=com.programmesport.experience.timeline.SimulationFutureAdapter.read(bound,UserTrajectoryFacts(snapshot.input,snapshot.tests,snapshot.engagements))
            assertEquals(listOf(bound.baseline.hypothesisId)+bound.arms.map {it.hypothesisId},futures.map {it.id})
            futures.zip(listOf(bound.baseline)+bound.arms).forEach { (future,arm) ->
                assertEquals(arm.conditionalPairs(),future.conditional)
                assertEquals(arm.goalsFr(),future.goalsFr)
                assertTrue(future.dated.none {it.nature.isFact})
            }
        } finally {db.close()}
    }
    private fun route(imported:Boolean=true,source:String="Fichier GPX importé") : RunningRoute {
        val points=listOf(GeoPoint(48.0,2.0,100.0),GeoPoint(48.003,2.0,130.0),GeoPoint(48.006,2.0,140.0))
        return RunningRoute("route","Montée",points.first(),points,667.0,null,null,mode=RunMode.EASY,computedAt=1,source=source,imported=imported)
    }
    private fun trustedProfile(route:RunningRoute)=AtlasEffortBinding.profile(route,"IGN RGE ALTI — fixture synthétique")
    private fun trustedActivity(route:RunningRoute,pace:Int?=null,speedKmh:Double?=null)=AtlasEffortBinding.activity(route,pace,speedKmh,"IGN RGE ALTI — fixture synthétique")
    @Test fun explorerAdapterPreservesEveryEngineSegmentAndItsSource() {
        val route=route()
        val direct=AtlasSegmentEffort.ofRoute(route,provenance="IGN RGE ALTI — fixture synthétique")
        assertEquals(direct,trustedProfile(route))
        assertNotNull(direct.effortSeconds);assertTrue(direct.formulaFr.contains("marche"))
        assertEquals(listOf("IGN RGE ALTI — fixture synthétique"),direct.sources)
    }
    @Test fun atlasUsesDeclaredActivityAndNeverBorrowsWalkingDurationForRunningOrCycling() {
        val course=route().copy(travel=TravelMode.RUN)
        val run=trustedActivity(course,360)
        assertEquals(AtlasActivity.read(trustedProfile(course),AtlasActivity.Lens(TravelMode.RUN,enteredPaceSecondsPerKm=360)),run)
        assertNull(trustedActivity(course).duration.value)
        val gentle=course.copy(points=course.points.mapIndexed { i,p -> p.copy(elevation=100.0+i*3.0) })
        assertTrue(trustedProfile(gentle).ascentM!! > 0.0) // Above the engine’s 3 m hysteresis.
        assertNotNull(trustedActivity(gentle,360).duration.value)
        val trail=trustedActivity(gentle.copy(mode=RunMode.TRAIL),360)
        assertNull(trail.duration.value);assertTrue(trail.duration.formulaFr.contains("trail"))
        assertNotNull(trustedActivity(course.copy(travel=TravelMode.WALK)).duration.value)
        assertNull(trustedActivity(course.copy(travel=TravelMode.BIKE),speedKmh=20.0).duration.value)
    }
    @Test fun routingProviderDoesNotBecomeElevationProvenanceAndNoMissingValueBecomesZero() {
        for(name in listOf("mon-parcours.gpx","GPX synthétique","Fichier GPX importé","IGN · BD TOPO")) {
            assertNull(AtlasEffortBinding.profile(route(imported=true,source=name)).ascentM)
        }
        val unknown=AtlasEffortBinding.profile(route(imported=false,source="IGN · BD TOPO"))
        assertNull(unknown.effortSeconds);assertTrue(unknown.segments.all {it.effortSeconds==null})
        val missing=route().let {it.copy(points=it.points.map {p->p.copy(elevation=null)})}
        assertNull(AtlasEffortBinding.profile(missing).effortSeconds)
    }
}
