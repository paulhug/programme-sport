package com.programmesport.adaptive

import android.content.Context
import android.media.AudioManager
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.view.View
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.nav.CourseCues
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech
import java.nio.file.Files
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorProgrammeOutputLeaseTest {
    private class FeedbackView(context:Context):View(context) {
        var count=0
        override fun performHapticFeedback(constant:Int):Boolean {count++;return true}
    }
    @Test fun removingTheRouteControlsRestoresTheStillVisibleProgrammeHostAndOldDisposalCannotRemoveItsReplacement() {
        val activity=Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view=FeedbackView(activity);activity.setContentView(view)
        val pocket=mutableListOf<CourseCues.Haptic>()
        val output=AndroidGuidanceOutput(activity){pocket+=it}
        val programme=Any();val route=Any();val replacement=Any()
        output.attach(programme,view);output.attach(route,view)
        output.attach(route,null)
        output.hapticProgram(CourseCues.Haptic.CONFIRM)
        assertEquals(1,view.count);assertTrue(pocket.isEmpty())
        output.attach(replacement,view);output.attach(programme,null);output.attach(route,null)
        output.hapticProgram(CourseCues.Haptic.CONFIRM)
        assertEquals(2,view.count);assertTrue(pocket.isEmpty())
        output.attach(replacement,null)
        output.hapticProgram(CourseCues.Haptic.CONFIRM)
        assertEquals(2,view.count);assertEquals(listOf(CourseCues.Haptic.CONFIRM),pocket)
        output.silence();activity.finish()
    }

    @Test fun aLateTtsInitAfterPauseCannotSpeakTheOldSourceAndOnlyTheApprovedRevisionProducesANewCue() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        ShadowTextToSpeech.addVoice(Voice("programme-local",Locale.FRANCE,Voice.QUALITY_NORMAL,Voice.LATENCY_NORMAL,false,emptySet()))
        shadowOf(app.getSystemService(AudioManager::class.java)).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        val output=AndroidGuidanceOutput(app)
        val guidance=OutdoorGuidanceRuntime(Files.createTempDirectory("programme-tts-revision").toFile()).also {it.output=output}
        val step=Step("run","run",Block.MAIN,1,seconds=60,rest=0,paceLow=300,paceHigh=310,
            instruction="Ancienne consigne",purpose="Course")
        var source=Plan("same-plan","Même séance","run",listOf(step))
        guidance.installProgramSource(Any()) {id->if(id=="source-session")source else null}
        guidance.startProgramPace(source,"outing","source-session",guidance.programPace.state.value.revision)
        val tts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        guidance.pauseGuidance()
        source=source.copy(steps=listOf(step.copy(paceLow=330,paceHigh=340,instruction="Nouvelle consigne approuvée")))
        tts.onInitListener.onInit(TextToSpeech.SUCCESS);shadowOf(Looper.getMainLooper()).idle()
        assertTrue(tts.spokenTextList.isEmpty())
        guidance.resumeGuidance();shadowOf(Looper.getMainLooper()).idle()
        assertTrue(tts.spokenTextList.isEmpty())
        val view=guidance.programPace.state.value
        val offer=view.pendingRevision!!
        assertTrue(offer.canApply)
        guidance.applyProgramRevision(offer,view.revision);shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1,tts.spokenTextList.size)
        assertTrue(tts.spokenTextList.single().contains("Nouvelle consigne approuvée"))
        assertTrue(tts.spokenTextList.single().contains("5:30 à 5:40/km"))
        assertFalse(tts.spokenTextList.single().contains("Ancienne consigne"))
        guidance.applyProgramRevision(offer,view.revision);shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1,tts.spokenTextList.size)
        guidance.close()
    }
}
