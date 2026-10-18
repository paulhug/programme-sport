package com.programmesport.adaptive

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.GeoPoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.adaptive.OutdoorLocationDevice as D
import com.programmesport.nav.LiveGuidance
import com.programmesport.outing.*
import java.io.File
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Guidage branché sur le vrai service de premier plan `location` (émulateur logiciel, pas un Galaxy) :
 * positions du fournisseur GPS de test, écran éteint ; le guidage reçoit les mêmes positions que le journal,
 * sans second abonnement ; la fin de sortie ferme le guidage, efface `resume.json` et rend la localisation.
 */
@RunWith(AndroidJUnit4::class)
class OutdoorGuidanceServiceDeviceTest {
    // Tracé droit vers le nord : les positions de D.push (≈ 9 m au nord à chaque pas depuis 45,0 / 6,0) le suivent.
    private val route = RunningRoute("synthetic-device-north", "SYNTHETIC tracé nord", GeoPoint(45.0, 6.0),
        (0..60).map { GeoPoint(45.0 + it * 0.0001, 6.0) }, 667.0, null, null, mode = RunMode.EASY, computedAt = 1)
    private val guidance get() = D.app.outdoorGuidance
    private val resume get() = File(D.app.noBackupFilesDir, "outdoor-guidance/resume.json")

    // Seules comptent les vibrations créées pendant ce test : l’historique de vibrator_manager garde les runs précédents.
    private val since = System.currentTimeMillis()
    private val created = Regex("createTime: (\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d{3})")
    private fun createdAt(line: String): Long? = created.find(line)?.groupValues?.get(1)?.let {
        runCatching { java.text.SimpleDateFormat("yyyy MM-dd HH:mm:ss.SSS", java.util.Locale.ROOT)
            .parse("${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} $it")!!.time }.getOrNull()
    }

    @Before fun setUp() {
        assumeTrue("localisation non accordée par le script hôte",
            D.context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
        assertFalse(D.runtime.serviceAttached && D.runtime.state.value.phase == OutdoorRecordingPhase.RECORDING)
        D.installGpsTestProvider()
    }
    @After fun tearDown() {
        // Ne jamais laisser l’écran éteint ou verrouillé à la phase suivante : un START lancé derrière le verrou est refusé.
        D.shell("input keyevent KEYCODE_WAKEUP"); D.shell("wm dismiss-keyguard")
        if (D.serviceRunning()) { OutdoorRecordingService.command(D.context, OutdoorRecordingService.STOP); D.waitUntil("arrêt du service", 30_000) { !D.serviceRunning() } }
        guidance.close(); D.removeGpsTestProvider()
    }

    @Test fun guidanceFollowsTheServiceFixesWithScreenOffAndStopsWithTheOuting() {
        OutdoorRecordingService.command(D.context, OutdoorRecordingService.START, OutdoorKind.WALK, route.name, route.distanceM, route.id)
        D.waitUntil("phase RECORDING") { D.runtime.state.value.phase == OutdoorRecordingPhase.RECORDING }
        assertEquals(route.id, D.runtime.state.value.metadata!!.routeId)
        D.waitUntil("service location au premier plan", 30_000) { D.foregroundLocationService() }
        val requests = D.locationRequestsOfApp().size
        assertTrue("guidage lancé", guidance.open(route, OutdoorKind.WALK, announce = true))
        assertTrue("aucun abonnement GPS ajouté par le guidage", D.locationRequestsOfApp().size <= maxOf(requests, 1))

        D.shell("input keyevent KEYCODE_SLEEP"); SystemClock.sleep(3000)
        D.feedUntil("guidage sur le tracé, écran éteint", 180_000) {
            val u = guidance.state.value.update
            u != null && u.state == LiveGuidance.State.ON_ROUTE && (u.alongM ?: 0.0) > 30.0 && D.runtime.state.value.samples >= 3
        }
        val v = guidance.state.value
        val rec = D.runtime.state.value
        assertEquals("enregistrement intact : phase=${rec.phase} samples=${rec.samples} rejected=${rec.rejected} guidage=${v.message}", OutdoorRecordingPhase.RECORDING, rec.phase)
        assertTrue("samples=${rec.samples}", rec.samples >= 2)
        assertNotNull("annonce attendue ; quiet=${v.quietFr} alerts=${v.update?.alerts} announcing=${v.announcing} resumed=${v.resumed} state=${v.update?.state} along=${v.update?.alongM}", v.lastCue)
        assertTrue(resume.isFile); assertFalse(resume.readText().contains("\"lat\""))
        // Poche, écran toujours éteint : écart de ≈ 120 m → alerte hors tracé de CourseCues (haptique WARN) → vibreur.
        val hasVibrator = D.app.getSystemService(android.os.VibratorManager::class.java).defaultVibrator.hasVibrator()
        val deadline = System.currentTimeMillis() + 150_000
        while (guidance.state.value.update?.state != LiveGuidance.State.OFF_ROUTE && System.currentTimeMillis() < deadline) { D.push(lon = 6.0015); SystemClock.sleep(2300) }
        assertEquals(LiveGuidance.State.OFF_ROUTE, guidance.state.value.update?.state)
        SystemClock.sleep(2000)
        val dump = D.shell("dumpsys vibrator_manager")
        val ours = dump.lines().filter { it.contains(D.context.packageName) || it.contains("uid=${android.os.Process.myUid()}") }
            .filter { (createdAt(it) ?: 0L) >= since - 1000 }
        // WARN (hors tracé) = 3 × 300 ms, une seule fois (repeat=-1), usage NOTIFICATION ; jamais d’attribut alarme.
        val warn = ours.filter { it.contains("Usage=NOTIFICATION") && it.contains("repeat=-1") && Regex("duration=300\\}").findAll(it).count() >= 3 }
        InstrumentationRegistry.getInstrumentation().sendStatus(0, android.os.Bundle().apply {
            putString("grok_has_vibrator", hasVibrator.toString()); putString("grok_since", since.toString())
            putString("grok_vibrations_fresh", ours.size.toString()); putString("grok_vibrations", warn.take(2).joinToString(" | ").take(1500)) })
        assertTrue("aucun attribut alarme", ours.none { it.contains("Usage=ALARM") })
        if (hasVibrator) assertTrue("vibration WARN du guidage écran éteint créée pendant ce test dans vibrator_manager", warn.isNotEmpty())
        D.shell("input keyevent KEYCODE_WAKEUP"); D.shell("wm dismiss-keyguard")

        OutdoorRecordingService.command(D.context, OutdoorRecordingService.STOP)
        D.waitUntil("fin de sortie", 60_000) { D.runtime.state.value.phase == OutdoorRecordingPhase.FINISHED }
        D.waitUntil("guidage fermé avec la sortie", 30_000) { !guidance.state.value.active }
        assertFalse("instantané effacé", resume.exists())
        D.waitUntil("localisation rendue", 30_000) { D.locationRequestsOfApp().isEmpty() }
    }
}
