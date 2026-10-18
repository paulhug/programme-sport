package com.programmesport.adaptive

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.adaptive.OutdoorLocationDevice as D
import com.programmesport.outing.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Vrai service de premier plan `location`, vrai LocationManager, fournisseur GPS de test.
 * Préconditions posées par le script hôte : localisation précise + notifications accordées,
 * appop mock_location autorisé pour la seule fixture debug, localisation système active.
 */
@RunWith(AndroidJUnit4::class)
class OutdoorLocationServiceDeviceTest {
    private fun samples()=D.runtime.state.value.samples
    private fun phase()=D.runtime.state.value.phase

    @Before fun setUp() {
        assumeTrue("localisation non accordée par le script hôte",
            D.context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)
        assertFalse("un enregistrement réel est déjà actif",D.runtime.serviceAttached && phase()==OutdoorRecordingPhase.RECORDING)
        D.installGpsTestProvider()
    }
    @After fun tearDown() {
        if(D.serviceRunning()) {OutdoorRecordingService.command(D.context,OutdoorRecordingService.STOP);D.waitUntil("arrêt du service",30_000) {!D.serviceRunning()}}
        D.removeGpsTestProvider()
    }

    @Test fun recordingContinuesInBackgroundAndScreenOffThenPauseStopReleaseLocation() {
        // close() d'ActivityScenario échoue après écran éteint sous TCG (« Current state was null ») ;
        // la fermeture est donc tolérée, jamais les assertions du scénario.
        val scenario=ActivityScenario.launch(MainActivity::class.java)
        try {
            OutdoorRecordingService.command(D.context,OutdoorRecordingService.START,OutdoorKind.RUN,"SYNTHETIC instrumenté")
            D.waitUntil("phase RECORDING") {phase()==OutdoorRecordingPhase.RECORDING}
            D.waitUntil("service location au premier plan",30_000) {D.foregroundLocationService()}
            assertTrue(D.notificationShown())
            val id=D.runtime.state.value.metadata!!.id

            D.waitUntil("abonnement GPS du service",30_000) {D.locationRequestsOfApp().isNotEmpty()}
            D.feedUntil("positions au premier plan") {samples()>=4}
            val foreground=samples()

            // Arrière-plan : l'Activity est arrêtée, le service de premier plan continue.
            D.shell("input keyevent KEYCODE_HOME");SystemClock.sleep(3000)
            D.feedUntil("positions en arrière-plan") {samples()>=foreground+4}
            val background=samples()

            // Écran éteint (pas de Doze profond garanti dans la fenêtre du test).
            D.shell("input keyevent KEYCODE_SLEEP");SystemClock.sleep(3000)
            D.feedUntil("positions écran éteint") {samples()>=background+4}
            val screenOff=samples()
            D.shell("input keyevent KEYCODE_WAKEUP");D.shell("wm dismiss-keyguard")

            // Retour au premier plan par l'interface visible : même enregistrement, même service.
            // (ActivityScenario perd son Activity après écran éteint sous TCG ; la recréation reste
            // couverte par Robolectric activityRecreationDoesNotOwnTheProvider…, pas ici.)
            D.shell("am start --activity-reorder-to-front -n ${D.context.packageName}/com.programmesport.adaptive.MainActivity")
            D.waitUntil("Activity au premier plan",30_000) {D.shell("dumpsys activity activities").lines().any {it.contains("topResumedActivity") && it.contains(D.context.packageName)}}
            assertEquals(OutdoorRecordingPhase.RECORDING,phase());assertTrue(D.foregroundLocationService())

            OutdoorRecordingService.command(D.context,OutdoorRecordingService.PAUSE)
            D.waitUntil("pause") {phase()==OutdoorRecordingPhase.PAUSED}
            D.waitUntil("requêtes de localisation libérées en pause",15_000) {D.locationRequestsOfApp().isEmpty()}
            D.feed(3);assertEquals(screenOff,samples())

            OutdoorRecordingService.command(D.context,OutdoorRecordingService.RESUME)
            D.waitUntil("reprise") {phase()==OutdoorRecordingPhase.RECORDING}
            D.feedUntil("positions après reprise") {samples()>=screenOff+2}

            OutdoorRecordingService.command(D.context,OutdoorRecordingService.STOP)
            D.waitUntil("fin") {phase()==OutdoorRecordingPhase.FINISHED}
            D.waitUntil("service arrêté",30_000) {!D.serviceRunning()}
            assertFalse(D.notificationShown())
            D.waitUntil("aucune requête de localisation après la fin",15_000) {D.locationRequestsOfApp().isEmpty()}
            val finalCount=samples()
            D.feed(3);assertEquals(finalCount,samples())
            val persisted=OutingStore(com.programmesport.EncryptedOutingPersistence(D.recordings)).loadRecording(id)!!
            assertEquals(finalCount,persisted.samples.count {it.use in setOf(SampleUse.ACCEPTED,SampleUse.STILL)})
            assertEquals(RecorderPhase.STOPPED,persisted.phase)
            runBlocking {D.runtime.delete(id)}
            assertFalse(java.io.File(D.recordings,"$id.outdoor").exists())
        } finally {runCatching {scenario.close()}}
    }

    @Test fun duplicateStartWhileRecordingCreatesNoSecondRecording() {
        ActivityScenario.launch(MainActivity::class.java).use {
            OutdoorRecordingService.command(D.context,OutdoorRecordingService.START,OutdoorKind.WALK,"SYNTHETIC doublon")
            D.waitUntil("phase RECORDING") {phase()==OutdoorRecordingPhase.RECORDING}
            val id=D.runtime.state.value.metadata!!.id
            OutdoorRecordingService.command(D.context,OutdoorRecordingService.START,OutdoorKind.WALK,"SYNTHETIC doublon 2")
            SystemClock.sleep(4000)
            assertEquals(id,D.runtime.state.value.metadata!!.id)
            assertEquals(1,D.recordings.listFiles()!!.count {it.name.endsWith(".outdoor") && it.name.startsWith(id)})
            OutdoorRecordingService.command(D.context,OutdoorRecordingService.STOP)
            D.waitUntil("fin") {phase()==OutdoorRecordingPhase.FINISHED}
            runBlocking {D.waitUntil("service arrêté",30_000) {!D.serviceRunning()};D.runtime.delete(id)}
        }
    }
}
