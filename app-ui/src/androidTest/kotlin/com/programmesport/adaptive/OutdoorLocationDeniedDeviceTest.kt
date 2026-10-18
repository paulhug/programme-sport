package com.programmesport.adaptive

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.adaptive.OutdoorLocationDevice as D
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** À lancer AVANT tout octroi de localisation : le script hôte l'exécute sur une installation neuve. */
@RunWith(AndroidJUnit4::class)
class OutdoorLocationDeniedDeviceTest {
    @Test fun startWithoutLocationPermissionNeverRecordsNeverShowsLocationServiceAndDoesNotCrash() {
        assumeTrue("permission déjà accordée : relancer sur installation neuve",
            D.context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED &&
            D.context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED)
        D.clearRecordings()
        ActivityScenario.launch(MainActivity::class.java).use {
            val pid=android.os.Process.myPid()
            OutdoorRecordingService.command(D.context,OutdoorRecordingService.START,title="SYNTHETIC refusé")
            // Android's foreground-service start timeout is 10 s; a service that stops without
            // startForeground() after startForegroundService() crashes its process.
            SystemClock.sleep(15_000)
            assertEquals(pid,android.os.Process.myPid())
            assertFalse(D.serviceRunning());assertFalse(D.notificationShown())
            assertEquals(OutdoorRecordingPhase.EMPTY,D.runtime.state.value.phase)
            assertTrue(D.recordings.listFiles().orEmpty().none {it.name.endsWith(".outdoor")})
            assertTrue(D.locationRequestsOfApp().isEmpty())
        }
    }
}
