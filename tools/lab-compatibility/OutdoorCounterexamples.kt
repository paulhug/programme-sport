package com.programmesport.labreview

import com.programmesport.*
import com.programmesport.track.GpxReceivedTimes
import java.time.Instant
import java.util.Locale

/** Runs only in an isolated JVM against candidate files, never in the Android product. */
fun main() {
    val at=Instant.parse("2026-10-11T22:00:00Z")
    fun xml(lat:Int,lon:Int)="""<gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1"><trk><trkseg><trkpt lat="$lat" lon="$lon"><time>2026-10-11T12:00:00.123456789Z</time></trkpt><trkpt lat="${lat}.001" lon="${lon}.001"><time>2026-10-11T12:00:01Z</time></trkpt></trkseg></trk></gpx>""".toByteArray()
    val bytesA=xml(45,6)
    val routesA=GpxImport.parse(bytesA,at.toEpochMilli())
    val routesB=GpxImport.parse(xml(46,7),at.toEpochMilli())
    val same=GpxReceivedTimes.read(bytesA,routesA,at)
    check(same.forRoute(0,routesA.single())!!.first().first()==Instant.parse("2026-10-11T12:00:00.123456789Z"))
    val mismatched=GpxReceivedTimes.read(bytesA,routesB,at)
    val timestampAttachedToDifferentGeometry=mismatched.forRoute(0,routesB.single())!=null

    val request=RouteFreshness.Request(GeoPoint(45.0,6.0),emptyList(),RouteShape.ORDERED,TravelMode.WALK)
    val oldLocale=Locale.getDefault()
    val requestChangesWithLocale:Boolean
    val geometryChangesWithLocale:Boolean
    try {
        Locale.setDefault(Locale.US)
        val requestUs=RouteFreshness.fingerprint(request)
        val geometryUs=OfflineCoverage.geometryKey(routesA.single())
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        requestChangesWithLocale=requestUs!=RouteFreshness.fingerprint(request)
        geometryChangesWithLocale=geometryUs!=OfflineCoverage.geometryKey(routesA.single())
    } finally { Locale.setDefault(oldLocale) }
    val night=SunlightWindows.plan(48.8566,2.3522,at.toEpochMilli(),30*60)
    val nightFinishCalledDay=night.departsInNight==true && night.finishesInDaylight==true
    val defects=listOf(timestampAttachedToDifferentGeometry,requestChangesWithLocale,geometryChangesWithLocale,nightFinishCalledDay).count {it}
    println("""{"candidateOnly":true,"notIntegrated":true,"matchingTimestampNanosecondsPreserved":true,"wrongGeometryReceivesTimes":$timestampAttachedToDifferentGeometry,"requestFingerprintChangesWithLocale":$requestChangesWithLocale,"geometryKeyChangesWithLocale":$geometryChangesWithLocale,"nightThirtyMinuteFinishCalledDay":$nightFinishCalledDay,"defectsReproduced":$defects}""")
}
