package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.Goal
import com.programmesport.GoalDates
import java.time.Instant
import java.time.ZoneId

/** Date-only edit. The frozen canonical Goal goes back to the existing P4 host, never GoalForm. */
@Composable
internal fun AmbitionDeadline2027(
    goal: Goal,
    zoneId: String,
    onDismiss: () -> Unit,
    onPrepare: (Goal, Long?) -> Unit,
) {
    val zone = remember(zoneId) { runCatching { ZoneId.of(zoneId) }.getOrNull() }
    val originalDate = remember(goal, zone) { goal.deadline?.let { at ->
        zone?.let { Instant.ofEpochMilli(at).atZone(it).toLocalDate() }
    } }
    var dateText by rememberSaveable(goal, zoneId) {
        mutableStateOf(goal.deadline?.let { at -> zone?.let { GoalDates.display(at, it) } }.orEmpty())
    }
    var removeDate by rememberSaveable(goal, zoneId) { mutableStateOf(false) }
    val parsed = if (zone == null || dateText.isBlank()) null else runCatching { GoalDates.parse(dateText, zone) }.getOrNull()
    val chosenDate = parsed?.let { Instant.ofEpochMilli(it).atZone(requireNotNull(zone)).toLocalDate() }
    val invalid = dateText.isNotBlank() && parsed == null
    val changed = if (removeDate) goal.deadline != null else chosenDate != null && chosenDate != originalDate

    FormDialog("L'échéance de ton ambition", onDismiss,
        actions = {
            Button({ onPrepare(goal, if (removeDate) null else parsed); onDismiss() },
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ambition-deadline-prepare"),
                enabled = changed && zone != null && !invalid) {
                Text(if (removeDate) "Préparer le retrait de l'échéance" else "Préparer l'échéance")
            }
            TextButton(onDismiss, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .testTag("ambition-deadline-close")) { Text("Retour sans changer l'échéance") }
        }) {
            Column(Modifier.fillMaxWidth().testTag("ambition-deadline-editor"),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(goal.name)
                Text("Choisis une date. Tu reliras l'échéance avant de la valider.")
                OutlinedTextField(dateText, { dateText = it; removeDate = false },
                    Modifier.fillMaxWidth().testTag("ambition-deadline-date"),
                    label = { Text("Date choisie") }, placeholder = { Text("JJ/MM/AAAA") },
                    singleLine = true, isError = invalid, enabled = zone != null,
                    supportingText = { Text(if (invalid) "Date attendue : JJ/MM/AAAA." else "JJ/MM/AAAA") })
                if (zone == null) Text("Relis ton fuseau horaire avant de choisir une date.")
                if (goal.deadline != null) TextButton({ dateText = ""; removeDate = true },
                    Modifier.heightIn(min = 48.dp).testTag("ambition-deadline-remove")) { Text("Retirer l'échéance") }
                if (removeDate) Text("Cette ambition n'aura plus d'échéance.")
            }
        }
}
