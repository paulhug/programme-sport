package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.programmesport.*
import com.programmesport.experience.training.LiveEditChoices

/** Proposition calculée par le moteur ; la transaction revérifie la séance avant l'écriture. */
@Composable
internal fun LiveAdaptationSheet(
    vm: AppModel,
    session: Session,
    signal: LiveAdaptationSignal,
    dismiss: () -> Unit,
    isCurrent: () -> Boolean = { true },
) {
    val attached = remember { booleanArrayOf(true) }
    DisposableEffect(Unit) { onDispose { attached[0] = false } }
    val gestureCurrent = trainingGestureCurrent()
    fun current() = attached[0] && gestureCurrent() && isCurrent()
    fun close() { if (current()) { attached[0] = false; dismiss() } }
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var review by remember(session, signal, state.entries) { mutableStateOf<LiveEditReview?>(null) }
    var finalSession by remember(session, signal, state.entries) { mutableStateOf<Session?>(null) }
    var error by remember(session, signal) { mutableStateOf<String?>(null) }
    val calculation = computed(session, signal, state.entries) {
        LiveAdaptation.propose(vm.pack, state.input(vm.pack), session, signal, System.currentTimeMillis())
    }
    val proposal = calculation.value
    FormDialog(
        if (signal == LiveAdaptationSignal.TOO_HARD) "C'est trop dur" else "Je suis fatigué",
        { if (!busy) close() },
        actions = {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            val checked = review
            if (checked != null) {
                WideButton("Appliquer à la suite", !busy && finalSession != null, Modifier.testTag("training-adaptation-apply")) {
                    if (current() && review === checked && finalSession != null) vm.applyLiveEdit(checked,
                        { if (current()) { error = it; review = null } },
                        { close() })
                }
            } else {
                val edit = proposal?.edit
                if (edit != null) WideButton("Vérifier cette adaptation", !busy, Modifier.testTag("training-adaptation-review")) {
                    if (current()) vm.reviewLiveEdit(session, edit,
                        { if (current()) error = it }) {
                        if (current()) runCatching { LiveEditChoices.project(vm.pack, vm.state.value.input(vm.pack), session,
                            it.edit, vm.activeSession.runtime.clock.now()) }.onSuccess { projected ->
                            finalSession = projected; review = it; error = null
                        }.onFailure { failure -> error = failure.message ?: "La proposition a changé. Relis la séance conservée." }
                    }
                }
            }
            TextButton({ if (!busy) close() }, enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("training-adaptation-keep")) {
                Text("Garder la séance actuelle")
            }
        },
    ) {
        Column(Modifier.testTag("training-live-adaptation"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Adapter les efforts à venir", style = MaterialTheme.typography.headlineSmall)
            Text("Ta séance peut être allégée à partir de ce que tu viens de signaler.")
            val offered = proposal
            if (offered == null) Text(calculation.error ?: "Calcul de la proposition…")
            else {
                offered.factsFr.forEach { Text(it) }
                offered.unavailableFr?.let { Text(it, modifier = Modifier.testTag("training-adaptation-unavailable")) }
            }
            review?.let { checked ->
                HorizontalDivider()
                Text("Avant de confirmer", style = MaterialTheme.typography.titleMedium)
                checked.summary.forEach { Text(it) }
                finalSession?.let { projected ->
                    Text("Plan final complet", style = MaterialTheme.typography.titleMedium)
                    Column(Modifier.testTag("training-adaptation-final-plan"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        projected.plan.steps.forEach { step ->
                            val name = vm.pack.exercises.firstOrNull { it.id == step.exercise }?.fr ?: "Mouvement conservé"
                            val status = when (step.id) {
                                in projected.retired -> "Prescription retirée · historique conservé"
                                in projected.done -> "Étape terminée"
                                in projected.skipped -> "Étape passée"
                                projected.current -> "Étape en cours après confirmation"
                                else -> "Suite prescrite"
                            }
                            Text("$name · ${step.label()} · $status")
                        }
                    }
                }
            }
            Text("Les séries déjà validées restent conservées. La saisie de la série en cours devra être reprise si son exercice est remplacé.",
                style = MaterialTheme.typography.bodySmall)
            Text("Une douleur mérite d'arrêter le mouvement et de la signaler depuis les outils de séance.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
