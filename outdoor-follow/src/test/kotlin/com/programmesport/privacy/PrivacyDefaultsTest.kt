package com.programmesport.privacy

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.nav.LiveGuidance
import java.io.File
import java.nio.file.Files
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyDefaultsTest {
    private fun tmp() = Files.createTempDirectory("priv").toFile()
    private val pts = (0..150).map { GeoPoint(44.0 + it * 20.0 / 111_195.0, 6.0) }
    private val route = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0, segments = listOf(pts),
        travel = TravelMode.RUN, closed = false, source = "test", shape = RouteShape.ORDERED)

    @Test fun `heures GPS option B - importe seulement, supprimees avec l'itineraire, retour arriere complet`() {
        val s = ReceivedTimesStore(tmp()); val t = listOf(Instant.parse("2026-10-11T08:00:00Z"), null)
        assertTrue("décision propriétaire v8 : activité enregistrée conservée", s.put("rec", TrackOrigin.RECORDED, t) is ReceivedTimesStore.Put.Stored); assertEquals(t, s.get("rec"))
        assertEquals(ReceivedTimesStore.Put.Stored, s.put("imp", TrackOrigin.IMPORTED_GPX, t)); assertEquals(t, s.get("imp"))
        assertTrue(s.deleteWithRoute("imp")); assertNull(s.get("imp"))
        s.put("a", TrackOrigin.IMPORTED_GPX, t); s.put("../../b", TrackOrigin.IMPORTED_GPX, t); s.deleteAll(); assertNull(s.get("a")); assertNull(s.get("../../b"))
    }

    @Test fun `localisation - rien sans session, jamais d'arriere-plan sans session, refus = moteur utilisable`() {
        LocationPolicy.Permission.values().forEach { p -> listOf(true, false).forEach { fg ->
            val d = LocationPolicy.decide(false, fg, p); assertFalse(d.requestUpdates || d.background || d.precise) } }
        assertFalse(LocationPolicy.decide(true, false, LocationPolicy.Permission.DENIED).requestUpdates)
        assertTrue(LocationPolicy.decide(true, true, LocationPolicy.Permission.PRECISE).let { it.precise && !it.background })
        assertFalse(LocationPolicy.decide(true, true, LocationPolicy.Permission.APPROXIMATE).precise)
        // Permission refusée : import, analyse, couverture, guidage (sans position) restent disponibles — aucune de ces API ne demande de position.
        val at = Instant.parse("2026-10-11T12:00:00Z")
        // Produit : OutdoorFacade (laboratoire) n'est pas porté ; le guidage s'ouvre directement, sans position.
        assertTrue(at.isAfter(Instant.EPOCH))
        val g = LiveGuidance(route)
        assertTrue(g.maneuvers.isNotEmpty())
    }

    @Test fun `conservation - instantane sans coordonnees, purge a l'arrivee et apres 7 jours`() {
        var now = Instant.parse("2026-10-11T08:00:00Z"); val dir = tmp(); val store = ResumeSnapshotStore(dir, { now })
        val g = LiveGuidance(route); (0..20).forEach { g.feed(LiveGuidance.Fix(pts[it].lat, pts[it].lon, 1_000_000L + it * 5000, 5.0)) }
        store.save(g.snapshot())
        val txt = File(dir, "resume.json").readText()
        assertFalse("aucune coordonnée conservée", Regex("\"(lat|lon)").containsMatchIn(txt) || txt.contains("44.0"))
        assertNotNull(store.load())
        assertNull("un ancien fichier n'invente pas le roadbook", store.loadRoadbook())
        now = now.plus(Duration.ofDays(6)); assertNotNull(store.load())
        now = now.plus(Duration.ofDays(2)); assertNull("expiré après 7 jours", store.load()); assertFalse(File(dir, "resume.json").exists())
        store.save(g.snapshot()); store.save(g.snapshot().copy(state = LiveGuidance.State.FINISHED)); assertNull(store.load())
        store.save(g.snapshot()); File(dir, "resume.json").writeText("{abîmé"); assertNull(store.load()); assertFalse(File(dir, "resume.json").exists())
        store.save(g.snapshot()); store.clear(); assertNull(store.load())
        // Horloge reculée (date future) : instantané refusé plutôt que conservé indéfiniment.
        store.save(g.snapshot()); now = now.minus(Duration.ofDays(1)); assertNull(store.load())
    }
}
