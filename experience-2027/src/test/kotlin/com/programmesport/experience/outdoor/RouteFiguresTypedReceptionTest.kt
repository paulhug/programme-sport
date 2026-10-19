package com.programmesport.experience.outdoor

import com.programmesport.*
import com.programmesport.outing.OutdoorUse
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class RouteFiguresTypedReceptionTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-06-21T08:00:00Z")
    private fun walk():Pair<RunningRoute,RouteRequest> {
        val points=(0..20).map { RouteMath.destination(GeoPoint(45.0,6.0),it*80.0,90.0).copy(elevation=1000.0+it*2.0) }
        val raw=RunningRoute("SYNTHETIC","SYNTHETIC marche",points.first(),points,1600.0,null,null,
            ascentM=RouteMath.ascent(points),mode=RunMode.TRAIL,computedAt=1,travel=TravelMode.WALK)
        val request=RouteRequest(points.first(),mode=RunMode.TRAIL,travel=TravelMode.WALK)
        return RouteDuration.apply(raw,request) to request
    }
    private fun scene(r:RunningRoute,q:RouteRequest):Pair<OutdoorRouteScene,PrepItem> {
        val input=OutdoorInputs(r,zone=zone,planReading=OutdoorUse.plan(r),geographicReading=GeoFidelity.route(r,q))
        return OutdoorScenes.route(input) to OutdoorPreparation.scene(PrepInputs(input,null,null,null,now))!!.items.single { it.key=="daylight" }
    }
    @Test fun aJustifiedWalkRetainsTheExactEngineValueAndMayShowADepartureDeadline() {
        val (r,q)=walk();val reading=RouteFigures.fromEngine(OutdoorUse.plan(r),GeoFidelity.route(r,q))
        val d=RouteFigures.planDuration(r,reading)
        assertEquals(RouteDuration.decide(r,q).seconds!!.toDouble(),d.seconds!!,0.0)
        assertEquals(FigureKind2027.JUSTIFIED_ESTIMATE,d.kind)
        val (route,prep)=scene(r,q)
        assertTrue(route.facts.single { it.labelFr=="Durée" }.valueFr.startsWith("≈ "))
        assertTrue(prep.detailFr.contains("partez avant"))
        assertEquals(PrepState.READY,prep.state)
    }
    @Test fun aBikeEstimateIsNeverPresentedAsAFinishTimeOrDepartureDeadline() {
        val (walk,_)=walk();val q=RouteRequest(walk.origin,mode=RunMode.ROAD,travel=TravelMode.BIKE,speedKmh=15.0)
        val r=RouteDuration.apply(walk.copy(travel=TravelMode.BIKE,mode=RunMode.ROAD),q)
        val (route,prep)=scene(r,q)
        assertEquals("d'après votre allure, sans la montée",route.facts.single { it.labelFr=="Durée" }.noteFr)
        assertTrue(prep.detailFr.contains("impossible de dire à quelle heure vous finirez"))
        assertFalse(prep.detailFr.contains("partez avant"))
        assertEquals(PrepState.ATTENTION,prep.state)
    }
    @Test fun realMissingPaceAndUnknownReliefLeadToDifferentActions() {
        val (walk,_)=walk();val q=RouteRequest(walk.origin,mode=RunMode.ROAD,travel=TravelMode.RUN)
        val r=RouteDuration.apply(walk.copy(travel=TravelMode.RUN,mode=RunMode.ROAD),q)
        assertEquals(PrepAction.SET_PACE,scene(r,q).second.action)
        val bare=walk.copy(points=walk.points.map { it.copy(elevation=null) },ascentM=null,elevationProfile=emptyList(),elevationSegments=emptyList())
        val wq=RouteRequest(bare.origin,mode=RunMode.TRAIL,travel=TravelMode.WALK)
        val missing=RouteDuration.apply(bare,wq)
        val p=scene(missing,wq).second
        assertEquals(PrepAction.NONE,p.action)
        assertTrue(p.detailFr.contains("relief inconnu"))
        assertFalse(p.detailFr.contains("partez avant"))
    }
    @Test fun enginePhrasesCannotOverrideCanonicalTypedCauses() {
        val (r,q)=walk();val g=GeoFidelity.route(r,q)
        val engine=OutdoorUse.plan(r).let { it.copy(duration=it.duration.copy(textFr="Repère d’allure absent et autre texte")) }
        assertEquals(FigureKind2027.JUSTIFIED_ESTIMATE,RouteFigures.planDuration(r,RouteFigures.fromEngine(engine,g)).kind)
        assertEquals(FigureCause2027.NONE,RouteFigures.planDuration(r,RouteFigures.fromEngine(engine,g)).cause)
    }
    @Test fun missingEngineReadingNeverMakesAnOldDurationJustified() {
        val (r,_)=walk();val d=RouteFigures.planDuration(r,null)
        assertEquals(FigureKind2027.UNCERTAIN,d.kind)
        val p=OutdoorPreparation.daylight(d,r.origin.lat,r.origin.lon,now,zone)
        assertFalse(p.detailFr.contains("partez avant"))
    }
    @Test fun anOldMissingDurationWithoutReadingDoesNotInventAMissingPace() {
        val (known,_)=walk();val old=known.copy(durationEstimateSeconds=null,notes=emptyList())
        val d=RouteFigures.planDuration(old,null)
        assertEquals(FigureCause2027.UNKNOWN,d.cause)
        assertNull(d.seconds)
        val item=OutdoorPreparation.daylight(d,old.origin.lat,old.origin.lon,now,zone)
        assertEquals(PrepAction.NONE,item.action)
        assertFalse(item.detailFr.contains("renseignez votre allure"))
        assertFalse(item.detailFr.contains("partez avant"))
    }

}
