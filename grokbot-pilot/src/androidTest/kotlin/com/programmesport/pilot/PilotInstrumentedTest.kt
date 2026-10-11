package com.programmesport.pilot

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import com.programmesport.pilot.vendor.StructuredAvailability
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class PilotInstrumentedTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val pkg = ctx.packageName
    private val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
    private fun shell(cmd: String) = ui.executeShellCommand(cmd).use { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes().decodeToString() }
    private fun storeFile() = File(ctx.filesDir, "availability.txt")

    @After fun cleanup() { storeFile().delete() }

    // --- Cycle de vie ---
    @Test fun lifecycle_demarrageEtFermeture() {
        val s = ActivityScenario.launch(PilotActivity::class.java)
        s.onActivity { assertTrue(it.status.startsWith("sessions=")) }
        s.close()
        assertEquals(Lifecycle.State.DESTROYED, s.state)
    }

    @Test fun lifecycle_arrierePlanPremierPlan() {
        ActivityScenario.launch(PilotActivity::class.java).use { s ->
            s.onActivity { it.increment() }
            s.moveToState(Lifecycle.State.CREATED); assertEquals(Lifecycle.State.CREATED, s.state)
            s.moveToState(Lifecycle.State.RESUMED)
            s.onActivity { assertEquals(1, it.counter) }
        }
    }

    @Test fun lifecycle_recreationRestaureEtat() {
        ActivityScenario.launch(PilotActivity::class.java).use { s ->
            s.onActivity { it.increment(); it.increment() }
            s.recreate() // même chemin que rotation / changement de configuration
            s.onActivity { assertEquals(2, it.counter) }
        }
    }

    @Test fun lifecycle_rotationReelle() {
        ActivityScenario.launch(PilotActivity::class.java).use { s ->
            s.onActivity { it.increment() }
            val before = mutableListOf<Int>(); s.onActivity { before += System.identityHashCode(it) }
            s.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            SystemClock.sleep(3000); InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            s.onActivity {
                assertEquals(android.content.res.Configuration.ORIENTATION_LANDSCAPE, it.resources.configuration.orientation)
                assertNotEquals("activité recréée", before.single(), System.identityHashCode(it))
                assertEquals(1, it.counter)
            }
        }
    }

    // --- Stockage ---
    @Test fun stockage_ecritureLectureSuppression() {
        val s = AvailabilityStore(storeFile())
        s.save(StructuredAvailability.WeeklyAvailability(mapOf(2 to 40)))
        assertEquals(mapOf(2 to 40), (s.load() as AvailabilityStore.Result.Loaded).availability.minutesByDay)
        assertTrue(s.delete()); assertEquals(AvailabilityStore.Result.Missing, s.load())
    }

    @Test fun stockage_corrompu_activiteDemarreSansInventer() {
        storeFile().writeBytes(byteArrayOf(0, 1, 2, -1))
        assertTrue(AvailabilityStore(storeFile()).load() is AvailabilityStore.Result.Corrupt)
        ActivityScenario.launch(PilotActivity::class.java).use { s -> s.onActivity { assertNull("budget non inventé", it.report!!.todayMinutes) } }
    }

    @Test fun stockage_migrationV1_et_repriseApresInterruption() {
        storeFile().writeText("3:50")
        File(ctx.filesDir, "availability.txt.tmp").writeText("v2\n3=9999\n") // écriture interrompue
        val r = AvailabilityStore(storeFile()).load() as AvailabilityStore.Result.Loaded
        assertTrue(r.migratedFromV1); assertEquals(mapOf(3 to 50), r.availability.minutesByDay)
        assertFalse(File(ctx.filesDir, "availability.txt.tmp").exists())
    }

    @Test fun stockage_volumeImportant() {
        val s = AvailabilityStore(storeFile()); val t0 = SystemClock.elapsedRealtime()
        repeat(100) { i -> s.save(StructuredAvailability.WeeklyAvailability((1..7).associateWith { 10 + (i + it) % 120 })); assertTrue(s.load() is AvailabilityStore.Result.Loaded) }
        android.util.Log.i("GrokPilot", "100 cycles save/load ms=${SystemClock.elapsedRealtime() - t0}")
    }

    // --- Permissions ---
    @Test fun permissions_accordeeRefuseeRetiree() {
        shell("pm grant $pkg ${Manifest.permission.ACCESS_FINE_LOCATION}")
        assertEquals(PackageManager.PERMISSION_GRANTED, ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION))
        ActivityScenario.launch(PilotActivity::class.java).use { s -> s.onActivity { assertTrue(it.status.contains("location=granted")) } }
        // D3 (défaut de test corrigé) : `pm revoke` tue le processus de l'app, qui est AUSSI celui de
        // l'instrumentation -> toute la suite s'arrêtait. Le refus et le retrait pendant l'usage sont
        // donc pilotés depuis l'hôte : tools/grokbot-pilot/host_scenarios.sh.
    }

    // --- Outdoor ---
    @Test fun outdoor_importGpx() {
        val gpx = """<?xml version="1.0"?><gpx version="1.1" creator="pilot"><trk><trkseg>
            <trkpt lat="45.8326" lon="6.8652"><ele>1035</ele></trkpt>
            <trkpt lat="45.8336" lon="6.8662"><ele>1040</ele></trkpt>
            <trkpt lat="45.8346" lon="6.8672"><ele>1050</ele></trkpt></trkseg></trk></gpx>"""
        val pts = GpxTrack.parse(gpx.byteInputStream())
        assertEquals(3, pts.size); assertEquals(1050.0, pts.last().ele!!, 0.0)
        assertEquals(272.0, GpxTrack.lengthMeters(pts), 5.0)
        assertThrows(IllegalArgumentException::class.java) { GpxTrack.parse("""<gpx><trkpt lat="95" lon="0"/></gpx>""".byteInputStream()) }
    }

    @Test fun outdoor_simulationGps_fournisseurDeTest() {
        shell("appops set $pkg android:mock_location allow")
        shell("pm grant $pkg ${Manifest.permission.ACCESS_FINE_LOCATION}")
        // D2ter : un processus sans activité au premier plan est soumis aux limites de localisation
        // en arrière-plan (livraison bridée). Le scénario simule une navigation : écran du pilote ouvert.
        val screen = ActivityScenario.launch(PilotActivity::class.java)
        val lm = ctx.getSystemService(LocationManager::class.java)
        val p = "grokpilot"
        lm.addTestProvider(p, ProviderProperties.Builder().build()); lm.setTestProviderEnabled(p, true)
        try {
            val loc = Location(p).apply { latitude = 45.8326; longitude = 6.8652; accuracy = 5f; time = System.currentTimeMillis(); elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() }
            // D2 (bis, constaté sur émulateur GitHub) : getLastKnownLocation reste null pour un fournisseur
            // de test sans abonné. On s'abonne (requestLocationUpdates) puis on republie jusqu'à réception.
            val received = java.util.concurrent.LinkedBlockingQueue<Location>()
            val listener = android.location.LocationListener { received.offer(it) }
            lm.requestLocationUpdates(p, 0L, 0f, listener, android.os.Looper.getMainLooper())
            var last: Location? = null
            try {
                val deadline = SystemClock.elapsedRealtime() + 20_000
                while (last == null && SystemClock.elapsedRealtime() < deadline) {
                    lm.setTestProviderLocation(p, Location(loc).apply { time = System.currentTimeMillis(); elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() })
                    last = received.poll(500, java.util.concurrent.TimeUnit.MILLISECONDS)
                }
            } finally { lm.removeUpdates(listener) }
            assertNotNull("position simulée reçue", last); assertEquals(45.8326, last!!.latitude, 1e-6)
            // Parcours interrompu : fournisseur désactivé -> plus de position fraîche publiée.
            lm.setTestProviderEnabled(p, false); assertFalse(lm.isProviderEnabled(p))
        } finally { lm.removeTestProvider(p); screen.close() }
    }

    // --- Sport ---
    @Test fun sport_packCoachEtAdaptateurSurArt() {
        val pack = ContentPack.load(); assertTrue(ContentPack.evidence().valid)
        val now = ZonedDateTime.of(2026, 10, 12, 0, 30, 0, 0, ZoneId.of("Europe/Paris")).toInstant().toEpochMilli()
        val goal = Goal("g", "Course 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true)
        val input = Input(emptyList(), listOf(goal), emptyList(), pack.equipment.map { it.copy(confirmed = true) }, Settings(easyPace = 390))
        val t = Coach.build(pack, input, emptyList(), now); assertEquals(t, Coach.build(pack, input, emptyList(), now))
        assertTrue(t.sessions.isNotEmpty())
        val avail = StructuredAvailability.WeeklyAvailability(mapOf(1 to 1)) // lundi : 1 min
        val local = AvailabilityAdapter.filterForToday(t, avail, now, ZoneId.of("Europe/Paris"))
        assertEquals(1, local.todayMinutes); assertEquals(t.sessions.count { it.estimatedMinutes > 1 }, local.filtered.size)
        val raw = StructuredAvailability.filterByToday(t, avail, now)
        assertNull("D1 : composant brut voit dimanche (inconnu)", raw.todayMinutes)
    }
}
