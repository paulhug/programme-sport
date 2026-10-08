package com.programmesport

import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test

class GpxExportTest {
    private fun route(): RunningRoute {
        val segments = listOf(
            listOf(GeoPoint(0.0005, -0.000000123456789, 0.0000008), GeoPoint(0.0105, 0.0000009)),
            listOf(GeoPoint(48.85, 179.99999, 10.0), GeoPoint(48.86, -179.99999, 15.0)),
        )
        return RunningRoute("export", "Canal <rive> & sentier", segments.first().first(), segments.flatten(),
            segments.sumOf { it.zipWithNext().sumOf { (a, b) -> RouteMath.distance(a, b) } },
            null, null, mode = RunMode.EASY, computedAt = 1, segments = segments, imported = true,
            closed = false, waypoints = listOf(RouteWaypoint("stop", "Eau & abri 🏕", segments.last().first())))
    }

    @Test fun decimalsAreLosslessAcrossLocalesAndSeparateSegmentsStaySeparate() {
        val original = route()
        val previous = Locale.getDefault()
        try {
            for (locale in listOf(Locale.FRANCE, Locale.US)) {
                Locale.setDefault(locale)
                val xml = RouteMath.gpx(original)
                val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(xml.byteInputStream(Charsets.UTF_8))
                val decimal = Regex("[+-]?[0-9]+(?:\\.[0-9]+)?")
                for (tag in listOf("trkpt", "wpt")) {
                    val points = doc.getElementsByTagName(tag)
                    for (i in 0 until points.length) for (attribute in listOf("lat", "lon")) {
                        val value = points.item(i).attributes.getNamedItem(attribute).nodeValue
                        assertTrue("GPX decimal, without scientific notation: $value", decimal.matches(value))
                    }
                }
                val elevations = doc.getElementsByTagName("ele")
                for (i in 0 until elevations.length) assertTrue(decimal.matches(elevations.item(i).textContent))
                assertEquals(2, doc.getElementsByTagName("trkseg").length)
                assertEquals(0, doc.getElementsByTagName("time").length)
                assertEquals(0, doc.getElementsByTagName("rte").length)
                val read = GpxImport.parse(xml.toByteArray(Charsets.UTF_8), 2).single()
                assertEquals(original.segments, read.segments)
                assertEquals(original.name, read.name)
                assertEquals(original.distanceM, read.distanceM, 0.000001)
                assertNull(read.durationEstimateSeconds)
            }
        } finally { Locale.setDefault(previous) }
    }

    @Test fun namedStopsAndXmlTextAreExportedWithoutCreatingAnotherTrack() {
        val original = route().copy(name = "Canal\u0000 & <rive> 🏕", source = "Source\uFFFF <locale>")
        val xml = RouteMath.gpx(original)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())
        val stops = doc.getElementsByTagName("wpt")
        assertEquals(1, stops.length)
        assertEquals("Eau & abri 🏕", (stops.item(0) as org.w3c.dom.Element).getElementsByTagName("name").item(0).textContent)
        assertEquals(1, doc.getElementsByTagName("trk").length)
        assertEquals(4, doc.getElementsByTagName("trkpt").length)
        assertEquals("Canal & <rive> 🏕", GpxImport.parse(xml.toByteArray(), 2).single().name)
        assertTrue(doc.getElementsByTagName("desc").item(0).textContent.contains("Parcours prévu, non réalisé. Source <locale>"))
        assertTrue(xml.indexOf("<wpt ") < xml.indexOf("<trk>"))
    }
}
