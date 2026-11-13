package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*

/** One review and one atomic write for metadata, membership and selected child changes. */
@Composable
internal fun GoalProgramEdit2027(
    vm: AppModel, state: Snapshot, draft: GoalProgramEditDraft,
    close: () -> Unit, replace: (GoalProgramEditDraft) -> Unit,
) {
    val busy by vm.busy.collectAsState()
    LaunchedEffect(state.goalPrograms, state.goals) { if (!draft.matches(state)) draft.conflict = true }
    val guardedClose = { if (!busy) close() }
    key(draft) {
        VolatileUiStateHost(draft.fields) {
            when (draft.kind) {
                ProgramEditKind.DEFAULTS -> GoalProgramForm(draft.source, guardedClose, reviewOnly = true) { value, priority, deadline ->
                    draft.defaults(value, priority, deadline, System.currentTimeMillis())
                }
                ProgramEditKind.BATCH -> GoalBatchDialog(draft.source, draft.children, draft.selected, guardedClose, failure = draft.error, reviewOnly = true) { values ->
                    try { draft.batch(values, System.currentTimeMillis()) }
                    catch (error: IllegalArgumentException) { draft.error = error.message }
                }
                else -> Unit
            }
        }
    }
    draft.review?.let { review ->
        val back = { if (!busy) {
            if (draft.kind in setOf(ProgramEditKind.ATTACH, ProgramEditKind.DETACH)) close() else draft.review = null
        } }
        FormDialog("Relire les changements", back, actions = {
            draft.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("program-edit-error")) }
            if (busy) Text("Enregistrement de l’ensemble…")
            WideButton("Confirmer les changements", !busy) {
                // Snapshot is read again at the gesture; the repository still compares inside its transaction.
                if (!draft.matches(vm.state.value)) draft.conflict = true
                else vm.editGoalProgram(draft.source, review.program, draft.expectedGoals, review.goals,
                    onError = { draft.error = it }, onSaved = close)
            }
        }) {
            Text(review.program.title, style = MaterialTheme.typography.headlineSmall)
            Text(review.summary, Modifier.testTag("program-edit-review"))
            review.program.description?.let { Text(it) }
            Text("État : " + when (review.program.status) {
                GoalProgramStatus.ACTIVE -> "Actif"
                GoalProgramStatus.PAUSED -> "En pause"
                GoalProgramStatus.COMPLETE -> "Terminé"
                GoalProgramStatus.ARCHIVED -> "Archivé"
            })
            Text("Priorité commune : ${review.program.defaultPriority?.let { ProgrammingPriority.from(it).label } ?: "aucune"}")
            Text("Échéance commune : ${review.program.defaultDeadline?.let(GoalDates::display) ?: "aucune"}")
            if (review.goals.isEmpty()) Text("Aucun objectif ne sera réécrit.")
            review.goals.forEach { goal ->
                Text(goal.name, style = MaterialTheme.typography.titleMedium)
                Text("Priorité propre : ${ProgrammingPriority.from(goal.priority).label} · échéance propre : ${goal.deadline?.let(GoalDates::display) ?: "aucune"}")
                Text(if (goal.programId == null) "Retiré de ce programme, objectif conservé." else
                    "Héritage priorité : ${if (goal.inheritProgramPriority) "actif" else "exception"} · échéance : ${if (goal.inheritProgramDeadline) "actif" else "exception"}")
            }
            Text("Le programme et les objectifs indiqués sont enregistrés ensemble. Aucune séance ni performance n’est créée ou supprimée.")
        }
    }
    if (draft.conflict) AlertDialog(
        onDismissRequest = { if (!busy) draft.conflict = false },
        modifier = Modifier.testTag("program-source-changed"),
        title = { Text("Le programme ou ses objectifs ont changé") },
        text = { Text("Ton brouillon est conservé. Il ne peut pas remplacer cette nouvelle version. Recharger remplace les saisies et la proposition par les faits actuels ; une sélection incomplète ne sera jamais appliquée en partie." + draft.error?.let { "\n$it" }.orEmpty()) },
        confirmButton = { TextButton({
            if (!busy) {
                val fresh = draft.reloaded(vm.state.value)
                if (fresh != null) replace(fresh)
                else draft.error = "Le programme, le rattachement ou la sélection n’est plus disponible. Ferme puis reprends depuis sa version actuelle."
            }
        }, enabled = !busy) { Text("Recharger la version actuelle") } },
        dismissButton = { TextButton({ draft.conflict = false }, enabled = !busy) { Text("Garder mon brouillon") } },
    )
}
