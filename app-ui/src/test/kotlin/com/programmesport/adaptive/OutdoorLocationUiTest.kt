package com.programmesport.adaptive

import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.location.LocationManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorProgressReason
import com.programmesport.OutdoorRouteProgress
import com.programmesport.RouteWaypoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Synthetic state/callback fixtures: no GPS access, network, permission dialog or location persistence. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorLocationUiTest {
    @get:Rule val compose = createComposeRule()

    private fun show(
        state: OutdoorLocationState,
        requested: Boolean = true,
        progress: OutdoorRouteProgress? = null,
        activate: () -> Unit = {},
        stop: () -> Unit = {},
        retry: () -> Unit = {},
        appSettings: () -> Unit = {},
        locationSettings: () -> Unit = {},
    ) {
        compose.setContent {
            MaterialTheme {
                Surface {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        OutdoorLocationControls(state, requested, activate, stop, retry, progress,
                            appSettings, locationSettings)
                    }
                }
            }
        }
    }

    @Test
    fun hostRequestsFineAndCoarseTogetherOnlyAfterExplicitActivation() {
        val application = ApplicationProvider.getApplicationContext<TestSportApplication>()
        shadowOf(application).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION)
        lateinit var activity: Activity
        compose.setContent {
            val context = LocalContext.current
            activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>().first()
            val session = rememberOutdoorLocationSession()
            MaterialTheme {
                Surface {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        OutdoorLocationControls(session.state, session.requested, session.activate,
                            session.stop, session.retry)
                    }
                }
            }
        }
        compose.onNodeWithText("Localisation inactive").assertExists()
        compose.runOnIdle { assertNull(shadowOf(activity).lastRequestedPermission) }
        compose.onNodeWithTag("outdoor-location-activate").performClick()
        compose.runOnIdle {
            val request = shadowOf(activity).lastRequestedPermission
            assertNotNull(request)
            assertEquals(setOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                request.requestedPermissions.toSet())
        }
    }

    @Test
    fun hostPausesProviderUpdatesOnPauseAndDisposalWithoutRestoringAnOptInSession() {
        val application = ApplicationProvider.getApplicationContext<TestSportApplication>()
        shadowOf(application).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION)
        val manager = application.getSystemService(LocationManager::class.java)
        val location = shadowOf(manager)
        val owner = TestOutdoorLifecycleOwner()
        var visible by mutableStateOf(true)
        compose.runOnIdle {
            location.setLocationEnabled(true)
            location.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
            owner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.setContent {
            MaterialTheme {
                Surface {
                    CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                        if (visible) {
                            val session = rememberOutdoorLocationSession()
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                OutdoorLocationControls(session.state, session.requested, session.activate,
                                    session.stop, session.retry)
                            }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { assertTrue(location.requestLocationUpdateListeners.isEmpty()) }
        compose.onNodeWithTag("outdoor-location-activate").performClick()
        compose.runOnIdle {
            assertFalse(location.requestLocationUpdateListeners.isEmpty())
            owner.registry.currentState = Lifecycle.State.STARTED
            assertTrue(location.requestLocationUpdateListeners.isEmpty())
        }
        compose.onNodeWithText("Localisation en pause").assertExists()
        compose.runOnIdle {
            owner.registry.currentState = Lifecycle.State.RESUMED
            assertFalse(location.requestLocationUpdateListeners.isEmpty())
            visible = false
        }
        compose.runOnIdle {
            assertTrue(location.requestLocationUpdateListeners.isEmpty())
            visible = true
        }
        compose.onNodeWithText("Localisation inactive").assertExists()
        compose.runOnIdle { assertTrue(location.requestLocationUpdateListeners.isEmpty()) }
    }

    @Test
    fun theCompactPositionSwitchUsesTheSameActivationAndStopWithoutAutomaticAction() {
        var requested by mutableStateOf(false)
        var activations=0
        var stops=0
        compose.setContent {MaterialTheme {Surface {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                OutdoorLocationControls(OutdoorLocationState(),requested,
                    {activations++;requested=true},{stops++;requested=false},{},compact=true)
            }
        }}}
        compose.onNodeWithText("Utilisée seulement sur ce téléphone.").assertExists()
        compose.onNodeWithText("Localisation inactive").assertDoesNotExist()
        assertEquals(0,activations);assertEquals(0,stops)
        compose.onNodeWithTag("outdoor-location-activate").performClick()
        assertEquals(1,activations);assertEquals(0,stops)
        compose.onNodeWithTag("outdoor-location-stop").performClick()
        assertEquals(1,activations);assertEquals(1,stops)
        compose.onNodeWithTag("outdoor-location-detail").performClick()
        compose.onNodeWithText("Localisation inactive").assertExists()
    }

    @Test
    fun inactiveScreenNeverActivatesLocationUntilAnExplicitTap() {
        var activation = 0
        var stop = 0
        var retry = 0
        show(OutdoorLocationState(), requested = false,
            activate = { activation++ }, stop = { stop++ }, retry = { retry++ })
        compose.onNodeWithText("Localisation inactive").assertExists()
        compose.onNodeWithText("Position utilisée localement", substring = true).assertExists()
        compose.onNodeWithTag("outdoor-location-stop").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(0, activation)
            assertEquals(0, stop)
            assertEquals(0, retry)
        }
        compose.onNodeWithTag("outdoor-location-activate").performClick()
        compose.runOnIdle { assertEquals(1, activation) }
    }

    @Test
    fun approximatePermissionShowsItsAccuracyWithoutPretendingPreciseRouteProgress() {
        var precisionSettings = 0
        val state = OutdoorLocationState(OutdoorLocationStatus.ACTIVE,
            OutdoorLocationPermission.APPROXIMATE, fix(accuracy = 800.0))
        show(state, progress = OutdoorRouteProgress(distanceToTraceM = 120.0,
            distanceLowerBoundM = 0.0, distanceUpperBoundM = 920.0, routeDistanceM = 2000.0,
            progressM = 400.0, progressFraction = .2, remainingM = 1600.0,
            nextWaypoint = RouteWaypoint("next", "Étape B", GeoPoint(48.85, 2.35)),
            distanceToNextWaypointM = 600.0, reason = OutdoorProgressReason.APPROXIMATE),
            appSettings = { precisionSettings++ })
        compose.onNodeWithText("Position approximative").assertExists()
        compose.onNodeWithText("Rayon estimé par Android : 800 m ; la position réelle peut être en dehors.").assertExists()
        compose.onNodeWithText("Distance au tracé : ≈120 m").assertExists()
        compose.onNodeWithText("Progression :", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Prochaine étape :", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("outdoor-location-progress-unavailable").assertExists()
        compose.runOnIdle { assertEquals(0, precisionSettings) }
        compose.onNodeWithText("Réglages de précision").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, precisionSettings) }
    }

    @Test
    fun denialLeavesRetryAndAndroidSettingsUnderExplicitUserControl() {
        var retries = 0
        var settings = 0
        show(OutdoorLocationState(OutdoorLocationStatus.DENIED),
            retry = { retries++ }, appSettings = { settings++ })
        compose.onNodeWithText("Autorisation de localisation refusée").assertExists()
        compose.runOnIdle {
            assertEquals(0, retries)
            assertEquals(0, settings)
        }
        compose.onNodeWithTag("outdoor-location-retry").performScrollTo().performClick()
        compose.onNodeWithText("Réglages de l’autorisation").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, retries)
            assertEquals(1, settings)
        }
    }

    @Test
    fun unavailablePositionHasNoInventedZeroDistanceOrProgress() {
        show(OutdoorLocationState(OutdoorLocationStatus.UNAVAILABLE,
            OutdoorLocationPermission.PRECISE), progress = OutdoorRouteProgress())
        compose.onNodeWithText("Position temporairement indisponible").assertExists()
        compose.onNodeWithText("Distance au tracé :", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Progression :", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Rayon estimé par Android :", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("outdoor-location-retry").assertExists()
    }

    @Test
    fun missingAccuracyIsUnknownAndCannotAdvertiseReliableProgress() {
        show(OutdoorLocationState(OutdoorLocationStatus.ACTIVE,
            OutdoorLocationPermission.PRECISE, fix(accuracy = null)),
            progress = OutdoorRouteProgress(reason = OutdoorProgressReason.LOW_ACCURACY))
        compose.onNodeWithText("Précision de position inconnue").assertExists()
        compose.onNodeWithText("Précision non fournie par Android").assertExists()
        compose.onNodeWithText("Rayon estimé par Android : 0 m", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Progression indisponible : précision insuffisante ou inconnue.").assertExists()
    }

    @Test
    fun precisePermissionWithPoorActualAccuracyIsClearlyImpreciseAndSuppressesOldProgress() {
        show(OutdoorLocationState(OutdoorLocationStatus.ACTIVE,
            OutdoorLocationPermission.PRECISE, fix(accuracy = 1500.0)),
            progress = OutdoorRouteProgress(distanceToTraceM = 120.0, routeDistanceM = 2000.0,
                progressM = 400.0, progressFraction = .2,
                nextWaypoint = RouteWaypoint("next", "Étape B", GeoPoint(48.85, 2.35)),
                distanceToNextWaypointM = 600.0, reason = OutdoorProgressReason.RELIABLE))
        compose.onNodeWithText("Position imprécise").assertExists()
        compose.onNodeWithText("La mesure actuelle est trop imprécise", substring = true).assertExists()
        compose.onNodeWithText("Rayon estimé par Android : 1,5 km ; la position réelle peut être en dehors.").assertExists()
        compose.onNodeWithText("Progression :", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Prochaine étape :", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("outdoor-location-progress-unavailable").assertExists()
    }

    @Test
    fun explicitStopReturnsToInactiveAndRemovesLiveMeasurements() {
        var requested by mutableStateOf(true)
        var stops = 0
        compose.setContent {
            MaterialTheme {
                Surface {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        val state = if (requested) OutdoorLocationState(OutdoorLocationStatus.ACTIVE,
                            OutdoorLocationPermission.PRECISE, fix(accuracy = 8.0)) else OutdoorLocationState()
                        OutdoorLocationControls(state, requested, {}, { stops++; requested = false }, {})
                    }
                }
            }
        }
        compose.onNodeWithText("Position en direct").assertExists()
        compose.runOnIdle { assertEquals(0, stops) }
        compose.onNodeWithTag("outdoor-location-stop").performScrollTo().performClick()
        compose.onNodeWithText("Localisation inactive").assertExists()
        compose.onNodeWithText("Rayon estimé par Android :", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("outdoor-location-activate").assertExists()
        compose.runOnIdle { assertEquals(1, stops) }
    }

    @Test
    fun reliablePreciseFixShowsActualTraceProgressAndNextWaypointDistance() {
        show(OutdoorLocationState(OutdoorLocationStatus.ACTIVE,
            OutdoorLocationPermission.PRECISE, fix(accuracy = 8.0)),
            progress = OutdoorRouteProgress(distanceToTraceM = 7.0,
                distanceLowerBoundM = 0.0, distanceUpperBoundM = 15.0, routeDistanceM = 2000.0,
                progressM = 400.0, progressFraction = .2, remainingM = 1600.0,
                nextWaypoint = RouteWaypoint("next", "Étape B", GeoPoint(48.85, 2.35)),
                distanceToNextWaypointM = 600.0, reason = OutdoorProgressReason.RELIABLE))
        compose.onNodeWithText("Distance au tracé : ≈7 m").assertExists()
        compose.onNodeWithText("Progression : ≈400 m sur 2 km").assertExists()
        compose.onNodeWithText("Prochaine étape : Étape B").assertExists()
        compose.onNodeWithText("≈600 m sur le tracé jusqu’à cette étape").assertExists()
        compose.onNodeWithTag("outdoor-location-progress-unavailable").assertDoesNotExist()
    }

    @Test
    fun disabledProviderOffersSettingsWithoutOpeningThemAutomatically() {
        var settings = 0
        show(OutdoorLocationState(OutdoorLocationStatus.DISABLED,
            OutdoorLocationPermission.PRECISE), locationSettings = { settings++ })
        compose.onNodeWithText("Localisation désactivée sur l’appareil").assertExists()
        compose.runOnIdle { assertEquals(0, settings) }
        compose.onNodeWithText("Réglages de localisation Android").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, settings) }
    }

    @Test
    fun staleFixNeverDisplaysAnOutdatedProgressEvenIfLastCalculationWasReliable() {
        show(OutdoorLocationState(OutdoorLocationStatus.STALE,
            OutdoorLocationPermission.PRECISE, fix(accuracy = 8.0)),
            progress = OutdoorRouteProgress(distanceToTraceM = 7.0, routeDistanceM = 2000.0,
                progressM = 400.0, progressFraction = .2,
                nextWaypoint = RouteWaypoint("next", "Étape B", GeoPoint(48.85, 2.35)),
                distanceToNextWaypointM = 600.0, reason = OutdoorProgressReason.RELIABLE))
        compose.onNodeWithText("Dernière position trop ancienne").assertExists()
        compose.onNodeWithText("Distance au tracé :", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Progression :", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Prochaine étape :", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("outdoor-location-progress-unavailable").assertExists()
    }

    private fun fix(accuracy: Double?) = OutdoorLocationFix(GeoPoint(48.85, 2.35), accuracy, 100_000_000L,
        provider = "gps")

    private class TestOutdoorLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }
}
