package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.programmesport.OnDemandLocalFacts
import com.programmesport.Pack
import com.programmesport.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SessionChangeSheetContent(
    pack: Pack,
    facts: OnDemandLocalFacts,
    bodyweightOnly: Boolean,
    onClose: () -> Unit,
    onStart: (Session) -> Unit,
    now: () -> Long = { System.currentTimeMillis() },
    catalog: List<SessionChangeSport> = sessionChangeSports(),
) {
    var sportId by remember { mutableStateOf<String?>(null) }
    var kindName by remember { mutableStateOf<String?>(null) }
    var minutesText by remember { mutableStateOf("") }
    var view by remember { mutableStateOf<SessionChangeView?>(null) }
    var consulting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sport = catalog.firstOrNull { it.id == sportId }
    val kind = sport?.kinds?.firstOrNull { it.name == kindName }
    val minutes = minutesText.toIntOrNull()

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Changer ma séance",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "La consultation n'écrit rien. Seul « Commencer » engage une séance. Le programme et les objectifs restent.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Sport", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            catalog.forEach { item ->
                FilterChip(
                    selected = item.id == sportId,
                    onClick = {
                        if (!item.enabled) return@FilterChip
                        sportId = item.id
                        kindName = item.kinds.singleOrNull()?.name
                        view = null
                    },
                    label = { Text(item.label) },
                    enabled = item.enabled,
                    modifier = Modifier.testTag("session-change-sport-${item.id}"),
                )
            }
        }
        catalog.filter { !it.enabled }.forEach { item ->
            Text(
                "${item.label} : ${item.disabledReason}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("session-change-disabled-${item.id}"),
            )
        }
        if (sport != null && sport.kinds.size > 1) {
            Text("Type", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sport.kinds.forEach { candidate ->
                    FilterChip(
                        selected = candidate.name == kindName,
                        onClick = { kindName = candidate.name; view = null },
                        label = { Text(candidate.label) },
                        modifier = Modifier.testTag("session-change-kind-${candidate.name}"),
                    )
                }
            }
        } else if (kind != null) {
            Text(
                "$SESSION_CHANGE_TYPE · ${kind.label}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("session-change-kind-${kind.name}"),
            )
        }
        Text("Durée disponible, de 10 à 180 minutes", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = minutesText,
            onValueChange = { raw ->
                minutesText = raw.filter { it.isDigit() }.take(3)
                view = null
            },
            label = { Text("Minutes") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("session-change-minutes"),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sessionChangeShortcuts.forEach { shortcut ->
                FilterChip(
                    selected = minutesText == shortcut.toString(),
                    onClick = { minutesText = shortcut.toString(); view = null },
                    label = { Text("$shortcut") },
                    modifier = Modifier.testTag("session-change-shortcut-$shortcut"),
                )
            }
        }
        if (bodyweightOnly) {
            Text("Réglage du jour : sans matériel.", style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                val selected = kind ?: return@Button
                val budget = minutes ?: return@Button
                consulting = true
                view = null
                scope.launch {
                    val result = withContext(Dispatchers.Default) {
                        SessionChange.consult(pack, facts, now(), selected, budget, bodyweightOnly)
                    }
                    view = result
                    consulting = false
                }
            },
            enabled = kind != null && minutes != null && !consulting,
            modifier = Modifier.heightIn(min = 48.dp).testTag("session-change-consult"),
        ) { Text(if (consulting) "Préparation…" else "Voir la séance") }

        view?.let { proposal ->
            ProposalBlock(pack, proposal)
            if (proposal.canAccept) {
                Button(
                    onClick = {
                        val accepted = SessionChange.accept(proposal, now())
                        val session = SessionChange.sessionToStart(accepted) ?: return@Button
                        onStart(session)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("session-change-start"),
                ) { Text("Commencer") }
            }
        }
        TextButton(
            onClick = {
                view?.let { SessionChange.refuse(it) }
                onClose()
            },
            modifier = Modifier.testTag("session-change-keep"),
        ) { Text(if (view == null) "Retour" else "Garder la séance prévue") }
    }
}

@Composable
private fun ProposalBlock(pack: Pack, view: SessionChangeView) {
    val estimated = view.estimatedMinutes
    if (view.blockers.isNotEmpty() || estimated == null) {
        Text(
            view.blockers.joinToString("\n\n").ifBlank { "Aucune séance n'est proposée." },
            modifier = Modifier.testTag("session-change-blockers"),
        )
        return
    }
    Text(
        "$estimated min",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.testTag("session-change-estimated"),
    )
    if (estimated != view.requestedMinutes) {
        Text(
            "Budget demandé : ${view.requestedMinutes} min. La durée ci-dessus est celle estimée par le moteur.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    val equipment = SessionChange.equipmentNames(pack, view)
    Text(
        if (equipment.isEmpty()) "Aucun matériel n'est demandé par les exercices de cette proposition."
        else "Matériel demandé : ${equipment.joinToString()}.",
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag("session-change-equipment"),
    )
    if (view.notices.isNotEmpty()) {
        Text(
            view.notices.joinToString("\n\n"),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("session-change-notices"),
        )
    }
}
