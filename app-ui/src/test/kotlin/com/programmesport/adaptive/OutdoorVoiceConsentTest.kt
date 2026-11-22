package com.programmesport.adaptive

import android.media.AudioManager
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.nav.CourseCues
import com.programmesport.outing.*
import java.nio.file.Files
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowTextToSpeech

/** Real shared TTS/focus adapter with Robolectric TTS, synthetic measured fixes, no audibility/device claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorVoiceConsentTest {
    private val app get()=ApplicationProvider.getApplicationContext<TestSportApplication>()
    private fun cue(text:String,priority:CourseCues.Priority=CourseCues.Priority.NORMAL)=CourseCues.Cue(
        text,CourseCues.Kind.WAYPOINT_REACHED,priority,text,null,null,null,
        setOf(CourseCues.Channel.SPEECH,CourseCues.Channel.HAPTIC),CourseCues.Haptic.CONFIRM)
    private fun localVoice() {
        ShadowTextToSpeech.addVoice(Voice("local-fr",Locale.FRANCE,Voice.QUALITY_NORMAL,Voice.LATENCY_NORMAL,false,emptySet()))
        shadowOf(app.getSystemService(AudioManager::class.java)).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
    }
    private fun drain()=shadowOf(Looper.getMainLooper()).idle()
    private fun worker(action:()->Unit)=Thread(action).apply {start();join()}
    private fun guide(out:AndroidGuidanceOutput)=OutdoorGuidanceRuntime(Files.createTempDirectory("voice-consent").toFile()).also {it.output=out}
    private val plan=Plan("programme","Programme","run",listOf(
        Step("one","run",Block.MAIN,1,seconds=10,rest=0,paceLow=300,paceHigh=310,instruction="Course facile",purpose="Allure"),
        Step("two","run",Block.MAIN,1,seconds=20,rest=0,paceLow=330,paceHigh=340,instruction="Course facile",purpose="Allure")))

    @Test fun offVoiceCreatesNoEngineEvenWhenAnOldPanelWarmsItAndReenableWaitsForANewCue() {
        localVoice()
        val before=ShadowTextToSpeech.getLastTextToSpeechInstance()
        val pulses=mutableListOf<CourseCues.Haptic>()
        val out=AndroidGuidanceOutput(app){pulses+=it}
        out.voicePreference(false)
        out.warmUp();out.speakProgram(cue("Old forbidden block"));out.hapticProgram(CourseCues.Haptic.CONFIRM)
        drain()
        assertSame(before,ShadowTextToSpeech.getLastTextToSpeechInstance())
        assertEquals(AndroidGuidanceOutput.Voice.NOT_STARTED,out.voice.value)
        assertEquals(listOf(CourseCues.Haptic.CONFIRM),pulses)
        out.voicePreference(true);drain()
        assertSame(before,ShadowTextToSpeech.getLastTextToSpeechInstance())
        out.speakProgram(cue("New admitted block"))
        val tts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        tts.onInitListener.onInit(TextToSpeech.SUCCESS);drain()
        assertEquals(listOf("New admitted block"),tts.spokenTextList)
        out.silence()
    }

    @Test fun alreadyQueuedOnInitCannotSpeakAfterVoiceOffAndOutdoorOffNeverStopsEnabledTraining() {
        localVoice()
        val shared=LocalSpeechOutput.get(app)
        shared.connect("explicit-training"){}
        val tts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        val out=AndroidGuidanceOutput(app)
        out.speakProgram(cue("Old programme awaiting init"))
        tts.onInitListener.onInit(TextToSpeech.SUCCESS) // queued before cleanup: generation only on Main is too late
        worker {out.voicePreference(false);out.voicePreference(true)}
        // The enabled training turn arrives before Outdoor's queued cleanup. Its revoked pending turn cannot block it.
        shared.speak("explicit-training","Training remains enabled",LocalSpeechArbiter.TRAINING)
        drain()
        assertEquals(listOf("Training remains enabled"),tts.spokenTextList)
        out.voicePreference(false)
        assertFalse(tts.isStopped);assertFalse(tts.isShutdown)
        shared.stop("explicit-training")
        out.voicePreference(true);out.speak(cue("Fresh direction"))
        assertEquals(listOf("Training remains enabled","Fresh direction"),tts.spokenTextList)
        out.silence();shared.disconnect("explicit-training")
    }

    @Test fun programmeMuteRetiresPendingInitializationAndUnmuteOnlyAnnouncesTheNextObservedBlock() {
        localVoice()
        val out=AndroidGuidanceOutput(app)
        val g=guide(out);g.preferences(true,true,true)
        g.startProgramPace(plan,"outing")
        val tts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        tts.onInitListener.onInit(TextToSpeech.SUCCESS)
        worker {g.muteProgramAnnouncements(true)}
        drain()
        assertTrue(tts.spokenTextList.isEmpty())
        g.muteProgramAnnouncements(false);drain();assertTrue(tts.spokenTextList.isEmpty())
        g.onFix(45.0,6.0,0,5.0,0.0,SampleUse.ACCEPTED,"outing")
        g.onFix(45.0,6.0,10_000,5.0,10.0,SampleUse.ACCEPTED,"outing")
        assertEquals(1,g.programPace.state.value.index)
        assertEquals(1,tts.spokenTextList.size)
        assertTrue(tts.spokenTextList.single().contains("5:30 à 5:40/km"))
        assertFalse(tts.spokenTextList.single().contains("5:00 à 5:10/km"))
        g.close()
    }

    @Test fun revokedVibrationDoesNotReplayAfterReenableAndCriticalHapticsHaveTheSamePriorityAsSpeech() {
        val pulses=mutableListOf<CourseCues.Haptic>()
        val out=AndroidGuidanceOutput(app){pulses+=it}
        worker {out.hapticProgram(CourseCues.Haptic.CONFIRM);out.vibrationAllowed=false;out.vibrationAllowed=true}
        drain();assertTrue(pulses.isEmpty())
        out.hapticCue(cue("Critical",CourseCues.Priority.CRITICAL).copy(haptic=CourseCues.Haptic.WARN))
        out.haptic(CourseCues.Haptic.TICK);out.hapticProgram(CourseCues.Haptic.CONFIRM)
        assertEquals(listOf(CourseCues.Haptic.WARN),pulses)
        out.pauseProgram();out.haptic(CourseCues.Haptic.TICK)
        assertEquals(listOf(CourseCues.Haptic.WARN),pulses)
        out.pauseRoute();out.hapticProgram(CourseCues.Haptic.CONFIRM)
        assertEquals(listOf(CourseCues.Haptic.WARN,CourseCues.Haptic.CONFIRM),pulses)
        out.silence()
    }

    @Test fun removingAnOldPanelCannotRedirectTheNewVisibleHostsHapticToThePocketVibrator() {
        val pulses=mutableListOf<CourseCues.Haptic>();val out=AndroidGuidanceOutput(app){pulses+=it}
        val activity=org.robolectric.Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup().get()
        val oldOwner=Any();val newOwner=Any()
        out.attach(oldOwner,activity.window.decorView)
        out.attach(newOwner,activity.window.decorView)
        out.attach(oldOwner,null)
        out.haptic(CourseCues.Haptic.CONFIRM)
        assertTrue(pulses.isEmpty())
        out.attach(newOwner,null);out.haptic(CourseCues.Haptic.CONFIRM)
        assertEquals(listOf(CourseCues.Haptic.CONFIRM),pulses)
        out.silence();activity.finish()
    }

    @Test fun voiceOffLeavesTheSeparatelyAllowedRealVibratorWaveformUntilAnActualPause() {
        val vibrator=app.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
        shadowOf(vibrator).setHasVibrator(true)
        val out=AndroidGuidanceOutput(app)
        out.haptic(CourseCues.Haptic.WARN)
        assertTrue(shadowOf(vibrator).isVibrating)
        out.voicePreference(false)
        assertTrue(shadowOf(vibrator).isVibrating)
        out.pause();assertFalse(shadowOf(vibrator).isVibrating)
        out.silence()
    }

    private class Journal:OutingPersistence {
        val rows=linkedMapOf<String,MutableList<String>>()
        override fun append(id:String,line:String){rows.getOrPut(id){mutableListOf()}+=line}
        override fun lines(id:String)=rows[id]?.toList().orEmpty()
        override fun ids()=rows.keys.toList()
        override fun delete(id:String)=rows.remove(id)!=null
    }
    @Test fun finishedAndReplacedRecordingCannotSpeakThroughAnOldInitOrFocusCallback()=runBlocking {
        localVoice()
        var now=Instant.ofEpochMilli(1_800_000_000_000)
        val journal=Journal();val out=AndroidGuidanceOutput(app);val g=guide(out)
        val runtime=OutdoorRecordingRuntime(OutingStore(journal)){now}.also{it.guidance=g}
        try {
            runtime.start(OutdoorKind.RUN,"Old outing",null,null,true,true)
            val oldId=runtime.state.value.metadata!!.id
            g.preferences(true,true,true);g.startProgramPace(plan,oldId)
            val oldTts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
            oldTts.onInitListener.onInit(TextToSpeech.SUCCESS)
            runtime.finish() // no Main queue drain: an already posted init is older than the committed STOP
            now=now.plusSeconds(60)
            runtime.start(OutdoorKind.RUN,"New outing",null,null,true,true)
            val newId=runtime.state.value.metadata!!.id
            assertNotEquals(oldId,newId)
            g.startProgramPace(plan.copy(name="New programme"),newId)
            val newTts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
            newTts.onInitListener.onInit(TextToSpeech.SUCCESS);drain()
            assertTrue(oldTts.spokenTextList.isEmpty())
            assertTrue(oldTts.isShutdown)
            assertEquals(1,newTts.spokenTextList.size)
            val audio=shadowOf(app.getSystemService(AudioManager::class.java))
            val oldFocus=audio.lastAudioFocusRequest
            out.speak(cue("Fresh route",CourseCues.Priority.CRITICAL))
            oldFocus.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            assertFalse(newTts.isStopped)
            assertEquals(newId,g.programPace.state.value.recordingId)
            assertEquals(OutdoorRecordingPhase.RECORDING,runtime.state.value.phase)
            assertEquals(setOf(oldId,newId),journal.ids().toSet())
        } finally {runtime.finish();drain()}
    }
}
