package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
internal fun AssistantShortSessionSheet(vm: AppModel, intent: AssistantExecutableIntent.ShortSession,
    dismiss: () -> Unit, started: () -> Unit, isCurrent: () -> Boolean = { true }) {
    val snapshot by vm.state.collectAsState()
    val busy by vm.busy.collectAsState()
    var error by remember(intent) { mutableStateOf<String?>(null) }
    val prepared = computed(snapshot.entries, intent) {
        AssistantShortSession.prepare(assistantWorld(snapshot, vm.pack, System.currentTimeMillis()), intent)
    }
    FormDialog("Ta séance en version courte", { if (!busy) dismiss() }, actions = {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        prepared.value?.plan?.let { plan ->
            Button(onClick = {
                if (isCurrent()) vm.startAssistantShortSession(intent, plan, actionVisibleHeads(snapshot.entries).toSet(),
                    { if (isCurrent()) error = it }, onSaved = { if (isCurrent()) { dismiss(); started() } },
                    isCurrent = isCurrent)
            }, enabled = !busy, modifier = Modifier.testTag("assistant-start-short-session")) { Text("Commencer cette séance") }
        }
        TextButton(onClick = dismiss, enabled = !busy) { Text("Garder la proposition actuelle") }
    }) {
        Column(Modifier.fillMaxWidth().testTag("assistant-short-session"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Budget disponible : ${intent.minutes} min", style = MaterialTheme.typography.titleLarge)
            val offered = prepared.value
            if (offered == null) Text(prepared.error ?: "Calcul de la version courte…")
            else {
                offered.reasonsFr.forEach { Text(it) }
                offered.unavailableFr?.let { Text(it) }
                offered.plan?.let { plan ->
                    HorizontalDivider()
                    Text(plan.name, style = MaterialTheme.typography.titleMedium)
                    plan.steps.forEach { Text(SessionDigest.step(it, vm.pack)) }
                }
            }
            Text("Aucun entraînement n’est marqué réalisé. Le bouton Commencer crée une séance guidée ; tu valideras tes séries pendant la séance.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
