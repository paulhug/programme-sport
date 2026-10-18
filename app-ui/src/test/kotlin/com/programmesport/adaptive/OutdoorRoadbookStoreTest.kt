package com.programmesport.adaptive

import com.programmesport.EncryptedOutingPersistence
import com.programmesport.GeoPoint
import com.programmesport.OfflineCoverage
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.Roadbook
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import javax.crypto.KeyGenerator
import org.junit.Assert.*
import org.junit.Test

/** Roadbook déclaré : conservé chiffré, repris après mort du processus, effaçable sans toucher au reste. */
class OutdoorRoadbookStoreTest {
    private val root = Files.createTempDirectory("roadbooks").toFile()
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private fun store() = OutdoorRoadbookStore(EncryptedOutingPersistence(File(root, "rb")) { key })
    private val corner = GeoPoint(45.0054, 6.0)
    private val route = RunningRoute("synthetic-l", "Parcours synthétique en L", GeoPoint(45.0, 6.0),
        OutdoorGuidanceChainTest.densify(listOf(GeoPoint(45.0, 6.0), corner, GeoPoint(45.0054, 6.00762))), 1200.0, null, null, mode = RunMode.EASY, computedAt = 1)
    private val pause = Roadbook.Point("pause-angle", Roadbook.Role.PAUSE, "Pause à l’angle secret", corner.lat, corner.lon, note = "banc", pauseSeconds = 300)
    private fun runtime(s: OutdoorRoadbookStore?) = OutdoorGuidanceRuntime(File(root, "guidance"), { Instant.ofEpochMilli(1_800_000_000_000L) }, { LocalDate.of(2027, 6, 21) }, s)

    @Test fun roundTripIsEncryptedAndRefusesAnotherGeometry() {
        val book = Roadbook("rb-1", OfflineCoverage.geometryKey(route), OutdoorKind.HIKE, points = listOf(pause))
        store().save(route.id, book)
        assertEquals(book, store().load(route.id, book.routeKey))
        val disk = File(root, "rb").walk().filter { it.isFile }.joinToString("") { String(it.readBytes(), Charsets.ISO_8859_1) }
        assertFalse("nom en clair", disk.contains("secret")); assertFalse("coordonnée en clair", disk.contains("45.0054"))
        assertNull("tracé modifié : pas de rattachement inventé", store().load(route.id, "autre-geometrie"))
        assertNull(store().load("autre-parcours", book.routeKey))
    }

    @Test fun declaredStagesSurviveProcessDeathAndForgetRemovesOnlyTheRoadbook() {
        val first = runtime(store())
        assertTrue(first.open(route, OutdoorKind.WALK)); assertTrue(first.declare(pause))
        // Mort du processus : nouvelle instance, même dossier.
        val second = runtime(store())
        assertTrue(second.open(route, OutdoorKind.WALK))
        assertEquals(listOf("pause-angle"), second.roadbook!!.points.map { it.id })
        assertTrue(second.state.value.sheet!!.points.any { it.id == "pause-angle" })
        second.remove("pause-angle")
        assertTrue(runtime(store()).let { it.open(route, OutdoorKind.WALK); it.roadbook!!.points.isEmpty() })
        // Effacement explicite.
        val third = runtime(store()); third.open(route, OutdoorKind.WALK); third.declare(pause)
        assertEquals(1, store().count())
        assertTrue(third.forgetRoadbook(route, OutdoorKind.WALK))
        assertTrue(third.state.value.active); assertTrue(third.roadbook!!.points.isEmpty())
        assertEquals(0, store().count())
        assertTrue(File(root, "guidance/resume.json").isFile)
    }

    @Test fun withoutAStoreNothingIsWrittenBesideTheResumeSnapshot() {
        val g = runtime(null); g.open(route, OutdoorKind.WALK); g.declare(pause)
        assertFalse(File(root, "rb").exists())
        assertFalse(File(root, "guidance").walk().filter { it.isFile }.any { it.readText().contains("45.0054") })
    }
}
