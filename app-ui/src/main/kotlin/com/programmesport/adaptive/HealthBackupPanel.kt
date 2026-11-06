package com.programmesport.adaptive

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*

internal fun healthBackupFailure(t:Throwable):String=when(t.message) {
    "HEALTH_BACKUP_VERSION"->"Sauvegarde Santé non reconnue. Vérifie le fichier."
    "HEALTH_BACKUP_SPACE","HEALTH_BACKUP_SIZE","HEALTH_BACKUP_ROW_LIMIT","HEALTH_IMPORT_STORAGE_LIMIT","HEALTH_STORAGE_QUOTA_ERROR"->"La sauvegarde n’a pas pu aboutir. Vérifie l’espace disponible."
    "HEALTH_CORRECTION_LIMIT","HEALTH_CORRECTION_ID_CONFLICT"->"Ces corrections ne peuvent pas être réunies. La restauration est annulée."
    "HEALTH_BACKUP_CLEANUP"->"La sauvegarde n’a pas pu se terminer. Rouvre cet écran."
    else->"Vérifie le fichier, ta phrase de récupération et l’espace disponible."
}

@Composable internal fun HealthBackupReview(report:HealthRestoreReport,busy:Boolean,confirm:()->Unit,cancel:()->Unit) {
    SignatureSurface(SignatureTone.CALM) {
        Overline("AVANT DE RESTAURER")
        Text("Sauvegarde vérifiée",style=MaterialTheme.typography.headlineSmall)
        Text("Ajouts : ${report.addedRevisions} versions, ${report.addedHeads} nouveaux éléments, ${report.addedCorrections} corrections.",style=MaterialTheme.typography.bodyLarge)
        Text("Confirme les ajouts pour restaurer ta sauvegarde.",style=MaterialTheme.typography.bodyMedium)
    }
    SectionHeader("Contenu de la sauvegarde")
    Text("${report.inventory.revisions} versions · ${report.inventory.heads-report.inventory.deleted} éléments disponibles · ${report.inventory.deleted} suppressions · ${report.inventory.corrections} corrections")
    SectionHeader("Déjà sur ton téléphone")
    Text("${report.alreadyKnownRevisions} versions déjà présentes · ${report.retainedLocalHeads} versions locales gardées")
    Button(enabled=!busy,onClick=confirm,modifier=Modifier.fillMaxWidth().testTag("health-backup-restore-confirm")) { Text("Ajouter sans remplacer mes données") }
    TextButton(enabled=!busy,onClick=cancel) { Text("Annuler la restauration") }
}

/** One user-initiated file operation at a time. Passwords, file URIs and decoded inventories are
 * never saved in instance state. ProtectedActionAuthentication gates export and committed merge. */
@Composable internal fun HealthBackupPanel(data:HealthDataStore,enabled:Boolean=true,onBusyChange:(Boolean)->Unit={},onRestored:suspend ()->Unit={}) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    val information = rememberSaveable { mutableStateOf(false) }
    var passwordDialog by remember { mutableStateOf<Boolean?>(null) }
    var password by remember { mutableStateOf<CharArray?>(null) }
    var staged by remember { mutableStateOf<File?>(null) }
    var review by remember { mutableStateOf<HealthRestoreReport?>(null) }
    var receipt by remember { mutableStateOf<HealthRestoreReceipt?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var operationFailed by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var externalChoice by remember { mutableStateOf(false) }
    var awaitingAuthentication by remember { mutableStateOf(false) }
    var interruptedPreparation by rememberSaveable { mutableStateOf(false) }
    val busy=job!=null || externalChoice || awaitingAuthentication
    val reportBusy by rememberUpdatedState(onBusyChange)
    LaunchedEffect(busy) { reportBusy(busy) }
    fun discard() {
        interruptedPreparation=false
        password?.fill('\u0000');password=null;review=null;passwordDialog=null
        try { HealthBackupFiles.remove(staged) }
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;operationFailed=true;status=healthBackupFailure(t) }
        staged=null
    }
    fun fileChoiceFailed() {
        externalChoice=false
        discard()
        operationFailed=true
        status="Le fichier n’a pas pu être choisi. Réessaie."
    }
    val authentication=rememberProtectedAction { message->awaitingAuthentication=false;externalChoice=false;discard();operationFailed=true;status=message }
    LaunchedEffect(Unit) {
        if(interruptedPreparation && password==null && staged==null && job==null && !externalChoice) {
            interruptedPreparation=false;status="Choisis à nouveau le fichier ou sa phrase de récupération."
        }
    }
    DisposableEffect(Unit) { onDispose { job?.cancel();password?.fill('\u0000');password=null
        try { HealthBackupFiles.remove(staged) } catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t }
        finally { reportBusy(false) }
    } }
    LaunchedEffect(open,data) { if(open) {
        try { receipt=withContext(Dispatchers.IO) { HealthPortableStore.lastRestore(data) } }
        catch(c:CancellationException) { throw c }
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;operationFailed=true;status="Le dernier bilan de restauration est indisponible." }
    } }
    fun export(uri:Uri) {
        val secret=password ?: return;password=null;externalChoice=false
        job=scope.launch {
            try {
                operationFailed=false;status="Création de la sauvegarde…"
                val inventory=withContext(Dispatchers.IO) {
                    val active=currentCoroutineContext();val spool=HealthBackupFiles.create(context)
                    try {
                        require(uri.scheme=="content")
                        val exported=requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { out->
                            HealthPortableStore.export(data,out,spool,secret) { active.ensureActive() }
                        }
                        // A successful write call alone does not establish that the provider kept
                        // a complete usable file. Authenticate and validate the actual saved bytes.
                        val checked=requireNotNull(context.contentResolver.openInputStream(uri)).use { input->
                            HealthPortableStore.restore(data,input,secret,false) { active.ensureActive() }
                        }
                        check(checked.inventory==exported) { "HEALTH_BACKUP_INTEGRITY" }
                        exported
                    } finally { HealthBackupFiles.remove(spool) }
                }
                status="Sauvegarde terminée : ${inventory.revisions} versions et ${inventory.corrections} corrections."
            } catch(c:CancellationException) { operationFailed=true;status="Sauvegarde interrompue. Recommence avant d’utiliser le fichier.";throw c }
            catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;operationFailed=true;status=healthBackupFailure(t) }
            finally { secret.fill('\u0000');interruptedPreparation=false;job=null }
        }
    }
    val createFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri->
        externalChoice=false
        if(uri==null)discard()
        else if(password==null) { discard();operationFailed=true;status="Saisis à nouveau ta phrase pour créer la sauvegarde." }
        else {
            val expectedSecret=password
            awaitingAuthentication=true
            authentication.request("Exporter la sauvegarde Santé") {
                awaitingAuthentication=false
                if(password!==expectedSecret) {
                    operationFailed=true;status="Saisis à nouveau ta phrase pour créer la sauvegarde."
                } else export(uri)
            }
        }
    }
    val openFile=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri->
        externalChoice=false
        if(uri!=null) {
            val copied=AtomicReference<File?>(null)
            job=scope.launch {
                try {
                    discard();operationFailed=false;interruptedPreparation=true;status="Ouverture de la sauvegarde…"
                    staged=withContext(Dispatchers.IO) { val active=currentCoroutineContext();HealthBackupFiles.importCiphertext(context,uri) { active.ensureActive() }.also(copied::set) }
                    passwordDialog=false;status=null
                } catch(c:CancellationException) { HealthBackupFiles.remove(copied.get());status="Ouverture annulée.";throw c }
                catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;discard();operationFailed=true;status=healthBackupFailure(t) }
                finally { job=null }
            }
        }
    }
    fun verify(secret:CharArray) {
        val file=staged ?: run { secret.fill('\u0000');return }
        password?.fill('\u0000');password=secret
        val workingSecret=secret.copyOf()
        job=scope.launch {
            try {
                operationFailed=false;status="Vérification…"
                review=withContext(Dispatchers.IO) { val active=currentCoroutineContext()
                    file.inputStream().use { HealthPortableStore.restore(data,it,workingSecret,false) { active.ensureActive() } }
                }
                status="Sauvegarde prête à restaurer."
            } catch(c:CancellationException) { discard();status="Vérification annulée.";throw c }
            catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;discard();operationFailed=true;status=healthBackupFailure(t) }
            finally { workingSecret.fill('\u0000');job=null }
        }
    }
    fun restore() {
        val file=staged ?: return;val secret=password ?: return;password=null
        val committed=AtomicReference<HealthRestoreReport?>(null)
        job=scope.launch {
            try {
                operationFailed=false;status="Restauration…"
                val report=withContext(Dispatchers.IO) { val active=currentCoroutineContext()
                    file.inputStream().use { HealthPortableStore.restore(data,it,secret,true) { active.ensureActive() } }.also(committed::set)
                }
                review=null;receipt=HealthRestoreReceipt(java.time.Instant.now().toString(),report)
                status="Restauration terminée : ${report.addedRevisions} versions et ${report.addedCorrections} corrections ajoutées."
                try { onRestored() }
                catch(c:CancellationException) { throw c }
                catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;operationFailed=true;status="Restauration terminée. Rouvre cet écran pour voir tes données." }
            } catch(c:CancellationException) {
                status=if(committed.get()!=null)"Restauration terminée. Tu peux retrouver son bilan ici."
                    else "Restauration annulée."
                throw c
            } catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;operationFailed=true;status=healthBackupFailure(t) }
            finally { secret.fill('\u0000');discard();job=null }
        }
    }
    SignatureSurface(SignatureTone.CALM,Modifier.testTag("health-backup-open").clickable(enabled=enabled && !busy,role=Role.Button) {
        if(open) { authentication.cancel();discard() };open=!open
    }) {
        Overline("SAUVEGARDE SANTÉ")
        Text("Sauvegarder ou restaurer mes données santé",style=MaterialTheme.typography.titleLarge)
        Text(if(open)"Fermer ce parcours ↑" else "Créer ou ouvrir une sauvegarde →",style=MaterialTheme.typography.bodyMedium)
    }
    if(open) {
        SectionHeader("Sources santé et corrections")
        Text("Le journal sportif se sauvegarde séparément, dans Gestion des données.")
        Text("Garde ta phrase de récupération séparément.",style=MaterialTheme.typography.bodyMedium)
        status?.let { HealthSourceState("Sauvegarde Santé",it,failure=operationFailed,modifier=Modifier.testTag("health-backup-status")) }
        if(busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            if(awaitingAuthentication)Text("Confirme sur Android pour continuer.")
            if(job!=null)TextButton(onClick={job?.cancel()}) { Text("Annuler l'opération en cours") }
        }
        if(review==null) {
            SectionHeader("Créer un fichier de récupération")
            Button(enabled=enabled && !busy,onClick={discard();operationFailed=false;interruptedPreparation=true;passwordDialog=true},modifier=Modifier.fillMaxWidth()) { Text("Créer une sauvegarde santé chiffrée") }
            SectionHeader("Retrouver une archive existante")
            OutlinedButton(enabled=enabled && !busy,onClick={
                discard();operationFailed=false;externalChoice=true
                try { openFile.launch(arrayOf("application/octet-stream","*/*")) }
                catch(_:RuntimeException) { fileChoiceFailed() }
            },modifier=Modifier.fillMaxWidth()) { Text("Choisir une sauvegarde santé à vérifier") }
        }
        review?.let { displayedReview->
            val displayedFile=staged
            val displayedSecret=password
            HealthBackupReview(displayedReview,busy || !enabled,
            confirm=confirm@ {
                if(displayedFile==null || displayedSecret==null || staged!==displayedFile ||
                    password!==displayedSecret || review!==displayedReview) {
                    operationFailed=true;status="Vérifie à nouveau la sauvegarde avant de restaurer."
                    return@confirm
                }
                awaitingAuthentication=true
                authentication.request("Ajouter les données santé de la sauvegarde") {
                    awaitingAuthentication=false
                    if(staged!==displayedFile || password!==displayedSecret || review!==displayedReview) {
                        operationFailed=true;status="Vérifie à nouveau la sauvegarde avant de restaurer."
                    } else restore()
                }
            },
            cancel={authentication.cancel();discard();operationFailed=false;status="Restauration annulée."}) }
        receipt?.let { r->
            Text("Dernière restauration validée · ${TrustedHealthDisplay.localTime(r.restoredAt,ZoneId.systemDefault())}",style=MaterialTheme.typography.titleSmall)
            Text("${r.report.addedRevisions} versions ajoutées · ${r.report.addedCorrections} corrections · ${r.report.retainedLocalHeads} versions locales gardées",style=MaterialTheme.typography.bodySmall)
        }
        Disclosure("Comment c’est calculé", "health-backup-calculation", openState=information) {
            Text("La sauvegarde inclut les données Samsung Health et Health Connect confirmées, leurs versions, les suppressions et tes corrections.")
            Text("Le journal sportif, les programmes, objectifs et parcours ont leur propre sauvegarde dans Gestion des données.")
            Text("Une restauration ajoute les éléments absents et garde tes données et préférences actuelles. Les autres versions restent consultables dans les sources.")
            Text("Tes autorisations, la synchronisation automatique et les clés Android ne sont pas réinstallées. Les imports en attente, bilans d’import, suivis et bilans recalculables sont exclus, ainsi que les modèles et fonds cartographiques.")
            Text("Tu choisis le fichier, qui est chiffré. Il n’y a pas de sauvegarde en ligne automatique. La phrase n’est jamais enregistrée : si tu la perds, le fichier ne peut plus être ouvert. Quitter cet écran annule la préparation.")
            Text("Une sauvegarde conserve ce qui est sur ton appareil, sans certifier que chaque catégorie et période a été importée.")
            review?.let { report -> Text("Sauvegarde créée le ${TrustedHealthDisplay.localTime(report.inventory.createdAt,ZoneId.systemDefault())}.") }
        }
    }
    passwordDialog?.let { create->ScopedBackupPasswordDialog(create,busy,
        dismiss={discard()},submit={ chars->
            passwordDialog=null
            if(create) {
                password?.fill('\u0000');password=chars;externalChoice=true
                try { createFile.launch("Programme-Sport-Sante-${LocalDate.now()}.pshealth") }
                catch(_:RuntimeException) { fileChoiceFailed() }
            } else verify(chars)
        },restoreExplanation="Saisis la phrase de ta sauvegarde, puis vérifie les ajouts.") }
}
