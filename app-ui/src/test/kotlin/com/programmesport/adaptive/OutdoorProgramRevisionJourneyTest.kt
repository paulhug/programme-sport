package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.nav.CourseCues
import com.programmesport.outing.OutdoorKind
import java.nio.file.Files
import java.time.Duration
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Real programme surface/runtime, synthetic accepted fixes; no provider, service or physical voice qualification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h900dp",application=RecordingTestApplication::class)
class OutdoorProgramRevisionJourneyTest {
    @get:Rule val compose=createComposeRule()
    private class Heard:GuidanceOutput {
        val cues=mutableListOf<CourseCues.Cue>()
        var pauses=0
        override fun speak(cue:CourseCues.Cue){cues+=cue}
        override fun haptic(pattern:CourseCues.Haptic){}
        override fun silence(){}
        override fun pauseProgram(){pauses++}
    }
    @Test fun revisedTargetsRequireExplicitFreshConfirmationAndOldStartStopOrReviewCallbacksCannotResetMeasuredDistance() {
        val app=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        val runtime=app.outdoorRecording
        val guidance=requireNotNull(runtime.guidance)
        val heard=Heard();guidance.output=heard
        val first=Step("work","run",Block.MAIN,1,distanceM=500.0,rest=0,paceLow=300,paceHigh=310,
            instruction="Course facile",purpose="Allure")
        val original=Plan("same-plan","Allures", "run",listOf(first))
        var shown by mutableStateOf(original)
        compose.repositoryFixture {runtime.start(OutdoorKind.RUN,"Synthetic programme",null,null,true,true)}
        val id=runtime.state.value.metadata!!.id
        val before=compose.repositoryFixture {app.repo.backup().entries}
        fun fix(seconds:Long,latitude:Double) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
            compose.repositoryFixture {runtime.accept(latitude,6.0,app.recordingNow(),5.0,null)}
        }
        try {
            compose.setContent {MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {
                OutdoorProgramPace2027(shown,runtime)
            }}}
            val oldStart=compose.onNodeWithTag("outdoor-program-pace-start").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.onNodeWithTag("outdoor-program-pace-start").performScrollTo().performClick()
            fix(0,45.0);fix(10,45.0001)
            val measured=guidance.programPace.state.value.measuredM
            assertTrue(measured in 10.0..13.0)
            val oldStop=compose.onNodeWithText("Arrêter les consignes de séance").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.runOnIdle {shown=original.copy(steps=listOf(first.copy(distanceM=700.0,paceLow=330,paceHigh=340)))}
            compose.onNodeWithTag("outdoor-program-revision").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("5:00 à 5:10/km").assertDoesNotExist()
            compose.runOnIdle {oldStart();oldStop()}
            assertEquals(measured,guidance.programPace.state.value.measuredM,.001)
            assertNotNull(guidance.programPace.state.value.pendingRevision)
            val staleReview=compose.onNodeWithTag("outdoor-program-revision-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.runOnIdle {shown=original.copy(steps=listOf(first.copy(distanceM=900.0,paceLow=350,paceHigh=360)))}
            compose.waitForIdle()
            compose.runOnIdle {staleReview()}
            assertNotNull(guidance.programPace.state.value.pendingRevision)
            fix(10,45.0003)
            assertEquals(measured,guidance.programPace.state.value.measuredM,.001)
            compose.onNodeWithTag("outdoor-program-revision-confirm").performScrollTo().performClick()
            assertNull(guidance.programPace.state.value.pendingRevision)
            assertEquals(900.0,guidance.programPace.state.value.current!!.distanceM!!,0.0)
            assertEquals(350,guidance.programPace.state.value.current!!.low)
            assertEquals(measured,guidance.programPace.state.value.measuredM,.001)
            fix(10,45.0004)
            assertEquals(measured,guidance.programPace.state.value.measuredM,.001)
            fix(10,45.0005)
            assertTrue(guidance.programPace.state.value.measuredM>measured)
            assertEquals(5,compose.repositoryFixture {runtime.store.loadRecording(id)!!.samples.size})
            assertEquals(before,compose.repositoryFixture {app.repo.backup().entries})
            assertFalse(guidance.programPace.state.value.finished)
            val previousOwnerStop=compose.onNodeWithText("Arrêter les consignes de séance").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            val replacement=OutdoorGuidanceRuntime(Files.createTempDirectory("replacement-programme").toFile()).also{it.output=heard}
            compose.runOnIdle {runtime.guidance=replacement}
            compose.waitForIdle()
            val pauses=heard.pauses
            compose.runOnIdle {previousOwnerStop()}
            assertEquals("Retired UI must not interrupt a later output owner",pauses,heard.pauses)
        } finally {compose.repositoryFixture {runtime.finish()}}
    }
}
