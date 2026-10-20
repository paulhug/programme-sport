package com.programmesport.adaptive

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.programmesport.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Shared local speech output for canonical training sessions. No microphone, download or network voice. */
internal class SessionVoiceCoach(context: Context) {
    enum class Voice { OFF, STARTING, READY, UNAVAILABLE }
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val audio = app.getSystemService(AudioManager::class.java)
    private val state = MutableStateFlow(Voice.OFF)
    val voice = state.asStateFlow()
    private var engine: TextToSpeech? = null
    private var sessionId: String? = null
    private var generation = 0L
    private var utterance = 0L
    private var pending: Pair<String, Long>? = null
    private var focused = false
    private val policy = SessionVoicePolicy()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setAcceptsDelayedFocusGain(false)
        .setOnAudioFocusChangeListener({ if (it != AudioManager.AUDIOFOCUS_GAIN) silence() }, main).build()

    fun enabled(id: String) = sessionId == id

    fun enable(s: Session, clock: BenchmarkClock, names: (String) -> String) {
        disable()
        sessionId = s.id
        state.value = Voice.STARTING
        val token = generation
        // Always post: some engines call onInit synchronously from their constructor.
        engine = runCatching { TextToSpeech(app) { status -> main.post {
            if (generation != token || sessionId == null) return@post
            val tts = engine ?: return@post
            val local = if (status == TextToSpeech.SUCCESS) runCatching {
                tts.voices?.filter { !it.isNetworkConnectionRequired && it.locale.language == "fr" &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
                    ?.sortedBy { it.name }?.firstOrNull()
            }.getOrNull() else null
            val ready = local != null && runCatching { tts.setVoice(local) == TextToSpeech.SUCCESS }.getOrDefault(false)
            state.value = if (ready) Voice.READY else Voice.UNAVAILABLE
            val next = pending
            pending = null
            if (ready && next != null && SystemClock.elapsedRealtime() - next.second <= 5000) speak(next.first)
        } } }.getOrNull()
        if (engine == null) state.value = Voice.UNAVAILABLE
        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) { main.post { if (id == "$generation:$utterance") releaseFocus() } }
            @Deprecated("Android compatibility callback")
            override fun onError(id: String?) { main.post {
                if (id == "$generation:$utterance") { releaseFocus(); state.value = Voice.UNAVAILABLE }
            } }
        })
        update(s, clock, names, explicit = true)
    }

    fun update(s: Session, clock: BenchmarkClock, names: (String) -> String, explicit: Boolean = false) {
        if (!enabled(s.id)) return
        val result = policy.update(s, clock, names, explicit)
        if (result.invalidate) silence()
        result.text?.let { text ->
            if (state.value == Voice.STARTING) pending = text to SystemClock.elapsedRealtime()
            else if (state.value == Voice.READY) speak(text)
        }
        if (s.finished != null) disable()
    }

    private fun speak(text: String) {
        if (sessionId == null || state.value != Voice.READY) return
        if (runCatching { audio?.requestAudioFocus(focus) }.getOrNull() != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        focused = true
        val status = runCatching { engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "$generation:$utterance") }.getOrNull()
        if (status != TextToSpeech.SUCCESS) { releaseFocus(); state.value = Voice.UNAVAILABLE }
    }

    private fun releaseFocus() {
        if (focused) { focused = false; runCatching { audio?.abandonAudioFocusRequest(focus) } }
    }
    fun silence() {
        utterance++
        pending = null
        runCatching { engine?.stop() }
        releaseFocus()
    }
    fun disable() {
        generation++
        silence()
        runCatching { engine?.shutdown() }
        engine = null; sessionId = null; policy.clear(); state.value = Voice.OFF
    }
}

@Composable
internal fun SessionVoiceControls(vm: AppModel, session: Session) {
    val coach = vm.activeSession.voiceCoach
    val voice by coach.voice.collectAsState()
    fun names(id: String) = vm.pack.exercises.firstOrNull { it.id == id }?.fr ?: id
    SectionHeader("Coach vocal")
    Text(when (voice) {
        SessionVoiceCoach.Voice.OFF -> "Guidage parlé désactivé."
        SessionVoiceCoach.Voice.STARTING -> "Préparation de la voix locale…"
        SessionVoiceCoach.Voice.READY -> "Voix française locale prête pour cette séance."
        SessionVoiceCoach.Voice.UNAVAILABLE -> "Voix française locale indisponible. Les consignes restent à l’écran."
    })
    Text("Le coach annonce les étapes et les durées prévues. Il ne valide aucun effort. En veille, une annonce peut être retardée ou omise.")
    if (coach.enabled(session.id)) {
        Secondary("Désactiver le coach vocal") { coach.disable() }
        if (voice == SessionVoiceCoach.Voice.READY)
            Secondary("Relire la consigne actuelle") { coach.update(session, vm.activeSession.runtime.clock.now(), ::names, explicit = true) }
    } else Secondary("Activer le coach vocal pour cette séance") {
        coach.enable(session, vm.activeSession.runtime.clock.now(), ::names)
    }
}
