package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.programmesport.*
import com.programmesport.experience.training.NextSportSessionStart

@Composable
internal fun AssistantNextSessionSheet(vm: AppModel, intent: AssistantExecutableIntent.NextSession,
    dismiss: () -> Unit, started: () -> Unit, isCurrent: () -> Boolean) {
    val snapshot by vm.state.collectAsState()
    val busy by vm.busy.collectAsState()
    var minutes by remember(intent) { mutableStateOf(intent.requestedMinutes) }
    var customMinutes by remember(intent) { mutableStateOf("") }
    var preview by remember(intent, snapshot.entries) { mutableStateOf<Pair<Plan, Int>?>(null) }
    var error by remember(intent) { mutableStateOf<String?>(null) }
    val reading = computed(snapshot.entries, intent, minutes) {
        AssistantNextSession.prepare(assistantWorld(snapshot, vm.pack, System.currentTimeMillis()), intent, minutes)
    }
    FormDialog("Préparer la séance suivante", { if (!busy) dismiss() }, actions = {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        val shown = preview
        val source = reading.value?.source
        if (shown != null && source != null) Button(onClick = {
            if (isCurrent()) vm.startAssistantNextSession(source, shown.second, shown.first,
                actionVisibleHeads(snapshot.entries).toSet(), isCurrent,
                { if (isCurrent()) { error = it; preview = null } },
                { if (isCurrent()) { dismiss(); started() } }, focus = intent.focus, requiredExercise = intent.requiredExercise)
        }, enabled = !busy, modifier = Modifier.testTag("assistant-next-session-start")) { Text("Commencer cette séance") }
        if (shown != null) TextButton(onClick = { if (isCurrent()) preview = null }, enabled = !busy) { Text("Revoir la durée") }
        TextButton(onClick = dismiss, enabled = !busy) { Text("Garder pour plus tard") }
    }) {
        Column(Modifier.fillMaxWidth().testTag("assistant-next-session-sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tes séries réellement validées, leurs corrections et les contraintes actuelles servent au calcul.")
            intent.requiredExercise?.let { id ->
                vm.pack.exercises.firstOrNull { it.id == id }?.let { Text("Travail demandé : ${it.fr}.") }
            }
            val ready = reading.value
            if (ready == null) Text(reading.error ?: "Lecture de la séance source…")
            else if (ready.unavailable != null) Text(ready.unavailable)
            else if (minutes == null) {
                Text("Combien de temps veux-tu prévoir ?", style = MaterialTheme.typography.titleMedium)
                NextSportSession.STANDARD_MINUTES.forEach { choice ->
                    OutlinedButton(onClick = { if (isCurrent()) minutes = choice }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().testTag("assistant-next-duration-$choice")) { Text("$choice min disponibles") }
                }
                val custom = customMinutes.toIntOrNull()?.takeIf(NextSportSessionStart::validMinutes)
                OutlinedTextField(value = customMinutes, onValueChange = { customMinutes = it.filter(Char::isDigit).take(3) },
                    label = { Text("Autre durée en minutes") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = customMinutes.isNotBlank() && custom == null,
                    modifier = Modifier.fillMaxWidth().testTag("assistant-next-custom-minutes"))
                if (customMinutes.isNotBlank() && custom == null) Text("Ce budget n’est pas accepté pour cette préparation.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { if (isCurrent() && custom != null) minutes = custom }, enabled = !busy && custom != null,
                    modifier = Modifier.fillMaxWidth().testTag("assistant-next-duration-custom")) { Text("Utiliser cette durée") }
            } else {
                val shown = preview
                if (shown == null) ready.scene?.let { scene ->
                    NextSportSession2027(scene, onPreview = { plan, requested ->
                        if (isCurrent()) { preview = plan to requested; error = null }
                    }, busy = busy)
                } else Column(Modifier.testTag("assistant-next-preview"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(shown.first.name, style = MaterialTheme.typography.titleMedium)
                    Text("${shown.second} min demandées · environ ${PlanDurationPresentation.minutes(shown.first)} min estimées pour le contenu.")
                    shown.first.steps.forEach { Text(SessionDigest.step(it, vm.pack)) }
                    shown.first.reasons.forEach { Text(it) }
                }
            }
            Text("Vérifie que les mouvements et la durée proposés correspondent à ce que tu souhaites travailler. Aucun entraînement n’est marqué réalisé.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
