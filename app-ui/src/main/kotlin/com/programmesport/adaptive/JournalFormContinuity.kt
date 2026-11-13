package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*
import java.util.UUID

internal typealias JournalFormSave<T> = (T?, T, (String) -> Unit, () -> Unit) -> Unit

/** Complete canonical source and editable display can differ (notably an unconfirmed pack equipment). */
internal class JournalFormContinuity<T : Any>(initial: T?, expected: T?) {
    class Ticket<T>(val source: T?, val value: T) {
        val id = UUID.randomUUID().toString()
        override fun toString() = "JournalFormContinuity.Ticket(REDACTED)"
    }
    var displayed by mutableStateOf(initial)
        private set
    var source by mutableStateOf(expected)
        private set
    val fields = VolatileUiStateMemory()
    var pending by mutableStateOf<Ticket<T>?>(null)
        private set
    var accepted by mutableStateOf<Ticket<T>?>(null)
        private set
    var failure by mutableStateOf<String?>(null)
    var conflict by mutableStateOf(false)
    var gestureRevision by mutableLongStateOf(0L)
        private set
    private var acknowledged = false
    private var acknowledgedSource: T? = null
    fun matches(latest: T?) = source == latest
    fun observe(latest: T?) {
        if (pending == null && accepted == null && !matches(latest) && !(acknowledged && acknowledgedSource == latest)) {
            conflict = true; gestureRevision++
        }
    }
    fun keep(latest: T?) { acknowledged = true; acknowledgedSource = latest; conflict = false; gestureRevision++ }
    fun reload(latest: T, display: T = latest) {
        if (pending != null || accepted != null) return
        source = latest; displayed = display; failure = null; conflict = false; acknowledged = false
        fields.clear()
        gestureRevision++
    }
    fun begin(value: T, id: (T) -> String): Ticket<T>? {
        if (pending != null || accepted != null) return null
        require(source == null || id(source!!) == id(value)) { "L’identité de cet élément ne peut pas changer." }
        return Ticket(source, value).also { pending = it; failure = null; gestureRevision++ }
    }
    fun fail(ticket: Ticket<T>, reason: String): Boolean {
        if (pending !== ticket) return false
        pending = null; failure = reason; gestureRevision++
        return true
    }
    fun accept(ticket: Ticket<T>) { if (pending === ticket) { pending = null; accepted = ticket; gestureRevision++ } }
}

/** Only opaque owner tokens leave this RAM registry; success must come from the exact typed VM receipt. */
@Composable
internal fun <T : Any> JournalFormHost(kind: String, label: String, initial: T?, expected: T?, latest: T?,
    identity: (T) -> String, dismiss: () -> Unit, save: (T) -> Unit,
    receiptSave: JournalFormSave<T>? = null,
    reloadDisplay: (T) -> T = { it },
    content: @Composable (T?, () -> Unit, (T) -> Unit) -> Unit,
) {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    key(kind, initial?.let(identity)) {
        val memory: CentralNavigationMemory = androidx.lifecycle.viewmodel.compose.viewModel()
        val owner = rememberVolatileEditorOwner(memory, "$kind-form")
        val privateState = memory.editorUiState(owner)
        val revision = privateState.revision
        val owns = { privateState.revision == revision }
        key(privateState, revision) {
            VolatileUiStateHost(privateState) {
                val session = rememberSaveable { JournalFormContinuity(initial, expected) }
                val current by rememberUpdatedState(latest)
                val displayLatest by rememberUpdatedState(reloadDisplay)
                val gestures = rememberConsentSettingsGestures(Triple(privateState, revision, session.gestureRevision to session.fields.revision)) {
                    if (owns()) Triple(privateState, revision, session.gestureRevision to session.fields.revision) else null
                }
                val commit by rememberUpdatedState(receiptSave)
                val legacy by rememberUpdatedState(save)
                val close by rememberUpdatedState(dismiss)
                val leave: () -> Unit = gestures.bind { if (owns() && session.pending == null && session.accepted == null) { memory.releaseEditor(owner); close() } }
                val accepted = session.accepted
                LaunchedEffect(accepted?.id, lifecycleState) {
                    if (accepted != null && owns() && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                        memory.releaseEditor(owner); close()
                    }
                }
                LaunchedEffect(latest, session.pending?.id, accepted?.id) { session.observe(latest) }
                VolatileUiStateHost(session.fields) {
                    val submit: (T) -> Unit = gestures.bind { value ->
                        if (owns() && session.pending == null && session.accepted == null) {
                            if (!session.matches(current)) session.conflict = true
                            else {
                                val send = commit
                                if (send == null) legacy(value)
                                else session.begin(value, identity)?.let { ticket ->
                                    send(ticket.source, ticket.value,
                                        { reason -> session.fail(ticket, reason) },
                                        { if (owns()) session.accept(ticket) else session.fail(ticket, "Ouverture terminée.") })
                                }
                            }
                        }
                    }
                    content(session.displayed, leave, submit)
                }
                if (session.failure != null && !session.conflict) AlertDialog(
                    onDismissRequest = gestures.bind { session.failure = null }, modifier = Modifier.testTag("journal-form-save-refused"),
                    title = { Text("L’enregistrement n’a pas abouti") },
                    text = { Text("${session.failure} Les saisies restent conservées.") },
                    confirmButton = { TextButton(gestures.bind { session.failure = null }) { Text("Continuer la saisie") } },
                )
                if (session.conflict) AlertDialog(
                    onDismissRequest = gestures.bind { session.keep(current) }, modifier = Modifier.testTag("journal-form-source-changed"),
                    title = { Text("$label a changé") },
                    text = { Text(if (current == null) "$label n’est plus disponible. Le brouillon ne peut pas le recréer ; tes saisies restent conservées."
                        else "Les données ont été actualisées depuis l’ouverture. Tes saisies restent conservées et ne remplaceront pas cette version sans la relire.") },
                    confirmButton = { TextButton(gestures.bind { current?.let { session.reload(it, displayLatest(it)) } ?: leave() }) { Text(if (current == null) "Fermer le formulaire" else "Recharger la version actuelle") } },
                    dismissButton = { TextButton(gestures.bind { session.keep(current) }) { Text("Garder mon brouillon") } },
                )
                if (session.pending != null || accepted != null) FormDialog("Traitement de la demande", {}, dismissEnabled = false) {
                    Text("$label · les valeurs confirmées sont en cours de traitement.", Modifier.testTag("journal-form-submitting"))
                    LinearProgressIndicator()
                    Text("Les saisies restent conservées jusqu’au reçu de cette demande.")
                }
            }
        }
    }
}
