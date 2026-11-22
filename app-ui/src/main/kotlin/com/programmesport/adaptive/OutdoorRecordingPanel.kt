package com.programmesport.adaptive

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.programmesport.*
import com.programmesport.experience.outdoor.*
import com.programmesport.experience.journal.TraceDeletion
import com.programmesport.experience.journal.TraceDeletion2027
import com.programmesport.experience.journal.JournalLink2027
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.RecordedTraceExport
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString

private class OutdoorStartPayload(
    val requestId:String,
    val opponent:RunningOpponentPreparation?,
    val onStarted:((OutdoorRecordingCommandTarget)->Unit)?,
)

/** Experience CW-OUTDOOR-005; data commands remain owned by the existing runtime/repository. */
@Composable
internal fun OutdoorRecordingPanel(runtime:OutdoorRecordingRuntime,route:RunningRoute?,onPrivateLocation:()->Unit, onOpenActivity:(Activity)->Unit = {},
    guidanceVibration:Boolean=true,onGuidanceVibration:((Boolean)->Unit)?=null,
    guidanceHost: (@Composable (OutdoorGuidanceRuntime, RunningRoute, OutdoorKind, OutdoorLocationFix?) -> Unit)? = null,
    onOpenMeasuredTrace: ((String) -> Unit)? = null,
    onFollowOnly: (() -> Unit)? = null,
    onReturnToOuting: (() -> Unit)? = null,
    following: Boolean = false,
    compactOuting: Boolean = false,
    showEntry: Boolean = true,
    showDetails: Boolean = true,
    onRecordStarted: ((OutdoorRecordingCommandTarget) -> Unit)? = null,
    startRequest: Long = 0L,
    onStartRequestConsumed: () -> Unit = {},
    discardRequest: Pair<String,Long>? = null,
    onDiscardRequestConsumed: () -> Unit = {},
    onClose: (() -> Unit)? = null,
    deleteScope: CoroutineScope? = null,
    canStart: () -> Boolean = { true },
) {
    val context=LocalContext.current
    val currentRoute by rememberUpdatedState(route)
    val currentStartAdmission by rememberUpdatedState(canStart)
    val scope=rememberCoroutineScope()
    val documents:AppModel=androidx.lifecycle.viewmodel.compose.viewModel()
    val repository=(context.applicationContext as SportApplication).repo
    var journalReview by remember {mutableStateOf<OutdoorJournalReview?>(null)}
    var journalBusy by remember {mutableStateOf(false)}
    val view by runtime.state.collectAsStateWithLifecycle()
    val shownMetadata=view.metadata
    val presentedTarget=runtime.commandTarget(shownMetadata?.id)
    val presentedTraceView=view
    val presentedTraceTicket=runtime.commandTicket()
    val commandOwner=remember(runtime) {java.util.concurrent.atomic.AtomicBoolean(true)}
    val startReception=remember(runtime) {OutdoorStartReception(runtime)}
    val traceConsultation=remember(runtime) {OutdoorTraceConsultation()}
    DisposableEffect(runtime) {onDispose {commandOwner.set(false);startReception.retire();traceConsultation.retire()}}
    // A return to the same trace is a new presentation owner, not permission to revive an old read.
    val journalSource=remember(runtime,view.metadata?.id,view.phase) {Any()}
    val currentJournalSource by rememberUpdatedState(journalSource)
    val recordingFacts = recordingInput(runtime)
    val recordingLine = com.programmesport.experience.outdoor.OutingRecording.line(recordingFacts,
        System.currentTimeMillis(), java.time.ZoneId.systemDefault())
    val history by runtime.history.collectAsStateWithLifecycle()
    val restoredTrace by runtime.restoredTrace.collectAsStateWithLifecycle()
    val association=remember(repository,view.metadata?.id) {view.metadata?.id?.let {repository.outdoorAssociation(it).map { receipt->receipt to true }}
        ?: kotlinx.coroutines.flow.flowOf(null to true)}
    val receiptState by key(view.metadata?.id) {association.collectAsStateWithLifecycle(initialValue=null to false)}
    val journalReceipt=receiptState.first
    val receiptReady=receiptState.second
    val deletion = if (!receiptReady) null else TraceDeletion.of(when {
        journalReceipt == null -> JournalLink2027.NOT_IN_JOURNAL
        journalReceipt.removed -> JournalLink2027.REMOVED
        else -> JournalLink2027.IN_JOURNAL
    })
    var deletionTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var deletionChoice by remember { mutableStateOf<TraceDeletion2027?>(null) }
    var deletionAssociation by remember {mutableStateOf<OutdoorJournalReceipt?>(null)}
    val canDelete = receiptReady && deletionChoice != null && deletionChoice == deletion &&
        deletionAssociation==journalReceipt && deletionTarget == view.metadata?.id

    val clockElapsed by produceState<Long?>(null,view.metadata?.id,view.phase) {
        do {value=runtime.elapsedNow();if(view.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED)) break;delay(1000)} while(isActive)
    }
    var dialog by rememberSaveable {mutableStateOf<String?>(null)}
    var dialogRequest by remember(runtime) {mutableStateOf<OutdoorRecordingDialogRequest?>(null)}
    fun closeRecordingDialog(request:OutdoorRecordingDialogRequest):Boolean {
        if(!commandOwner.get() || dialogRequest!==request || dialog!=request.action ||
            !runtime.matchesCommandTarget(request.target))return false
        dialogRequest=null;dialog=null;return true
    }
    fun openRecordingDialog(action:String):Boolean {
        val expected=presentedTarget
        if(!commandOwner.get() || expected==null || !runtime.matchesCommandTarget(expected))return false
        dialogRequest=OutdoorRecordingDialogRequest(action,expected);dialog=action
        return true
    }
    val discardProgress by runtime.discardProgress.collectAsStateWithLifecycle()
    val deleting=discardProgress!=null && discardProgress?.id==view.metadata?.id
    fun requestDelete(expected:OutdoorRecordingCommandTarget?=presentedTarget) {
        if (!commandOwner.get() || expected==null || !runtime.matchesCommandTarget(expected) || !receiptReady || journalBusy || deleting) return
        deletionTarget=expected.recordingId
        deletionChoice=deletion
        deletionAssociation=journalReceipt
        dialogRequest=OutdoorRecordingDialogRequest("delete",expected)
        dialog="delete"
    }
    LaunchedEffect(discardRequest,receiptReady,journalBusy) {
        val request=discardRequest ?: return@LaunchedEffect
        if (!receiptReady || journalBusy) return@LaunchedEffect
        onDiscardRequestConsumed()
        if (view.metadata?.id==request.first) requestDelete()
    }
    var kind by rememberSaveable(route?.id) {mutableStateOf<String?>(null)}
    // La commande autorisée retient exactement le type et le parcours confirmés.
    var confirmedStart by remember { mutableStateOf<Pair<OutdoorKind, RunningRoute?>?>(null) }
    var hint by documents.outdoorTraceMessage
    var pending by remember {mutableStateOf(false)}
    var awaitingStart by remember { mutableStateOf(false) }
    val startReceipt by runtime.startReceipt.collectAsStateWithLifecycle()
    var startPayload by remember { mutableStateOf<OutdoorStartPayload?>(null) }
    var opponentPreparation by rememberJsonDraft(RunningOpponentPreparation())
    var confirmedOpponent by remember { mutableStateOf<RunningOpponentPreparation?>(null) }
    LaunchedEffect(startRequest) { if(startRequest>0L && view.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {kind=null;dialog="start";onStartRequestConsumed()} }
    LaunchedEffect(startReceipt,view.metadata?.id) {
        val payload=startPayload
        val receipt=startReceipt
        if(awaitingStart && payload!=null && receipt!=null && receipt.requestId==payload.requestId && startReception.accept(receipt,view)) {
            awaitingStart=false;pending=false;startPayload=null
            val prepared=payload.opponent
            val target=OutdoorRecordingCommandTarget(receipt.ticket,receipt.recordingId)
            val meta=view.metadata
            val saved=runCatching {
                if(meta?.kind==OutdoorKind.RUN) prepared?.selection(meta.id)?.let { selected ->
                    require(RunningOpponentEngine.valid(selected))
                    repository.put(RunningOpponentEngine.KIND,meta.id,Codec.json.encodeToString(selected))
                }
            }.onFailure { if(it is CancellationException) throw it }
            if(saved.isSuccess) {
                if(commandOwner.get() && runtime.matchesCommandTarget(target))payload.onStarted?.invoke(target)
            }
            else hint="L’enregistrement a démarré, mais le duel n’a pas été conservé. Choisis à nouveau un adversaire."
        }
    }
    var traceExpanded by rememberSaveable {mutableStateOf(false)}
    var prepareNext by rememberSaveable {mutableStateOf(false)}
    var historyLimit by remember {mutableIntStateOf(5)}
    LaunchedEffect(dialog,dialogRequest,view.metadata?.id,view.phase) {
        if(dialog in setOf("stop","resume","delete","backup")) {
            val request=dialogRequest
            if(request==null || request.action!=dialog || !runtime.matchesCommandTarget(request.target) ||
                (dialog in setOf("stop","resume") && view.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED))) {
                dialog=null;dialogRequest=null
                hint="Confirmation expirée. Rouvre les commandes de la sortie ; ses données sont conservées."
            }
        }
    }
    fun command(action:String,target:OutdoorRecordingCommandTarget?=presentedTarget) {
        if(!commandOwner.get())return
        try {
            val start=if(action==OutdoorRecordingService.START)confirmedStart else null
            if(action==OutdoorRecordingService.START && start==null)return
            if(action==OutdoorRecordingService.START && (!currentStartAdmission() || currentRoute!=start?.second)) {
                confirmedStart=null;pending=false;awaitingStart=false
                hint="La préparation a changé. Vérifie le départ et le parcours avant de confirmer à nouveau."
                return
            }
            if(action!=OutdoorRecordingService.START && (target==null || !runtime.matchesCommandTarget(target))) {
                pending=false;hint="La sortie ouverte a changé ; aucune commande n’a été envoyée.";return
            }
            val selected=start?.second
            val metadata=shownMetadata?.takeIf {it.id==target?.recordingId}
            val activityKind=start?.first ?: metadata?.kind ?: return
            if(action==OutdoorRecordingService.START) {
                val request=startReception.prepare(runtime.state.value) ?: run {
                    pending=false;awaitingStart=false;confirmedStart=null;confirmedOpponent=null;startPayload=null
                    hint="La sortie ouverte a changé. Vérifie-la avant de confirmer un démarrage."
                    return
                }
                startPayload=OutdoorStartPayload(request.id,confirmedOpponent,onRecordStarted)
                confirmedOpponent=null;awaitingStart=true
                (context.applicationContext as? SportApplication)?.releaseLocalModel()
                val dispatched=OutdoorRecordingService.command(context,action,activityKind,selected?.name ?: "Sortie libre",
                    selected?.distanceM,selected?.id,null,request.id)
                confirmedStart=null
                if(!dispatched) {
                    startReception.retire();awaitingStart=false;startPayload=null;pending=false
                    hint=runtime.state.value.message ?: "Démarrage non transmis à Android. Confirme à nouveau depuis cette sortie."
                    return
                }
            } else {
                val actual=requireNotNull(metadata)
                OutdoorRecordingService.command(context,action,activityKind,actual.title,actual.plannedM,actual.routeId,target)
            }
            pending=true;hint=null
        } catch(_:RuntimeException) {
            pending=false
            if(action==OutdoorRecordingService.START) {
                startReception.retire();awaitingStart=false;confirmedStart=null;confirmedOpponent=null;startPayload=null
            }
            hint=when(action) {
                OutdoorRecordingService.PAUSE->"Pause non confirmée. Vérifie l’état de la sortie avant de réessayer."
                OutdoorRecordingService.STOP->"Fin non confirmée. Vérifie l’état de la sortie avant de réessayer."
                else->"Android a refusé le démarrage. Garde l’application visible et vérifie la localisation."
            }
        }
    }
    var permissionAction by remember {mutableStateOf<OutdoorRecordingAuthorization?>(null)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val request=permissionAction;permissionAction=null
        if(!commandOwner.get())return@rememberLauncherForActivityResult
        if(request!=null && OutdoorRecordingService.permitted(context))command(request.action,request.target)
        else {pending=false;hint="Autorisation interrompue ou refusée. Relance l’action depuis la sortie ouverte."}
    }
    fun authorize(action:String,target:OutdoorRecordingCommandTarget?=presentedTarget) {
        if(!commandOwner.get())return
        if(action==OutdoorRecordingService.START && (confirmedStart==null || !currentStartAdmission() || currentRoute!=confirmedStart?.second)) {
            confirmedStart=null;pending=false;awaitingStart=false
            hint="La préparation a changé. Vérifie le départ et le parcours avant de confirmer à nouveau."
            return
        }
        if(action!=OutdoorRecordingService.START && (target==null || !runtime.matchesCommandTarget(target))) {
            hint="La sortie ouverte a changé ; aucune reprise n’a été envoyée.";return
        }
        onPrivateLocation()
        val wanted=buildList {
            if(!OutdoorRecordingService.permitted(context)) {add(Manifest.permission.ACCESS_FINE_LOCATION);add(Manifest.permission.ACCESS_COARSE_LOCATION)}
            if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if(wanted.isEmpty())command(action,target)
        else {
            permissionAction=OutdoorRecordingAuthorization(action,if(action==OutdoorRecordingService.START)null else target)
            try {permission.launch(wanted.toTypedArray())}
            catch(_:RuntimeException) {permissionAction=null;pending=false;hint="Autorisation interrompue. Relance l’action depuis la sortie ouverte."}
        }
    }
    val protected=rememberProtectedAction {hint=it}
    var backupBusy by documents.outdoorTraceBackupBusy
    var exportable by remember(view.metadata?.id, view.phase) {mutableStateOf<Boolean?>(null)}
    LaunchedEffect(view.metadata?.id, view.phase, view.samples) {
        val id = view.metadata?.id
        exportable = if (id == null || view.phase != OutdoorRecordingPhase.FINISHED) null
        else runCatching { runtime.canExport(id) }.getOrDefault(false)
    }
    val export=rememberOutdoorGpxDocumentPicker<OutdoorMeasuredGpxSource>(
        epoch={documents.dataEpoch.value},
        sourceCurrent={source -> commandOwner.get() && runtime.matchesCommandTarget(source.target) &&
            runtime.state.value.metadata===source.metadata && runtime.state.value.phase==OutdoorRecordingPhase.FINISHED},
        prepare={source -> measuredOutdoorGpxFiles(runtime,source)},
        description="Exporter la trace GPS réellement enregistrée",onNotice={hint=it})
    var backupId by documents.outdoorTraceBackupId
    var backupMode by documents.outdoorTraceBackupMode
    var portable by documents.outdoorTraceBackupBytes
    var backupPicker by documents.outdoorTraceBackupPicker
    var returnToOuting by documents.outdoorTraceReturnToOuting
    val backupFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {uri ->
        val encrypted=portable
        if(uri==null) {
            encrypted?.fill(0);portable=null;hint="Sauvegarde annulée."
        } else if(encrypted==null) {
            hint="Sauvegarde interrompue après la fermeture de l’application. Prépare une nouvelle copie."
        } else protected.request("Écrire la sauvegarde chiffrée de cette trace GPS") {
            if(portable !== encrypted) {hint="Cette copie n’est plus disponible. Prépare une nouvelle sauvegarde.";return@request}
            portable=null
            documents.viewModelScope.launch(start=CoroutineStart.UNDISPATCHED) {
                backupBusy=true
                try {
                    withContext(Dispatchers.IO) {requireNotNull(context.applicationContext.contentResolver.openOutputStream(uri,"wt")).use {it.write(encrypted);it.flush()}}
                    hint="Ta trace a été sauvegardée."
                } catch(c:CancellationException) {throw c}
                catch(_:Exception) {hint="Écriture non confirmée : ne considère pas le fichier comme une sauvegarde complète."}
                finally {encrypted.fill(0);backupBusy=false}
            }
        }
    }
    LaunchedEffect(backupPicker) {
        if(backupPicker) {
            backupPicker=false
            try {backupFile.launch("programme-sport-trace.psoutdoor")}
            catch(_:RuntimeException) {portable?.fill(0);portable=null;hint="Sélection de destination interrompue. Prépare une nouvelle copie."}
        }
    }
    LaunchedEffect(returnToOuting,onReturnToOuting) {
        val id=returnToOuting
        if(id!=null) {
            returnToOuting=null
            if(runtime.state.value.metadata?.id==id) onReturnToOuting?.invoke()
        }
    }
    val restoreFile=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri ->
        if(uri==null) hint="Ouverture annulée."
        else protected.request("Ouvrir une sauvegarde chiffrée de trace Outdoor") {
            documents.viewModelScope.launch(start=CoroutineStart.UNDISPATCHED) {
                backupBusy=true
                try {
                    val bytes=withContext(Dispatchers.IO) {requireNotNull(context.applicationContext.contentResolver.openInputStream(uri)).use {
                        InputLimits.read(it,com.programmesport.outing.OutdoorTraceBackup.MAX_FILE_BYTES) {ensureActive()}
                    }}
                    portable?.fill(0);portable=bytes;backupMode="restore"
                } catch(c:CancellationException) {throw c}
                catch(_:Exception) {hint="Ce fichier ne peut pas être ouvert."}
                finally {backupBusy=false}
            }
        }
    }
    LaunchedEffect(runtime) {runCatching {runtime.refresh()}.onFailure {hint="Le journal est indisponible. Réessaie."}}
    LaunchedEffect(journalSource) {journalReview=null;journalBusy=false;prepareNext=false;traceExpanded=false}
    LaunchedEffect(view.metadata?.id,view.phase,view.message) {pending=false}
    LaunchedEffect(pending,view.metadata?.id) {if(pending) {delay(10000);pending=false;hint="Vérifie ta sortie avant de réessayer."}}
    // GPS messages are not failed START receipts. The request has its own bounded lifetime.
    LaunchedEffect(startPayload) {if(startPayload!=null) {
        delay(10000)
        startReception.retire();awaitingStart=false;startPayload=null;pending=false
        hint="Le démarrage demandé n’a pas été confirmé. Vérifie la sortie ouverte."
    }}
    fun beginJournalReview() {
        if (!receiptReady || journalBusy || deleting) return
        val id = view.metadata?.id ?: return
        val source=journalSource
        fun stillOwnsReview()=currentJournalSource===source && runtime.state.value.let {
            it.metadata?.id==id && it.phase==OutdoorRecordingPhase.FINISHED
        }
        journalBusy = true
        scope.launch {
            try {
                val review=repository.reviewOutdoor(runtime.publication(id))
                if(stillOwnsReview())journalReview=review
            } catch(cancelled:CancellationException) {throw cancelled}
            catch(_:Exception) {
                if(stillOwnsReview())hint="Lecture du journal impossible ; rien n’a été ajouté."
            } finally {
                if(currentJournalSource===source)journalBusy=false
            }
        }
    }
    fun discard() {
        if (!canDelete || journalBusy || deleting) return
        val id=deletionTarget ?: return
        val admittedAssociation=deletionAssociation
        val ticket=runtime.commandTicket() ?: return
        if(!runtime.claimDiscard(id)) return
        val task=(deleteScope ?: documents.viewModelScope).launch {
            try {
                val current=runtime.state.value
                val metadata=requireNotNull(current.metadata)
                check(metadata.id==id && runtime.commandTicket()==ticket)
                if (current.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
                    OutdoorRecordingService.command(context,OutdoorRecordingService.STOP,metadata.kind,metadata.title,metadata.plannedM,metadata.routeId,OutdoorRecordingCommandTarget(ticket,id))
                }
                val started=android.os.SystemClock.elapsedRealtime()
                var terminal:OutdoorRecordedView?=null
                while(terminal==null) {
                    currentCoroutineContext().ensureActive()
                    val stopped=runtime.state.value
                    check(stopped.metadata?.id==id && runtime.commandTicket()==ticket)
                    if(stopped.phase==OutdoorRecordingPhase.FINISHED && !runtime.serviceAttached) terminal=stopped
                    else {
                        if(android.os.SystemClock.elapsedRealtime()-started>=10_000) runtime.slowDiscard(id)
                        // Detachment does not emit a new recorded view. Continue polling the real owner.
                        delay(25)
                    }
                }
                runtime.deleteConfirmed(id,requireNotNull(terminal),ticket,repository,admittedAssociation)
                if(runtime.state.value.metadata==null) onClose?.invoke()
            } catch(cancelled:CancellationException) {throw cancelled}
            catch(_:Exception) {hint="Suppression non effectuée. Vérifie la sortie avant de réessayer."}
        }
        // One release only, including cancellation before the owning scope could launch.
        task.invokeOnCompletion {runtime.endDiscard(id)}
    }
    if (showDetails) Card(Modifier.fillMaxWidth().testTag("outdoor-recording-panel")) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(deleting) Text(if(discardProgress?.slow==true) "Suppression… L’arrêt prend plus de temps." else "Suppression…",
                Modifier.testTag("recording-delete-progress"))
            if(!compactOuting && view.phase !in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
                Text("Enregistrement de la sortie",style=MaterialTheme.typography.titleMedium)
            }
            val active=view.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)
            if(active && !compactOuting) onReturnToOuting?.let { open ->
                TextButton(open,Modifier.testTag("recording-open-page")) {Text("Revenir à la sortie")}
            }
            if(showEntry && !active && (view.phase!=OutdoorRecordingPhase.FINISHED || prepareNext)) {
                val entry = OutdoorStart.entry(route != null, following)
                Button({ if(entry.opensSheet) { kind=null;dialog="start" } else onReturnToOuting?.invoke() },
                    enabled=!pending,modifier=Modifier.testTag("recording-start")) {Text(entry.labelFr)}
            }
            // After a finished outing, preparing the next one stays reachable from this panel.
            if(showEntry && !active && view.phase==OutdoorRecordingPhase.FINISHED && !prepareNext)
                TextButton({prepareNext=true},enabled=!pending,modifier=Modifier.testTag("recording-prepare-next")) {Text("Préparer une autre sortie")}
            if(view.metadata!=null) {
                val finished=view.phase==OutdoorRecordingPhase.FINISHED
                val shortOuting=view.report?.elapsedMs?.let {it<60_000}==true || recordingFacts.measuredM==null
                if (!finished) {
                    Text(clockElapsed?.let { HumanDuration.seconds(it/1000) } ?: "Durée indisponible",
                        Modifier.testTag("recording-clock"),style=MaterialTheme.typography.displayLarge)
                    val signalLost=recordingFacts.notice==OutingNoticeKind2027.SIGNAL_LOST
                    Text(recordingFacts.measuredM?.let(OutdoorPresentation::distance)
                        ?: if(view.phase==OutdoorRecordingPhase.RECORDING && !signalLost) "Recherche du GPS…" else "Distance indisponible",
                        Modifier.testTag("recording-distance"),style=MaterialTheme.typography.headlineMedium)
                    Text(view.report?.paceSecondsPerKm?.let { "Allure · ${com.programmesport.outing.TraceCommentary.pace(it)}" }
                        ?: "Allure indisponible",Modifier.testTag("recording-pace"))
                    val status=when(view.phase) {
                        OutdoorRecordingPhase.PAUSED -> "En pause"
                        OutdoorRecordingPhase.INTERRUPTED -> if(recordingFacts.notice==OutingNoticeKind2027.PERMISSION_REVOKED)
                            OutingRecording.PERMISSION_INTERRUPTED_FR else "Sortie interrompue · touche Reprendre"
                        else -> if(signalLost) "GPS perdu · la distance reprendra avec le signal" else recordingLine?.signalFr
                    }
                    status?.let {Text(it,Modifier.testTag("recording-phase"))}
                    recordingLine?.actionFr?.let { action ->
                        OutlinedButton({context.startActivity(android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))},
                            Modifier.testTag("outing-recording-action")) {Text(action)}
                    }
                }
                if(!compactOuting) FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    if(view.phase==OutdoorRecordingPhase.RECORDING) OutlinedButton({command(OutdoorRecordingService.PAUSE)},enabled=!pending && !deleting,modifier=Modifier.testTag("recording-pause")) {Text("Pause")}
                    if(view.phase in setOf(OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) Button({openRecordingDialog("resume")},enabled=!pending && !deleting,modifier=Modifier.testTag("recording-resume")) {Text("Reprendre")}
                    if(active) OutlinedButton({openRecordingDialog("stop")},enabled=!pending && !deleting,modifier=Modifier.testTag("recording-stop")) {Text("Terminer")}
                }
                // G52–G55 : guidage branché sur le même flux de positions que l'enregistrement (aucun second GPS).
                val guidance=runtime.guidance
                if(active && guidance!=null && route!=null && view.metadata!!.routeId==route.id) {
                    val here by runtime.position.collectAsStateWithLifecycle()
                    guidanceHost?.invoke(guidance, route, view.metadata!!.kind, here.fix)
                }
                if(!finished) RunningOpponentPanel(runtime)
                if(finished) {
                    val report=view.report
                    val elapsed=report?.elapsedMs?.let {HumanDuration.seconds(it/1000)}
                    val title=if(shortOuting) "Sortie trop courte pour être mesurée" else listOfNotNull(
                        OutdoorStart.kindFr(OutdoorKind2027.valueOf(view.metadata!!.kind.name)),
                        recordingFacts.measuredM?.let(OutdoorPresentation::distance),elapsed).joinToString(" · ")
                    Column(Modifier.testTag("recording-after")) {
                        Text(title,style=MaterialTheme.typography.titleLarge,modifier=Modifier.testTag("recording-phase"))
                    }
                    if(view.incomplete) Text("Trace incomplète.",style=MaterialTheme.typography.bodySmall)
                    if(shortOuting) Text(elapsed ?: "Durée indisponible",Modifier.testTag("recording-duration"))
                    else FlowRow(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        val figures=listOfNotNull(
                            recordingFacts.measuredM?.let {"Distance" to OutdoorPresentation.distance(it)},
                            elapsed?.let {"Durée" to it},
                            report?.ascentM?.let {"Dénivelé" to "${number(it)} m"},
                            report?.paceSecondsPerKm?.let {"Allure" to com.programmesport.outing.TraceCommentary.pace(it)})
                        figures.forEach {(label,value)->Column {Text(value,style=MaterialTheme.typography.titleLarge);Text(label,style=MaterialTheme.typography.labelSmall)}}
                    }
                    onOpenMeasuredTrace?.let { open ->
                        TextButton({ if(commandOwner.get() && runtime.state.value===view &&
                            presentedTarget?.let(runtime::matchesCommandTarget)==true)open(view.metadata!!.id)
                        }, Modifier.testTag("recording-open-measured")) { Text("Voir la trace") }
                    }
                    val receipt=journalReceipt
                    @Composable fun DeleteButton(primary:Boolean) {
                        val action={requestDelete()}
                        val label=if(journalReceipt==null) "Supprimer" else deletion?.buttonFr ?: "Vérification…"
                        val modifier=Modifier.fillMaxWidth().testTag("recording-trace-delete")
                        if(primary) Button(action,modifier,enabled=deletion!=null && !journalBusy && !deleting) {Text(label,Modifier.fillMaxWidth(),textAlign=androidx.compose.ui.text.style.TextAlign.Center)}
                        else OutlinedButton(action,modifier,enabled=deletion!=null && !journalBusy && !deleting) {Text(label,Modifier.fillMaxWidth(),textAlign=androidx.compose.ui.text.style.TextAlign.Center)}
                    }
                    if(shortOuting) DeleteButton(true)
                    if(receiptReady && receipt==null) {
                        val label=if(shortOuting) "Garder quand même" else "Garder dans mon journal"
                        if(shortOuting) OutlinedButton({beginJournalReview()},enabled=!journalBusy && !deleting,modifier=Modifier.fillMaxWidth().testTag("recording-journal-add")) {Text(label,Modifier.fillMaxWidth(),textAlign=androidx.compose.ui.text.style.TextAlign.Center)}
                        else Button({beginJournalReview()},enabled=!journalBusy && !deleting,modifier=Modifier.fillMaxWidth().testTag("recording-journal-add")) {Text(label,Modifier.fillMaxWidth(),textAlign=androidx.compose.ui.text.style.TextAlign.Center)}
                    }
                    if(!shortOuting) DeleteButton(false)
                    when {
                        !receiptReady -> Text("Lecture du journal sportif…",style=MaterialTheme.typography.labelSmall)
                        receipt==null -> Unit
                        receipt.removed -> Text("Retirée du journal.",style=MaterialTheme.typography.labelSmall,modifier=Modifier.fillMaxWidth().testTag("recording-journal-receipt"))
                        else -> {
                            TextButton({onOpenActivity(receipt.activity!!)},Modifier.fillMaxWidth().testTag("recording-journal-open")) {
                                Text("Ajoutée au journal sportif · Voir l’activité",style=MaterialTheme.typography.labelSmall)
                            }
                            if(ActivityFacts.outdoorNeedsReview(receipt.activity!!)) {
                                Text("À relire",style=MaterialTheme.typography.labelLarge)
                                Text(OutdoorPresentation.REVIEW,style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    TextButton({traceExpanded=!traceExpanded},Modifier.testTag("recording-trace-expand")) {Text(if(traceExpanded)"Masquer les options" else "Options de la sortie")}
                    if(traceExpanded) Column {
                        when(exportable) {
                            true -> OutlinedButton({
                                val metadata=shownMetadata
                                val target=presentedTarget
                                if(metadata!=null && target!=null)export.start(OutdoorMeasuredGpxSource(metadata,target))
                            },enabled=!backupBusy && !backupPicker && !export.pending,modifier=Modifier.testTag("recording-export")) {Text("Exporter la trace GPX")}
                            false -> Text(RecordedTraceExport.NOT_A_LINE,Modifier.testTag("recording-export-refused"))
                            null -> Text("Vérification…",Modifier.testTag("recording-export-check"))
                        }
                        OutlinedButton({if(openRecordingDialog("backup"))backupId=presentedTarget?.recordingId},enabled=!backupBusy && !backupPicker && !export.pending,modifier=Modifier.testTag("recording-trace-backup")) {Text("Sauvegarder cette trace (chiffrée)")}
                        RunningOpponentPanel(runtime)
                        deletion?.noteFr?.let {Text(it,style=MaterialTheme.typography.bodySmall)}
                        deletion?.addFirstFr?.let { label ->
                            TextButton({beginJournalReview()},enabled=!journalBusy,modifier=Modifier.testTag("recording-journal-add-first")) {Text(label)}
                        }
                    }
                }
            }
            if(!compactOuting) {
                Text("Sauvegardes",style=MaterialTheme.typography.titleSmall)
                if(!active) TextButton({hint=null;restoreFile.launch(arrayOf("application/octet-stream","*/*"))},
                    enabled=!backupBusy && !backupPicker && !export.pending,modifier=Modifier.testTag("recording-trace-restore")) {Text("Restaurer une trace GPS")}
                else Text("Termine la sortie ouverte pour restaurer une trace GPS.")
            }
            restoredTrace?.takeIf {receiptReady && it.recordingId==view.metadata?.id}?.let {restored ->
                val associationNow=when {
                    journalReceipt==null -> com.programmesport.outing.RestoredTraceAssociation.NONE
                    journalReceipt?.removed==true -> com.programmesport.outing.RestoredTraceAssociation.REMOVED
                    else -> com.programmesport.outing.RestoredTraceAssociation.LINKED
                }
                Text(TraceBackupWords.restored(restored.copy(association=associationNow)),Modifier.testTag("recording-restore-receipt"))
                journalReceipt?.activity?.let {saved ->
                    TextButton({onOpenActivity(saved)},Modifier.testTag("recording-restore-activity")) {Text("Voir l'activité")}
                }
            }
            (hint ?: view.message)?.let {Text(it,Modifier.testTag("recording-message"))}
            if(!compactOuting && !active && history.isNotEmpty()) {
                Text("Activités enregistrées",style=MaterialTheme.typography.titleSmall)
                history.take(historyLimit).forEach {meta->TextButton({scope.launch {
                    traceConsultation.open(runtime,meta,{commandOwner.get()},
                        onOpen={onOpenMeasuredTrace?.invoke(it)},onFailure={hint="La trace ne peut pas être ouverte."},
                        expected=presentedTraceView,ticket=presentedTraceTicket)
                }}) {Text(meta.title+" · "+OutdoorPresentation.recordedDate(meta))}}
                if(history.size>historyLimit) TextButton({historyLimit+=5}) {Text("Afficher plus")}
            }
            Disclosure("Comment c’est calculé", "outdoor-recording-calculation") {
                Text("La trace mesurée est indépendante du parcours prévu. Tes positions restent dans un journal privé chiffré sur cet appareil. Les périodes sans positions ne sont pas reconstituées.")
                Text("Le temps en déplacement utilise les positions GPS retenues ; il ne mesure pas un effort continu. La pause n’ajoute pas de distance. Terminer conserve les mesures déjà enregistrées.")
                if(view.phase==OutdoorRecordingPhase.FINISHED) {
                    view.report?.let { report ->
                        report.elapsedMs?.let {Text("Durée totale : ${HumanDuration.seconds(it/1000)} · du départ à l’arrêt, pauses comprises")}
                        if(view.samples>=2 && report.movingMs>0L) Text("Temps en déplacement : ${HumanDuration.seconds(report.movingMs/1000)}")
                    }
                    view.metadata?.plannedM?.let {Text("Parcours prévu : ${OutdoorPresentation.distance(it)}")}
                    if(view.rejected>0) Text("${view.rejected} positions écartées")
                }
                Text("Le suivi peut continuer écran fermé avec une notification. Android peut l’interrompre.")
                Text("Le journal sportif ne contient pas les points GPS. Chaque trace se sauvegarde séparément, chiffrée par mot de passe. Une restauration garde les traces et le journal existants ; elle n’ajoute pas automatiquement une activité au journal.")
            }
        }
    }
    if(backupMode!=null) ScopedBackupPasswordDialog(backupMode=="export",backupBusy,
        dismiss={portable?.fill(0);portable=null;backupMode=null},
        restoreExplanation="Cette trace sera vérifiée puis ajoutée sans remplacer les traces ni le journal sportif existants. Une identité identique sera ignorée ; un contenu contradictoire sera refusé. Aucun ajout automatique au journal sportif.",
        submit={password ->
            val mode=backupMode;backupMode=null
            val id=backupId
            val encrypted=if(mode=="restore") portable.also {portable=null} else null
            documents.viewModelScope.launch(start=CoroutineStart.UNDISPATCHED) {
                backupBusy=true
                try {
                    if(mode=="export") {
                        val bytes=runtime.backupTrace(requireNotNull(id),password)
                        portable?.fill(0);portable=bytes;backupPicker=true
                    } else {
                        val result=runtime.restoreTraceResult(requireNotNull(encrypted),password,repository)
                        hint=null
                        if(runtime.state.value.metadata?.id==result.recordingId) returnToOuting=result.recordingId
                        else hint=TraceBackupWords.restored(result)+" La sortie en cours reste ouverte."
                    }
                } catch(c:CancellationException) {throw c}
                catch(error:Exception) {portable?.fill(0);portable=null;hint=TraceBackupWords.failure((error as? com.programmesport.outing.OutdoorTraceFailure)?.problem,mode=="export")}
                finally {password.fill('\u0000');encrypted?.fill(0);backupBusy=false}
            }
        })
    journalReview?.let {review ->
        fun confirm(target:String?=null,separate:Boolean=false) {
            val source=journalSource
            fun stillOwnsConfirmation()=currentJournalSource===source && runtime.state.value.let {
                it.metadata?.id==review.publication.recordingId && it.phase==OutdoorRecordingPhase.FINISHED
            }
            journalBusy=true
            scope.launch {
                try {
                    // Re-read the terminal source under the runtime lock before the central transaction.
                    val fresh=runtime.publication(review.publication.recordingId)
                    com.programmesport.outing.requireSameOutdoorPublication(review.publication.fingerprint,fresh.fingerprint)
                    val receipt=repository.confirmOutdoor(fresh,target,separate)
                    if(stillOwnsConfirmation()) {
                        journalReview=null
                        hint=if(receipt.removed) "Activité déjà retirée du journal." else "Activité enregistrée dans le journal sportif."
                    }
                } catch(cancelled:CancellationException) {throw cancelled}
                catch(error:Exception) {
                    if(stillOwnsConfirmation())hint=if(error is com.programmesport.outing.OutdoorPublicationChanged) TraceBackupWords.CHANGED else TraceBackupWords.ADD_FAILED
                } finally {
                    if(currentJournalSource===source)journalBusy=false
                }
            }
        }
        FormDialog("Ajouter au journal",{if(!journalBusy)journalReview=null},actions={
            ActionPair(start={TextButton({journalReview=null},enabled=!journalBusy) {Text("Annuler")}},
                end={TextButton({confirm(separate=review.candidates.isNotEmpty())},enabled=!journalBusy,modifier=Modifier.testTag("recording-journal-confirm")) {
                    Text(if(review.candidates.isEmpty()) "Ajouter au journal" else "Ajouter comme sortie distincte")
                }})
        }) {
                Text("Seules les mesures disponibles sont ajoutées. Le parcours prévu et les coordonnées ne sont pas copiés dans le journal sportif.")
                if(!review.publication.qualified) Text("À relire. "+OutdoorPresentation.REVIEW)
                if(review.candidates.isNotEmpty()) Column {
                    Text("Une activité proche existe déjà",style=MaterialTheme.typography.titleSmall)
                    Text("L’heure seule ne prouve pas que c’est la même sortie.")
                }
                review.candidates.forEach {a ->
                    Card(Modifier.fillMaxWidth().testTag("recording-candidate-card")) {Column(Modifier.padding(8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    val compatible=ActivityFusion.compatible(RawActivityObservation("canonical:${a.id}",a,receivedAt=a.at),review.publication.raw)
                    Text("${activityDateLabel(a)} · ${OutdoorPresentation.sport(a.sport)} · ${OutdoorPresentation.distance(a.distanceM)}",style=MaterialTheme.typography.labelSmall,modifier=Modifier.testTag("recording-candidate"))
                    Text(a.sources.map(OutdoorPresentation::source).distinct().joinToString(" · "),style=MaterialTheme.typography.bodySmall)
                    if(compatible) TextButton({confirm(a.id)},enabled=!journalBusy) {Text("C’est la même sortie : rapprocher")}
                    else Text("Mesures incompatibles : rapprochement possible plus tard depuis le journal")
                    }}
                }
        }
    }

    if(dialog=="start") {
        val baseStartScene = OutdoorStart.scene(OutdoorStartInput2027(route?.travel, route?.name,
            kind?.let(OutdoorKind2027::valueOf), pending)).let { if(onFollowOnly==null) it.copy(followFr=null) else it }
        val preparingRun=baseStartScene.kinds.any { it.selected && it.kind==OutdoorKind2027.RUN }
        val startScene=if(preparingRun && !opponentPreparation.valid) baseStartScene.copy(
            recordEnabled=false,recordWhyNotFr="Complète une cible valide ou choisis une performance précédente ; tu peux aussi partir sans duel.")
            else baseStartScene
        OutdoorStartSheet2027(startScene, onKind={ kind=it.name }, onIntent={ intent ->
            when(intent) {
                StartIntent2027.Cancel -> if(!pending) dialog=null
                StartIntent2027.FollowOnly -> if(!pending && route!=null && onFollowOnly!=null) {
                    dialog=null;onFollowOnly()
                }
                is StartIntent2027.Record -> if(!pending && OutdoorStart.record(startScene)==intent) {
                    confirmedStart=OutdoorKind.valueOf(intent.kind.name) to route?.let { chosen ->
                        chosen.copy(points=chosen.points.toList(),segments=chosen.segments.map {it.toList()},
                            waypoints=chosen.waypoints.toList(),notes=chosen.notes.toList(),terrain=chosen.terrain.toList(),
                            elevationProfile=chosen.elevationProfile.toList(),elevationSegments=chosen.elevationSegments.map {it.toList()})
                    }
                    confirmedOpponent=opponentPreparation.takeIf { intent.kind==OutdoorKind2027.RUN }
                    dialog=null;authorize(OutdoorRecordingService.START)
                }
            }
        }, messageFr=hint, preparation={
            if(preparingRun) RunningOpponentPreparationForm(runtime,opponentPreparation) {opponentPreparation=it}
        })
    }
    val requestedDialog=dialog
    val request=dialogRequest
    if(requestedDialog=="stop" && request?.action=="stop") OutdoorFinishDialog(
        {closeRecordingDialog(request)},
        {if(closeRecordingDialog(request))command(OutdoorRecordingService.STOP,request.target)},
        {if(closeRecordingDialog(request))requestDelete(request.target)},finishTag="recording-confirm")
    if(requestedDialog!=null && requestedDialog!="start" && requestedDialog!="stop" &&
        request!=null && request.action==requestedDialog) AlertDialog(
        onDismissRequest={closeRecordingDialog(request)},
        title={Text(when(requestedDialog) {
            "delete"->if(deletionChoice==TraceDeletion.of(JournalLink2027.NOT_IN_JOURNAL))"Supprimer cette sortie ?" else deletionChoice?.titleFr ?: "Vérification du journal sportif…"
            "backup"->"Sauvegarder les coordonnées de cette trace ?"
            else->"Autoriser l’enregistrement GPS ?"
        })},text={Text(when(requestedDialog) {
            "backup"->TraceBackupWords.EXPLANATION
            "delete"->if(deletionChoice==TraceDeletion.of(JournalLink2027.NOT_IN_JOURNAL))"Rien ne sera gardé." else deletionChoice?.bodyFr ?: "Le journal doit être relu avant cette suppression."
            else->"Autorise la localisation pour enregistrer ta sortie. Tu pourras mettre en pause ou terminer à tout moment."
        })},confirmButton={TextButton({
            if(requestedDialog=="resume") {
                if(closeRecordingDialog(request))authorize(OutdoorRecordingService.RESUME,request.target)
            } else if(closeRecordingDialog(request)) {
                when(requestedDialog) {
                    "backup"->backupMode="export"
                    "delete"->discard()
                }
            }
        },enabled=requestedDialog!="delete" || canDelete && !deleting && !journalBusy,
            modifier=Modifier.testTag("recording-confirm")) {Text(if(requestedDialog=="delete") deletionChoice?.confirmFr ?: "Confirmer" else "Confirmer")}},
        dismissButton={TextButton({closeRecordingDialog(request)}) {Text("Annuler")}})
}
