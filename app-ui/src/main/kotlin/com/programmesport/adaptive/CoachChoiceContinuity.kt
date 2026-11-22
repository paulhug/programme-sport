package com.programmesport.adaptive

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*
import kotlinx.serialization.encodeToString

/** Exact prescription, retained only inside the volatile UI registry; list position is never an identity. */
internal data class CoachSessionChoice(val plan: Plan, val goalIds: Set<String>) {
    fun matches(session: TrajectorySession) = plan == session.plan && goalIds == session.goals.map { it.id }.toSet()
    override fun toString() = "CoachSessionChoice(REDACTED)"
    companion object { fun of(session: TrajectorySession) = CoachSessionChoice(Codec.json.decodeFromString<Plan>(Codec.json.encodeToString(session.plan)), session.goals.map { it.id }.toSet()) }
}

internal fun coachAnalysisGoal(selectedId: String?, goals: List<Goal>): Goal? =
    if (selectedId != null) goals.singleOrNull { it.id == selectedId }
    else goals.firstOrNull { Coach.active(it) } ?: goals.firstOrNull()

/** The actual Coach list keeps its chosen explanations across preview, rotation and a reordered report. */
@Composable
internal fun CoachSessionChoices2027(sessions: List<TrajectorySession>, pack: Pack, input: Input,
    detailed: Boolean, motion: Boolean, available: Boolean = true,
    preview: (Plan) -> Unit, defer: (Plan) -> Unit, prefer: (Plan) -> Unit) {
    val memory: CentralNavigationMemory = androidx.lifecycle.viewmodel.compose.viewModel()
    val owner = rememberVolatileEditorOwner(memory, "coach-session-choice")
    VolatileUiStateHost(memory.editorUiState(owner)) {
        var expanded by rememberSaveable { mutableStateOf<CoachSessionChoice?>(null) }
        if (available && expanded != null && sessions.none { expanded?.matches(it) == true }) {
            Text("Les propositions ont changé. Les explications de ta séance précédente ne sont pas appliquées à une autre séance.",
                Modifier.testTag("coach-session-choice-changed"))
            TextButton({ expanded = null }) { Text("Choisir une séance actuelle") }
        }
        sessions.forEachIndexed { index, item ->
            key(item.plan, item.goals.map { it.id }.toSet()) {
                val chosen = expanded?.matches(item) == true
                CoachSessionSurface(index, "${index + 1} · ${SessionTitlePresentation.title(item.plan.name)}") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Priorité ${item.priority.label}", style = MaterialTheme.typography.titleSmall, color = Tokens.priorityColor(item.priority))
                        IntensityBadge(item.intensity)
                    }
                    Text("${item.stability} · environ ${HumanDuration.minutes(item.estimatedMinutes.toLong())}")
                    Text("Objectifs : ${item.goals.joinToString { it.name }.ifBlank { "entretien général" }}")
                    if (detailed || chosen) Text("Qualités : ${pack.qualities.filter { it.id in item.qualities }.joinToString { it.name }}")
                    val gear = item.plan.steps.flatMap { step -> pack.exercises.find { it.id == step.exercise }?.equipment.orEmpty() }.distinct()
                    Text("Matériel : ${gear.joinToString { id -> input.equipment.find { it.id == id }?.name ?: "matériel à vérifier" }.ifBlank { "aucun équipement requis" }}")
                    OutlinedButton({ expanded = if (chosen) null else CoachSessionChoice.of(item) },
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("coach-session-why-${item.plan.id}")) {
                        Text(if (chosen) "Fermer les explications" else "Pourquoi cette séance ?")
                    }
                    AnimatedVisibility(chosen,
                        enter = if (motion) fadeIn() + expandVertically() else EnterTransition.None,
                        exit = if (motion) fadeOut() + shrinkVertically() else ExitTransition.None) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item.reasons.forEach { Text("• $it") }
                            Empty("Compatible avec les restrictions renseignées au calcul ; vérification renouvelée au démarrage.")
                        }
                    }
                    WideButton(if (index == 0) "Voir la séance complète" else "Examiner cette séance envisagée",
                        modifier = Modifier.testTag("coach-session-preview-${item.plan.id}")) { preview(item.plan) }
                    if (index == 0) Secondary(com.programmesport.experience.today.DayActions.DISMISS_PROPOSAL_FR) { defer(item.plan) }
                    else Secondary("Préférer cette séance en prochain") { prefer(item.plan) }
                }
            }
        }
    }
}
