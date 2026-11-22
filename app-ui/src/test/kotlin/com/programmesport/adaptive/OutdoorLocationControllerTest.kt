package com.programmesport.adaptive

import android.Manifest
import android.app.Application
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationProvider
import android.os.CancellationSignal
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorLocationStatus
import java.time.Duration
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowLocationManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorLocationControllerTest {
    private lateinit var context: Application
    private lateinit var manager: LocationManager
    private lateinit var providers: ShadowLocationManager
    private lateinit var controller: OutdoorLocationController
    private var now = 100_000_000_000L

    @Before fun setup() {
        context = ApplicationProvider.getApplicationContext()
        manager = context.getSystemService(LocationManager::class.java)
        providers = shadowOf(manager)
        providers.setLocationEnabled(true)
        providers.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        providers.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        shadowOf(context).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        controller = OutdoorLocationController(context, { now }, requestCurrent = { _, _, _ -> }, requestProvider = null)
    }

    @After fun tearDown() = controller.close()

    private fun grantPrecise() = shadowOf(context).grantPermissions(
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
    )
    private fun grantApproximate() = shadowOf(context).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
    private fun active() = controller.setSession(enabled = true, foreground = true)
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun tick() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_001))
    private fun location(
        provider: String = LocationManager.GPS_PROVIDER,
        latitude: Double = 44.66,
        longitude: Double = 6.77,
        accuracy: Float? = 5f,
        at: Long = now,
    ) = Location(provider).apply {
        this.latitude = latitude
        this.longitude = longitude
        accuracy?.let { this.accuracy = it }
        elapsedRealtimeNanos = at
        time = 1_000L
    }
    private fun gpsListener(): LocationListener = providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).single()
    @Test fun acquisitionCountsOnlyTheVoluntaryObservationAndSeparatesWaitingFromFixAge() {
        grantPrecise();active()
        val callback=gpsListener()
        callback.onLocationChanged(location())
        assertNull(controller.acquisitionProbe.snapshot()) // No diagnostic opt-in.
        now+=2_000_000_000L
        controller.acquisitionProbe.begin()
        callback.onLocationChanged(location(at=now-120_000_000_000L))
        now+=1_234_000_000L
        val fresh=location(at=now,accuracy=2f)
        callback.onLocationChanged(fresh)
        callback.onLocationChanged(fresh) // Duplicate is not a newly retained fix.
        val snapshot=controller.acquisitionProbe.snapshot()!!
        assertEquals(1L,snapshot.accepted)
        assertEquals(2L,snapshot.rejected)
        assertEquals(1_234L,snapshot.firstAcceptedMs)
        assertEquals(2_000L,snapshot.requestAgeAtOpenMs)
        assertEquals(listOf("GPS","NETWORK"),snapshot.providers)
        assertEquals(OutdoorLocationPermission.PRECISE,snapshot.permission)
        assertEquals("OutdoorAcquisitionSnapshot(REDACTED)",snapshot.toString())
        controller.acquisitionProbe.end()
        callback.onLocationChanged(location(at=now+1))
        assertNull(controller.acquisitionProbe.snapshot())
    }

    @Test fun pauseRevokesAcquisitionAndOldEmptyCurrentCallbackCannotPolluteTheNextObservation() {
        controller.close()
        val replies=mutableListOf<(Location?)->Unit>()
        controller=OutdoorLocationController(context,{now},requestCurrent={_,_,reply->replies+=reply},requestProvider=null)
        grantPrecise();active();controller.acquisitionProbe.begin()
        assertEquals(2,replies.size) // GPS and network are both asked, neither blocks the other.
        replies.first()(null)
        assertEquals(1L,controller.acquisitionProbe.snapshot()!!.emptyCurrent)
        controller.setSession(true,false)
        assertNull(controller.acquisitionProbe.snapshot())
        active();controller.acquisitionProbe.begin()
        replies.first()(null)
        assertEquals(0L,controller.acquisitionProbe.snapshot()!!.emptyCurrent)
        replies.last()(null)
        assertEquals(1L,controller.acquisitionProbe.snapshot()!!.emptyCurrent)
        shadowOf(context).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        controller.refresh()
        assertNull(controller.acquisitionProbe.snapshot())
    }
    private fun assertStopped() {
        assertTrue(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        assertTrue(providers.getLocationUpdateListeners(LocationManager.NETWORK_PROVIDER).isEmpty())
        assertNull(controller.state.value.fix)
    }

    @Test fun noRegistrationOrPointBeforeExplicitConsentEvenWithPermission() {
        grantPrecise()
        controller.setSession(enabled = false, foreground = true)
        assertEquals(OutdoorLocationStatus.INACTIVE, controller.state.value.status)
        assertStopped()
        assertTrue(shadowOf(context).getReceiversForIntent(Intent(LocationManager.PROVIDERS_CHANGED_ACTION)).isEmpty())
    }

    @Test fun aNewOwnerDoesNotRestoreConsentAndOldCallbacksCannotReachItsNewSession() {
        grantPrecise();active()
        val oldListener=gpsListener()
        oldListener.onLocationChanged(location());idle()
        assertNotNull(controller.state.value.fix)
        controller.close()
        controller=OutdoorLocationController(context, { now }, requestCurrent = { _, _, _ -> }, requestProvider = null)
        controller.setSession(enabled=false,foreground=true)
        oldListener.onLocationChanged(location());idle()
        assertStopped();assertEquals(OutdoorLocationStatus.INACTIVE,controller.state.value.status)
        active()
        oldListener.onLocationChanged(location());idle()
        assertNull(controller.state.value.fix);assertEquals(OutdoorLocationStatus.WAITING,controller.state.value.status)
        providers.simulateLocation(LocationManager.GPS_PROVIDER,location(latitude=44.67));idle()
        assertEquals(44.67,controller.state.value.fix!!.point.lat,0.0)
    }

    @Test fun activationWithoutPermissionIsDeniedAndDoesNotReadProviders() {
        active()
        assertEquals(OutdoorLocationStatus.DENIED, controller.state.value.status)
        assertEquals(OutdoorLocationPermission.NONE, controller.state.value.permission)
        assertStopped()
    }

    @Test fun precisePermissionUsesGpsAndPlatformFallbackThenPublishesActualAccuracy() {
        grantPrecise()
        active()
        assertEquals(OutdoorLocationStatus.WAITING, controller.state.value.status)
        assertFalse(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        assertFalse(providers.getLocationUpdateListeners(LocationManager.NETWORK_PROVIDER).isEmpty())
        providers.simulateLocation(LocationManager.GPS_PROVIDER, location())
        idle()
        val state = controller.state.value
        assertEquals(OutdoorLocationStatus.ACTIVE, state.status)
        assertEquals(OutdoorLocationPermission.PRECISE, state.permission)
        assertEquals(44.66, state.fix!!.point.lat, 0.000001)
        assertEquals(5.0, state.fix!!.accuracyM!!, 0.0)
        assertEquals(LocationManager.GPS_PROVIDER, state.fix!!.provider)
    }

    @Test fun approximatePermissionAllowsAndroidProvidersAndKeepsReportedUncertainty() {
        grantApproximate()
        active()
        assertFalse(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        providers.simulateLocation(LocationManager.NETWORK_PROVIDER,
            location(provider = LocationManager.NETWORK_PROVIDER, accuracy = 1_500f))
        idle()
        assertEquals(OutdoorLocationPermission.APPROXIMATE, controller.state.value.permission)
        assertEquals(OutdoorLocationStatus.ACTIVE, controller.state.value.status)
        assertEquals(1_500.0, controller.state.value.fix!!.accuracyM!!, 0.0)
    }

    @Test fun approximatePermissionCanUseGpsWithoutAnyNetworkProvider() {
        grantApproximate()
        providers.removeProvider(LocationManager.NETWORK_PROVIDER)
        active()
        assertEquals(OutdoorLocationStatus.WAITING, controller.state.value.status)
        assertFalse(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        assertTrue(providers.getLocationUpdateListeners(LocationManager.NETWORK_PROVIDER).isEmpty())
        // Robolectric does not implement Android's coarse obfuscation. This fixture is the
        // already-obfuscated result delivered by Android, not a precise point rounded by us.
        providers.simulateLocation(LocationManager.GPS_PROVIDER, location(latitude = 44.65, longitude = 6.78, accuracy = 2_000f))
        idle()
        val state = controller.state.value
        assertEquals(OutdoorLocationStatus.ACTIVE, state.status)
        assertEquals(OutdoorLocationPermission.APPROXIMATE, state.permission)
        assertEquals(2_000.0, state.fix!!.accuracyM!!, 0.0)
        assertEquals(LocationManager.GPS_PROVIDER, state.fix!!.provider)
    }

    @Test fun oemGpsPermissionRejectionKeepsWorkingNetworkFallbackWithoutRepeatedRegistration() {
        grantApproximate()
        controller.close()
        var attempts = 0
        controller = OutdoorLocationController(context, { now }) { manager, provider, listener ->
            attempts++
            if (provider == LocationManager.GPS_PROVIDER) throw SecurityException("Synthetic OEM restriction")
            manager.requestLocationUpdates(provider, 2_000L, 0f, listener, Looper.getMainLooper())
        }
        active()
        assertEquals(OutdoorLocationStatus.WAITING, controller.state.value.status)
        assertTrue(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        val listener = providers.getLocationUpdateListeners(LocationManager.NETWORK_PROVIDER).single()
        controller.refresh()
        controller.setSession(enabled = true, foreground = true)
        assertEquals(2, attempts)
        assertSame(listener, providers.getLocationUpdateListeners(LocationManager.NETWORK_PROVIDER).single())
        providers.simulateLocation(LocationManager.NETWORK_PROVIDER,
            location(provider = LocationManager.NETWORK_PROVIDER, accuracy = 2_000f))
        idle()
        assertEquals(OutdoorLocationStatus.ACTIVE, controller.state.value.status)
        assertEquals(OutdoorLocationPermission.APPROXIMATE, controller.state.value.permission)
    }

    @Test fun permissionRevocationDuringPartialRegistrationRemovesAlreadyRegisteredProvider() {
        grantPrecise()
        controller.close()
        controller = OutdoorLocationController(context, { now }) { manager, provider, listener ->
            if (provider == LocationManager.NETWORK_PROVIDER) {
                assertFalse(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
                shadowOf(context).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                throw SecurityException("Synthetic permission revocation")
            }
            manager.requestLocationUpdates(provider, 2_000L, 0f, listener, Looper.getMainLooper())
        }
        active()
        assertEquals(OutdoorLocationStatus.DENIED, controller.state.value.status)
        assertEquals(OutdoorLocationPermission.NONE, controller.state.value.permission)
        assertStopped()
        assertTrue(shadowOf(context).getReceiversForIntent(Intent(LocationManager.PROVIDERS_CHANGED_ACTION)).isEmpty())
    }

    @Test fun backgroundPauseClearsPointAndLatePreviousSessionCallbacksCannotRestoreIt() {
        grantPrecise()
        active()
        val oldListener = gpsListener()
        oldListener.onLocationChanged(location())
        assertNotNull(controller.state.value.fix)
        controller.setSession(enabled = true, foreground = false)
        assertStopped()
        assertEquals(OutdoorLocationStatus.INACTIVE, controller.state.value.status)
        oldListener.onLocationChanged(location())
        assertStopped()
        active()
        oldListener.onLocationChanged(location())
        assertNull(controller.state.value.fix)
        assertEquals(OutdoorLocationStatus.WAITING, controller.state.value.status)
    }

    @Test fun optOutAndDisposalRemoveCallbacksReceiverAndDoNotRestart() {
        grantPrecise()
        active()
        gpsListener().onLocationChanged(location())
        controller.setSession(enabled = false, foreground = true)
        assertStopped()
        assertTrue(shadowOf(context).getReceiversForIntent(Intent(LocationManager.PROVIDERS_CHANGED_ACTION)).isEmpty())
        active()
        controller.close()
        controller.refresh()
        active()
        assertStopped()
        assertEquals(OutdoorLocationStatus.INACTIVE, controller.state.value.status)
    }

    @Test fun preciseRevocationFallsBackToCoarseWithoutRetainingPrecisePointThenDenialStops() {
        grantPrecise()
        active()
        gpsListener().onLocationChanged(location())
        shadowOf(context).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        controller.refresh()
        assertEquals(OutdoorLocationPermission.APPROXIMATE, controller.state.value.permission)
        assertNull(controller.state.value.fix)
        assertFalse(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        assertFalse(providers.getLocationUpdateListeners(LocationManager.NETWORK_PROVIDER).isEmpty())
        shadowOf(context).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        tick()
        assertEquals(OutdoorLocationStatus.DENIED, controller.state.value.status)
        assertStopped()
    }

    @Test fun stalePointClearsAfterMonotonicDeadlineWithoutWallClockDependence() {
        grantPrecise()
        active()
        gpsListener().onLocationChanged(location())
        now += 30_001_000_000L
        tick()
        assertEquals(OutdoorLocationStatus.STALE, controller.state.value.status)
        assertNull(controller.state.value.fix)
        assertFalse(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        gpsListener().onLocationChanged(location(latitude = 44.661))
        assertEquals(OutdoorLocationStatus.ACTIVE, controller.state.value.status)
    }

    @Test fun rejectsInvalidFutureStaleAndOutOfOrderFixesWithoutReplacingFreshPoint() {
        grantPrecise()
        active()
        val listener = gpsListener()
        listener.onLocationChanged(location())
        val first = controller.state.value.fix
        listener.onLocationChanged(location(latitude = Double.NaN, at = now + 1))
        listener.onLocationChanged(location(accuracy = -1f, at = now + 1))
        listener.onLocationChanged(location(latitude = 44.67, at = now + 1))
        listener.onLocationChanged(location(latitude = 44.68, at = now - 1))
        listener.onLocationChanged(location(latitude = 44.69, at = now - 31_000_000_000L))
        assertEquals(first, controller.state.value.fix)
        now += 1_000_000_000L
        listener.onLocationChanged(location(latitude = 44.665))
        assertEquals(44.665, controller.state.value.fix!!.point.lat, 0.000001)
    }

    @Test fun noAccuracyIsNotInventedAndLastKnownLocationIsNotReadOnOptIn() {
        grantPrecise()
        providers.setLastKnownLocation(LocationManager.GPS_PROVIDER, location(at = now - 1_000_000_000L))
        active()
        assertNull(controller.state.value.fix)
        gpsListener().onLocationChanged(location(accuracy = null))
        assertEquals(OutdoorLocationStatus.ACTIVE, controller.state.value.status)
        assertNull(controller.state.value.fix!!.accuracyM)
    }

    @Test fun disabledDeviceLocationIsClearAndSettingsBroadcastCanResumeAcquisition() {
        grantPrecise()
        providers.setLocationEnabled(false)
        active()
        assertEquals(OutdoorLocationStatus.DISABLED, controller.state.value.status)
        assertStopped()
        providers.setLocationEnabled(true)
        providers.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        context.sendBroadcast(Intent(LocationManager.PROVIDERS_CHANGED_ACTION))
        idle()
        assertEquals(OutdoorLocationStatus.WAITING, controller.state.value.status)
        assertFalse(providers.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
    }

    @Test fun missingUsableProviderIsUnavailableAndColdAcquisitionTimesOutWithoutFakePoint() {
        grantApproximate()
        providers.removeProvider(LocationManager.NETWORK_PROVIDER)
        providers.removeProvider(LocationManager.GPS_PROVIDER)
        active()
        assertEquals(OutdoorLocationStatus.UNAVAILABLE, controller.state.value.status)
        assertStopped()
    }

    @Test fun coldAcquisitionBecomesTemporarilyUnavailableButCanRecoverOnRealFix() {
        grantPrecise()
        active()
        now += 30_001_000_000L
        tick()
        assertEquals(OutdoorLocationStatus.UNAVAILABLE, controller.state.value.status)
        assertNull(controller.state.value.fix)
        gpsListener().onLocationChanged(location())
        assertEquals(OutdoorLocationStatus.ACTIVE, controller.state.value.status)
    }
    @Test fun unavailableNetworkDoesNotEraseFreshGpsButCannotKeepAnExpiredPoint() {
        grantPrecise(); active()
        val callback = gpsListener()
        callback.onLocationChanged(location())
        callback.onStatusChanged(LocationManager.NETWORK_PROVIDER, LocationProvider.TEMPORARILY_UNAVAILABLE, null)
        assertEquals(OutdoorLocationStatus.ACTIVE, controller.state.value.status)
        assertEquals(44.66, controller.state.value.fix!!.point.lat, 0.0)
        now += 31_000_000_000L
        callback.onStatusChanged(LocationManager.NETWORK_PROVIDER, LocationProvider.OUT_OF_SERVICE, null)
        assertEquals(OutdoorLocationStatus.UNAVAILABLE, controller.state.value.status)
        assertNull(controller.state.value.fix)
    }

    @Test fun providerChangeRetainsOnlyFreshFixFromStillAvailableProvider() {
        grantPrecise(); active()
        gpsListener().onLocationChanged(location())
        providers.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        controller.refresh()
        assertEquals(OutdoorLocationStatus.ACTIVE, controller.state.value.status)
        assertEquals(LocationManager.GPS_PROVIDER, controller.state.value.fix!!.provider)
        providers.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        controller.refresh()
        assertNull(controller.state.value.fix)
    }

    @Test fun currentRequestsRaceProvidersAndCancelWithoutAcceptingLateOrStaleResult() {
        grantPrecise(); controller.close()
        providers.setProviderEnabled(LocationManager.FUSED_PROVIDER, true)
        val requests=linkedMapOf<String,Pair<CancellationSignal,(Location?)->Unit>>()
        controller = OutdoorLocationController(context, { now }, requestCurrent = { provider, cancellation, callback ->
            requests[provider] = cancellation to callback
        }, requestProvider = { manager, provider, callback ->
            manager.requestLocationUpdates(provider, 2_000L, 0f, callback, Looper.getMainLooper())
        })
        active()
        assertEquals(setOf(LocationManager.FUSED_PROVIDER,LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER),requests.keys)
        val gps=requests.getValue(LocationManager.GPS_PROVIDER).second
        gps(location(at = now - 31_000_000_000L))
        assertNull(controller.state.value.fix)
        // Fused can remain silent; the independent GPS current response is usable immediately.
        gps(location())
        assertEquals(OutdoorLocationStatus.ACTIVE, controller.state.value.status)
        assertEquals(LocationManager.GPS_PROVIDER,controller.state.value.fix!!.provider)
        controller.setSession(enabled = false, foreground = true)
        assertTrue(requests.values.all {it.first.isCanceled})
        gps(location())
        assertStopped()
        assertEquals(OutdoorLocationStatus.INACTIVE, controller.state.value.status)
    }

    @Test fun aRecentCachedFixFromBeforeForegroundOrPermissionReacquisitionIsNeverPromotedByTheNewCallback() {
        controller.close();grantPrecise()
        val replies=mutableListOf<(Location?)->Unit>()
        val callbacks=mutableListOf<LocationListener>()
        controller=OutdoorLocationController(context,{now},
            requestCurrent={_,_,reply->replies+=reply},requestProvider={_,_,callback->callbacks+=callback})
        active()
        val first=callbacks.first();val oldReply=replies.first()
        oldReply(location(at=now-1_000_000_000L))
        assertNull(controller.state.value.fix)
        first.onLocationChanged(location());assertNotNull(controller.state.value.fix)
        controller.setSession(true,false)
        now+=5_000_000_000L;active()
        val resumed=callbacks.last()
        assertNotSame(first,resumed)
        oldReply(location(latitude=46.0));first.onLocationChanged(location(latitude=46.0))
        assertNull(controller.state.value.fix)
        replies.last()(location(at=now-1_000_000_000L))
        assertNull(controller.state.value.fix)
        resumed.onLocationChanged(location());assertEquals(44.66,controller.state.value.fix!!.point.lat,0.0)
        now+=1_000_000_000L
        shadowOf(context).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        controller.refresh()
        val coarse=callbacks.last();assertNotSame(resumed,coarse)
        resumed.onLocationChanged(location(latitude=47.0))
        replies.last()(location(at=now-1_000_000_000L))
        assertNull(controller.state.value.fix)
        coarse.onLocationChanged(location(latitude=44.67,accuracy=100f))
        assertEquals(OutdoorLocationPermission.APPROXIMATE,controller.state.value.permission)
        assertEquals(44.67,controller.state.value.fix!!.point.lat,0.0)
    }

}
