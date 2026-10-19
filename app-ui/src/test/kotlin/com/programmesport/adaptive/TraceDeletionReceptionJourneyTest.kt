package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutdoorKind
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = RecordingTestApplication::class)
class TraceDeletionReceptionJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun anUnlinkedOutingHasAnHonestConfirmationAndCancelKeepsItsSource() {
        val app = ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        var now = Instant.parse("2026-10-19T12:00:00Z")
        val runtime = OutdoorRecordingRuntime(app.outdoorRecording.store) { now }
        // Avant la composition : aucun observateur de dépôt UI n’attend le looper.
        runBlocking {
            runtime.start(OutdoorKind.WALK, "Synthétique", null, null, true, true)
            runtime.accept(45.0, 6.0, now, 4.0, null)
            now = now.plusSeconds(10)
            runtime.accept(45.0001, 6.0, now, 4.0, null)
            runtime.finish()
        }
        val id = runtime.state.value.metadata!!.id
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
            OutdoorRecordingPanel(runtime, null, {})
        } } }
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Pas encore dans votre journal sportif.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("recording-trace-expand").performScrollTo().performClick()
        compose.onNodeWithTag("recording-journal-add-first").performScrollTo().assertExists()
        compose.onNodeWithTag("recording-trace-delete").performScrollTo().performClick()
        compose.onNodeWithText("Supprimer cette sortie ?").assertExists()
        compose.onNodeWithText("distance, durée et trace GPS", substring = true).assertExists()
        compose.onNodeWithText("Annuler").performClick()
        compose.runOnIdle {
            assertEquals(id, runtime.state.value.metadata!!.id)
            assertNotNull(runtime.store.metadata(id))
        }
        compose.onNodeWithTag("recording-trace-delete").performScrollTo().performClick()
        compose.onNodeWithTag("recording-confirm").performClick()
        compose.waitUntil(15_000) { runtime.state.value.metadata?.id != id }
    }
}
