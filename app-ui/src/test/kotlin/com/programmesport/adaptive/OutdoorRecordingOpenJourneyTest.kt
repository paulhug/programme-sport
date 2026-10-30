package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutdoorKind
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = RecordingTestApplication::class)
class OutdoorRecordingOpenJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun openingTheSameRealOutingTwiceShowsItsCommandsWithoutStartingAnyGps() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val app = ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        val runtime = app.outdoorRecording
        compose.repositoryFixture {
            vm.repo.reset()
            runtime.start(OutdoorKind.WALK, "SYNTHETIC sortie existante", 15000.0, null, true, true)
            runtime.finish()
        }
        compose.awaitOrDump("journal chargé") { vm.state.value.loaded }
        val id = requireNotNull(runtime.state.value.metadata).id
        var request by mutableLongStateOf(1L)
        compose.activity.setContent { val state by vm.state.collectAsState(); MaterialTheme { RoutePlannerScreen(vm, state, null, "Retour", {},
            openRecordingId = id, openRecordingRequest = request) } }
        compose.awaitOrDump("sortie réelle ouverte") { compose.onAllNodesWithTag("outdoor-recording-panel").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("recording-phase").performScrollTo().assertTextContains("Activité terminée", substring = true)
        compose.onNodeWithTag("outing").assertExists()
        compose.onNodeWithTag("outing-stop").performScrollTo().performClick()
        compose.onNodeWithTag("outdoor-panel-close").performClick()
        compose.awaitOrDump("panneau fermé") { compose.onAllNodesWithTag("outdoor-recording-panel").fetchSemanticsNodes().isEmpty() }
        compose.runOnIdle { request++ }
        compose.awaitOrDump("même sortie rouverte sur sa page") { compose.onAllNodesWithTag("outing").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("recording-open-measured").performScrollTo().performClick()
        compose.onNodeWithTag("outing").assertDoesNotExist()
        compose.onNodeWithTag("map-gestures").assertExists()
        assertEquals(id, runtime.state.value.metadata!!.id)
        assertEquals(OutdoorRecordingPhase.FINISHED, runtime.state.value.phase)
        var intent = shadowOf(app).nextStartedService
        while (intent != null) {
            assertFalse(intent.component?.className == OutdoorRecordingService::class.java.name &&
                intent.action in setOf(OutdoorRecordingService.START, OutdoorRecordingService.RESUME))
            intent = shadowOf(app).nextStartedService
        }
        assertTrue(compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.activities.isEmpty() })
    }
    @Test fun anOldNotificationCannotReplaceAnotherOpenRecordingOrPretendItWasOpened() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val runtime = ApplicationProvider.getApplicationContext<RecordingTestApplication>().outdoorRecording
        val old = compose.repositoryFixture {
            vm.repo.reset()
            runtime.start(OutdoorKind.WALK, "SYNTHETIC ancienne sortie", null, null, true, true)
            val id = runtime.state.value.metadata!!.id
            runtime.finish()
            runtime.start(OutdoorKind.WALK, "SYNTHETIC sortie ouverte", null, null, true, true)
            id
        }
        val active = requireNotNull(runtime.state.value.metadata).id
        compose.activity.setContent { val state by vm.state.collectAsState(); MaterialTheme { RoutePlannerScreen(vm, state, null, "Retour", {}, openRecordingId = old) } }
        compose.awaitOrDump("ancienne notification refusée explicitement") { compose.onAllNodesWithTag("recording-open-error").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("recording-open-error").performScrollTo().assertTextContains("Une autre sortie est ouverte", substring = true)
        assertEquals(active, runtime.state.value.metadata!!.id)
        assertEquals(OutdoorRecordingPhase.RECORDING, runtime.state.value.phase)
        assertEquals(setOf(old, active), runtime.store.ids().toSet())
        assertTrue(compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.activities.isEmpty() })
        compose.repositoryFixture { runtime.finish() }
    }

    @Test fun anUnavailableNotificationIdGivesARefusalWithoutReplacingTheRetainedTrace() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val runtime = ApplicationProvider.getApplicationContext<RecordingTestApplication>().outdoorRecording
        compose.repositoryFixture {
            vm.repo.reset()
            runtime.start(OutdoorKind.WALK, "SYNTHETIC sortie conservée", null, null, true, true)
            runtime.finish()
        }
        val retained = runtime.state.value
        compose.activity.setContent { val state by vm.state.collectAsState(); MaterialTheme { RoutePlannerScreen(vm, state, null, "Retour", {}, openRecordingId = "SYNTHETIC absent") } }
        compose.awaitOrDump("identifiant indisponible refusé") { compose.onAllNodesWithTag("recording-open-error").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("recording-open-error").performScrollTo().assertTextContains("Cette sortie n'a pas pu être ouverte", substring = true)
        assertEquals(retained, runtime.state.value)
        assertEquals(listOf(retained.metadata!!.id), runtime.store.ids())
        assertTrue(compose.repositoryFixture { vm.repo.sportSnapshot(vm.pack).input.activities.isEmpty() })
    }
}
