package com.programmesport.adaptive

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.viewmodel.compose.viewModel
import com.programmesport.Goal
import com.programmesport.GoalProgram

/** An editing source is a complete immutable fact, not merely its id or modified timestamp.
 * This holder is saved only inside the private RAM registry, never Android SavedState.
 */
internal data class GoalEditorParentAnchor(val program: GoalProgram?)

internal class GoalEditorContinuity(initial: Goal?, initialParent: GoalProgram? = null) {
    var source by mutableStateOf(initial)
        private set
    var parent by mutableStateOf(initialParent)
        private set
    val fields = VolatileUiStateMemory()
    val submissions = GoalEditorSubmission()
    var failure by mutableStateOf<String?>(null)
    var conflict by mutableStateOf(false)
    var revision by mutableLongStateOf(0L)
        private set
    private var acknowledged = false
    private var acknowledgedGoal: Goal? = null
    private var acknowledgedParent: GoalProgram? = null
    fun retireInteraction() { revision++ }
    fun observe(latest: Goal?, latestParent: GoalProgram?) {
        if (submissions.pending != null || submissions.accepted != null) return
        if (!matches(latest, latestParent) && !(acknowledged && acknowledgedGoal == latest && acknowledgedParent == latestParent)) {
            failure = null
            conflict = true
            revision++
        }
    }
    fun keepDraft(latest: Goal?, latestParent: GoalProgram?) {
        acknowledged = true; acknowledgedGoal = latest; acknowledgedParent = latestParent
        conflict = false
        revision++
    }
    fun matches(latest: Goal?, latestParent: GoalProgram? = null) = source == latest && parent == latestParent
    fun reload(latest: Goal, latestParent: GoalProgram? = null) {
        if (submissions.pending != null || submissions.accepted != null) return
        source = latest
        parent = latestParent
        failure = null
        conflict = false
        acknowledged = false; acknowledgedGoal = null; acknowledgedParent = null
        fields.clear()
        revision++
    }
}

/** Keeps the original source and its unsubmitted fields together across rotation/return.
 * A live source update never silently rebases old fields onto new metadata. Reload is explicit.
 * The caller must ALSO compare expected inside its database transaction (the UI check is not CAS).
 */
@Composable
internal fun GoalEditorContinuityHost(
    initial: Goal?, latest: Goal?, prefix: String, dismiss: () -> Unit,
    save: (Goal?, Goal) -> Unit,
    ownerIdentity: String? = initial?.id,
    programs: List<GoalProgram>? = null,
    saveWithParent: ((Goal?, GoalProgram?, Goal, (String) -> Unit) -> Unit)? = null,
    parentAnchor: GoalEditorParentAnchor? = null,
    saveWithReceipt: GoalEditorReceiptSave? = null,
    onAccepted: ((Goal) -> Unit)? = null,
    content: @Composable (Goal?, () -> Unit, (Goal) -> Unit) -> Unit,
) {
    val inherited = LocalGoalInheritedMetadata.current
    // Specialised editors nested in GoalForm share its source, intent and final guard.
    if (inherited != null && inherited.source == initial && saveWithParent == null && saveWithReceipt == null &&
        (ownerIdentity == null || inherited.source?.id == ownerIdentity)) {
        content(initial, dismiss) { value -> save(initial, value) }
        return
    }
    val availablePrograms = programs ?: LocalGoalEditorPrograms.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    key(ownerIdentity, prefix) {
        val memory: CentralNavigationMemory = viewModel()
        val owner = rememberVolatileEditorOwner(memory, prefix)
        val privateState = memory.editorUiState(owner)
        val ownerRevision = privateState.revision
        val ownsRevision = { privateState.revision == ownerRevision }
        key(privateState, ownerRevision) {
            VolatileUiStateHost(privateState) {
                val session = rememberSaveable { GoalEditorContinuity(initial,
                    if (parentAnchor != null) parentAnchor.program else availablePrograms.singleOrNull { it.id == initial?.programId }) }
                val current by rememberUpdatedState(latest)
                val currentParent by rememberUpdatedState(availablePrograms.singleOrNull { it.id == latest?.programId })
                val parentCommit by rememberUpdatedState(saveWithParent)
                val commit by rememberUpdatedState(save)
                val receiptCommit by rememberUpdatedState(saveWithReceipt)
                val acceptedEffect by rememberUpdatedState(onAccepted)
                val close by rememberUpdatedState(dismiss)
                val finishLeave: () -> Unit = { if (ownsRevision()) { memory.releaseEditor(owner); close() } }
                val pending = session.submissions.pending
                val accepted = session.submissions.accepted
                val gestures = rememberConsentSettingsGestures(Triple(ownerRevision, session.revision, session.submissions.revision)) {
                    Triple(privateState.revision, session.revision, session.submissions.revision)
                }
                val leave = gestures.bind {
                    if (session.submissions.pending == null && session.submissions.accepted == null) finishLeave()
                }
                LaunchedEffect(accepted?.id, lifecycleState) {
                    // After onSaveInstanceState the old composition may still exist. Retain its RAM receipt
                    // until a resumed host can close the actually visible/restored form.
                    if (accepted != null && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) && ownsRevision() &&
                        session.submissions.acknowledge(accepted)) {
                        acceptedEffect?.invoke(accepted.value)
                        finishLeave()
                    }
                }
                LaunchedEffect(latest, currentParent, pending?.id, accepted?.id) {
                    if (pending == null && accepted == null) session.observe(latest, currentParent)
                    if (ownerIdentity != null && session.source == null) session.conflict = true
                }
                val missingOriginal = ownerIdentity != null && session.source == null
                if (!missingOriginal) VolatileUiStateHost(session.fields) {
                    val zone = LocalGoalFormZone.current
                    val metadata = rememberSaveable { GoalInheritedMetadataDraft(session.source, session.parent, zone) }
                    CompositionLocalProvider(LocalGoalInheritedMetadata provides metadata, LocalGoalEditorPrograms provides availablePrograms) {
                        content(session.source, leave, gestures.repeated<Goal> { value ->
                            if (!ownsRevision() || session.submissions.pending != null || session.submissions.accepted != null) {
                                // A queued second gesture cannot start another write or rebase the frozen source.
                            } else if (session.matches(current, currentParent)) {
                                val result = metadata.apply(value)
                                val receiptSave = receiptCommit
                                val parentSave = parentCommit
                                if (receiptSave != null) {
                                    val ticket = session.submissions.begin(session.source, session.parent, result)
                                    if (ticket != null) {
                                        session.failure = null
                                        receiptSave(ticket.source, ticket.parent, ticket.value,
                                            { reason -> if (session.submissions.fail(ticket)) session.failure = reason },
                                            { if (ownsRevision()) session.submissions.accept(ticket) else session.submissions.fail(ticket) })
                                    }
                                } else {
                                    // Legacy callbacks have no receipt, but a valid intent still retires
                                    // this rendered gesture. Validation failures remain retryable.
                                    session.retireInteraction()
                                    if (parentSave != null) parentSave(session.source, session.parent, result) { session.failure = it }
                                    else commit(session.source, result)
                                }
                            } else session.conflict = true
                        })
                    }
                }
                val failure = session.failure
                if (failure != null && !session.conflict) AlertDialog(
                    onDismissRequest = gestures.bind { session.failure = null },
                    modifier = Modifier.testTag("goal-save-refused"),
                    title = { Text("L’objectif n’a pas été enregistré") },
                    text = { Text(failure + " Ton brouillon est conservé.") },
                    confirmButton = { TextButton(gestures.bind { session.failure = null }) { Text("Continuer la saisie") } },
                )
                if (session.conflict || missingOriginal) AlertDialog(
                    onDismissRequest = gestures.bind { if (missingOriginal) finishLeave() else session.keepDraft(current, currentParent) },
                    modifier = Modifier.testTag("goal-source-changed"),
                    title = { Text(if (current == null) "Cet objectif n’est plus enregistré" else "L’objectif ou son programme a changé") },
                    text = { Text(if (missingOriginal)
                        "La source de cet objectif n’est plus disponible dans cette ouverture. Aucun nouvel objectif ne sera créé à sa place."
                        else if (current == null)
                        "Ton brouillon reste ici, mais il ne peut pas recréer un objectif supprimé. Fermer abandonnera ces saisies."
                        else if (session.source?.programId != current?.programId)
                            "Cet objectif n’est plus rattaché au même programme. Ton brouillon est conservé. Recharger accepte explicitement l’objectif et son parent actuels ; le retour reste lié à l’écran d’origine."
                        else if (session.parent != null && currentParent == null)
                            "Le programme parent n’est plus disponible. Ton brouillon est conservé et aucun autre programme ne le remplace. Recharger accepte explicitement l’objectif sans ce parent."
                        else "Ton brouillon est conservé. Il ne remplacera pas la nouvelle version. Recharger remplacera les saisies non enregistrées par l’objectif actuel.") },
                    confirmButton = {
                        TextButton(gestures.bind { current?.let { session.reload(it, currentParent) } ?: finishLeave() }, Modifier.testTag("goal-reload-source")) {
                            Text(if (current == null) "Fermer l’éditeur" else "Recharger l’objectif actuel")
                        }
                    },
                    dismissButton = {
                        if (!missingOriginal) TextButton(gestures.bind { session.keepDraft(current, currentParent) }, Modifier.testTag("goal-keep-draft")) { Text("Garder mon brouillon") }
                    },
                )
                if (pending != null || accepted != null) FormDialog("Traitement de la demande", {}, dismissEnabled = false) {
                    Text((pending ?: accepted)!!.value.name, Modifier.testTag("goal-editor-submitting"))
                    androidx.compose.material3.LinearProgressIndicator()
                    Text("L’envoi est en cours. Les valeurs du formulaire restent conservées.")
                }
            }
        }
    }
}
