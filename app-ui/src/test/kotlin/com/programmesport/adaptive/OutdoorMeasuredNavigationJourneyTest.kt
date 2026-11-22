package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import java.time.Duration
import android.os.Looper
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real planner/recap/measurement binding. Default navigation callback deliberately exercises
 * the component's own retained ID; Main already supplies its own ID. No GPU/pixel or GPS claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h1000dp",application=RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorMeasuredNavigationJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun explicitlyOpenedMeasuredTraceSurvivesRotationWithoutReopeningGpsOrInventingAPlannedTrace() {
        val app=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        val runtime=app.outdoorRecording
        compose.repositoryFixture {
            runtime.start(OutdoorKind.RUN,"Synthetic measured outing",null,null,true,true)
            runtime.accept(45.0,6.0,app.recordingNow(),5.0,null)
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
        compose.repositoryFixture {
            runtime.accept(45.0001,6.0,app.recordingNow(),5.0,null)
            runtime.finish()
        }
        val id=runtime.state.value.metadata!!.id
        val original=compose.repositoryFixture {runtime.store.loadRecording(id)!!.samples}
        val vm=AppModel(app)
        val snapshot=compose.repositoryFixture {Snapshot(vm.repo.current(),true)}
        val restore=StateRestorationTester(compose)
        restore.setContent {MaterialTheme {Surface {RoutePlannerScreen(vm,snapshot,null,"Return",{})}}}
        openOutdoorPlannerForTest(compose)
        compose.onNodeWithTag("recording-open-measured").performScrollTo().performClick()
        openOutdoorPlannerForTest(compose)
        compose.awaitOrDump("actual measured source read",20_000) {
            compose.onAllNodesWithTag("measured-trace-notice").fetchSemanticsNodes().isNotEmpty()
        }
        val before=compose.onNodeWithTag("measured-trace-notice").fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.Text].map{it.text}
        restore.emulateSavedInstanceStateRestore()
        openOutdoorPlannerForTest(compose)
        compose.awaitOrDump("same measured source after rotation",20_000) {
            compose.onAllNodesWithTag("measured-trace-notice").fetchSemanticsNodes().isNotEmpty()
        }
        val after=compose.onNodeWithTag("measured-trace-notice").fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.Text].map{it.text}
        assertEquals(before,after)
        assertEquals(id,runtime.state.value.metadata!!.id)
        assertEquals(OutdoorRecordingPhase.FINISHED,runtime.state.value.phase)
        assertEquals(original,compose.repositoryFixture {runtime.store.loadRecording(id)!!.samples})
        assertNull(vm.routeController.state.value.selected)
        assertNull(shadowOf(app).nextStartedService)
    }
}
