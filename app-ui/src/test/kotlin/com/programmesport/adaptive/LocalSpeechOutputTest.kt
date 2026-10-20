package com.programmesport.adaptive

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.LocalSpeechArbiter
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Host lifecycle only: actual audibility, routing and Android focus remain device qualifications. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class LocalSpeechOutputTest {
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
}
