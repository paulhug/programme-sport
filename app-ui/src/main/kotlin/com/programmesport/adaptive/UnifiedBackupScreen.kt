package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.ScreenFailures
import kotlinx.coroutines.*

/** Secrets belong only to this visible composition. The Activity/VM handoff owns ciphertext,
 * exact operation nonces and routing metadata across SAF, app lock and native credentials. */
@Composable internal fun UnifiedBackupScreen(vm:AppModel,back:()->Unit) {
    val context=LocalContext.current
    val activity=context.healthActivity() as? MainActivity
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val service=remember(context,vm) {UnifiedBackupService(context,vm)}
    val handoff=vm.unifiedBackupHandoff
    val current by handoff.state.collectAsState()
    val scope=rememberCoroutineScope()
    var review by remember {mutableStateOf<UnifiedBackupReview?>(null)}
    var plainSource by remember {mutableStateOf<UnifiedBackupSource?>(null)}
    var password by remember {mutableStateOf<CharArray?>(null)}
    var passwordDialog by remember {mutableStateOf<Boolean?>(null)}
    var exportScope by remember {mutableStateOf(UnifiedBackupScope.BOTH)}
    var job by remember {mutableStateOf<Job?>(null)}
    var status by remember {mutableStateOf<String?>(null)}
    var failed by remember {mutableStateOf(false)}
    var options by rememberSaveable {mutableStateOf(false)}
    val choosing=current?.step in listOf(UnifiedBackupHandoff.Step.EXPORT_CHOOSING,UnifiedBackupHandoff.Step.RESTORE_CHOOSING)
    val busy=job!=null || current?.authenticating==true || choosing || current?.step==UnifiedBackupHandoff.Step.WORKING

    fun erasePassword() {password?.fill('\u0000');password=null;passwordDialog=null}
    fun closeReview() {val old=review;review=null;old?.close()}
    fun scrub() {
        erasePassword()
        val old=review;review=null
        val oldPlain=plainSource;plainSource=null
        val pending=job
        pending?.cancel()
        // The service owns its separate checked review. Closing this UI review and a legacy
        // plaintext source stops its next checkpoint and unlinks raw staging immediately.
        try {old?.close()} finally {oldPlain?.close()}
    }
    fun fail(t:Throwable) {
        if(ScreenFailures.fatal(t))throw t
        failed=true;status=unifiedBackupFailure(t)
    }
    fun runOperation(operation:String?=current?.operation,block:suspend ()->Unit) {
        status=null;failed=false
        job=scope.launch {
            try {block()}
            catch(c:CancellationException) {
                if(operation!=null && handoff.state.value?.step==UnifiedBackupHandoff.Step.WORKING)handoff.retry(operation)
                throw c
            }
            catch(t:Throwable) {
                if(operation!=null)handoff.retry(operation)
                erasePassword();fail(t)
            }
            finally {job=null}
        }
    }
    fun leave() {
        val operation=current?.operation
        val pending=job
        activity?.invalidateUnifiedBackupAuthentication()
        scrub()
        if(operation!=null) {
            if(pending==null)handoff.clearIf(operation)
            else pending.invokeOnCompletion {handoff.clearIf(operation)}
        }
        back()
    }
    BackHandler(onBack=::leave)
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver {_,event ->
            if(event==Lifecycle.Event.ON_STOP) {handoff.stopped();scrub()}
        }
        lifecycle.addObserver(observer)
        val release=HealthWindowPrivacy.acquire(activity?.window)
        onDispose {lifecycle.removeObserver(observer);scrub();release()}
    }
    suspend fun readPreview(selected:UnifiedBackupSource,chars:CharArray?,operation:String) {
        val copy=chars?.copyOf()
        try {review=service.preview(selected,copy);handoff.reviewed(operation)}
        finally {copy?.fill('\u0000')}
    }
    fun preview(chars:CharArray?) {
        val selected=(handoff.state.value?.source ?: plainSource) ?: run {chars?.fill('\u0000');return}
        val operation=handoff.state.value?.operation ?: run {chars?.fill('\u0000');return}
        erasePassword();password=chars;closeReview()
        runOperation(operation) {readPreview(selected,chars,operation)}
    }
    LaunchedEffect(current?.operation,current?.step,current?.proof?.ticket?.generation,lifecycleState,job==null,failed) {
        val selected=current ?: return@LaunchedEffect
        if(!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || job!=null || failed || selected.authenticating)return@LaunchedEffect
        when(selected.step) {
            UnifiedBackupHandoff.Step.RESTORE_PICKED -> runOperation(selected.operation) {
                val source=service.capture(requireNotNull(selected.uri))
                if(!handoff.captured(selected.operation,source))source.close()
                else if(source.needsPassword)passwordDialog=false else {plainSource=source;readPreview(source,null,selected.operation)}
            }
            UnifiedBackupHandoff.Step.RESTORE_SOURCE, UnifiedBackupHandoff.Step.RESTORE_REVIEWED -> {
                if(selected.source==null && !selected.needsPassword && plainSource==null)runOperation(selected.operation) {
                    val restored=service.capture(requireNotNull(selected.uri))
                    if(!handoff.recaptured(selected.operation,restored)) {
                        restored.close();error("UNIFIED_BACKUP_CHANGED")
                    }
                    plainSource=restored;readPreview(restored,null,selected.operation)
                }
                else if(selected.step==UnifiedBackupHandoff.Step.RESTORE_SOURCE && review==null && !selected.authenticating) {
                    if(selected.needsPassword)passwordDialog=false else preview(null)
                }
            }
            UnifiedBackupHandoff.Step.EXPORT_TARGET -> {
                if(BuildConfig.DEBUG)android.util.Log.i("Backup","target proof=${selected.proof!=null} authAttempted=${selected.authAttempted} authenticating=${selected.authenticating}")
                if(selected.proof!=null) {
                    val permitted=handoff.consumeProof(activity?.backupAuthorizationGeneration() ?: -1)
                    if(permitted!=null)runOperation(permitted.operation) {
                        val target=requireNotNull(permitted.uri)
                        try {
                            if(BuildConfig.DEBUG)android.util.Log.i("Backup","writing")
                            try {service.exportPrepared(requireNotNull(permitted.prepared),target)} catch(t:Throwable) {
                                // Passe avant APK du S21+ : un fichier vide qu'on prendrait pour une sauvegarde est dangereux.
                                if(t !is CancellationException) {
                                    if(BuildConfig.DEBUG)android.util.Log.w("Backup","write failed: ${t::class.java.simpleName}",t)
                                    runCatching {android.provider.DocumentsContract.deleteDocument(context.contentResolver,target)}
                                }
                                throw t
                            }
                            val written=runCatching {context.contentResolver.openFileDescriptor(target,"r")?.use {it.statSize}}.getOrNull()
                            if(BuildConfig.DEBUG)android.util.Log.i("Backup","written bytes=$written")
                            if(written!=null && written<=0L) {
                                runCatching {android.provider.DocumentsContract.deleteDocument(context.contentResolver,target)}
                                error("UNIFIED_BACKUP_EMPTY_FILE")
                            }
                            handoff.completed(permitted.operation)
                            context.getSharedPreferences("export-reminder",0).edit().putLong("last-export",System.currentTimeMillis()).apply();status="Sauvegarde créée et vérifiée."
                        } finally {
                            if(handoff.state.value?.operation!=permitted.operation)permitted.prepared?.close()
                        }
                    }
                } else if(!selected.authAttempted) {
                    // Vérification finale du S21+ : la demande d'authentification échouait en silence et laissait un fichier de
                    // 0 octet. Tout refus supprime le document créé et dit pourquoi.
                    val asked=activity?.requestUnifiedBackupAuthentication()==true
                    if(BuildConfig.DEBUG)android.util.Log.i("Backup","authentication requested=$asked")
                    if(!asked) {
                        selected.uri?.let {uri -> runCatching {android.provider.DocumentsContract.deleteDocument(context.contentResolver,uri)}}
                        handoff.clearIf(selected.operation)
                        failed=true
                        status="La confirmation du téléphone n’a pas pu être demandée : aucun fichier n’a été gardé. Déverrouille l’application si besoin, puis recommence la sauvegarde."
                    }
                }
            }
            else -> Unit
        }
        if(selected.sourceDigest!=null && selected.proof!=null && review==null) {
            if(selected.needsPassword)passwordDialog=false
            else if(plainSource!=null)preview(null)
        }
    }
    fun beginExport(selected:UnifiedBackupScope) {
        if(busy || current!=null)return
        erasePassword();closeReview();status=null;failed=false
        exportScope=selected;passwordDialog=true
    }
    fun confirm() {
        val checked=review ?: return
        val operation=current?.operation ?: return
        failed=false;status=null
        val permitted=if(handoff.hasProof(activity?.backupAuthorizationGeneration() ?: -1))
            handoff.consumeProof(activity?.backupAuthorizationGeneration() ?: -1) else null
        if(permitted==null) {
            erasePassword()
            closeReview()
            handoff.reviewed(operation)
            activity?.requestUnifiedBackupAuthentication()
            return
        }
        val original=password
        runOperation(operation) {
            val chars=original?.copyOf()
            erasePassword()
            try {
                service.confirm(checked,chars,onCommitted={handoff.completed(operation)})
                closeReview();status="Restauration terminée."
            } finally {
                chars?.fill('\u0000')
                if(handoff.state.value?.operation!=operation)permitted.source?.close()
            }
        }
    }

    Page("Sauvegarde et restauration","Ton journal et tes données Santé, dans un seul fichier.") {
        Secondary("Retour",::leave)
        SignatureSurface(SignatureTone.CALM) {
            Text("Journal et Santé réunis",style=MaterialTheme.typography.headlineSmall)
            Text("Une sauvegarde chiffrée, un seul mot de passe. Garde le fichier et son mot de passe pour retrouver tes données.")
        }
        Button(onClick={beginExport(UnifiedBackupScope.BOTH)},enabled=!busy && current==null,
            modifier=Modifier.fillMaxWidth().testTag("unified-backup-create")) {Text("Créer une sauvegarde")}
        Button(onClick={erasePassword();closeReview();activity?.launchUnifiedBackupRestorePicker()},enabled=!busy && current==null,
            modifier=Modifier.fillMaxWidth().testTag("unified-backup-restore")) {Text("Restaurer une sauvegarde")}
        Text("Choisis ton fichier : les anciennes sauvegardes du journal et de Santé sont aussi reconnues. Son contenu sera vérifié avant ta confirmation.")
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        status?.let {Text(it,color=if(failed)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier=Modifier.testTag("unified-backup-status"))}
        if(failed && current?.step==UnifiedBackupHandoff.Step.RESTORE_PICKED && !busy)
            TextButton(onClick={failed=false;status=null}) {Text("Réessayer la vérification")}
        if(current?.step==UnifiedBackupHandoff.Step.EXPORT_TARGET && current?.authenticating!=true && current?.proof==null) {
            Button(enabled=!busy,onClick={failed=false;status=null;activity?.requestUnifiedBackupAuthentication()},modifier=Modifier.fillMaxWidth()) {Text("Confirmer l’export")}
        }
        if(current?.sourceDigest!=null && review==null && !busy) {
            Text(if(current?.needsPassword==true) "Le fichier est conservé chiffré. Saisis à nouveau son mot de passe pour reprendre la vérification."
                else "Le fichier est sélectionné. Vérifie son contenu pour reprendre.")
            TextButton(onClick={failed=false;status=null;if(current?.needsPassword==true)passwordDialog=false else preview(null)}) {Text("Vérifier le contenu")}
        }
        review?.let {checked ->
            SectionHeader("Avant de restaurer")
            Text(when(checked.scope) {
                UnifiedBackupScope.BOTH -> "Cette sauvegarde contient le journal et les données Santé."
                UnifiedBackupScope.JOURNAL -> "Cette sauvegarde contient le journal sportif."
                UnifiedBackupScope.HEALTH -> "Cette sauvegarde contient les données Santé."
            })
            checked.journalEntries?.let {Text("Journal : $it événement(s).")}
            checked.health?.let {Text("Santé : ${it.inventory.revisions} versions, ${it.inventory.corrections} corrections.")}
            if(checked.scope!=UnifiedBackupScope.HEALTH)
                Text(if(checked.journalAlreadyRestored)"Le journal a déjà été restauré. Cette reprise ne le remplace pas à nouveau."
                    else "Le journal reprend l’état du fichier ; son état actuel est gardé dans un point de retour.")
            if(checked.scope!=UnifiedBackupScope.JOURNAL)Text("Les données Santé locales restent prioritaires.")
            Text("Les autorisations et la synchronisation automatique ne sont pas réactivées.")
            Button(enabled=!busy,onClick=::confirm,modifier=Modifier.fillMaxWidth().testTag("unified-backup-confirm")) {Text("Confirmer la restauration")}
        }
        if(current!=null && !busy)TextButton(onClick={
            activity?.cancelUnifiedBackup();scrub()
            if(!failed)status="Préparation fermée."
        }) {Text("Annuler la préparation")}
        TextButton(onClick={options=!options},modifier=Modifier.testTag("unified-backup-more")) {Text(if(options)"Moins d’options" else "Plus d’options")}
        if(options) {
            Text("Créer une sauvegarde séparée")
            OutlinedButton(onClick={beginExport(UnifiedBackupScope.JOURNAL)},enabled=!busy && current==null,
                modifier=Modifier.fillMaxWidth()) {Text("Journal uniquement")}
            OutlinedButton(onClick={beginExport(UnifiedBackupScope.HEALTH)},enabled=!busy && current==null,
                modifier=Modifier.fillMaxWidth()) {Text("Santé uniquement")}
        }
        Text("Les points des traces Outdoor, les modèles et les fonds de carte ne sont pas inclus. Sauvegarde chaque trace depuis Outdoor. Rien n’est envoyé automatiquement en ligne.",style=MaterialTheme.typography.bodySmall)
    }
    passwordDialog?.let {create ->
        ScopedBackupPasswordDialog(create,busy,dismiss={erasePassword()},submit={chars ->
            passwordDialog=null
            if(create) {
                password=chars
                runOperation(null) {
                    val copy=chars.copyOf()
                    erasePassword()
                    try {
                        if(BuildConfig.DEBUG)android.util.Log.i("Backup","prepare export scope=$exportScope activity=${activity!=null}")
                        status="Préparation et vérification de la sauvegarde… Cela peut prendre quelques minutes avec beaucoup de données Santé ; le choix du fichier s’ouvrira ensuite."
                        val prepared=try {service.prepareExport(copy,exportScope)} catch(t:Throwable) {
                            if(t !is CancellationException && BuildConfig.DEBUG)android.util.Log.w("Backup","prepare failed: ${t::class.java.simpleName}",t)
                            throw t
                        }
                        handoff.prepared(prepared)
                        if(BuildConfig.DEBUG)android.util.Log.i("Backup","prepared step=${handoff.state.value?.step}")
                        if(activity==null) {status="Le sélecteur de fichier n’est pas disponible depuis cet écran. Rouvre la sauvegarde.";failed=true}
                        else activity.launchUnifiedBackupExportPicker(requireNotNull(handoff.state.value).operation)
                    } finally {copy.fill('\u0000');chars.fill('\u0000')}
                }
            } else preview(chars)
        },restoreExplanation="Saisis le mot de passe de cette sauvegarde. Une confirmation du téléphone est requise avant toute restauration.")
    }
}
