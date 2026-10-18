package com.programmesport.privacy

import com.programmesport.nav.LiveGuidance
import com.programmesport.privacy.LocationPolicy.Permission
import com.programmesport.privacy.LocationPolicy.Session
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

/** Décision produit du propriétaire (11/10/2026 22:21), contrat v8 §15. */
class OwnerDecisionV8Test {
    private fun tmp() = Files.createTempDirectory("v8").toFile()
    private val t0 = Instant.parse("2026-10-11T08:00:00Z")
    private fun act(id: String) = ActivityStore.Activity(id, TrackOrigin.RECORDED, t0,
        (0..50).map { ActivityStore.Sample(44.0 + it * 1e-4, 6.0, t0.plusSeconds(it * 5L), 1200.0 + it) },
        listOf(ActivityStore.Pause(t0.plusSeconds(100), t0.plusSeconds(160))), mapOf("distanceM" to 556.0, "paceSPerKm" to 360.0), "Sortie")

    @Test fun `(1) activite enregistree - coordonnees, heures, pauses, analyse conservees a l'identique, locales, supprimables`() {
        val root = tmp(); val s = ActivityStore(root); s.save(act("a1")); s.save(act("a2").copy(origin = TrackOrigin.IMPORTED_GPX))
        val back = ActivityStore(root).load("a1")!!
        assertEquals(act("a1"), back)
        assertEquals(2, s.list().activities.size)
        val times = ReceivedTimesStore(root); times.put("a1", TrackOrigin.RECORDED, back.samples.map { it.time })
        assertTrue(s.delete("a1", times)); assertNull(s.load("a1")); assertNull(times.get("a1")); assertNotNull(s.load("a2"))
        assertFalse("aucune coordonnée dans toString", act("x").toString().contains("44.0") || act("x").samples[0].toString().contains("44.0"))
    }

    @Test fun `(2) localisation - jamais sans session, arriere-plan avec service de premier plan pendant activite ou guidage`() {
        Permission.values().forEach { p -> listOf(true, false).forEach { fg ->
            val d = LocationPolicy.decide(Session.NONE, fg, p); assertFalse(d.requestUpdates || d.background || d.foregroundServiceLocation) } }
        listOf(Session.RECORDING, Session.GUIDANCE, Session.RECORDING_AND_GUIDANCE).forEach { s ->
            val bg = LocationPolicy.decide(s, false, Permission.PRECISE); assertTrue(bg.requestUpdates && bg.precise && bg.background && bg.foregroundServiceLocation)
            assertFalse(LocationPolicy.decide(s, false, Permission.DENIED).requestUpdates)
            assertFalse(LocationPolicy.decide(s, true, Permission.APPROXIMATE).precise)
        }
        // Fin de session ⇒ arrêt immédiat.
        assertFalse(LocationPolicy.decide(Session.NONE, false, Permission.PRECISE).requestUpdates)
    }

    @Test fun `(3) purge des instantanes a 7 jours ne supprime jamais une activite ni des heures importees`() {
        val root = tmp(); var now = t0
        val acts = ActivityStore(root); acts.save(act("keep")); val times = ReceivedTimesStore(root); times.put("gpx", TrackOrigin.IMPORTED_GPX, listOf(t0))
        val snaps = ResumeSnapshotStore(root, { now }); snaps.save(LiveGuidance.Snapshot("k", 1.0, LiveGuidance.State.ON_ROUTE, 1, 1.0, 1, emptySet()))
        now = t0.plus(Duration.ofDays(8)); assertNull(snaps.load()); snaps.clear()
        now = t0.plus(Duration.ofDays(400))
        assertNotNull("activité gardée jusqu'à suppression", ActivityStore(root).load("keep")); assertEquals(listOf(t0), times.get("gpx"))
        assertEquals(setOf("activities", "times"), root.list()!!.filter { File(root, it).isDirectory }.toSet())
    }

    @Test fun `fichier d'activite corrompu - jamais supprime automatiquement, compte comme illisible`() {
        val root = tmp(); val s = ActivityStore(root); s.save(act("a")); val f = File(root, "activities").listFiles()!!.single()
        f.writeText("{tronqué"); val l = s.list(); assertEquals(0, l.activities.size); assertEquals(1, l.unreadable); assertTrue(f.isFile)
    }
}
