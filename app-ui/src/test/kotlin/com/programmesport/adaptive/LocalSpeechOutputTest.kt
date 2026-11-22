package com.programmesport.adaptive

import android.os.Looper
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale
import androidx.test.core.app.ApplicationProvider
import com.programmesport.LocalSpeechArbiter
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

/** Host lifecycle only: actual audibility, routing and Android focus remain device qualifications. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class LocalSpeechOutputTest {
    @Test fun offlineFrenchSelectionSharedPriorityAndFocusLossNeverReplayAnInterruptedInstruction() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        ShadowTextToSpeech.addVoice(Voice("a-network",Locale.FRANCE,Voice.QUALITY_NORMAL,Voice.LATENCY_NORMAL,true,emptySet()))
        ShadowTextToSpeech.addVoice(Voice("z-local",Locale.FRANCE,Voice.QUALITY_NORMAL,Voice.LATENCY_NORMAL,false,emptySet()))
        val output=LocalSpeechOutput.get(app)
        var state=LocalSpeechOutput.State.OFF
        output.connect("training") { state=it }
        output.connect("outdoor") {}
        val tts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        tts.onInitListener.onInit(TextToSpeech.SUCCESS)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(LocalSpeechOutput.State.READY,state)
        assertEquals("z-local",tts.currentVoice.name)
        val audio=shadowOf(app.getSystemService(AudioManager::class.java))
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        output.speak("training","Série un",LocalSpeechArbiter.TRAINING)
        val first=audio.lastAudioFocusRequest
        output.speak("outdoor","Tournez à droite",LocalSpeechArbiter.OUTDOOR)
        val second=audio.lastAudioFocusRequest
        output.speak("training","Instruction devenue obsolète",LocalSpeechArbiter.TRAINING)
        assertEquals(listOf("Série un","Tournez à droite"),tts.spokenTextList)
        first.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertFalse("Un ancien focus ne coupe pas le nouveau guidage",tts.isStopped)
        second.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue(tts.isStopped)
        second.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2,tts.spokenTextList.size)
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        output.speak("training","Annonce refusée",LocalSpeechArbiter.TRAINING)
        assertEquals(2,tts.spokenTextList.size)
        output.disconnect("training");output.disconnect("outdoor")
        assertTrue(tts.isShutdown)
    }

    @Test fun aNetworkOnlyVoiceLeavesGuidanceUnavailableAndNeverSpeaks() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        ShadowTextToSpeech.addVoice(Voice("online",Locale.FRANCE,Voice.QUALITY_NORMAL,Voice.LATENCY_NORMAL,true,emptySet()))
        val output=LocalSpeechOutput.get(app)
        var state=LocalSpeechOutput.State.OFF
        output.connect("test") { state=it }
        val tts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        tts.onInitListener.onInit(TextToSpeech.SUCCESS)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(LocalSpeechOutput.State.UNAVAILABLE,state)
        output.speak("test","Consigne qui reste visuelle",LocalSpeechArbiter.TRAINING)
        assertTrue(tts.spokenTextList.isEmpty())
        output.disconnect("test")
    }

    @Test fun trainingAndOutdoorShareOneOutputAndDisconnectOnlyTheirOwnClient() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val training = LocalSpeechOutput.get(app)
        val outdoor = LocalSpeechOutput.get(app)
        assertSame(training, outdoor)
        var trainingState = LocalSpeechOutput.State.OFF
        var outdoorState = LocalSpeechOutput.State.OFF
        training.connect("training") { trainingState = it }
        outdoor.connect("outdoor") { outdoorState = it }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(trainingState, outdoorState)
        assertNotEquals(LocalSpeechOutput.State.OFF, outdoorState)
        training.disconnect("training")
        assertEquals(LocalSpeechOutput.State.OFF, trainingState)
        assertNotEquals(LocalSpeechOutput.State.OFF, outdoorState)
        outdoor.disconnect("outdoor")
        assertEquals(LocalSpeechOutput.State.OFF, outdoorState)
        training.speak("training", "Annonce obsolète", LocalSpeechArbiter.TRAINING)
        assertEquals(LocalSpeechOutput.State.OFF, trainingState)
    }
    @Test fun aReadyObserverCanSubmitANewerTurnWithoutTheInitializersOldPendingTurnDroppingItsFocus() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        ShadowTextToSpeech.addVoice(Voice("local-fr",Locale.FRANCE,Voice.QUALITY_NORMAL,Voice.LATENCY_NORMAL,false,emptySet()))
        val audio=shadowOf(app.getSystemService(AudioManager::class.java))
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        val output=LocalSpeechOutput.get(app)
        output.connect("observer") {state ->
            if(state==LocalSpeechOutput.State.READY)output.speak("observer","New current direction",LocalSpeechArbiter.OUTDOOR)
        }
        output.speak("observer","Old pending direction",LocalSpeechArbiter.OUTDOOR)
        val tts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        tts.onInitListener.onInit(TextToSpeech.SUCCESS);shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("New current direction"),tts.spokenTextList)
        audio.lastAudioFocusRequest.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue("Init must leave the new turn owned by its real focus listener",tts.isStopped)
        output.disconnect("observer")
    }

    @Test fun duplicateInitializationDoesNotRetireTheAlreadySpeakingTurnOrItsFocus() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        ShadowTextToSpeech.addVoice(Voice("local-fr",Locale.FRANCE,Voice.QUALITY_NORMAL,Voice.LATENCY_NORMAL,false,emptySet()))
        val audio=shadowOf(app.getSystemService(AudioManager::class.java))
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        val output=LocalSpeechOutput.get(app)
        output.connect("route"){}
        val tts=shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        tts.onInitListener.onInit(TextToSpeech.SUCCESS);shadowOf(Looper.getMainLooper()).idle()
        output.speak("route","Current real direction",LocalSpeechArbiter.OUTDOOR)
        val focus=audio.lastAudioFocusRequest
        tts.onInitListener.onInit(TextToSpeech.SUCCESS);shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("Current real direction"),tts.spokenTextList)
        focus.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue(tts.isStopped)
        output.disconnect("route")
    }

}
