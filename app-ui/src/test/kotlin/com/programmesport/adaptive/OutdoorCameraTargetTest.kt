package com.programmesport.adaptive

import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class OutdoorCameraTargetTest {
    @Test fun oldNativeIdleCannotUndoNewGpsTargetButManualExplorationAndZoomStillWork() {
        val old=GeoPoint(46.6,2.5);val gps=GeoPoint(44.66,6.77)
        val target=OutdoorCameraTarget(old);var zoom=5.0
        target.latitude=gps.lat;target.longitude=gps.lon;zoom=15.0
        target.rendererIdle(old,5.0,gpsOwnsTarget=true) {zoom=it}
        assertEquals(gps.lat,target.latitude,0.0);assertEquals(gps.lon,target.longitude,0.0);assertEquals(15.0,zoom,0.0)
        val explored=GeoPoint(44.65,6.79)
        target.rendererIdle(explored,14.2,gpsOwnsTarget=false) {zoom=it}
        assertEquals(explored.lat,target.latitude,0.0);assertEquals(explored.lon,target.longitude,0.0);assertEquals(14.2,zoom,0.0)
        target.rendererIdle(GeoPoint(Double.NaN,6.79),14.0,false) {zoom=it}
        assertEquals(14.2,zoom,0.0)
        target.recenter(gps)
        val firstRequest=target.request
        target.recenter(gps)
        assertEquals(firstRequest+1,target.request)
        target.rendererIdle(explored,12.0,false) {zoom=it}
        assertEquals(gps.lat,target.latitude,0.0);assertEquals(gps.lon,target.longitude,0.0)
        assertEquals(14.2,zoom,0.0)
        target.rendererIdle(gps,15.0,false) {zoom=it}
        assertEquals(15.0,zoom,0.0)
        target.recenter(gps)
        target.freeCamera()
        target.rendererIdle(explored,13.0,false) {zoom=it}
        assertEquals(explored.lat,target.latitude,0.0);assertEquals(13.0,zoom,0.0)
    }
    @Test fun aLateInitialIdleAtTheSameCentreCannotReplaceTheRequestedFitZoom() {
        val point=GeoPoint(45.0,6.0)
        val target=OutdoorCameraTarget(point)
        var zoom=15.0
        target.expectViewport(zoom)
        assertFalse(target.rendererIdle(point,14.0,false) {zoom=it})
        assertEquals(15.0,zoom,0.0)
        assertTrue(target.rendererIdle(point,15.0,false) {zoom=it})
        assertEquals(15.0,zoom,0.0)
    }

    @Test fun thePersonCanStillFreeTheCameraAndChooseTheOldZoomDeliberately() {
        val point=GeoPoint(45.0,6.0)
        val target=OutdoorCameraTarget(point)
        var zoom=15.0
        target.expectViewport(zoom)
        assertFalse(target.rendererIdle(point,14.0,false) {zoom=it})
        target.freeCamera()
        assertTrue(target.rendererIdle(point,14.0,false) {zoom=it})
        assertEquals(14.0,zoom,0.0)
    }

    @Test fun recenterAcknowledgementOwnsBothTheRequestedCentreAndZoom() {
        val point=GeoPoint(45.0007,6.0014)
        val target=OutdoorCameraTarget(GeoPoint(45.0,6.0))
        var zoom=14.0
        target.recenter(point,15.0)
        assertFalse(target.rendererIdle(point,14.0,false) {zoom=it})
        assertFalse(target.rendererIdle(GeoPoint(45.0,6.0),15.0,false) {zoom=it})
        assertTrue(target.rendererIdle(point,15.0,false) {zoom=it})
        assertEquals(15.0,zoom,0.0)
    }

}
