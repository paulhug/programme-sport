package com.programmesport.adaptive

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
    val on = coach.enabled(session.id)
    SectionHeader("Coach vocal")
    // Un interrupteur nommé (activer / désactiver pour cette séance) et l'état réel de la voix locale, dit en clair.
    androidx.compose.foundation.layout.Row(
        androidx.compose.ui.Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(on, role = androidx.compose.ui.semantics.Role.Switch) {
                if (it) coach.enable(session, vm.activeSession.runtime.clock.now(), ::names) else coach.disable()
            }.testTag("voice-coach-switch"),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
    ) {
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.weight(1f)) {
            Text(if (on) "Guidage parlé pour cette séance" else "Activer le coach vocal pour cette séance", style = MaterialTheme.typography.titleSmall)
            Text(when (voice) {
                SessionVoiceCoach.Voice.OFF -> "Guidage parlé désactivé."
                SessionVoiceCoach.Voice.STARTING -> "Préparation de la voix locale…"
                SessionVoiceCoach.Voice.READY -> "Voix française locale prête pour cette séance."
                SessionVoiceCoach.Voice.UNAVAILABLE -> "Voix française locale indisponible. Les consignes restent à l’écran."
            }, style = MaterialTheme.typography.bodySmall, color = if (voice == SessionVoiceCoach.Voice.UNAVAILABLE) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, null)
    }
    Text("Le coach annonce les étapes et les durées prévues. Il ne valide aucun effort. En veille, une annonce peut être retardée ou omise.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (on && voice == SessionVoiceCoach.Voice.READY)
        Secondary("Relire la consigne actuelle") { coach.update(session, vm.activeSession.runtime.clock.now(), ::names, explicit = true) }
}
