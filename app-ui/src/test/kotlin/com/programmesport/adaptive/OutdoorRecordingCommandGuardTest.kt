package com.programmesport.adaptive

import android.Manifest
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Régression du crash ForegroundServiceDidNotStartInTimeException observé sur émulateur API 34
 * (OutdoorLocationDeniedDeviceTest) : sans localisation, aucune demande de service de premier plan.
 * Robolectric n'applique pas le délai Android ; il vérifie seulement qu'aucun service n'est demandé.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
class OutdoorRecordingCommandGuardTest {
    private val app:RecordingTestApplication get()=ApplicationProvider.getApplicationContext()

    @Test fun startAndResumeWithoutLocationNeverRequestAForegroundService() {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        for(action in listOf(OutdoorRecordingService.START,OutdoorRecordingService.RESUME)) {
            OutdoorRecordingService.command(app,action,title="SYNTHETIC")
            assertNull(shadowOf(app).nextStartedService)
            assertEquals("Localisation non autorisée : aucun démarrage.",app.outdoorRecording.state.value.message)
        }
        assertTrue(app.outdoorRecording.store.ids().isEmpty())
    }

    @Test fun startWithLocationStillRequestsTheForegroundService() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        OutdoorRecordingService.command(app,OutdoorRecordingService.START,title="SYNTHETIC")
        assertEquals(OutdoorRecordingService.START,shadowOf(app).nextStartedService?.action)
    }
}
