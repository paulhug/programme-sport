package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class GpxImportTest {
    private val a = "<trkpt lat=\"48.86\" lon=\"2.35\"><ele>30</ele></trkpt>"
    private val b = "<trkpt lat=\"48.87\" lon=\"2.35\"><ele>40</ele></trkpt>"

    private fun parse(body: String) =
        GpxImport.parse(
            ("<gpx version=\"1.1\" xmlns=\"http://www.topografix.com/GPX/1/1\">$body</gpx>")
                .toByteArray(),
            123,
        )

    private fun rejected(body: String) {
        assertThrows(IllegalArgumentException::class.java) { parse(body) }
    }

    @Test fun longNamesFailExplicitlyInsteadOfBecomingATruncatedSuccessfulImport() {
        for (length in listOf(161, 2049, 3000)) {
            rejected("<trk><name>${"é".repeat(length)}</name><trkseg>$a$b</trkseg></trk>")
        }
        val name = "L’été à l’écluse · " + "é".repeat(130)
        assertEquals(name, parse("<trk><name>$name</name><trkseg>$a$b</trkseg></trk>").single().name)
    }

    @Test fun truncatedElevationMustNotTurnInvalidSourceIntoAValidScalar() {
        val invalid = "30" + " ".repeat(2046) + "NOT_A_NUMBER"
        rejected("<trk><trkseg><trkpt lat=\"48.86\" lon=\"2.35\"><ele>$invalid</ele></trkpt>$b</trkseg></trk>")
        // Large extensions are not interpreted as scalar facts.
        assertEquals(2, parse("<trk><extensions>${"x".repeat(3000)}</extensions><trkseg>$a$b</trkseg></trk>").single().points.size)
    }

    @Test
    fun openTrackIsNotArtificiallyClosedAndTimesAreNotAnActivity() {
        val r = parse("<trk><name>Parc &amp; canal</name><trkseg>$a$b</trkseg></trk>").single()
        assertFalse(r.closed)
        assertTrue(r.imported)
        assertNull(r.durationEstimateSeconds)
        assertEquals(2, r.points.size)
        assertEquals("Parc & canal", r.name)
        assertEquals(10.0, r.ascentM!!, .001)
        assertTrue(RouteMath.valid(r))
    }

    @Test
    fun gapsAndAltitudeJumpsBetweenSegmentsAreNotCounted() {
        val r =
            parse(
                    "<trk><trkseg>$a$b</trkseg><trkseg><trkpt lat=\"49\" lon=\"3\"><ele>3000</ele></trkpt><trkpt lat=\"49.01\" lon=\"3\"><ele>3005</ele></trkpt></trkseg></trk>"
                )
                .single()
        assertEquals(2, r.segments.size)
        assertEquals(2223.9, r.distanceM, 1.0)
        assertEquals(15.0, r.ascentM!!, .01)
        assertFalse(r.closed)
    }

    @Test
    fun exportAndImportPreserveAllSegmentsAndEscapedName() {
        val original =
            parse(
                    "<trk><name>Parc &lt;A&gt; &amp; rive</name><trkseg>$a$b</trkseg><trkseg>$b$a</trkseg></trk>"
                )
                .single()
        val reread = GpxImport.parse(RouteMath.gpx(original).toByteArray(), 456).single()
        assertEquals(original.segments, reread.segments)
        assertEquals(original.name, reread.name)
        assertEquals(original.distanceM, reread.distanceM, .0001)
        assertFalse(RouteMath.gpx(original).contains("<time>"))
    }

    @Test
    fun routesAndTracksRemainSeparateIncludingGpx10() {
        val xml =
            "<gpx version=\"1.0\" xmlns=\"http://www.topografix.com/GPX/1/0\"><rte><name>R</name><rtept lat=\"48\" lon=\"2\"/><rtept lat=\"48.01\" lon=\"2\"/></rte><trk><name>T</name><trkseg>$a$b</trkseg></trk></gpx>"
        val routes = GpxImport.parse(xml.toByteArray(), 0)
        assertEquals(listOf("R", "T"), routes.map { it.name })
        assertNull(routes.first().ascentM)
    }

    @Test
    fun invalidCoordinatesOrPartialAltitudeNeverBecomeInventedValues() {
        rejected("<trk><trkseg>$a<trkpt lat=\"NaN\" lon=\"2\"/></trkseg></trk>")
        rejected("<trk><trkseg>$a<trkpt lat=\"99\" lon=\"2\"/></trkseg></trk>")
        val r = parse("<trk><trkseg>$a<trkpt lat=\"48.87\" lon=\"2.35\"/></trkseg></trk>").single()
        assertNull(r.ascentM)
        assertNull(r.points.last().elevation)
    }

    @Test
    fun entitiesSizeAndMalformedXmlAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            GpxImport.parse(
                "<!DOCTYPE gpx [<!ENTITY x SYSTEM 'file:///invalid'>]><gpx version=\"1.1\">&x;</gpx>"
                    .toByteArray(),
                0,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            GpxImport.parse(ByteArray(GpxImport.MAX_BYTES + 1), 0)
        }
        rejected("<trk><trkseg>$a$b</trk>")
        rejected("<wpt lat=\"48.86\" lon=\"2.35\"/>")
    }

    @Test
    fun extensionPointsCannotInjectGeometry() {
        val r =
            parse("<trk><extensions><trkseg>$a$b</trkseg></extensions><trkseg>$a$b</trkseg></trk>")
                .single()
        assertEquals(2, r.points.size)
    }
}
