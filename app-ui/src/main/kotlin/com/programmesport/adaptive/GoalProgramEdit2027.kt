package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.*

/** One review and one atomic write for metadata, membership and selected child changes. */
@Composable
internal fun GoalProgramEdit2027(
    vm: AppModel, state: Snapshot, draft: GoalProgramEditDraft,
    close: () -> Unit, replace: (GoalProgramEditDraft) -> Unit,
) {
    val busy by vm.busy.collectAsState()
    val epoch by vm.dataEpoch.collectAsState()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val sourceOwned = draft.ownsEpoch(epoch)
    val currentClose by rememberUpdatedState(close)
    val currentReplace by rememberUpdatedState(replace)
    val locked = busy || draft.pending != null || draft.accepted != null
    val gestures = rememberConsentSettingsGestures(Triple(draft, epoch, draft.revision)) {
        Triple(draft, vm.dataEpoch.value, draft.revision)
    }
    fun interactive() = sourceOwned && draft.ownsEpoch(vm.dataEpoch.value) && !vm.busy.value &&
        draft.pending == null && draft.accepted == null
    fun canLeave() = !vm.busy.value && draft.pending == null &&
        (draft.accepted == null || !draft.ownsEpoch(vm.dataEpoch.value))
    val accepted = draft.accepted
    LaunchedEffect(draft, accepted, lifecycle, epoch) {
        if (accepted != null && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && draft.ownsEpoch(epoch) && draft.acknowledge(accepted))
            currentClose()
    }
    LaunchedEffect(state.goalPrograms, state.goals, draft.pending, draft.accepted) {
        if (draft.pending == null && draft.accepted == null && !draft.matches(state)) draft.conflict = true
    }
    val guardedClose = gestures.bind { if (canLeave()) currentClose() }
    val defaults = gestures.bind<Triple<GoalProgram, Boolean, Boolean>> { (value, priority, deadline) ->
        if (interactive()) draft.defaults(value, priority, deadline, System.currentTimeMillis())
    }
    val batch = gestures.bind<List<Goal>> { values ->
        if (interactive()) try { draft.batch(values, System.currentTimeMillis()) }
        catch (error: IllegalArgumentException) { draft.error = error.message }
    }
    // A staged review owns the screen. Keep fields in the private registry while removing
    // the old editable dialog, so queued input cannot alter the already reviewed values.
    if (draft.review == null) key(draft) {
        VolatileUiStateHost(draft.fields) {
            when (draft.kind) {
                ProgramEditKind.DEFAULTS -> GoalProgramForm(draft.source, guardedClose, reviewOnly = true) { value, priority, deadline ->
                    defaults(Triple(value, priority, deadline))
                }
                ProgramEditKind.BATCH -> GoalBatchDialog(draft.source, draft.children, draft.selected, guardedClose, failure = draft.error, reviewOnly = true) { values ->
                    batch(values)
                }
                else -> Unit
            }
        }
    }
    draft.review?.let { review ->
        val back = gestures.bind { if (canLeave()) {
            if (draft.kind in setOf(ProgramEditKind.ATTACH, ProgramEditKind.DETACH)) close() else draft.review = null
        } }
        FormDialog("Relire les changements", back, actions = {
            draft.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("program-edit-error")) }
            if (locked) Text("Enregistrement de l’ensemble…")
            if (!sourceOwned) Text("Les données ont été remplacées. Ce brouillon ne peut plus modifier ce programme.")
            WideButton("Confirmer les changements", !locked && sourceOwned, onClick = gestures.bind {
                // Snapshot is read again at the gesture; the repository still compares inside its transaction.
                if (interactive()) {
                    if (!draft.matches(vm.state.value)) draft.conflict = true
                    else draft.begin(review)?.let { ticket ->
                        vm.editGoalProgram(draft.source, ticket.review.program, draft.expectedGoals, ticket.review.goals,
                            onError = { draft.fail(ticket, it) }, onSaved = { draft.complete(ticket) })
                    }
                }
            })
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
            val changes = review.goals.associateBy { it.id }
            draft.expectedGoals.forEach { before ->
                val after = changes[before.id] ?: before
                val previous = programReviewMetadata(draft.source, before)
                val next = programReviewMetadata(review.program, after)
                if (previous != next || before != after) {
                    Text(before.name, style = MaterialTheme.typography.titleMedium)
                    Text("Avant · $previous")
                    Text("Après · $next", Modifier.testTag("program-edit-effective-${before.id}"))
                }
            }
            Text("Le programme et les objectifs indiqués sont enregistrés ensemble. Aucune séance ni performance n’est créée ou supprimée.")
        }
    }
    if (draft.conflict && !locked) AlertDialog(
        onDismissRequest = gestures.bind { if (interactive()) draft.conflict = false },
        modifier = Modifier.testTag("program-source-changed"),
        title = { Text("Le programme ou ses objectifs ont changé") },
        text = { Text("Ton brouillon est conservé. Il ne peut pas remplacer cette nouvelle version. Recharger remplace les saisies et la proposition par les faits actuels ; une sélection incomplète ne sera jamais appliquée en partie." + draft.error?.let { "\n$it" }.orEmpty()) },
        confirmButton = { TextButton(gestures.bind {
            if (interactive()) {
                val fresh = draft.reloaded(vm.state.value)
                if (fresh != null) currentReplace(fresh)
                else draft.error = "Le programme, le rattachement ou la sélection n’est plus disponible. Ferme puis reprends depuis sa version actuelle."
            }
        }, enabled = !locked && sourceOwned) { Text("Recharger la version actuelle") } },
        dismissButton = { TextButton(gestures.bind { if (interactive()) draft.conflict = false }, enabled = !locked && sourceOwned) { Text("Garder mon brouillon") } },
    )
}

/** Display the effect of the reviewed parent without copying inherited values into child payloads. */
private fun programReviewMetadata(parent: GoalProgram, goal: Goal): String {
    val resolved = goal.takeIf { it.programId == parent.id }?.let { GoalPrograms.resolve(parent, it) }
    val priority = resolved?.priority ?: goal.priority
    val deadline = if (resolved != null) resolved.deadline else goal.deadline
    return "Priorité ${number(priority)} (${if (resolved?.priorityInherited == true) "commune" else "propre"}) · " +
        "échéance ${deadline?.let(GoalDates::display) ?: "aucune"} (${if (resolved?.deadlineInherited == true) "commune" else "propre"})"
}
