package com.programmesport.adaptive

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.adaptive.OutdoorLocationDevice as D
import com.programmesport.outing.*
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Mort réelle du processus pendant un enregistrement. Deux instrumentations pilotées par
 * tools/grok-instrumented/run.py : `grokPhase=writer` démarre et publie son PID puis reste
 * vivant ; l'hôte tue ce PID (kill -9 via run-as, équivalent LMK) ou révoque la permission ;
 * `grokPhase=reader` vérifie dans un nouveau PID. Sans argument, les deux cas sont ignorés.
 */
@RunWith(AndroidJUnit4::class)
class OutdoorProcessDeathDeviceTest {
    private val phaseArg get()=InstrumentationRegistry.getArguments().getString("grokPhase")
    private val marker get()=File(D.context.filesDir,"grok-process-death.marker")

    @Test fun writer() {
        assumeTrue(phaseArg=="writer")
        assertEquals(PackageManager.PERMISSION_GRANTED,D.context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION))
        D.clearRecordings();marker.delete()
        D.installGpsTestProvider()
        ActivityScenario.launch(MainActivity::class.java)
        OutdoorRecordingService.command(D.context,OutdoorRecordingService.START,OutdoorKind.HIKE,"SYNTHETIC mort processus")
        D.waitUntil("phase RECORDING") {D.runtime.state.value.phase==OutdoorRecordingPhase.RECORDING}
        D.waitUntil("abonnement GPS du service",30_000) {D.locationRequestsOfApp().isNotEmpty()}
        D.feedUntil("positions") {D.runtime.state.value.samples>=3}
        val id=D.runtime.state.value.metadata!!.id
        val tmp=File(marker.path+".tmp");tmp.writeText("${android.os.Process.myPid()} $id ${D.runtime.state.value.samples}");tmp.renameTo(marker)
        // Stay alive with the service, listener and Activity live until the host kills this PID.
        val end=SystemClock.uptimeMillis()+240_000
        while(SystemClock.uptimeMillis()<end) {D.push();SystemClock.sleep(2300)}
        fail("le processus n'a pas été tué par l'hôte")
    }

    @Test fun reader() {
        assumeTrue(phaseArg=="reader")
        val (pid,id,_)=marker.readText().split(" ")
        assertNotEquals(pid.toInt(),android.os.Process.myPid())
        // START_NOT_STICKY : aucun service relancé, aucune requête de localisation, aucune reprise GPS automatique.
        assertFalse(D.serviceRunning());assertFalse(D.notificationShown())
        assertTrue(D.locationRequestsOfApp().isEmpty())
        val store=OutingStore(com.programmesport.EncryptedOutingPersistence(D.recordings))
        val persisted=store.loadRecording(id)!!
        assertTrue("au moins les positions publiées avant la mort",persisted.samples.size>=3)
        assertNotEquals(RecorderPhase.STOPPED,persisted.phase)
        runBlocking {D.runtime.refresh()}
        assertEquals(id,D.runtime.state.value.metadata!!.id)
        assertEquals(OutdoorRecordingPhase.INTERRUPTED,D.runtime.state.value.phase)
        assertTrue(D.runtime.state.value.incomplete)
        // Fin explicite : la trace devient terminée et marquée interrompue, sans GPS inventé.
        val before=persisted.samples.size
        runBlocking {D.runtime.finish()}
        val finished=store.loadRecording(id)!!
        assertEquals(RecorderPhase.STOPPED,finished.phase);assertEquals(before,finished.samples.size)
        assertTrue(store.readMarks(id).any {it.kind==OutingMarkKind.INTERRUPT})
        runBlocking {D.runtime.delete(id)};marker.delete();D.removeGpsTestProvider()
    }
}
