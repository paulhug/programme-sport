package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.input.ImeAction
import java.time.Instant

/** Preparation only. The global reviewed action is the sole durable confirmation. */
@Composable
internal fun PlannedWorkoutMoveSheet(draft: PlannedWorkoutMoveDraft, now: Long, busy: Boolean,
    onDraft: (PlannedWorkoutMoveDraft) -> Unit, onReview: (Long) -> Unit, onClose: () -> Unit) {
    val focusTime = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    val clearInput = rememberClearInputFocus()
    val check = draft.check(now)
    Column(Modifier.fillMaxWidth().padding(20.dp).testTag("planning-workout-move"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Déplacer cette séance", style = MaterialTheme.typography.headlineSmall)
        Text("Créneau actuel : ${Instant.ofEpochMilli(draft.expected.at).atZone(java.time.ZoneId.of(draft.expected.zone))}")
        Text("Nouvel horaire dans le fuseau ${draft.zoneId}. La prescription et les unités restent identiques.")
        OutlinedTextField(draft.dateText, { onDraft(draft.copy(dateText = it, offsetSeconds = null)) },
            Modifier.fillMaxWidth().testTag("planning-workout-date"), label = { Text("Date · AAAA-MM-JJ") }, singleLine = true, enabled = !busy,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), keyboardActions = KeyboardActions(onNext = { focusTime.requestFocus() }))
        OutlinedTextField(draft.timeText, { onDraft(draft.copy(timeText = it, offsetSeconds = null)) },
            Modifier.fillMaxWidth().focusRequester(focusTime).testTag("planning-workout-time"), label = { Text("Heure · HH:mm") }, singleLine = true, enabled = !busy,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { clearInput() }))
        check.offsets.forEach { offset ->
            val selected = draft.offsetSeconds == offset.totalSeconds
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .selectable(selected, enabled = !busy, role = Role.RadioButton, onClick = { clearInput(); onDraft(draft.copy(offsetSeconds = offset.totalSeconds)) })
                .semantics(mergeDescendants = true) { contentDescription = "Décalage UTC$offset" }
                .testTag("planning-workout-offset-${offset.totalSeconds}")) {
                RadioButton(selected, onClick = null, enabled = !busy)
                Text("UTC$offset", Modifier.padding(vertical = 12.dp))
            }
        }
        check.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("planning-workout-error").semantics { liveRegion = LiveRegionMode.Polite }) }
        Text("La vérification contrôle aussi tes cours, ta récupération et tes disponibilités. Tu reliras le changement avant de confirmer.", style = MaterialTheme.typography.bodySmall)
        Button({ clearInput(); check.at?.let(onReview) }, enabled = !busy && check.at != null,
            modifier = Modifier.fillMaxWidth().testTag("planning-workout-review")) { Text("Vérifier le déplacement") }
        TextButton({ clearInput(); onClose() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Annuler") }
    }
}
