package com.programmesport.adaptive

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.programmesport.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Shared local speech output for canonical training sessions. No microphone, download or network voice. */
internal class SessionVoiceCoach(context: Context) {
    enum class Voice { OFF, STARTING, READY, UNAVAILABLE }
    private val output = LocalSpeechOutput.get(context)
    private val owner = "training-${java.util.UUID.randomUUID()}"
    private val state = MutableStateFlow(Voice.OFF)
    val voice = state.asStateFlow()
    private var sessionId: String? = null
    private val policy = SessionVoicePolicy()

    fun enabled(id: String) = sessionId == id
    fun enable(s: Session, clock: BenchmarkClock, names: (String) -> String) {
        disable()
        sessionId = s.id
        output.connect(owner) { state.value = Voice.valueOf(it.name) }
        val initial = policy.update(s, clock, names, explicit = true, detailed = false)
        initial.text?.let { output.speak(owner, it, LocalSpeechArbiter.TRAINING) }
    }
    fun update(s: Session, clock: BenchmarkClock, names: (String) -> String, explicit: Boolean = false) {
        if (!enabled(s.id)) return
        val result = policy.update(s, clock, names, explicit)
        if (result.invalidate) silence()
        result.text?.let { output.speak(owner, it, LocalSpeechArbiter.TRAINING) }
        if (s.finished != null) disable()
    }
    fun silence() { output.stop(owner) }
    fun disable() {
        output.disconnect(owner)
        sessionId = null; policy.clear(); state.value = Voice.OFF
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
