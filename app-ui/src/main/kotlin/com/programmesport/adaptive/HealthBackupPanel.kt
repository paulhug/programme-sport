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
    "HEALTH_BACKUP_VERSION"->"Format de sauvegarde santé non reconnu. Une ancienne sauvegarde du journal s’ouvre depuis Gestion des données → Vérifier et restaurer une sauvegarde."
    "HEALTH_BACKUP_SPACE","HEALTH_BACKUP_SIZE","HEALTH_BACKUP_ROW_LIMIT","HEALTH_IMPORT_STORAGE_LIMIT","HEALTH_STORAGE_QUOTA_ERROR"->"Espace ou limite de ressources atteint. Aucun historique existant supprimé ; aucune sauvegarde tronquée n’est annoncée comme terminée."
    "HEALTH_CORRECTION_LIMIT","HEALTH_CORRECTION_ID_CONFLICT"->"Les décisions personnelles ne peuvent pas être réunies sans conflit ou dépassement de limite. Restauration annulée, données existantes conservées."
    "HEALTH_BACKUP_CLEANUP"->"Le nettoyage du fichier chiffré temporaire n’a pas abouti. Rouvre ce parcours pour réessayer ; aucune copie en clair n’est créée."
    else->"Opération non terminée. Vérifie le fichier, la phrase de récupération et l’espace disponible. Les données déjà présentes restent conservées."
}

@Composable internal fun HealthBackupReview(report:HealthRestoreReport,busy:Boolean,confirm:()->Unit,cancel:()->Unit) {
    SignatureSurface(SignatureTone.CALM) {
        Overline("VÉRIFICATION AVANT RESTAURATION")
        Text("Archive vérifiée",style=MaterialTheme.typography.headlineSmall)
        Text("Ajouts prévus : ${report.addedRevisions} révisions, ${report.addedHeads} identités absentes et ${report.addedCorrections} décisions.",style=MaterialTheme.typography.bodyLarge)
        Text("Rien n’est ajouté avant ta confirmation et l’authentification Android.",style=MaterialTheme.typography.bodyMedium)
    }
    SectionHeader("Ce que contient le fichier")
    Text("Créée le ${TrustedHealthDisplay.localTime(report.inventory.createdAt,ZoneId.systemDefault())}. ${report.inventory.revisions} révisions source, ${report.inventory.heads-report.inventory.deleted} identités actives, ${report.inventory.deleted} suppressions conservées et ${report.inventory.corrections} décisions personnelles.")
    SectionHeader("Tes données actuelles gardent la priorité")
    Text("${report.alreadyKnownRevisions} révisions déjà connues. ${report.retainedLocalHeads} différences : la version actuelle de cet appareil sera conservée ; les autres révisions restent consultables dans les sources.")
    Text("Les préférences personnelles déjà présentes gardent la priorité. Aucune autorisation Samsung/Health Connect, synchronisation automatique ou clé Android n’est réinstallée.")
    Button(enabled=!busy,onClick=confirm,modifier=Modifier.fillMaxWidth().testTag("health-backup-restore-confirm")) { Text("Ajouter à mes données, sans remplacer l’existant") }
    TextButton(enabled=!busy,onClick=cancel) { Text("Annuler la restauration") }
}

/** One user-initiated file operation at a time. Passwords, file URIs and decoded inventories are
 * never saved in instance state. ProtectedActionAuthentication gates export and committed merge. */
@Composable internal fun HealthBackupPanel(data:HealthDataStore,enabled:Boolean=true,onBusyChange:(Boolean)->Unit={},onRestored:suspend ()->Unit={}) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    var information by rememberSaveable { mutableStateOf(false) }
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
        status="Le sélecteur de fichier n'a pas pu être ouvert. Relance l'opération ; aucune sauvegarde n'a été écrite ni restaurée."
    }
    val authentication=rememberProtectedAction { message->awaitingAuthentication=false;externalChoice=false;discard();operationFailed=true;status=message }
    LaunchedEffect(Unit) {
        if(interruptedPreparation && password==null && staged==null && job==null && !externalChoice) {
            interruptedPreparation=false;status="La préparation précédente a été interrompue. Choisis à nouveau le fichier ou la phrase ; aucun secret n’a été restauré."
        }
    }
    DisposableEffect(Unit) { onDispose { job?.cancel();password?.fill('\u0000');password=null
        try { HealthBackupFiles.remove(staged) } catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t }
        finally { reportBusy(false) }
    } }
    LaunchedEffect(open,data) { if(open) {
        try { receipt=withContext(Dispatchers.IO) { HealthPortableStore.lastRestore(data) } }
        catch(c:CancellationException) { throw c }
        catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;operationFailed=true;status="Dernier reçu local indisponible ; les sources restent conservées." }
    } }
    fun export(uri:Uri) {
        val secret=password ?: return;password=null;externalChoice=false
        job=scope.launch {
            try {
                operationFailed=false;status="Création de l’archive chiffrée…"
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
                status="Sauvegarde santé terminée : ${inventory.revisions} révisions et ${inventory.corrections} décisions personnelles. Conserve aussi la sauvegarde du journal sportif."
            } catch(c:CancellationException) { operationFailed=true;status="Export interrompu. Le fichier choisi peut être incomplet ; relance l’export avant de t’y fier.";throw c }
            catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;operationFailed=true;status=healthBackupFailure(t) }
            finally { secret.fill('\u0000');interruptedPreparation=false;job=null }
        }
    }
    val createFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri->
        externalChoice=false
        if(uri==null)discard()
        else if(password==null) { discard();operationFailed=true;status="La phrase n’est plus en mémoire après la réouverture. Relance l’export ; le fichier choisi n’a pas été écrit." }
        else {
            val expectedSecret=password
            awaitingAuthentication=true
            authentication.request("Exporter l'archive santé chiffrée") {
                awaitingAuthentication=false
                if(password!==expectedSecret) {
                    operationFailed=true;status="Cette préparation n'est plus disponible. Relance l'export avec ta phrase de récupération."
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
                    discard();operationFailed=false;interruptedPreparation=true;status="Copie privée du fichier chiffré…"
                    staged=withContext(Dispatchers.IO) { val active=currentCoroutineContext();HealthBackupFiles.importCiphertext(context,uri) { active.ensureActive() }.also(copied::set) }
                    passwordDialog=false;status=null
                } catch(c:CancellationException) { HealthBackupFiles.remove(copied.get());status="Préparation annulée ; données existantes conservées.";throw c }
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
                operationFailed=false;status="Vérification complète et simulation des ajouts…"
                review=withContext(Dispatchers.IO) { val active=currentCoroutineContext()
                    file.inputStream().use { HealthPortableStore.restore(data,it,workingSecret,false) { active.ensureActive() } }
                }
                status="Vérification terminée. Aucune modification validée avant ta confirmation."
            } catch(c:CancellationException) { discard();status="Vérification annulée ; données existantes conservées.";throw c }
            catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;discard();operationFailed=true;status=healthBackupFailure(t) }
            finally { workingSecret.fill('\u0000');job=null }
        }
    }
    fun restore() {
        val file=staged ?: return;val secret=password ?: return;password=null
        val committed=AtomicReference<HealthRestoreReport?>(null)
        job=scope.launch {
            try {
                operationFailed=false;status="Ajout vérifié des données et décisions…"
                val report=withContext(Dispatchers.IO) { val active=currentCoroutineContext()
                    file.inputStream().use { HealthPortableStore.restore(data,it,secret,true) { active.ensureActive() } }.also(committed::set)
                }
                review=null;receipt=HealthRestoreReceipt(java.time.Instant.now().toString(),report)
                status="Restauration enregistrée : ${report.addedRevisions} révisions ajoutées, ${report.addedCorrections} décisions ajoutées ; données existantes conservées."
                try { onRestored() }
                catch(c:CancellationException) { throw c }
                catch(t:Throwable) { if(com.programmesport.ScreenFailures.fatal(t))throw t;operationFailed=true;status="Restauration enregistrée. Rouvre la vue pour actualiser son affichage ; aucun nouvel import nécessaire." }
            } catch(c:CancellationException) {
                status=if(committed.get()!=null)"Restauration enregistrée ; le reçu local reste consultable en rouvrant ce parcours."
                    else "Restauration annulée avant validation ; données existantes conservées."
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
        Text(if(open)"Fermer ce parcours ↑" else "Créer un fichier chiffré ou vérifier une archive →",style=MaterialTheme.typography.bodyMedium)
    }
    if(open) {
        SectionHeader("Sources santé et corrections")
        Text("Cette archive couvre les révisions Samsung/Health Connect confirmées, les suppressions source, les relations et tes corrections. L’historique sportif, les programmes, objectifs et parcours personnels se sauvegardent séparément avec le journal dans Gestion des données.")
        Text("La perte de ta phrase rend le fichier inutilisable. Choisis une phrase que tu pourras retrouver ; elle n’est jamais enregistrée par l’application.",style=MaterialTheme.typography.bodyMedium)
        Text("Destination choisie par toi, fichier chiffré. Aucune sauvegarde cloud automatique. Une restauration ajoute les sources absentes et garde les versions déjà présentes. Quitter ce parcours annule la préparation ; le mot de passe n’est pas enregistré.",style=MaterialTheme.typography.bodySmall)
        status?.let { HealthSourceState("État de l’opération",it,failure=operationFailed,modifier=Modifier.testTag("health-backup-status")) }
        if(busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            if(awaitingAuthentication)Text("Confirmation Android en attente. Les autres actions seront disponibles après confirmation ou annulation.")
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
                    operationFailed=true;status="Cet aperçu n'est plus disponible. Vérifie à nouveau l'archive avant de confirmer sa restauration."
                    return@confirm
                }
                awaitingAuthentication=true
                authentication.request("Ajouter les données santé de la sauvegarde") {
                    awaitingAuthentication=false
                    if(staged!==displayedFile || password!==displayedSecret || review!==displayedReview) {
                        operationFailed=true;status="Cet aperçu n'est plus disponible. Vérifie à nouveau l'archive avant de confirmer sa restauration."
                    } else restore()
                }
            },
            cancel={authentication.cancel();discard();operationFailed=false;status="Restauration annulée ; données existantes conservées."}) }
        receipt?.let { r->
            Text("Dernière restauration validée · ${TrustedHealthDisplay.localTime(r.restoredAt,ZoneId.systemDefault())}",style=MaterialTheme.typography.titleSmall)
            Text("${r.report.addedRevisions} révisions et ${r.report.addedCorrections} décisions ajoutées ; ${r.report.retainedLocalHeads} versions locales conservées malgré une différence.",style=MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick={information=!information}) { Text(if(information)"Masquer le périmètre de la sauvegarde" else "Périmètre et détails de la sauvegarde") }
        if(information)Text("Exclus : imports en attente, bilans techniques d’import, permissions, jetons de suivi, synchronisation automatique et audits reconstructibles. Les modèles et fonds cartographiques ne font pas partie de cette archive. Elle décrit les données conservées, sans garantir que toutes les familles et périodes ont été lues.",style=MaterialTheme.typography.bodySmall)
    }
    passwordDialog?.let { create->ScopedBackupPasswordDialog(create,busy,
        dismiss={discard()},submit={ chars->
            passwordDialog=null
            if(create) {
                password?.fill('\u0000');password=chars;externalChoice=true
                try { createFile.launch("Programme-Sport-Sante-${LocalDate.now()}.pshealth") }
                catch(_:RuntimeException) { fileChoiceFailed() }
            } else verify(chars)
        },restoreExplanation="Saisis la phrase de cette archive santé. Toutes les parties et les ajouts seront vérifiés avant confirmation. Les données existantes seront conservées.") }
}
