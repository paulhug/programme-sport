package com.programmesport.adaptive

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.EncryptedOutingPersistence
import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.nav.CourseCues
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.Roadbook
import java.io.File
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Guidage sur le vrai runtime Android (émulateur logiciel, pas un Galaxy) : câblage de production
 * [SportApplication.outdoorGuidance], roadbook chiffré par l'AndroidKeyStore réel, voix française réelle
 * ou son absence déclarée. Données synthétiques uniquement. L'alias Keystore de production n'est pas supprimé.
 */
@RunWith(AndroidJUnit4::class)
class OutdoorGuidanceDeviceTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentation.targetContext.applicationContext as SportApplication
    private val roadbooks get() = File(app.noBackupFilesDir, "outdoor-roadbooks")
    private val resume get() = File(app.noBackupFilesDir, "outdoor-guidance")
    private val corner = GeoPoint(45.0054, 6.0)
    private val route = RunningRoute("synthetic-device-l", "SYNTHETIC parcours en L", GeoPoint(45.0, 6.0),
        densify(listOf(GeoPoint(45.0, 6.0), corner, GeoPoint(45.0054, 6.00762))), 1200.0, null, null, mode = RunMode.EASY, computedAt = 1)
    private val pause = Roadbook.Point("pause-angle", Roadbook.Role.PAUSE, "SYNTHETIC pause secrète", corner.lat, corner.lon, pauseSeconds = 300)

    @After fun tearDown() {
        instrumentation.runOnMainSync { app.outdoorGuidance.forgetRoadbook(route, OutdoorKind.WALK); app.outdoorGuidance.close() }
    }

    @Test fun declaredStagesAreSealedByTheDeviceKeystoreAndSurviveANewRuntime() {
        val g = app.outdoorGuidance
        assertTrue(g.open(route, OutdoorKind.WALK, announce = false))
        assertTrue(g.declare(pause))
        assertNull("aucun échec de conservation", g.state.value.message)
        val files = roadbooks.listFiles().orEmpty().filter { it.isFile }
        assertEquals(1, files.size)
        val disk = String(files.single().readBytes(), Charsets.ISO_8859_1)
        assertFalse(disk.contains("secrète")); assertFalse(disk.contains("45.0054"))
        assertFalse("resume.json sans coordonnées", File(resume, "resume.json").readText().contains("45.0054"))
        // Nouvelle instance (équivalent de la reprise après mort du processus) : déchiffrement par la clé matérielle logicielle.
        val again = OutdoorGuidanceRuntime(resume, roadbooks = OutdoorRoadbookStore(EncryptedOutingPersistence(roadbooks)))
        assertTrue(again.open(route, OutdoorKind.WALK, announce = false))
        assertEquals(listOf("pause-angle"), again.roadbook!!.points.map { it.id })
        assertTrue(again.forgetRoadbook(route, OutdoorKind.WALK))
        assertTrue(roadbooks.listFiles().orEmpty().none { it.isFile })
        again.close()
    }

    @Test fun frenchVoiceIsEitherReadyOrDeclaredUnavailable() {
        val out = AndroidGuidanceOutput(app)
        instrumentation.runOnMainSync { out.warmUp() }
        val deadline = System.currentTimeMillis() + 120_000
        while (out.voice.value == AndroidGuidanceOutput.Voice.STARTING && System.currentTimeMillis() < deadline) Thread.sleep(250)
        val voice = out.voice.value
        instrumentation.sendStatus(0, Bundle().apply { putString("grok_voice", voice.name) })
        assertTrue("état final $voice", voice == AndroidGuidanceOutput.Voice.READY || voice == AndroidGuidanceOutput.Voice.UNAVAILABLE)
        // Une annonce ne lève jamais d'exception, voix présente ou non.
        out.speak(CourseCues.Cue("device-start", CourseCues.Kind.STARTED, CourseCues.Priority.NORMAL, "Guidage lancé.", null, null, null,
            setOf(CourseCues.Channel.VISUAL, CourseCues.Channel.SPEECH), null))
        out.silence()
    }

    /** Décision du propriétaire (18/10/2026 19:38) : VIBRATE, permission normale accordée à l'installation ; chemin vibreur sans vue. */
    @Test fun vibratePermissionIsGrantedAndTheScreenOffPathNeverThrows() {
        assertEquals(android.content.pm.PackageManager.PERMISSION_GRANTED, app.checkSelfPermission(android.Manifest.permission.VIBRATE))
        val out = AndroidGuidanceOutput(app)
        CourseCues.Haptic.entries.forEach { out.haptic(it) }
        out.hapticsAllowed = false
        out.haptic(CourseCues.Haptic.WARN)
        val vibrator = app.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
        instrumentation.sendStatus(0, Bundle().apply { putString("grok_has_vibrator", vibrator.hasVibrator().toString()) })
    }

    private companion object {
        fun densify(points: List<GeoPoint>, stepM: Double = 20.0): List<GeoPoint> {
            val out = ArrayList<GeoPoint>()
            points.zipWithNext().forEach { (a, b) ->
                val dLat = (b.lat - a.lat) * 111_320.0; val dLon = (b.lon - a.lon) * 111_320.0 * Math.cos(Math.toRadians(a.lat))
                val n = maxOf(1, (Math.hypot(dLat, dLon) / stepM).toInt())
                for (i in 0 until n) out += GeoPoint(a.lat + (b.lat - a.lat) * i / n, a.lon + (b.lon - a.lon) * i / n)
            }
            out += points.last(); return out
        }
    }
}
