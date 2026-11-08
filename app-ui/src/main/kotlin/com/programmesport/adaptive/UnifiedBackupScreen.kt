package com.programmesport.adaptive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.programmesport.ScreenFailures
import kotlinx.coroutines.*
import java.time.LocalDate

/** One picker accepts old journal, old Santé and combined backups. No password, URI or
 * decoded backup enters saved state. Only explicit authenticated confirmation writes data. */
@Composable internal fun UnifiedBackupScreen(vm: AppModel, back: () -> Unit) {
    val context = LocalContext.current
    val service = remember(context, vm) { UnifiedBackupService(context, vm) }
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<UnifiedBackupSource?>(null) }
    var review by remember { mutableStateOf<UnifiedBackupReview?>(null) }
    var password by remember { mutableStateOf<CharArray?>(null) }
    var passwordDialog by remember { mutableStateOf<Boolean?>(null) }
    var exportScope by remember { mutableStateOf(UnifiedBackupScope.BOTH) }
    var job by remember { mutableStateOf<Job?>(null) }
    var choosingFile by remember { mutableStateOf(false) }
    var authenticating by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var options by rememberSaveable { mutableStateOf(false) }
    val busy = job != null || choosingFile || authenticating

    fun discard() {
        password?.fill('\u0000'); password = null
        val previousReview = review; review = null
        val previousSource = source; source = null
        passwordDialog = null
        try { previousReview?.close() }
        finally { previousSource?.close() }
    }
    fun fail(t: Throwable) {
        if (ScreenFailures.fatal(t)) throw t
        failed = true
        status = unifiedBackupFailure(t)
    }
    fun runOperation(keepReviewOnFailure: Boolean = false, block: suspend () -> Unit) {
        status = null; failed = false
        job = scope.launch {
            try { block() }
            catch (c: CancellationException) { throw c }
            catch (t: Throwable) { if (!keepReviewOnFailure) discard(); fail(t) }
            finally { job = null }
        }
    }
    val authentication = rememberProtectedAction { message ->
        authenticating = false; choosingFile = false
        val previous = status.takeIf { failed && review != null }
        if (review == null) discard()
        failed = true; status = previous?.let { "$it\n$message" } ?: message
    }
    val activity = context.healthActivity()
    DisposableEffect(activity) {
        val release = HealthWindowPrivacy.acquire(activity?.window)
        onDispose { release() }
    }
    DisposableEffect(service) {
        onDispose {
            authentication.cancel()
            password?.fill('\u0000'); password = null
            val closingReview = review; review = null
            val closingSource = source; source = null
            val pending = job
            pending?.cancel()
            // A cancelled IO operation may still hold these ciphertext files. Close only
            // after its finally blocks and borrowed password have been released.
            val close = {
                try { closingReview?.close() }
                finally { closingSource?.close() }
            }
            if (pending == null) close() else pending.invokeOnCompletion { close() }
        }
    }
    fun preview(chars: CharArray?) {
        password?.fill('\u0000'); password = chars
        val selected = source ?: return
        runOperation {
            val operationPassword = chars?.copyOf()
            try { review = service.preview(selected, operationPassword) }
            finally { operationPassword?.fill('\u0000') }
        }
    }
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        choosingFile = false
        if (uri == null) { discard(); status = "Sauvegarde annulée." }
        else {
            val chars = password
            if (chars == null) { discard(); status = "Recommence la sauvegarde pour saisir ton mot de passe." }
            else runOperation {
                val operationPassword = chars.copyOf()
                try { service.export(uri, operationPassword, exportScope) }
                finally { operationPassword.fill('\u0000') }
                discard()
                status = "Sauvegarde créée et vérifiée."
            }
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        choosingFile = false
        if (uri == null) { discard(); status = "Restauration annulée." }
        else runOperation {
            val captured = service.capture(uri)
            source = captured
            if (captured.needsPassword) passwordDialog = false
            else review = service.preview(captured, null)
        }
    }
    fun beginExport(selected: UnifiedBackupScope) {
        if (busy) return
        discard(); status = null; failed = false
        exportScope = selected; passwordDialog = true
    }
    fun cancelReview() {
        val previous = status.takeIf { failed }
        authentication.cancel(); authenticating = false
        discard()
        failed = previous != null
        status = previous?.let { "$it\nPréparation fermée." } ?: "Restauration annulée."
    }

    Page("Sauvegarde et restauration", "Ton journal et tes données Santé, dans un seul fichier.") {
        Secondary("Retour", back)
        SignatureSurface(SignatureTone.CALM) {
            Text("Journal et Santé réunis", style = MaterialTheme.typography.headlineSmall)
            Text("Une sauvegarde chiffrée, un seul mot de passe. Garde le fichier et son mot de passe pour retrouver tes données.")
        }
        Button(onClick = { beginExport(UnifiedBackupScope.BOTH) }, enabled = !busy && review == null,
            modifier = Modifier.fillMaxWidth().testTag("unified-backup-create")) {
            Text("Créer une sauvegarde")
        }
        Button(onClick = {
            discard(); status = null; failed = false; choosingFile = true
            try { openFile.launch(arrayOf("*/*")) }
            catch (t: RuntimeException) { choosingFile = false; fail(t) }
        }, enabled = !busy && review == null, modifier = Modifier.fillMaxWidth().testTag("unified-backup-restore")) {
            Text("Restaurer une sauvegarde")
        }
        Text("Choisis ton fichier : les anciennes sauvegardes du journal et de Santé sont aussi reconnues. Son contenu sera vérifié avant ta confirmation.")
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        status?.let { Text(it, color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("unified-backup-status")) }
        review?.let { checked ->
            SectionHeader("Avant de restaurer")
            Text(when (checked.scope) {
                UnifiedBackupScope.BOTH -> "Cette sauvegarde contient le journal et les données Santé."
                UnifiedBackupScope.JOURNAL -> "Cette sauvegarde contient le journal sportif."
                UnifiedBackupScope.HEALTH -> "Cette sauvegarde contient les données Santé."
            })
            checked.journalEntries?.let { Text("Journal : $it événement(s).") }
            checked.health?.let { Text("Santé : ${it.inventory.revisions} versions, ${it.inventory.corrections} corrections.") }
            if (checked.scope != UnifiedBackupScope.HEALTH)
                Text("Le journal reprend l’état du fichier ; son état actuel est gardé dans un point de retour.")
            if (checked.scope != UnifiedBackupScope.JOURNAL)
                Text("Les données Santé locales restent prioritaires.")
            Text("Les autorisations et la synchronisation automatique ne sont pas réactivées.")
            Button(enabled = !busy, onClick = {
                authenticating = true
                authentication.request("Restaurer la sauvegarde vérifiée") {
                    authenticating = false
                    runOperation(keepReviewOnFailure = true) {
                        val operationPassword = password?.copyOf()
                        try { service.confirm(checked, operationPassword) }
                        finally { operationPassword?.fill('\u0000') }
                        discard()
                        status = "Restauration terminée."
                    }
                }
            }, modifier = Modifier.fillMaxWidth().testTag("unified-backup-confirm")) { Text("Confirmer la restauration") }
            TextButton(enabled = !busy, onClick = ::cancelReview) { Text("Annuler la restauration") }
        }
        TextButton(onClick = { options = !options }, modifier = Modifier.testTag("unified-backup-more")) {
            Text(if (options) "Moins d’options" else "Plus d’options")
        }
        if (options) {
            Text("Créer une sauvegarde séparée")
            OutlinedButton(onClick = { beginExport(UnifiedBackupScope.JOURNAL) }, enabled = !busy && review == null,
                modifier = Modifier.fillMaxWidth()) { Text("Journal uniquement") }
            OutlinedButton(onClick = { beginExport(UnifiedBackupScope.HEALTH) }, enabled = !busy && review == null,
                modifier = Modifier.fillMaxWidth()) { Text("Santé uniquement") }
        }
        Text("Les points des traces Outdoor, les modèles et les fonds de carte ne sont pas inclus. Sauvegarde chaque trace depuis Outdoor. Rien n’est envoyé automatiquement en ligne.",
            style = MaterialTheme.typography.bodySmall)
    }
    passwordDialog?.let { create ->
        ScopedBackupPasswordDialog(create, busy,
            dismiss = { discard() },
            submit = { chars ->
                passwordDialog = null
                if (create) {
                    password?.fill('\u0000'); password = chars
                    authenticating = true
                    authentication.request("Créer une sauvegarde chiffrée") {
                        authenticating = false; choosingFile = true
                        val filename = when (exportScope) {
                            UnifiedBackupScope.BOTH -> "Programme-Sport-${LocalDate.now()}.psbackup"
                            UnifiedBackupScope.JOURNAL -> "Programme-Sport-Journal-${LocalDate.now()}.psbackup"
                            UnifiedBackupScope.HEALTH -> "Programme-Sport-Sante-${LocalDate.now()}.pshealth"
                        }
                        try { createFile.launch(filename) }
                        catch (t: RuntimeException) { choosingFile = false; discard(); fail(t) }
                    }
                } else preview(chars)
            }, restoreExplanation = "Saisis le mot de passe de cette sauvegarde. Son contenu sera vérifié avant ta confirmation.")
    }
}
