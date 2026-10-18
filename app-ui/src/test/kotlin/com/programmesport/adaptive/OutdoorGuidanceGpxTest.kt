package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.nav.CourseCues
import com.programmesport.nav.LiveGuidance
import com.programmesport.outing.OutdoorKind
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** Guidage sur un tracé importé par le vrai `GpxImport` du produit (fichier GPX synthétique, sans altitude ni heure). */
class OutdoorGuidanceGpxTest {
    private val dir = File(Files.createTempDirectory("guidance-gpx").toFile(), "guidance")
    private var time = Instant.ofEpochMilli(1_800_000_000_000L)
    private val spoken = ArrayList<CourseCues.Cue>()
    private fun runtime() = OutdoorGuidanceRuntime(dir, { time }, { LocalDate.of(2027, 6, 21) }).also {
        it.output = object : GuidanceOutput {
            override fun speak(cue: CourseCues.Cue) { spoken += cue }
            override fun haptic(pattern: CourseCues.Haptic) {}
            override fun silence() {}
        }
    }
    private val track = OutdoorGuidanceChainTest.densify(listOf(GeoPoint(45.0, 6.0), GeoPoint(45.0054, 6.0), GeoPoint(45.0054, 6.00762)))
    private fun gpx(segments: List<List<GeoPoint>>) = ("""<?xml version="1.0" encoding="UTF-8"?><gpx version="1.1" creator="synthetic" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>Synthétique L</name>""" +
        segments.joinToString("") { seg -> "<trkseg>" + seg.joinToString("") { """<trkpt lat="${it.lat}" lon="${it.lon}"/>""" } + "</trkseg>" } + "</trk></gpx>").toByteArray()

    @Test fun anImportedTrackIsFollowedWithTheSameEngineAndNoCoordinatesInTheSnapshot() {
        val route = GpxImport.parse(gpx(listOf(track)), 1L).single()
        val g = runtime()
        assertTrue(g.open(route, OutdoorKind.HIKE))
        OutdoorGuidanceChainTest.densify(track, 6.0).take(150).forEach { p -> time = time.plusSeconds(5); g.onFix(p.lat, p.lon, time.toEpochMilli(), 6.0) }
        assertEquals(LiveGuidance.State.ON_ROUTE, g.state.value.update!!.state)
        assertTrue(g.state.value.update!!.alongM!! > 700.0)
        assertTrue(spoken.any { it.maneuver != null })
        assertEquals(spoken.map { it.key }.distinct(), spoken.map { it.key })
        val text = File(dir, "resume.json").readText(); assertFalse(text.contains("\"lat\"")); assertFalse(text.contains("45.0054"))
        // Sans altitude dans le fichier : le temps de tronçon n'est pas inventé.
        assertTrue(g.state.value.sheet!!.legs.isNotEmpty())
    }

    @Test fun aTrackWithTwoSegmentsIsNeverSilentlyJoined() {
        val first = track.take(20); val second = track.drop(40)
        val route = GpxImport.parse(gpx(listOf(first, second)), 1L).single()
        assertEquals(2, route.segments.size)
        // Le moteur suivi par le produit annonce un tronçon non relié au lieu d'un raccord inventé.
        assertTrue(LiveGuidance(route).maneuvers.any { it.kind == LiveGuidance.ManeuverKind.LEG_GAP })
        assertTrue(runtime().open(route, OutdoorKind.HIKE))
    }
}
