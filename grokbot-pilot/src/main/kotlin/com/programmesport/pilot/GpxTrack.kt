package com.programmesport.pilot

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

/** Lecteur GPX minimal du pilote (trkpt lat/lon/ele). Rejette les coordonnées hors bornes. */
object GpxTrack {
    data class Point(val lat: Double, val lon: Double, val ele: Double?)

    fun parse(input: InputStream): List<Point> {
        val p = Xml.newPullParser(); p.setInput(input, null)
        val out = mutableListOf<Point>(); var lat = 0.0; var lon = 0.0; var ele: Double? = null; var inPt = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "trkpt", "rtept" -> {
                        lat = requireNotNull(p.getAttributeValue(null, "lat")).toDouble()
                        lon = requireNotNull(p.getAttributeValue(null, "lon")).toDouble()
                        require(lat in -90.0..90.0 && lon in -180.0..180.0) { "coordonnée hors bornes" }
                        ele = null; inPt = true
                    }
                    "ele" -> if (inPt) ele = p.nextText().trim().toDoubleOrNull()
                }
                XmlPullParser.END_TAG -> if (p.name == "trkpt" || p.name == "rtept") { out += Point(lat, lon, ele); inPt = false }
            }
        }
        return out
    }

    fun lengthMeters(points: List<Point>): Double = points.zipWithNext().sumOf { (a, b) ->
        val r = 6_371_000.0; val dLat = Math.toRadians(b.lat - a.lat); val dLon = Math.toRadians(b.lon - a.lon)
        val h = Math.sin(dLat / 2).let { it * it } + Math.cos(Math.toRadians(a.lat)) * Math.cos(Math.toRadians(b.lat)) * Math.sin(dLon / 2).let { it * it }
        2 * r * Math.asin(Math.sqrt(h))
    }
}
