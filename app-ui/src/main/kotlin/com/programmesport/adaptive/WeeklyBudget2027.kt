@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.experience.planning.*

/**
 * « Temps disponible pour mes séances » dans le planning (L-CL-27) : sept lignes en lecture, et « Modifier ». Présentation
 * pure de [WeeklyBudgets.section] ; aucun stockage ici.
 */
@Composable
internal fun BudgetSection2027(section: BudgetSection, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().testTag("budget-section"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(section.titleFr, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(section.explainFr, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        Text(section.summaryFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("budget-summary"))
        section.rows.forEach { r -> BudgetDayLine(r, Modifier.testTag("budget-day-${r.dayIso}")) }
        Text(section.scopeFr, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        OutlinedButton(onEdit, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("budget-edit")) { Text(section.editFr) }
    }
}

@Composable
private fun BudgetDayLine(r: BudgetDayRow, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val base = modifier.fillMaxWidth().heightIn(min = 48.dp)
    val m = if (onClick != null) base.clickable(role = Role.Button, onClickLabel = "Changer le temps du ${r.dayFr.lowercase()}", onClick = onClick) else base
    Row(m.clearAndSetSemantics { contentDescription = r.accessibilityFr; if (onClick != null) onClick(label = "Changer") { onClick(); true } },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(r.dayFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(r.valueFr + if (r.changed) " ·" else "", style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (r.declared) FontWeight.SemiBold else FontWeight.Normal, color = if (r.declared) c.onSurface else c.onSurfaceVariant)
    }
}

/** Le brouillon survit à la rotation et à la recréation de l'écran ; il n'est jamais écrit sans « Enregistrer » confirmé. */
private val DraftSaver = listSaver<BudgetDraft, Int>(
    save = { d -> (1..7).flatMap { listOf(d.saved.minutesByDay[it] ?: 0, d.valueOf(it) ?: 0) } },
    restore = { l ->
        val saved = (1..7).mapNotNull { d -> l[(d - 1) * 2].takeIf { it > 0 }?.let { d to it } }.toMap()
        val values = (1..7).mapNotNull { d -> l[(d - 1) * 2 + 1].takeIf { it > 0 }?.let { d to it } }.toMap<Int, Int?>()
        BudgetDraft(WeeklyBudget2027(saved), values)
    },
)

/**
 * La feuille d'édition : chaque jour se touche et s'ouvre sur ses durées (20 à 120 min), « Autre durée » (10 à 180) et
 * « Non renseigné ». « Enregistrer » demande confirmation avec la liste des changements, puis émet
 * [WeeklyBudgetIntent.Save] ; « Annuler » ferme sans rien émettre.
 */
@Composable
internal fun WeeklyBudgetSheet2027(saved: WeeklyBudget2027, onSave: (WeeklyBudgetIntent.Save) -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, busy: Boolean = false, errorText: String? = null, simulation:Boolean=false) {
    var draft by rememberSaveable(saved, stateSaver = DraftSaver) { mutableStateOf(BudgetDraft(saved)) }
    var openDay by rememberSaveable { mutableStateOf<Int?>(null) }
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("budget-sheet"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if(simulation)"Hypothèse de temps disponible — rien n’est enregistré" else WeeklyBudgets.TITLE_FR, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(WeeklyBudgets.EXPLAIN_FR, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        WeeklyBudgets.rows(draft).forEach { r ->
            BudgetDayLine(r, Modifier.testTag("budget-edit-day-${r.dayIso}")) { openDay = if (openDay == r.dayIso) null else r.dayIso }
            if (openDay == r.dayIso) DayChoice2027(WeeklyBudgets.dayChoice(draft, r.dayIso),
                onPick = { m -> draft = draft.set(r.dayIso, m); openDay = null },
                onClear = { draft = draft.clear(r.dayIso); openDay = null })
        }
        Text(WeeklyBudgets.SCOPE_FR, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        errorText?.let { Text(it, Modifier.testTag("budget-error").semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error) }
        if (!draft.dirty) Text(WeeklyBudgets.NOTHING_CHANGED_FR, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("budget-unchanged"))
        Button({ asking = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("budget-save"), enabled = draft.dirty && !busy) { Text(if(simulation)"Ajouter cette hypothèse" else WeeklyBudgets.SAVE_FR) }
        OutlinedButton(onCancel, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("budget-cancel"), enabled = !busy) { Text(WeeklyBudgets.CANCEL_FR) }
    }
    if (asking) WeeklyBudgets.confirm(draft)?.let { q ->
        AlertDialog(onDismissRequest = { asking = false }, title = { Text(if(simulation)"Ajouter à la comparaison sur copie ?" else q.titleFr) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) { q.changesFr.forEach { Text(it, Modifier.testTag("budget-change")) } } },
            confirmButton = { TextButton({ asking = false; WeeklyBudgets.save(draft)?.let(onSave) }, Modifier.testTag("budget-confirm"), enabled = !busy) { Text(if(simulation)"Ajouter à la comparaison" else q.confirmFr) } },
            dismissButton = { TextButton({ asking = false }, Modifier.testTag("budget-confirm-cancel")) { Text(q.cancelFr) } })
    }
}

/** Les durées d'un jour : tuiles, « Autre durée » avec sa raison si la saisie ne va pas, et « Non renseigné ». */
@Composable
private fun DayChoice2027(choice: BudgetDayChoice, onPick: (Int) -> Unit, onClear: () -> Unit) {
    var other by rememberSaveable(choice.dayIso) { mutableStateOf(false) }
    var text by rememberSaveable(choice.dayIso) { mutableStateOf("") }
    var error by rememberSaveable(choice.dayIso) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(start = 8.dp).testTag("budget-choice-${choice.dayIso}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            choice.presets.forEach { m ->
                FilterChip(choice.current == m, { onPick(m) }, { Text(WeeklyBudgets.minutesFr(m)) }, Modifier.heightIn(min = 48.dp).testTag("budget-preset-$m"))
            }
            FilterChip(other, { other = !other }, { Text(choice.otherFr) }, Modifier.heightIn(min = 48.dp).testTag("budget-other"))
            FilterChip(choice.current == null, onClear, { Text(choice.clearFr) }, Modifier.heightIn(min = 48.dp).testTag("budget-clear"))
        }
        if (other) {
            OutlinedTextField(text, { text = it; error = null }, Modifier.fillMaxWidth().testTag("budget-other-field"), label = { Text("Minutes (10 à 180)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = error != null, singleLine = true,
                supportingText = error?.let { e -> { Text(e, Modifier.testTag("budget-other-error")) } })
            Button({
                when (val e = WeeklyBudgets.parse(text)) {
                    is BudgetEntry.Valid -> onPick(e.minutes)
                    is BudgetEntry.Invalid -> error = e.messageFr
                }
            }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("budget-other-ok")) { Text("Choisir") }
        }
    }
}
