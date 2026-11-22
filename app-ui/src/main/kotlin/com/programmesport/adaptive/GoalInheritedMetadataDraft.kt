package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*
import com.programmesport.programme.CanonicalProgramContext
import java.time.ZoneId

internal val LocalGoalEditorPrograms = staticCompositionLocalOf<List<GoalProgram>> { emptyList() }
internal val LocalGoalInheritedMetadata = staticCompositionLocalOf<GoalInheritedMetadataDraft?> { null }

/** Field intent is separate from the numeric value. No touch means the RAW source survives exactly. */
internal class GoalInheritedMetadataDraft(val source: Goal?, val parent: GoalProgram?, zone: ZoneId) {
    val civilTime = GoalFormCivilTime(zone)
    val resolved = source?.let { raw -> parent?.let { GoalPrograms.resolve(it, raw) }
        ?: ResolvedGoal(raw, raw.priority, raw.deadline, false, false) }
    private val initialPriority = (resolved?.priority ?: 1.0).toString()
    private val initialDeadline = resolved?.deadline?.let(civilTime::deadline).orEmpty()
    var priority by mutableStateOf(initialPriority)
        private set
    var deadline by mutableStateOf(initialDeadline)
        private set
    var priorityTouched by mutableStateOf(false)
        private set
    var deadlineTouched by mutableStateOf(false)
        private set
    val changed get() = priorityTouched && (source?.inheritProgramPriority == true || priority != initialPriority) ||
        deadlineTouched && (source?.inheritProgramDeadline == true || deadline != initialDeadline)
    fun choosePriority(value: String) { priority = value; priorityTouched = true }
    fun editDeadline(value: String) { deadline = value; deadlineTouched = true }
    fun ownDeadline() { deadlineTouched = true }
    fun clearDeadline() { deadline = ""; deadlineTouched = true }
    fun keepPriority() { priority = initialPriority; priorityTouched = false }
    fun keepDeadline() { deadline = initialDeadline; deadlineTouched = false }
    fun reset() { keepPriority(); keepDeadline() }
    fun apply(value: Goal): Goal {
        var result = if (source == null) value else value.copy(priority = source.priority, deadline = source.deadline,
            inheritProgramPriority = source.inheritProgramPriority, inheritProgramDeadline = source.inheritProgramDeadline)
        if (priorityTouched) result = CanonicalProgramContext.ownPriority(result, priority.toDouble())
        if (deadlineTouched) {
            val selected = if (deadline == initialDeadline) resolved?.deadline else civilTime.parseDeadline(deadline)
            result = CanonicalProgramContext.ownDeadline(result, selected)
        }
        return result
    }
}

@Composable
internal fun rememberGoalInheritedMetadata(source: Goal?): GoalInheritedMetadataDraft {
    val shared = LocalGoalInheritedMetadata.current
    if (shared != null && shared.source == source) return shared
    val programs = LocalGoalEditorPrograms.current
    val zone = LocalGoalFormZone.current
    return rememberSaveable { GoalInheritedMetadataDraft(source, programs.singleOrNull { it.id == source?.programId }, zone) }
}

/** Existing fields keep their labels. These controls expose provenance and an explicit own/keep intent. */
@Composable
internal fun GoalInheritedMetadataNotice(draft: GoalInheritedMetadataDraft) {
    val source = draft.source ?: return
    Column(Modifier.fillMaxWidth().testTag("goal-inherited-metadata")) {
        if (draft.parent != null) Text("Programme : ${draft.parent.title}", style = MaterialTheme.typography.labelLarge)
        else if (source.programId != null) Text("Le programme parent n’est plus disponible. Les valeurs propres sont affichées ; elles ne sont pas remplacées.")
        Text("Priorité affichée : ${draft.priority}" + when {
            draft.priorityTouched -> " · choix propre explicite"
            draft.resolved?.priorityInherited == true -> " · héritée du programme"
            else -> " · propre à l’objectif"
        }, Modifier.testTag("goal-priority-provenance"), style = MaterialTheme.typography.bodySmall)
        Text("Échéance affichée : ${draft.deadline.ifBlank { "aucune" }}" + when {
            draft.deadlineTouched -> " · choix propre explicite"
            draft.resolved?.deadlineInherited == true -> " · héritée du programme"
            else -> " · propre à l’objectif"
        }, Modifier.testTag("goal-deadline-provenance"), style = MaterialTheme.typography.bodySmall)
        if (source.priority !in 0.5..1.5 && !draft.priorityTouched) Text(
            "Ancienne priorité hors de la plage actuelle. Elle reste inchangée ; choisis une priorité actuelle pour l’enregistrer.",
            Modifier.testTag("goal-legacy-priority"), style = MaterialTheme.typography.bodySmall)
        if (source.inheritProgramPriority && draft.priorityTouched) TextButton(draft::keepPriority,
            Modifier.testTag("goal-keep-priority")) { Text("Garder l’héritage de priorité") }
        if (source.inheritProgramDeadline && !draft.deadlineTouched && draft.deadline.isNotBlank()) TextButton(draft::ownDeadline,
            Modifier.testTag("goal-own-deadline")) { Text("Garder cette date comme choix propre") }
        if (source.inheritProgramDeadline && draft.deadlineTouched) TextButton(draft::keepDeadline,
            Modifier.testTag("goal-keep-deadline")) { Text("Garder l’héritage d’échéance") }
        TextButton(draft::clearDeadline, Modifier.testTag("goal-clear-deadline")) { Text("Retirer l’échéance pour cet objectif") }
        Text("Modifier la priorité ou l’échéance crée une exception pour ce champ seulement. Les autres choix et objectifs restent conservés.", style = MaterialTheme.typography.bodySmall)
    }
}
