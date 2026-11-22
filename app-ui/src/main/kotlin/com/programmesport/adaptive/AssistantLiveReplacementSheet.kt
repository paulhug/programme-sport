package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
internal fun AssistantLiveReplacementSheet(vm: AppModel, session: Session,
    intent: AssistantExecutableIntent.LiveReplacement, dismiss: () -> Unit,
    isCurrent: () -> Boolean = { true }) {
    val snapshot by vm.state.collectAsState()
    val busy by vm.busy.collectAsState()
    var checked by remember(session, intent, snapshot.entries) { mutableStateOf<LiveEditReview?>(null) }
    var error by remember(session, intent) { mutableStateOf<String?>(null) }
    val prepared = computed(session, intent, snapshot.entries) {
        AssistantLiveReplacement.prepare(vm.pack, snapshot.input(vm.pack), session, intent, System.currentTimeMillis())
    }
    FormDialog("Remplacer cet exercice", { if (!busy) dismiss() }, actions = {
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        val reviewed = checked
        if (reviewed != null) Button(onClick = {
            if (isCurrent()) vm.applyLiveEdit(reviewed, { if (isCurrent()) { error = it; checked = null } },
                { if (isCurrent()) dismiss() })
        }, enabled = !busy, modifier = Modifier.testTag("assistant-confirm-replacement")) { Text("Appliquer ce remplacement") }
        else prepared.value?.edit?.let { edit ->
            Button(onClick = {
                if (isCurrent()) vm.reviewLiveEdit(session, edit, { if (isCurrent()) error = it }) {
                    if (isCurrent()) { checked = it; error = null }
                }
            }, enabled = !busy, modifier = Modifier.testTag("assistant-review-replacement")) { Text("Vérifier le remplacement") }
        }
        TextButton(onClick = dismiss, enabled = !busy) { Text("Garder ma séance") }
    }) {
        Column(Modifier.fillMaxWidth().testTag("assistant-live-replacement"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Les nouvelles valeurs viennent du moteur et de tes repères disponibles.")
            val proposal = prepared.value
            if (proposal == null) Text(prepared.error ?: "Calcul du remplacement…")
            else {
                proposal.facts.forEach { Text(it) }
                proposal.unavailable?.let { Text(it) }
            }
            checked?.let { review ->
                HorizontalDivider()
                Text("Avant de confirmer", style = MaterialTheme.typography.titleMedium)
                review.summary.forEach { Text(it) }
            }
            Text("Tes séries déjà enregistrées sont conservées. La saisie de la série en cours devra être reprise.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
