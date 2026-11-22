package com.programmesport.adaptive

import android.content.Context
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*
import com.programmesport.nav.CourseCues
import com.programmesport.outing.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.time.Instant

/** Real programme UI -> recording owner -> Android output. Synthetic lifecycle/GPS, no physical feedback verdict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorProgrammeOutputJourneyTest {
    @get:Rule val compose=createComposeRule()
    private class Owner:LifecycleOwner {
        val registry=LifecycleRegistry(this)
        override val lifecycle:Lifecycle get()=registry
    }
    private class FeedbackView(context:Context):View(context) {
        val feedback=mutableListOf<Int>()
        override fun performHapticFeedback(constant:Int):Boolean {feedback+=constant;return true}
    }
    private class Journal:OutingPersistence {
        private val entries=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String) {entries.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=entries[id]?.toList().orEmpty()
        override fun ids()=entries.keys.toList()
        override fun delete(id:String)=entries.remove(id)!=null
    }

    @Test fun programmeWithoutARouteUsesTheVisibleHostAndNeverReplaysCuesAfterPauseSignalLossOrReturn()=runBlocking {
        val activity=Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val feedback=FeedbackView(activity);activity.setContentView(feedback)
        val lifecycle=Owner().also {it.registry.currentState=Lifecycle.State.RESUMED}
        val pocket=mutableListOf<CourseCues.Haptic>()
        val output=AndroidGuidanceOutput(activity){pocket+=it}.also {
            it.hapticsAllowed=true;it.vibrationAllowed=false
        }
        var now=Instant.parse("2026-11-13T10:00:00Z")
        val step=Step("run","run",Block.MAIN,3,seconds=10,rest=0,paceLow=300,paceHigh=310,
            instruction="Allure cible, pas une mesure",purpose="Course")
        val session=SessionReducer.start("exact-session",Plan("plan","Trois blocs","run",listOf(step)),now.toEpochMilli())
        val guidance=OutdoorGuidanceRuntime(Files.createTempDirectory("programme-output").toFile(),{now}).also {
            it.output=output;it.preferences(false,true,true)
            it.installProgramSource(Any()) {id->if(id==session.id)OutdoorProgramSessions.plan(session) else null}
        }
        val runtime=OutdoorRecordingRuntime(OutingStore(Journal())){now}.also {it.guidance=guidance}
        runtime.start(OutdoorKind.RUN,"Synthetic without route",null,null,true,true)
        val recordingId=runtime.state.value.metadata!!.id
        compose.setContent {CompositionLocalProvider(LocalView provides feedback,LocalLifecycleOwner provides lifecycle) {
            MaterialTheme {OutdoorProgramPace2027(OutdoorProgramSessions.plan(session),runtime,sourceSessionId=session.id)}
        }}
        compose.onNodeWithTag("outdoor-program-pace-start").performClick()
        compose.runOnIdle {
            assertEquals(1,feedback.feedback.size)
            assertTrue(pocket.isEmpty())
            assertEquals(AndroidGuidanceOutput.Voice.NOT_STARTED,output.voice.value)
        }
        suspend fun fix(seconds:Long,latitude:Double,accuracy:Double=5.0) {
            now=now.plusSeconds(seconds);runtime.accept(latitude,6.0,now,accuracy,null)
            shadowOf(Looper.getMainLooper()).idle()
        }
        fix(0,45.0);fix(5,45.00005)
        compose.onNodeWithTag("outdoor-program-guidance-pause").performClick()
        fix(10,45.00015)
        assertEquals(5000L,guidance.programPace.state.value.elapsedMs)
        compose.onNodeWithTag("outdoor-program-guidance-pause").performClick()
        fix(5,45.0002);fix(5,45.00025)
        assertEquals(1,guidance.programPace.state.value.index)
        assertEquals(2,feedback.feedback.size)
        compose.runOnIdle {lifecycle.registry.currentState=Lifecycle.State.STARTED;output.vibrationAllowed=true}
        fix(5,45.0003);fix(5,45.00035)
        assertEquals(2,guidance.programPace.state.value.index)
        assertEquals(2,feedback.feedback.size)
        assertEquals(listOf(CourseCues.Haptic.CONFIRM),pocket)
        compose.runOnIdle {lifecycle.registry.currentState=Lifecycle.State.RESUMED}
        compose.waitForIdle()
        assertEquals("Returning does not replay the background segment",2,feedback.feedback.size)
        fix(5,45.0004,500.0);fix(5,45.00045);fix(5,45.0005)
        assertFalse(guidance.programPace.state.value.finished)
        assertEquals(5000L,guidance.programPace.state.value.elapsedMs)
        fix(5,45.00055)
        assertTrue(guidance.programPace.state.value.finished)
        assertEquals(3,feedback.feedback.size)
        runtime.finish()
        val count=feedback.feedback.size
        guidance.onFix(45.1,6.0,now.plusSeconds(10).toEpochMilli(),5.0,1000.0,SampleUse.ACCEPTED,recordingId)
        assertEquals(count,feedback.feedback.size)
        assertEquals(session.id,guidance.programPace.lastReading.value!!.sourceSessionId)
        assertTrue(session.actual.isEmpty())
        activity.finish()
    }
}
