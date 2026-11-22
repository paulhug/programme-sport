@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.programmesport.adaptive

import androidx.compose.foundation.gestures.scrollBy
import com.programmesport.experience.assistant.ReadinessAction
import com.programmesport.experience.assistant.ReadinessPhase
import com.programmesport.experience.assistant.ReadinessScene
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.assistant.AssistantResume
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

private class AssistantWeeklyBudgetReview(val value:com.programmesport.experience.planning.WeeklyBudget2027,
    val owner:AssistantInputOwnership.Owner,val source:AssistantTurn,val action:AssistantAction)

/**
 * Relais Work C01 : un contexte Assistant sauvegardé (état temporaire) peut être illisible ou devenu
 * incompatible après une mise à jour (kind, métrique ou unité inconnus). Il est alors abandonné :
 * jamais un plantage à la reprise, jamais un contexte reconstruit ou élargi.
 */
internal fun decodeAssistantContext(json: String?): AssistantContextSelection? =
    json?.let { try { Codec.json.decodeFromString<AssistantContextSelection>(it) } catch (_: IllegalArgumentException) { null } }

/**
 * L'Assistant, comme une messagerie.
 *
 * ## Ce que la 0.42 a retiré du fil
 *
 * Jusqu'à la 0.41, chaque réponse portait un badge de moteur, un bouton « Détail », un bouton
 * « Copier », des panneaux d'analyse, de mémoire et de connaissances, et la gestion du modèle
 * s'ouvrait au-dessus de la conversation. Rien de tout cela n'est perdu, mais rien n'est plus
 * dans le fil :
 *
 *  · le fil montre le message, la réponse, et au plus quelques actions compactes sous la
 *    dernière réponse (« Enregistrer », « Voir la séance », « Préparer le plan »…) ;
 *  · un appui long sur une réponse ouvre « Copier », « Voir pourquoi » (les faits du moteur) et,
 *    avec les Diagnostics bêta, le diagnostic exact du tour ;
 *  · le modèle se règle dans Paramètres → Assistant / IA ; ici n'en reste qu'un bandeau compact
 *    quand l'Assistant local ne peut pas répondre.
 *
 * ## Ce que la personne voit pendant une réponse
 *
 * La réponse s'écrit à mesure qu'elle est générée, et le bouton d'envoi devient « Arrêter ».
 * La conversation du modèle est préparée dès l'ouverture, pendant que la personne écrit.
 */
@Composable
fun AssistantScreen(vm: AppModel, state: Snapshot, dismiss: () -> Unit, initialPrompt: String = "",
    initialContext: AssistantContextSelection? = null, contextRequestId: Long = 0,
    navigate: (AssistantNavigation) -> Unit = {}) =
    AssistantScreenWithSwitch(vm, state, dismiss, initialPrompt, initialContext, contextRequestId, {}, navigate)

@Composable
internal fun AssistantScreenConnected(vm: AppModel, state: Snapshot, dismiss: () -> Unit, initialPrompt: String = "",
    initialContext: AssistantContextSelection? = null, contextRequestId: Long = 0,
    onSessionSwitchAction: (com.programmesport.experience.training.OnDemandAction2027) -> Unit,
    origin: AssistantOrigin? = null,
    receipt: @Composable () -> Unit = {},
    navigate: (AssistantNavigation) -> Unit = {}) =
    AssistantScreenWithSwitch(vm, state, dismiss, initialPrompt, initialContext, contextRequestId, onSessionSwitchAction, navigate, origin, receipt)

@Composable
private fun AssistantScreenWithSwitch(
    vm: AppModel,
    state: Snapshot,
    dismiss: () -> Unit,
    initialPrompt: String = "",
    initialContext:AssistantContextSelection?=null,
    contextRequestId:Long=0,
    onSessionSwitchAction: (com.programmesport.experience.training.OnDemandAction2027) -> Unit = {},
    navigate: (AssistantNavigation) -> Unit = {},
    origin: AssistantOrigin? = null,
    receipt: @Composable () -> Unit = {},
) {
    // Ordinary conversations remain shareable. A deliberately attached metric or a health
    // question acquires the same window privacy owner as the source detail, including retries.
    val scope = rememberCoroutineScope()
    val runtime = vm.localAssistant
    val settings = state.settings
    val conversation by vm.assistantConversation.collectAsState()
    val onDemandOwner = vm.assistantOnDemandOwner.value
    val onDemandState = vm.assistantOnDemand.value?.takeIf { AssistantOnDemand.sheetOwnedBy(onDemandOwner, conversation) }
    var history by remember(conversation) { mutableStateOf<List<AssistantTurn>>(emptyList()) }
    val entityReplays=remember(conversation) {mutableMapOf<String,Pair<AssistantTurn,AssistantEntityClarification.Continuation>>()}
    var entityAwaitingRequest by remember(conversation) {mutableStateOf<AssistantEntityClarification.Continuation?>(null)}
    val savedViewport = remember(conversation) { vm.assistantViewports.load(conversation) }
    // Reprise (règle Claude, AssistantResume) : moins de 30 min ou même journée → la lecture en cours ;
    // nouvelle journée ou plus de 6 h → le bas du fil, avec un repère de jour. La mécanique reste celle de Work.
    val resumePlan = remember(conversation) {
        savedViewport?.takeIf(AssistantViewportPolicy::valid)?.let {
            AssistantResume.plan(java.time.Instant.ofEpochMilli(it.lastSeen), java.time.ZonedDateTime.now(), it.atBottom, it.anchor != null)
        }
    }
    var activeResumePlan by remember(conversation) { mutableStateOf(resumePlan) }
    LaunchedEffect(conversation, resumePlan) {
        // A recent viewport does not consume the temporal note of an interrupted send.
        resumePlan?.contextNoteFr?.let { vm.assistantResumeNote = it }
    }
    val resumeViewport = remember(conversation) {
        AssistantViewportPolicy.restore(savedViewport, System.currentTimeMillis())
            ?.takeIf { resumePlan == null || resumePlan.kind != AssistantResume.Kind.BOTTOM_NEW_DAY }
    }
    // « Revenir à ma lecture » : à la reprise un autre jour, le fil s'ouvre en bas ; la lecture d'hier reste à un geste.
    val returnToReading = remember(conversation) {
        resumePlan?.takeIf { it.kind == AssistantResume.Kind.BOTTOM_NEW_DAY && it.offerReturnToReading }?.let { savedViewport?.anchor }
    }
    var loadedCount by rememberSaveable(conversation) {
        mutableIntStateOf(maxOf(20, (resumeViewport ?: savedViewport?.takeIf { returnToReading != null })?.loadedCount ?: 20))
    }
    var visibleTurns by remember(conversation) { mutableStateOf<Set<String>?>(null) }
    var moreOlderAvailable by remember(conversation) { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var historyVersion by remember(conversation) { mutableStateOf<Pair<Int,Int>?>(null) }
    val turnsVersion by vm.assistantTurns.collectAsState()
    LaunchedEffect(conversation, loadedCount, reload, turnsVersion) {
        val version = reload to turnsVersion
        // Opening an older page only fetches that page. A new/erased/edited turn still
        // reloads the visible history so removed content cannot survive in the UI cache.
        val rows = ArrayList<AssistantTurn>().apply {
            if (historyVersion == version && history.size <= loadedCount) addAll(history)
        }
        var offset = rows.size
        while (offset < loadedCount) {
            val count = minOf(100, loadedCount - offset)
            val page = vm.repo.conversation(conversation, count, offset)
            rows.addAll(0, page); offset += page.size
            if (page.size < count) break
        }
        history = rows
        historyVersion = version
        moreOlderAvailable = rows.size >= loadedCount
    }

    // L'état du modèle est une donnée vivante : une installation qui se termine pendant qu'on
    // discute rend l'Assistant conversant au message suivant.
    val modelStage by runtime.downloadStage.collectAsState()
    val selectedModel by runtime.selected.collectAsState()
    var installed by remember { mutableStateOf(runtime.installed()) }
    LaunchedEffect(modelStage, selectedModel.id) { installed = runtime.installed() }
    val usable = installed && settings.localAssistantEnabled

    // SEC-O1 (AssistantDraftPolicy) : le brouillon vit dans le modèle de vue, jamais dans l'état sauvegardé.
    var text by vm::assistantDraft
    var contextJson by rememberSaveable(conversation) { mutableStateOf<String?>(null) }
    // Relais Work C01 : un contexte temporaire illisible ou devenu incompatible (mise à jour, kind ou métrique
    // inconnus) est abandonné explicitement à la reprise, jamais une cause de plantage ni un contexte élargi.
    val selectedContext=remember(contextJson) { decodeAssistantContext(contextJson) }
    LaunchedEffect(contextJson,selectedContext) { if(contextJson!=null && selectedContext==null) contextJson=null }
    var handledContextRequest by rememberSaveable { mutableLongStateOf(Long.MIN_VALUE) }
    LaunchedEffect(contextRequestId,initialContext) {
        if((initialContext!=null || contextRequestId>0) && handledContextRequest!=contextRequestId) {
            contextJson=initialContext?.let { Codec.json.encodeToString(it) }
            handledContextRequest=contextRequestId
            text=initialPrompt
        }
    }
    var choosingContext by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialPrompt) { if (initialPrompt.isNotBlank() && text.isBlank()) text = initialPrompt }
    // Le tour en cours appartient au modèle de vue : il survit à la sortie de l'écran.
    val pendingUserText by vm.assistantPending.collectAsState()
    val pendingContext by vm.assistantPendingContext.collectAsState()
    // Ralentissements 18/11 : le flux de la réponse n'est lu que dans la bulle qui l'affiche ; chaque fragment ne
    // recompose plus tout l'écran ni les bulles déjà écrites.
    val streamedState = vm.assistantStreamed.collectAsState()
    val failedText by vm.assistantFailed.collectAsState()
    val failedContext by vm.assistantFailedContext.collectAsState()
    val generating = pendingUserText != null
    var privateMessageSent by rememberSaveable(conversation) { mutableStateOf(false) }
    fun privateQuestion(question: String) = AssistantPrivacyPolicy.privateQuestion(question)
    LaunchedEffect(generating, history) { if (!generating && history.isNotEmpty()) privateMessageSent = false }
    val privateContent = privateAssistantScreenContext(selectedContext, state) ||
        privateAssistantScreenContext(initialContext, state) && handledContextRequest != contextRequestId ||
        privateMessageSent || AssistantPrivacyPolicy.visibleHealth(history, visibleTurns) ||
        text.takeIf { it.isNotBlank() }?.let(::privateQuestion) == true ||
        privateAssistantScreenContext(failedContext, state) || failedText?.let(::privateQuestion) == true ||
        privateAssistantScreenContext(pendingContext, state) || pendingUserText?.let(::privateQuestion) == true
    val window=LocalContext.current.healthActivity()?.window
    DisposableEffect(window,privateContent) {
        val release=if(privateContent)HealthWindowPrivacy.acquire(window) else ({})
        onDispose { release() }
    }

    var showConversations by rememberSaveable { mutableStateOf(false) }
    var showAlerts by remember(conversation) { mutableStateOf(false) }
    var alertsOwner by remember(conversation) { mutableStateOf<AssistantInputOwnership.Owner?>(null) }
    var preparingCompletion by remember(conversation) { mutableStateOf(false) }
    var whyTurn by remember(conversation) { mutableStateOf<AssistantPanelItem<AssistantTurn>?>(null) }
    var diagnosticTurn by remember(conversation) { mutableStateOf<AssistantPanelItem<AssistantTurn>?>(null) }
    var review by remember(conversation) { mutableStateOf<Pair<AssistantTurn, AssistantProposal>?>(null) }
    var itineraryReview by remember(conversation) { mutableStateOf<AssistantReviewedIntent<AssistantExecutableIntent.Itinerary>?>(null) }
    var outdoorReview by remember(conversation) { mutableStateOf<AssistantReviewedIntent<AssistantExecutableIntent.Outdoor>?>(null) }
    val openWeekReview = LocalWeekReview.current
    var liveBudgetReview by remember(conversation) { mutableStateOf<AssistantReviewedIntent<AssistantExecutableIntent.LiveBudget>?>(null) }
    var liveAdaptationReview by remember(conversation) { mutableStateOf<AssistantReviewedIntent<AssistantExecutableIntent.LiveAdaptation>?>(null) }
    var liveReplacementReview by remember(conversation) { mutableStateOf<AssistantReviewedIntent<AssistantExecutableIntent.LiveReplacement>?>(null) }
    var shortSessionReview by remember(conversation) { mutableStateOf<AssistantReviewedIntent<AssistantExecutableIntent.ShortSession>?>(null) }
    var nextSessionReview by remember(conversation) { mutableStateOf<AssistantReviewedIntent<AssistantExecutableIntent.NextSession>?>(null) }
    var actionQueue by remember(conversation) { mutableStateOf<AssistantActionQueue?>(null) }
    val intentLeases = remember(conversation) { mutableSetOf<AssistantCommitLease>() }
    DisposableEffect(conversation) {
        onDispose { intentLeases.forEach(vm.repo::closeAssistantCommit); intentLeases.clear() }
    }
    var completing by remember(conversation) { mutableStateOf<AssistantActivityCompletion?>(null) }
    var readinessOpen by remember { mutableStateOf(false) }
    var weeklyBudgetReview by remember(conversation) { mutableStateOf<AssistantWeeklyBudgetReview?>(null) }
    var weeklyBudgetOpening by remember(conversation) { mutableStateOf<Any?>(null) }
    val privateDialog = listOfNotNull(whyTurn?.value, diagnosticTurn?.value, review?.first).any(AssistantPrivacyPolicy::privateTurn) || showAlerts || completing != null
    DisposableEffect(window, privateDialog) {
        val release = if (privateDialog) HealthWindowPrivacy.acquire(window) else ({})
        onDispose { release() }
    }


    fun applyRuntimeSettings() {
        // Lus à chaque tour (voir AppModel.sendToAssistant) et à chaque préparation : changer
        // le profil mémoire ou le processeur dans les Paramètres vaut dès le message suivant.
        runtime.budget = InferenceBudgets.byId(settings.inferenceBudgetId)
        runtime.backendPreference = settings.assistantBackend
    }

    // Opening Assistant observes AICore only. Gemma is never prepared or generated automatically.
    LaunchedEffect(vm) { vm.nanoAssistant.refresh() }

    // Navigate only after the write succeeds and the persisted receipt identifies
    // its exact goal. A matching target time can belong to another distance or goal.
    var awaitingGoalReceipt by remember(conversation) { mutableStateOf<String?>(null) }
    LaunchedEffect(awaitingGoalReceipt, history, state.goals) {
        val pending = awaitingGoalReceipt ?: return@LaunchedEffect
        val saved = history.firstOrNull { it.id == pending && it.conversation == conversation && it.confirmed }
            ?: return@LaunchedEffect
        val goalId = saved.actions.singleOrNull { it.kind == AssistantActions.OPEN_GOAL }?.target
        if (goalId.isNullOrBlank()) {
            // Multiple saved objects keep their own explicit links in the receipt.
            awaitingGoalReceipt = null
            return@LaunchedEffect
        }
        if (state.goals.none { it.id == goalId }) return@LaunchedEffect
        awaitingGoalReceipt = null
        navigate(AssistantNavigation("goal", goalId))
    }

    fun openReview(turn: AssistantTurn, action: AssistantAction, reviewLifecycleEpoch: Long,
        outdoorCurrent: () -> Boolean, isCurrent: () -> Boolean) {
        if (!isCurrent() || vm.assistantPending.value != null) return
        // Bind the own committed child synchronously before any P4 can be opened. A later lock
        // may clear the VM acknowledgement while an already accepted confirmation finishes.
        val queued = actionQueue
        val committed = vm.assistantCommittedTurn.value
        val queuedStep = queued?.steps?.getOrNull(queued.index)
        if (queued != null && queued.stopped == null && queued.childTurnId == null && queued.requestIdentity != null &&
            committed != null && committed.first === queued.requestIdentity && committed.second == turn.id && queuedStep != null &&
            turn.conversation == queued.owner && turn.userText == queued.request(queuedStep) && turn.selectedContext == queued.selector(queuedStep))
            actionQueue = queued.bindCommittedTurn(committed.first, committed.second)
        val reviewRequestToken = vm.assistantStopAction
        scope.launch {
            val lease = vm.repo.beginAssistantCommit(turn.conversation, send = false)
            intentLeases += lease
            var retained = false
            try {
            if (turn.conversation != vm.assistantConversation.value) return@launch
            val rows = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vm.repo.current() }
            val saved = rows.firstOrNull { it.kind == "assistant_turn" && it.entity == turn.id }?.let {
                runCatching { Codec.json.decodeFromString<AssistantTurn>(it.payload) }.getOrNull()
            }
            if (saved == null || saved != turn || saved.conversation != turn.conversation || saved.confirmed || action !in saved.actions ||
                !vm.repo.assistantCommitCurrent(lease) || turn.conversation != vm.assistantConversation.value ||
                vm.assistantPending.value != null || reviewRequestToken !== vm.assistantStopAction || !isCurrent()) return@launch
            val fresh = Snapshot(rows, true)
            val outdoorSource = rows.single { it.kind == "assistant_turn" && it.entity == turn.id }
            val outdoorSettings = rows.singleOrNull { it.kind == "settings" && it.entity == "preferences" }
            val validateOutdoor: suspend () -> Boolean = {
                assistantOutdoorSourceCurrent(vm.repo, outdoorSource, outdoorSettings, lease, outdoorCurrent)
            }
            val world = assistantWorld(fresh, vm.pack, System.currentTimeMillis())
            val structuredAction = action.takeIf { it.target?.startsWith(AssistantStructuredActions.PREFIX) == true }
            val payload = AssistantStructuredActions.decode(structuredAction?.target)
            val correctedAction = action.takeIf { it.target?.startsWith(AssistantProposalCorrections.PREFIX) == true }
            val correctionPayload = AssistantProposalCorrections.decode(correctedAction?.target)
            val resolution = if (correctedAction != null) correctionPayload?.let {
                AssistantProposalCorrections.replay(it, turn, AssistantModelPrivacy.world(world), rows)
            } else if (payload == null) AssistantIntentOrchestrator.resolve(entityReplays[turn.id]?.takeIf {it.first==saved}?.second?.text
                // Recette S21+ (D5) : « Plus court » a été compris avec la boucle du tour précédent ; le bouton la rejoue pareil.
                ?: AssistantOutdoorRequests.followUp(turn.userText, rows.asSequence().filter { it.kind == "assistant_turn" }
                    .mapNotNull { row -> runCatching { Codec.json.decodeFromString<AssistantTurn>(row.payload) }.getOrNull() }
                    .filter { it.conversation == turn.conversation && it.at < turn.at }.maxByOrNull { it.at }?.userText)
                ?: turn.userText,
                AssistantModelPrivacy.world(world), turn.selectedContext) else AssistantStructuredActions.resolve(payload.arguments,
                turn.userText, AssistantModelPrivacy.world(world), turn.selectedContext)
            val bound = action.takeIf { it.target?.startsWith("v11-intent:") == true }
            if (bound != null && bound.target != resolution?.actionBinding() ||
                structuredAction != null && (payload == null || payload.binding != resolution?.actionBinding()) ||
                correctedAction != null && (correctionPayload == null || correctionPayload.binding != resolution?.actionBinding())) {
                vm.message.value = "Le contexte a changé. Demande une nouvelle proposition avant de la vérifier."
                return@launch
            }
            val executable = resolution?.intent?.takeIf { bound != null || payload != null || correctionPayload != null }
            when (executable) {
                is AssistantExecutableIntent.Sequence -> {
                    actionQueue = AssistantActionQueue(turn.conversation, turn.id, AssistantActionSequences.fingerprint(saved), turn.selectedContext,
                        contextRequestId, vm.assistantPresentationEpoch, vm.dataEpoch.value, reviewLifecycleEpoch, contextJson, vm.assistantStopAction,
                        executable.steps, AssistantActionSequences.heads(rows))
                    return@launch
                }
                is AssistantExecutableIntent.Capability -> {
                    val result = CapabilityUi.invoke(executable.request, fresh, vm.pack)
                    presentAssistantCapability(executable.request, result, navigate, openWeekReview,
                        { vm.prepareCapabilityAction(it, turn.id) }, { vm.message.value = it })
                    return@launch
                }
                is AssistantExecutableIntent.Destination -> {
                    val destination = executable.navigation
                    navigate(if (destination.kind == "ambition" && destination.id != null)
                        destination.copy(id = AssistantCreationHandoff.encode(saved, requireNotNull(destination.id))) else destination)
                    return@launch
                }
                is AssistantExecutableIntent.Itinerary -> { itineraryReview = AssistantReviewedIntent(executable, lease, reviewRequestToken, outdoorCurrent, validateOutdoor); retained = true; return@launch }
                is AssistantExecutableIntent.Outdoor -> { outdoorReview = AssistantReviewedIntent(executable, lease, reviewRequestToken, outdoorCurrent, validateOutdoor); retained = true; return@launch }
                is AssistantExecutableIntent.LiveBudget -> { liveBudgetReview = AssistantReviewedIntent(executable, lease, reviewRequestToken); retained = true; return@launch }
                is AssistantExecutableIntent.LiveAdaptation -> { liveAdaptationReview = AssistantReviewedIntent(executable, lease, reviewRequestToken); retained = true; return@launch }
                is AssistantExecutableIntent.LiveReplacement -> { liveReplacementReview = AssistantReviewedIntent(executable, lease, reviewRequestToken); retained = true; return@launch }
                is AssistantExecutableIntent.ShortSession -> { shortSessionReview = AssistantReviewedIntent(executable, lease, reviewRequestToken); retained = true; return@launch }
                is AssistantExecutableIntent.NextSession -> { nextSessionReview = AssistantReviewedIntent(executable, lease, reviewRequestToken); retained = true; return@launch }
                is AssistantExecutableIntent.ProgramChange -> { vm.prepareAssistantProgramChange(executable.expected, executable.after, turn.id); return@launch }
                is AssistantExecutableIntent.GoalTarget -> { vm.prepareAssistantGoalTarget(executable.expected, executable.target, turn.id); return@launch }
                is AssistantExecutableIntent.CompositeTarget -> {
                    val review = try {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            vm.repo.assistantCompositeTargetReview(executable.expected, executable.selection,
                                executable.target, vm.pack)
                        }
                    } catch (rejected: IllegalArgumentException) {
                        vm.message.value = rejected.message ?: "Relis cette cible dans le programme."
                        return@launch
                    }
                    if (!vm.repo.assistantCommitCurrent(lease) || turn.conversation != vm.assistantConversation.value ||
                        vm.assistantPending.value != null || reviewRequestToken !== vm.assistantStopAction || !isCurrent()) return@launch
                    vm.prepareAssistantCompositeTarget(review, turn.id)
                    return@launch
                }
                is AssistantExecutableIntent.ActivityMove -> { vm.prepareAssistantActivityMove(executable.expected, executable.at, executable.zone, turn.id); return@launch }
                is AssistantExecutableIntent.RestToday -> { vm.prepareAssistantRestToday(turn.id); return@launch }
                null -> Unit
            }
            val selected=CapabilitySelection.deterministic(turn.userText,world,emptyList())
            if(selected?.value is CapabilityValue.WeekPlan) { vm.prepareCapabilityAction(CapabilityRequest.AdoptWeek,turn.id); return@launch }
            (selected?.value as? CapabilityValue.WeeklyBudget)?.let { vm.prepareCapabilityAction(CapabilityRequest.ReplaceWeeklyBudget(it.minutes),turn.id); return@launch }
            val change=selected?.value as? CapabilityValue.GoalChange
            if(change!=null) {
                val request=if(change.operation=="complete_goal") CapabilityRequest.CompleteGoal(change.before.id)
                    else CapabilityRequest.ExtendGoalDeadline(change.before.id,requireNotNull(change.after.deadline))
                vm.prepareCapabilityAction(request,turn.id); return@launch
            }
            val cancellation=selected?.value as? CapabilityValue.PlannedCancellation
            val pause=(selected?.value as? CapabilityValue.Draft)?.proposal?.intents?.singleOrNull() as? AssistantIntent.GoalIdUpdate
            if(cancellation!=null) { vm.prepareCapabilityAction(CapabilityRequest.CancelPlannedActivity(cancellation.activity.id),turn.id); return@launch }
            if(pause!=null && pause.status==GoalStatus.PAUSED) { vm.prepareCapabilityAction(CapabilityRequest.PauseGoal(pause.id),turn.id); return@launch }
            val proposal = runCatching { assistantProposalFor(vm.repo, fresh, vm.pack, turn) }.getOrNull()
            if (proposal == null || proposal.intents.isEmpty()) vm.message.value = "Rien à enregistrer pour ce message."
            else review = turn to proposal
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
              catch (_: Exception) { vm.message.value = "La proposition ne peut pas être relue pour le moment." }
            finally { if (!retained) { vm.repo.closeAssistantCommit(lease); intentLeases -= lease } }
        }
    }

    // A system keyboard may finish dictation after this editor has moved to another owner.
    // Tickets remain in RAM; old InputConnections and queued buttons can neither fill nor send.
    val inputLifecycle = LocalLifecycleOwner.current.lifecycle
    val focusManager = LocalFocusManager.current
    val inputOwnership = remember(vm, inputLifecycle, focusManager) { AssistantInputOwnership() }
    val inputDataEpoch by vm.dataEpoch.collectAsState()
    val inputPolicyEpoch by vm.cloudPreferences.changes.collectAsState()
    var inputLifecycleEpoch by remember(vm, inputLifecycle) { mutableLongStateOf(0L) }
    val rootInputEnabled = LocalAssistantInputEnabled.current
    val rootSurfaceActive = LocalAssistantSurfaceActive.current
    val rootContextRequest = LocalAssistantContextRequest.current
    val lockControls by rememberUpdatedState(LocalAppLock.current)
    fun inputSurfaceActive(): Boolean = rootInputEnabled() && lockControls?.state?.locked != true && rootSurfaceActive() && !choosingContext && !showConversations && !showAlerts &&
        whyTurn == null && diagnosticTurn == null && review == null && itineraryReview == null && outdoorReview == null &&
        liveBudgetReview == null && liveAdaptationReview == null && liveReplacementReview == null &&
        shortSessionReview == null && nextSessionReview == null && completing == null && weeklyBudgetReview == null &&
        !readinessOpen && !(vm.assistantOnDemand.value != null &&
            AssistantOnDemand.sheetOwnedBy(vm.assistantOnDemandOwner.value, vm.assistantConversation.value))
    // Message action rows may skip recomposition and keep an old callback; route them to the latest
    // perform (its own live checks still apply). Input/IME callbacks keep their per-render tickets.
    val performLatest = remember { arrayOfNulls<(AssistantAction, AssistantTurn) -> Unit>(1) }
    val stablePerform: (AssistantAction, AssistantTurn) -> Unit = remember { { a, t -> performLatest[0]?.invoke(a, t) } }
    // A row that skipped recomposition may legitimately keep a callback from the same lifecycle
    // epoch; it must not outlive a lifecycle event (stop/resume/destroy). Anchoring the emitting
    // epoch here rejects a queued click replayed after that event, before any consent screen
    // can be opened by a callback the person can no longer see the origin of.
    val actionRowPerform: (AssistantAction, AssistantTurn) -> Unit = remember(inputLifecycleEpoch) {
        val emittedLifecycleEpoch = inputLifecycleEpoch
        { a, t -> if (inputLifecycleEpoch == emittedLifecycleEpoch) stablePerform(a, t) }
    }
    fun currentInputOwner() = AssistantInputOwnership.Owner(vm.assistantConversation.value, vm.assistantPresentationEpoch,
        vm.dataEpoch.value, rootContextRequest?.invoke() ?: contextRequestId, handledContextRequest, contextJson,
        inputLifecycleEpoch, vm.assistantStopAction, inputSurfaceActive(), vm.cloudPreferences.changes.value)
    val renderedInputOwner = AssistantInputOwnership.Owner(conversation, vm.assistantPresentationEpoch, inputDataEpoch,
        contextRequestId, handledContextRequest, contextJson, inputLifecycleEpoch,
        vm.assistantStopAction, inputSurfaceActive(), inputPolicyEpoch)
    val inputTicket = inputOwnership.acquire(renderedInputOwner)
    val requestStopAction = vm.assistantStopAction
    val renderedFailedText = failedText
    val renderedFailedContext = failedContext
    fun currentInput(): Boolean = inputOwnership.current(inputTicket, currentInputOwner(),
        rootInputEnabled() && lockControls?.state?.locked != true && inputLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            ((initialContext == null && contextRequestId == 0L) || handledContextRequest == contextRequestId))
    var entityAwaiting by remember(conversation) { mutableStateOf<Any?>(null) }
    var entityClarification by remember(conversation) { mutableStateOf<Pair<AssistantEntityClarificationPending,AssistantInputOwnership.Owner>?>(null) }
    var entityChoosing by remember(conversation) { mutableStateOf<Any?>(null) }
    val entityCommitted by vm.assistantCommittedTurn.collectAsState()
    val entityPrivate=entityClarification?.first?.options?.any {option->when(option.kind) {
        AssistantEntityClarification.Kind.GOAL->state.goals.singleOrNull {it.id==option.id}?.let(AssistantModelPrivacy::goalContainsHealth)==true
        AssistantEntityClarification.Kind.PROGRAM->state.goalPrograms.singleOrNull {it.id==option.id}?.let {AssistantProgramChanges.privateProgram(it,state.goals)}==true
    }}==true
    DisposableEffect(window,entityPrivate) {
        val release=if(entityPrivate)HealthWindowPrivacy.acquire(window) else ({})
        onDispose {release()}
    }
    fun clarificationOwner() = currentInputOwner().copy(surfaceActive=false,request=null)
    val renderedClarificationOwner=clarificationOwner()
    LaunchedEffect(renderedClarificationOwner.presentationEpoch,renderedClarificationOwner.dataEpoch,
        renderedClarificationOwner.policyEpoch,renderedClarificationOwner.contextRequest,renderedClarificationOwner.context) {
        entityReplays.clear()
    }
    LaunchedEffect(history,entityCommitted,entityAwaiting,renderedClarificationOwner) {
        entityClarification?.takeIf {it.second!=clarificationOwner()}?.let {entityClarification=null}
        val ack=entityCommitted ?: return@LaunchedEffect
        if(entityAwaiting==null || ack.first!==entityAwaiting)return@LaunchedEffect
        val source=history.lastOrNull()?.takeIf {it.id==ack.second} ?: return@LaunchedEffect
        entityAwaiting=null
        val continuation=entityAwaitingRequest
        continuation?.let {entityReplays[source.id]=source to it}
        entityAwaitingRequest=null
        if(currentInput()) {
            val candidate=AssistantEntityClarificationPending.prepare(source,AssistantModelPrivacy.world(assistantWorld(state,vm.pack,System.currentTimeMillis())),state.entries,continuation)
            entityClarification=candidate?.let {it to clarificationOwner()}
        }
    }
    fun weeklyBudgetOwnerCurrent(owner:AssistantInputOwnership.Owner)=
        currentInputOwner().copy(surfaceActive=false)==owner && rootInputEnabled() && rootSurfaceActive() &&
            lockControls?.state?.locked!=true && inputLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    fun completionOwnerCurrent(owner: AssistantInputOwnership.Owner) =
        currentInputOwner().copy(surfaceActive = false) == owner && rootInputEnabled() && rootSurfaceActive() &&
            lockControls?.state?.locked != true && inputLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    // The form keeps its private draft while paused. JournalGestureAuthority owns stale gestures;
    // its accepted receipt is delivered after RESUMED instead of cancelling a completed write.
    fun completionFormOwnerCurrent(owner: AssistantInputOwnership.Owner) =
        currentInputOwner().copy(surfaceActive = false, lifecycleEpoch = 0) == owner.copy(lifecycleEpoch = 0) && rootSurfaceActive()
    fun openCompletion(expected: Activity) {
        val owner = alertsOwner ?: return
        if (!showAlerts || preparingCompletion || !completionOwnerCurrent(owner)) return
        preparingCompletion = true
        scope.launch {
            val lease = vm.repo.beginAssistantCommit(owner.conversation, send = false)
            var retained = false
            try {
                val rows = withContext(Dispatchers.IO) { vm.repo.current() }
                if (!showAlerts || !completionOwnerCurrent(owner) || !vm.repo.assistantCommitCurrent(lease)) return@launch
                val fresh = Snapshot(rows, true)
                val actual = fresh.activities.singleOrNull { it.id == expected.id }
                require(actual != null && actual == expected && actual.state == ActivityState.PLANNED) {
                    "Cette activité prévue a changé. Relis sa version actuelle avant de saisir le réalisé."
                }
                val zone = fresh.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id
                val draft = PlannedActivityRealization.prepare(requireNotNull(actual), System.currentTimeMillis(), zone)
                completing = AssistantActivityCompletion(draft, owner, lease)
                intentLeases += lease
                showAlerts = false
                retained = true
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (completionOwnerCurrent(owner)) vm.message.value = "Cette activité prévue doit être relue. Aucune réalisation n’a été enregistrée."
            } finally {
                preparingCompletion = false
                if (!retained) vm.repo.closeAssistantCommit(lease)
            }
        }
    }
    DisposableEffect(inputOwnership, inputLifecycle, focusManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (inputOwnership.isOpen() && event in setOf(Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY, Lifecycle.Event.ON_RESUME)) {
                inputOwnership.invalidate()
                entityReplays.clear()
                inputLifecycleEpoch++
                if (event != Lifecycle.Event.ON_RESUME) focusManager.clearFocus(force = true)
            }
        }
        inputLifecycle.addObserver(observer)
        onDispose { inputLifecycle.removeObserver(observer); inputOwnership.close() }
    }

    val guardedOrigin = origin?.copy(back = { if (currentInput()) origin.back() })
    guardedOrigin?.let { androidx.activity.compose.BackHandler(onBack = it.back) }

    // Bind queued actions to the conversation rendered by this composition.
    val requestConversation = conversation
    val requestContextOwner = handledContextRequest
    val requestContextJson = contextJson
    fun send(prompt: String, selection: AssistantContextSelection? = selectedContext): Boolean {
        if (prompt.isBlank() || generating || !currentInput()) return false
        // The effect or picker can replace the live input before this queued action is delivered.
        if (handledContextRequest != requestContextOwner || contextJson != requestContextJson ||
            (initialContext != null || contextRequestId > 0) && handledContextRequest != contextRequestId) return false
        val clarification=entityClarification
        if(clarification!=null) {
            if(entityChoosing!=null)return false
            val (pending,owner)=clarification
            if(owner!=clarificationOwner()) {entityClarification=null;return false}
            val chosen=AssistantEntityClarification.choose(prompt,pending.options,selection)
            if(chosen!=null) {
                val choiceDraft=text
                val choosingToken=Any()
                entityChoosing=choosingToken
                scope.launch {
                    val lease=vm.repo.beginAssistantCommit(requestConversation, send = false)
                    try {
                        val rows=withContext(Dispatchers.IO) {vm.repo.current()}
                        require(entityClarification===clarification && owner==clarificationOwner() && currentInput()) {"Le contexte de ce choix a changé."}
                        require(AssistantEntityClarificationPending.refusal(vm.repo,pending.source,lease,requestConversation)==null &&
                            AssistantActionSequences.heads(rows)==pending.heads) {"La demande ou ses sources ont changé ; reformule-la dans leur état actuel."}
                        val fresh=Snapshot(rows,true)
                        val resumed=requireNotNull(pending.continuation.resume(pending.request,chosen.id,AssistantActionSequences.heads(rows)))
                        val world=AssistantModelPrivacy.world(assistantWorld(fresh,vm.pack,System.currentTimeMillis()))
                        val resolution=AssistantIntentOrchestrator.resolve(resumed.text,world,null)
                        val next=AssistantEntityClarificationPending.prepare(pending.source,world,rows,resumed)
                        require(resolution?.intent!=null || next!=null) {resolution?.explanation ?: "Cette demande doit encore être précisée ; aucune action n’est préparée."}
                        if(entityClarification!==clarification || owner!=clarificationOwner() || !currentInput() || text!=choiceDraft)return@launch
                        if(vm.sendToAssistant(prompt,fresh,requestConversation,null,clarificationSource=pending.source,clarificationRequest=resumed.text)) {
                            entityAwaiting=vm.assistantRequestIdentity
                            entityAwaitingRequest=resumed
                            entityClarification=null
                            if(text==prompt)text=""
                            contextJson=null
                            inputOwnership.invalidate()
                        }
                    } catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
                    catch(rejected:IllegalArgumentException) {if(owner==clarificationOwner())vm.message.value=rejected.message}
                    catch(_:Exception) {if(owner==clarificationOwner())vm.message.value="Le choix ne peut pas être relu. Aucune proposition n’a été reprise."}
                    finally {vm.repo.closeAssistantCommit(lease);AssistantPanelCallbacks(choosingToken,{entityChoosing}).run {entityChoosing=null}}
                }
                return false // preserve the voluntary draft until asynchronous admission succeeds
            }
            val freshCommand=Regex("^(?:mets|passe|suspends|pause|termine|prolonge|modifie|change|ajuste|prepare|cree|deplace|annule|ouvre|reprends|renomme)\\b")
                .containsMatchIn(AssistantRequestModes.commandText(prompt))
            if(!freshCommand) {
                vm.message.value="Choisis un numéro ou le nom exact dans la question. Un simple accord ne sélectionne aucune cible."
                return false
            }
            entityClarification=null // a genuinely new instruction does not inherit the old question
        }
        if (!vm.sendToAssistant(prompt, state, requestConversation, selection)) return false
        entityAwaiting=vm.assistantRequestIdentity
        entityAwaitingRequest=null
        inputOwnership.invalidate()
        if(privateAssistantScreenContext(selection, state) || privateQuestion(prompt))privateMessageSent=true
        contextJson=null
        return true
    }

    fun openCatalog(kind:String,id:String?=null) {
        val result=CapabilityUi.open(kind,id,vm.state.value,vm.pack,navigate)
        if(!result.succeeded)vm.message.value=result.message
    }

    fun perform(action: AssistantAction, turn: AssistantTurn) {
        // A queued receipt action still belongs to its rendered thread after the VM switches.
        if (conversation != vm.assistantConversation.value || turn.conversation != conversation) return
        when (action.kind) {
            AssistantActions.REVIEW -> {
                val owner = currentInputOwner().copy(surfaceActive = false)
                openReview(turn, action, inputLifecycleEpoch, outdoorCurrent = {
                    currentInputOwner().copy(surfaceActive = false) == owner && rootInputEnabled() && rootSurfaceActive() &&
                        lockControls?.state?.locked != true && inputLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                }, isCurrent = { currentInput() })
            }
            AssistantActions.ASK -> {
                if (action.target?.startsWith(AssistantLiveBudget.CHOICE_PREFIX) != true) send(action.target ?: action.label)
                else scope.launch {
                    val lease = vm.repo.beginAssistantCommit(conversation, send = false)
                    try {
                        val choice = requireNotNull(AssistantLiveBudget.decodeChoice(action.target)) { "Ce choix de durée n’est plus lisible." }
                        val fresh = withContext(Dispatchers.IO) { Snapshot(vm.repo.current(), true) }
                        val stored = fresh.entries.filter { it.kind == "assistant_turn" && it.entity == turn.id }.singleOrNull()?.let {
                            runCatching { Codec.json.decodeFromString(AssistantTurn.serializer(), it.payload) }.getOrNull()
                        }
                        val source = fresh.sessions.singleOrNull { it.id == choice.sessionId && it.finished == null }
                        require(conversation == vm.assistantConversation.value && vm.repo.assistantCommitCurrent(lease) &&
                            stored?.conversation == conversation && stored?.actions?.contains(action) == true &&
                            AssistantLiveBudget.matchesChoice(choice, source)) {
                            "La séance ou cette demande a changé. Demande à nouveau une réduction de la suite."
                        }
                        if (!send(choice.prompt, AssistantContextSelection("session", choice.sessionId)))
                            vm.message.value = "Le contexte ou la demande en cours a changé. Relis le choix de durée avant de l’envoyer."
                    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                      catch (rejected: IllegalArgumentException) { vm.message.value = rejected.message }
                      catch (_: Exception) { vm.message.value = "Ce choix ne peut pas être relu. Réessaie depuis la séance actuelle." }
                    finally { vm.repo.closeAssistantCommit(lease) }
                }
            }
            AssistantActions.OPEN_ON_DEMAND -> {
                val latest = history.lastOrNull { item -> item.actions.any { it.kind == AssistantActions.OPEN_ON_DEMAND } }
                if (latest?.id != turn.id) vm.message.value = "Cette demande a été remplacée. Ouvre la proposition la plus récente."
                else {
                    val decoded = AssistantOnDemand.decode(action.target)
                    if (decoded == null) vm.closeAssistantOnDemand()
                    else vm.openAssistantOnDemand(conversation, decoded)
                }
            }
            AssistantActions.OPEN_WEEKLY_BUDGET -> {
                if(!currentInput())return
                val owner=currentInputOwner().copy(surfaceActive=false)
                val opening=Any()
                weeklyBudgetOpening=opening
                scope.launch {
                    val lease=vm.repo.beginAssistantCommit(conversation, send = false)
                    try {
                        val budget=vm.repo.weeklyBudgetState()
                        if(weeklyBudgetOpening!==opening || !weeklyBudgetOwnerCurrent(owner))return@launch
                        val rows=withContext(Dispatchers.IO) {vm.repo.current()}
                        val saved=rows.singleOrNull {it.kind=="assistant_turn" && it.entity==turn.id && !it.deleted}
                            ?.let {runCatching {Codec.json.decodeFromString(AssistantTurn.serializer(),it.payload)}.getOrNull()}
                        if(weeklyBudgetOpening!==opening || !weeklyBudgetOwnerCurrent(owner) || !vm.repo.assistantCommitCurrent(lease) || saved==null || saved!=turn || action !in saved.actions)return@launch
                        weeklyBudgetReview=AssistantWeeklyBudgetReview(com.programmesport.experience.planning.WeeklyBudget2027(budget.minutes.orEmpty()),owner,turn,action)
                    } catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
                    catch(_:Exception) {
                        if(weeklyBudgetOpening===opening && weeklyBudgetOwnerCurrent(owner))vm.message.value="Le budget ne peut pas être relu. Aucune proposition préparée."
                    } finally {
                        vm.repo.closeAssistantCommit(lease)
                        AssistantPanelCallbacks(opening,{weeklyBudgetOpening}).run {weeklyBudgetOpening=null}
                    }
                }
            }
            AssistantActions.OPEN_COACH -> openCatalog("coach")
            AssistantActions.OPEN_GOAL -> openCatalog("goal",action.target)
            AssistantActions.OPEN_PROGRAM -> openCatalog("program",action.target)
            AssistantActions.OPEN_ACTIVITY -> navigate(AssistantNavigation("activity",action.target))
            AssistantActions.OPEN_OBSERVATION -> navigate(AssistantNavigation("observation",action.target))
            AssistantActions.OPEN_PAIN -> navigate(AssistantNavigation("pain",action.target))
            AssistantActions.CONFIGURE -> navigate(AssistantNavigation("assistant-settings"))
            AssistantActions.OPEN_ROUTES -> {
                // Une carte d'itinéraire du fil : ouvrir CETTE proposition, pas la dernière liste.
                action.target?.let { target ->
                    val known = vm.routeController.state.value.routes.firstOrNull { it.id == target.substringBefore("#") }
                    if (known != null) vm.routeController.select(known)
                    else AssistantRouteMemory.byTurn[turn.id]?.let { all ->
                        // Étapes calculées hors du planificateur (trek) : on montre le trek entier, l'étape touchée sélectionnée.
                        val shown = all.mapNotNull(AssistantRouteMemory::asRoute)
                        // Lieux de trouver_lieux (un seul point) : la liste du planificateur, prête à choisir.
                        val places = all.filter { it.points.size == 1 }.sortedBy { if (it.id == target) 0 else 1 }.map { com.programmesport.PlaceResult(it.titleFr, it.points.first(), kind = it.practiceFr) }
                        if (shown.isEmpty() && places.isNotEmpty()) vm.routeController.showPlaces(places)
                        if (shown.isNotEmpty()) {
                            vm.routeController.showImported(shown)
                            shown.firstOrNull { it.id == target }?.let(vm.routeController::select)
                        }
                    }
                }
                navigate(AssistantNavigation("routes"))
            }
            AssistantActions.OPEN_AMBITION -> action.target?.let { phrase ->
                if (currentInput()) navigate(AssistantNavigation("ambition", AssistantCreationHandoff.encode(turn, phrase)))
            }
            AssistantActions.REST_TODAY -> {
                val zone = java.time.ZoneId.of(state.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
                if (java.time.Instant.ofEpochMilli(turn.at).atZone(zone).toLocalDate() != java.time.LocalDate.now(zone))
                    vm.message.value = "Cette proposition concerne un autre jour. Demande le repos pour aujourd’hui."
                else vm.prepareAssistantRestToday(turn.id)
            }
        }
    }

    val destination by vm.assistantDestination.collectAsState()
    LaunchedEffect(destination) {
        val target=destination ?: return@LaunchedEffect
        vm.assistantDestination.value=null
        openCatalog(target.kind,target.id)
    }

    // « Oui » à la proposition précédente : l'action acceptée s'exécute, sur le tour qui la portait.
    val accepted by vm.assistantAccepted.collectAsState()
    LaunchedEffect(accepted) {
        val (action, owner) = accepted ?: return@LaunchedEffect
        vm.assistantAccepted.value = null
        perform(action, owner)
    }

    // Disponibilité du modèle (WC-G46-AI-01) : phases distinctes, preuves de cette session seulement.
    val readiness = assistantReadiness(vm, settings, generating, if (usable) selectedModel.title else null)

    val conflicts = state.activities.count { it.reviewState == ReviewState.TO_REVIEW } +
        state.activities.count { it.state == ActivityState.PLANNED }

    val navigation: @Composable (Boolean) -> Unit = { compact ->
        AssistantTopBar(
            onSubtitle = { if (currentInput()) readinessOpen = true },
            responderPicker = { AssistantResponderPicker(vm, enabled = !generating) },
            dismiss = { if (currentInput()) dismiss() },
            onNewConversation = {
                if (!generating && currentInput()) { vm.newAssistantConversation(); text = ""; vm.assistantFailed.value = null }
            },
            onOpenConversations = { if (!generating && currentInput()) showConversations = true },
            onOpenSettings = { if (currentInput()) navigate(AssistantNavigation("assistant-settings")) },
            alertCount = conflicts,
            onOpenAlerts = { if (currentInput()) {
                alertsOwner = currentInputOwner().copy(surfaceActive = false)
                showAlerts = true
            } },
        )
        // Returning to the source is navigation, not conversation content. Keep the
        // existing action available when a long answer disposes the lazy header.
        origin?.let { AssistantOriginBanner(it, showReturn = !compact) }
        if (initialContext?.healthMetric != null) TextButton(dismiss, Modifier.testTag("assistant-return-health")) {
            Text("Retour à la mesure et à sa source")
        }
    }
    AssistantConversationLayout(navigation = navigation, conversation = { threadModifier, scrollingNavigation ->
        key(conversation) { ChatThread(
            history = history,
            pendingUserText = pendingUserText,
            generating = generating,
            streamed = "",
            streamedText = remember(streamedState) { { streamedState.value } },
            failedText = failedText,
            moreOlderAvailable = moreOlderAvailable,
            diagnostics = settings.developerDiagnosticsEnabled,
            onLoadOlder = { loadedCount += 20 },
            onRetry = {
                if (currentInput() && renderedFailedText != null && vm.assistantFailed.value == renderedFailedText &&
                    vm.assistantFailedContext.value == renderedFailedContext &&
                    vm.sendToAssistant(renderedFailedText, state, requestConversation, renderedFailedContext)) {
                    inputOwnership.invalidate()
                    if (privateAssistantScreenContext(renderedFailedContext, state) || privateQuestion(renderedFailedText)) privateMessageSent = true
                }
            },
            onAction = actionRowPerform.also { performLatest[0] = ::perform },
            onWhy = { whyTurn = AssistantPanelItem(it) },
            onDiagnostic = { diagnosticTurn = AssistantPanelItem(it) },
            onSuggestion = { send(it) },
            modifier = threadModifier,
            header = {
                if (scrollingNavigation) navigation(true)
                WeekReviewEntry()
                if (readiness.banner) ReadinessBanner(readiness, { navigate(AssistantNavigation("assistant-settings")) }) { readinessOpen = true }
                activeResumePlan?.takeIf { it.kind == AssistantResume.Kind.BOTTOM_NEW_DAY && history.isNotEmpty() }?.let { plan ->
                    Text(listOfNotNull(plan.dayMarkerFr, plan.gapFr).joinToString(" · "),
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).testTag("assistant-resume-day"),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
                    TextButton({if(currentInput())choosingContext=true},enabled=!generating,modifier=Modifier.testTag("assistant-add-context")) { Text(if(selectedContext==null) "+ Contexte" else "Changer") }
                    selectedContext?.let { selection->
                        val label=AssistantSelectedContext.resolve(selection,assistantWorld(state,vm.pack,System.currentTimeMillis())).label
                        Text(label,Modifier.weight(1f).testTag("assistant-selected-context"),style=MaterialTheme.typography.labelMedium,maxLines=2)
                        TextButton({if(currentInput())contextJson=null},enabled=!generating) { Text("Retirer") }
                    }
                }
            },
            welcome = com.programmesport.experience.assistant.AssistantWelcome.scene(
                hasJournal = state.activities.isNotEmpty() || state.goals.isNotEmpty(), healthAccess = settings.assistantHealthAccess),
            returnToReading = returnToReading,
            resumeViewport = resumeViewport,
            resumeAfterLongAbsence = savedViewport != null && resumeViewport == null,
            onResumePlan = { plan -> activeResumePlan = plan; vm.assistantResumeNote = plan.contextNoteFr },
            onViewport = { vm.assistantViewports.save(conversation, it) },
            onVisibleTurns = { visibleTurns = it },
            onStop = { if (currentInput()) requestStopAction() },
        ) }
    }, composer = { maxInputHeight, compact ->
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Keep the named return outside the transcript without taking the input's width.
            // Very low viewports retain the compact navigation target and room for a draft.
            val separateReturn = compact && origin != null && maxHeight >= 200.dp
            Column {
                if (separateReturn) AssistantOriginReturnChip(requireNotNull(guardedOrigin))
                // The receipt reserves space above input, inside the existing IME boundary.
                receipt()
                entityClarification?.let { (question,owner) ->
                    val choiceLabels=remember(question,state.entries) {
                        if(question.heads!=AssistantActionSequences.heads(state.entries))question.options.map {null}
                        else {
                            val world=assistantWorld(state,vm.pack,System.currentTimeMillis())
                            question.options.map {AssistantEntityChoicePresentation.read(it,world,sourceCurrent=true)}
                        }
                    }
                    // Measure the reply editor first. The scrollable choices use only the
                    // remaining height, including when the keyboard shortens the viewport.
                    Surface(tonalElevation=2.dp,modifier=Modifier.weight(1f,fill=false).fillMaxWidth().testTag("assistant-entity-clarification")) {
                        Column(Modifier.heightIn(max=220.dp).verticalScroll(rememberScrollState()).padding(12.dp)) {
                            Text("Quelle cible pour cette demande ?",style=MaterialTheme.typography.titleSmall)
                            Text(question.continuation.original)
                            Text("À préciser : ${question.request.clause}",modifier=Modifier.testTag("assistant-entity-clause"))
                            Text("Choisis un numéro ou un nom exact. La demande sera relue ; chaque action gardera sa confirmation.")
                            question.options.forEachIndexed {index,_->
                                val label=choiceLabels[index]
                                TextButton(enabled=label!=null && entityChoosing==null && !generating,
                                    onClick=AssistantPanelCallbacks(question,{entityClarification?.first},{owner==clarificationOwner() && currentInput()}).action {send("${index+1}")},
                                    modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("assistant-entity-choice-${index+1}")) {
                                    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.Start) {
                                        Text("${index+1}. ${label?.titleFr ?: "Cible à relire"}")
                                        label?.let {Text(it.detailFr,style=MaterialTheme.typography.bodySmall)}
                                    }
                                }
                            }
                            TextButton(onClick=AssistantPanelCallbacks(question,{entityClarification?.first},{owner==clarificationOwner() && currentInput()}).action {entityClarification=null},modifier=Modifier.testTag("assistant-entity-choice-cancel")) {Text("Annuler la reprise")}
                        }
                    }
                }
                actionQueue?.let { shown -> AssistantActionQueueHost(vm, state, shown, { actionQueue },
                    { expected, replacement -> if (actionQueue === expected) actionQueue = replacement },
                    { (rootContextRequest?.invoke() ?: contextRequestId) == shown.contextRequest &&
                        inputLifecycleEpoch == shown.lifecycleEpoch &&
                        contextJson == shown.screenContext && inputSurfaceActive() &&
                        inputLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }) }
                val renderedDraft = text
                key(inputTicket) {
                Composer(
                    maxInputHeight = maxInputHeight,
                    compact = compact,
                    leadingAction = if (compact && origin != null && !separateReturn) ({
                        IconButton(requireNotNull(guardedOrigin).back, Modifier.testTag("assistant-origin-back")) {
                            Icon(SportIcons.Back, contentDescription = "Revenir à ${origin.titleFr}")
                        }
                    }) else null,
                    text = text,
                    onTextChange = { if (currentInput()) text = it.take(4000) },
                    generating = generating,
                    onSend = {
                        if (currentInput() && text == renderedDraft) {
                            val toSend = renderedDraft.trim()
                            if (toSend.isNotBlank() && send(toSend)) text = ""
                        }
                    },
                    onStop = { if (currentInput()) requestStopAction() },
                )
                }
            }
        }
    })

    if(choosingContext) AssistantContextPicker(state,{choosingContext=false}) { contextJson=Codec.json.encodeToString(it);choosingContext=false }
    val privateDomainFacts = state.pain.any { it.status != "resolved" } || state.activities.any { activity ->
        ActivityFacts.isTrainingInput(activity) && (AssistantModelPrivacy.containsHealth(activity) ||
            activity.sets.any { it.context in setOf("pain", "illness") })
    }
    outdoorReview?.let { reviewed ->
        val request = reviewed.intent
        key(requestConversation, reviewed) {
            AssistantIntentReviewLease(vm, requestConversation, reviewed.lease, { if (outdoorReview === reviewed) outdoorReview = null }, requestToken = reviewed.requestToken) { isCurrent ->
                AssistantOutdoorPreparation(request, vm.routeController, { if (outdoorReview === reviewed) outdoorReview = null },
                    { navigate(AssistantNavigation("routes")) }, { isCurrent() && reviewed.outdoorCurrent?.invoke() != false },
                    onSelectedRequest = { routeRequest, label -> vm.routePlannerPrivateDraft.offerAssistantRequest(routeRequest, label, vm.routeController) },
                    validate = reviewed.validateOutdoor ?: { false })
            }
        }
    }
    itineraryReview?.let { reviewed ->
        key(requestConversation, reviewed) {
            AssistantIntentReviewLease(vm, requestConversation, reviewed.lease, { if (itineraryReview === reviewed) itineraryReview = null }, requestToken = reviewed.requestToken) { isCurrent ->
                AssistantItineraryPreparation(reviewed.intent.request, vm.routeController, { if (itineraryReview === reviewed) itineraryReview = null },
                    { navigate(AssistantNavigation("routes")) }, { isCurrent() && reviewed.outdoorCurrent?.invoke() != false },
                    { routeRequest, label -> vm.routePlannerPrivateDraft.offerAssistantRequest(routeRequest, label, vm.routeController) }, validate = reviewed.validateOutdoor ?: { false })
            }
        }
    }
    liveBudgetReview?.let { reviewed ->
        val panel=AssistantPanelCallbacks(reviewed,{ liveBudgetReview })
        val dismissPanel=panel.action { liveBudgetReview=null }
        val request = reviewed.intent
        // Freeze the admitted source. The sheet owns CAS and its successful edit changes the live digest
        // before its saved callback; replacing the source here would mislabel our own commit as stale.
        val session = remember(requestConversation, reviewed) {
            state.live?.takeIf { it.id == request.sessionId && AssistantLiveBudget.binding(it) == request.sessionBinding }
        }
        if (session != null) key(requestConversation, reviewed) {
            AssistantIntentReviewLease(vm, requestConversation, reviewed.lease, dismissPanel, privateData = true, requestToken = reviewed.requestToken) { isCurrent ->
                LiveBudgetAdaptationSheet(vm, session, request.minutes, request.basis,
                    dismiss = dismissPanel, isCurrent = {panel.isCurrent() && isCurrent()})
            }
        } else LaunchedEffect(reviewed) {
            vm.repo.closeAssistantCommit(reviewed.lease)
            panel.run { liveBudgetReview=null; vm.message.value="La séance a changé. Demande à nouveau une réduction de la suite." }
        }
    }
    liveAdaptationReview?.let { reviewed ->
        val panel=AssistantPanelCallbacks(reviewed,{ liveAdaptationReview })
        val dismissPanel=panel.action { liveAdaptationReview=null }
        val request = reviewed.intent
        val session = state.live?.takeIf { it.id == request.sessionId }
        if (session != null) key(requestConversation, reviewed) {
            AssistantIntentReviewLease(vm, requestConversation, reviewed.lease, dismissPanel,
                privateData = privateDomainFacts || session.actual.any { it.context in setOf("pain", "illness") }, requestToken = reviewed.requestToken) { isCurrent ->
                LiveAdaptationSheet(vm, session, request.signal, dismissPanel, isCurrent = {panel.isCurrent() && isCurrent()})
            }
        }
        else LaunchedEffect(reviewed) {
            vm.repo.closeAssistantCommit(reviewed.lease)
            panel.run { liveAdaptationReview=null; vm.message.value="Cette séance n’est plus en cours." }
        }
    }
    liveReplacementReview?.let { reviewed ->
        val panel=AssistantPanelCallbacks(reviewed,{ liveReplacementReview })
        val dismissPanel=panel.action { liveReplacementReview=null }
        val request = reviewed.intent
        val session = state.live?.takeIf { it.id == request.sessionId }
        if (session != null) key(requestConversation, reviewed) {
            AssistantIntentReviewLease(vm, requestConversation, reviewed.lease, dismissPanel,
                privateData = privateDomainFacts || session.actual.any { it.context in setOf("pain", "illness") }, requestToken = reviewed.requestToken) { isCurrent ->
                AssistantLiveReplacementSheet(vm, session, request, dismissPanel, {panel.isCurrent() && isCurrent()})
            }
        }
        else LaunchedEffect(reviewed) {
            vm.repo.closeAssistantCommit(reviewed.lease)
            panel.run { liveReplacementReview=null; vm.message.value="Cette séance n’est plus en cours." }
        }
    }
    shortSessionReview?.let { reviewed ->
        val panel=AssistantPanelCallbacks(reviewed,{ shortSessionReview })
        val dismissPanel=panel.action { shortSessionReview=null }
        val request = reviewed.intent
        key(requestConversation, reviewed) {
            AssistantIntentReviewLease(vm, requestConversation, reviewed.lease, dismissPanel,
                privateData = privateDomainFacts || state.sessions.any { session -> session.id == request.sourceSessionId &&
                    session.actual.any { it.context in setOf("pain", "illness") } }, requestToken = reviewed.requestToken) { isCurrent ->
                AssistantShortSessionSheet(vm, request, dismissPanel, started = {
                    onSessionSwitchAction(com.programmesport.experience.training.OnDemandAction2027.RESUME_SESSION)
                }, isCurrent = {panel.isCurrent() && isCurrent()})
            }
        }
    }
    nextSessionReview?.let { reviewed ->
        val panel=AssistantPanelCallbacks(reviewed,{ nextSessionReview })
        val dismissPanel=panel.action { nextSessionReview=null }
        key(requestConversation, reviewed) {
            AssistantIntentReviewLease(vm, requestConversation, reviewed.lease, dismissPanel,
                privateData = privateDomainFacts || state.sessions.any { session -> session.id == reviewed.intent.sourceSessionId &&
                    session.actual.any { it.context in setOf("pain", "illness") } }, requestToken = reviewed.requestToken) { isCurrent ->
                AssistantNextSessionSheet(vm, reviewed.intent, dismissPanel, started = {
                    onSessionSwitchAction(com.programmesport.experience.training.OnDemandAction2027.RESUME_SESSION)
                }, isCurrent = {panel.isCurrent() && isCurrent()})
            }
        }
    }
    if (showConversations) ConversationListSheet(
        vm = vm,
        current = conversation,
        dismiss = { showConversations = false },
        onOpen = { id -> vm.openAssistantConversation(id); text = ""; vm.assistantFailed.value = null; showConversations = false },
    )
    weeklyBudgetReview?.let { shown ->
        val panel=AssistantPanelCallbacks(shown,{weeklyBudgetReview},{weeklyBudgetOwnerCurrent(shown.owner)})
        val dismissBudget=panel.action {weeklyBudgetReview=null}
        ModalBottomSheet(onDismissRequest=dismissBudget,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
            WeeklyBudgetSheet2027(shown.value,onSave={ intent ->
                if(panel.isCurrent())scope.launch {
                    val lease=vm.repo.beginAssistantCommit(conversation, send = false)
                    try {
                        val rows=withContext(Dispatchers.IO) {vm.repo.current()}
                        val source=rows.singleOrNull {it.kind=="assistant_turn" && it.entity==shown.source.id && !it.deleted}
                            ?.let {runCatching {Codec.json.decodeFromString(AssistantTurn.serializer(),it.payload)}.getOrNull()}
                        if(source==null || source!=shown.source || shown.action !in source.actions || !vm.repo.assistantCommitCurrent(lease))return@launch
                        panel.run {
                            weeklyBudgetReview=null
                            vm.prepareCapabilityAction(CapabilityRequest.ReplaceWeeklyBudget(intent.budget.minutesByDay.takeIf {it.isNotEmpty()}))
                        }
                    } catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
                    catch(_:Exception) {if(panel.isCurrent())vm.message.value="Les sources du budget ont changé ou sont indisponibles. Rouvre sa revue."}
                    finally {vm.repo.closeAssistantCommit(lease)}
                }
            },onCancel=dismissBudget,modifier=Modifier.verticalScroll(rememberScrollState()))
        }
    }

    if (showAlerts) {
        val shownOwner = alertsOwner
        AlertsSheet(vm, state, { if (alertsOwner === shownOwner) { showAlerts = false; alertsOwner = null } },
            onComplete = ::openCompletion, isCurrent = { showAlerts && shownOwner != null && completionOwnerCurrent(shownOwner) })
    }
    if (readinessOpen) ReadinessSheet(readiness, { readinessOpen = false; navigate(AssistantNavigation("assistant-settings")) }) { readinessOpen = false }
    whyTurn?.let { shown -> WhySheet(shown.value,AssistantPanelCallbacks(shown,{whyTurn}).action {whyTurn=null}) }
    diagnosticTurn?.let { shown -> TurnDiagnosticSheet(shown.value,AssistantPanelCallbacks(shown,{diagnosticTurn}).action {diagnosticTurn=null}) }
    completing?.let { request ->
        key(conversation, request) {
            AssistantActivityCompletionHost(vm, state, request,
                isCurrent = { completing === request && completionFormOwnerCurrent(request.owner) },
                dismiss = { if (completing === request) completing = null },
                openSaved = { id -> navigate(AssistantNavigation("activity", id)) })
        }
    }
    onDemandState?.let { demand ->
        val panel=AssistantPanelCallbacks(demand,{vm.assistantOnDemand.value},{vm.assistantOnDemandOwner.value==conversation && vm.assistantConversation.value==conversation})
        val closeDemand=panel.action {vm.closeAssistantOnDemand()}
        ModalBottomSheet(onDismissRequest = closeDemand) {
            SessionSwitchSheetContent(
                navigate = {if(panel.isCurrent())onSessionSwitchAction(it)}, openOutdoor = {if(panel.isCurrent())navigate(AssistantNavigation("routes"))},
                pack = vm.pack, facts = onDemandFacts(state, false), bodyweightOnly = demand.fullEquipment == false,
                initialState = demand,
                retention = vm.assistantSessionSwitchRetention,
                onClose = closeDemand,
                onStart = { session, view, done ->
                    val owner = conversation
                    if(panel.isCurrent())vm.startOnDemand(session, vm.pack, onDemandFacts(state, false), view,
                        view.consultation.proposal.request.bodyweightOnly,
                        onError = { if(panel.isCurrent())done(false, it) }, onSaved = {
                            if (vm.assistantOnDemandOwner.value == owner && panel.isCurrent()) {
                                done(true, null)
                                closeDemand()
                                onSessionSwitchAction(com.programmesport.experience.training.OnDemandAction2027.RESUME_SESSION)
                            }
                        })
                },
            )
        }
    }
    review?.let { shown ->
        val (turn,proposal)=shown
        val panel=AssistantPanelCallbacks(shown,{review},{conversation==vm.assistantConversation.value})
        AssistantReviewDialog(proposal, state.goals, panel.action {review=null}) { reviewed ->
            if(!panel.isCurrent())return@AssistantReviewDialog
            val openRoadmap = reviewed.intents.filterIsInstance<AssistantIntent.RunningGoal>()
                .any { it.planRequested && it.request.targetSeconds != null }
            val owner = conversation
            vm.confirmAssistant(reviewed, turn.id) {
                if (vm.assistantConversation.value == owner && panel.isCurrent()) {
                    review = null
                    reload++
                    if (openRoadmap) awaitingGoalReceipt = turn.id
                }
            }
        }
    }
}

/** The installed local model comes first; Nano keeps its own observed fallback status. */
@Composable
private fun assistantReadiness(vm: AppModel, settings: Settings, generating: Boolean, installedModel: String?):
    ReadinessScene {
    val availability by vm.nanoAssistant.availability.collectAsState()
    val preparation by vm.nanoAssistant.preparation.collectAsState()
    val status = nanoAvailabilityFr(availability, preparation.active)
    val enabled = settings.localAssistantEnabled
    val installing = preparation.active || availability == NanoAssistant.Availability.DOWNLOADING
    val available = installedModel != null || availability == NanoAssistant.Availability.AVAILABLE
    val label = installedModel?.let { "$it · installé" } ?: "Gemini Nano · $status"
    val phase = when {
        !enabled -> ReadinessPhase.DISABLED
        generating -> ReadinessPhase.WRITING
        available -> ReadinessPhase.READY_UNPROVEN
        installing -> ReadinessPhase.INSTALLING
        availability == NanoAssistant.Availability.DOWNLOADABLE -> ReadinessPhase.NOT_INSTALLED
        availability == NanoAssistant.Availability.UNKNOWN -> ReadinessPhase.VERIFY
        else -> ReadinessPhase.FAILED
    }
    return ReadinessScene(
        phase = phase,
        chipFr = if (!enabled) "IA locale désactivée" else if (generating) "Réponse en cours" else label,
        headlineFr = if (!enabled) "IA locale désactivée" else if (generating) "Réponse en cours" else label,
        bodyFr = when {
            !enabled -> "Aucun modèle du téléphone ne répond tant que l’IA locale est désactivée."
            generating -> "Ton message est en cours de traitement."
            installedModel != null -> "Le fichier de $installedModel est installé. Une conversation vérifiera son fonctionnement ; Gemini Nano pourra prendre le relais."
            installing -> "La préparation est en cours sur ce téléphone."
            available -> "Le service signale Gemini Nano disponible sur ce téléphone."
            else -> "Vérifie la disponibilité dans les réglages de l’Assistant. Aucun téléchargement ne démarre sans ton accord."
        },
        meanwhileFr = "L’application peut toujours calculer et consulter les fiches terrain sans modèle.",
        steps = emptyList(),
        actionFr = if (enabled && (available || installing || generating)) null else "Réglages",
        action = if (enabled && (available || installing || generating)) ReadinessAction.NONE
            else ReadinessAction.OPEN_SETTINGS,
        banner = !enabled || (!available && !generating),
    )
}

@Composable
private fun AssistantTopBar(
    onSubtitle: () -> Unit = {},
    responderPicker: @Composable () -> Unit,
    dismiss: () -> Unit,
    onNewConversation: () -> Unit,
    onOpenConversations: () -> Unit,
    onOpenSettings: () -> Unit,
    alertCount: Int,
    onOpenAlerts: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(dismiss, modifier = Modifier.testTag("assistant-back")) { Icon(SportIcons.Back, "Retour") }
        Column(Modifier.weight(1f)) {
            Text("Assistant", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        TextButton(onNewConversation, modifier = Modifier.testTag("assistant-new")) { Text("Nouveau") }
        Box {
            IconButton({ menu = true }, modifier = Modifier.testTag("assistant-menu")) { Icon(SportIcons.More, "Plus d'options") }
            DropdownMenu(menu, { menu = false }) {
                responderPicker()
                DropdownMenuItem(text={Text("Modèle sur ce téléphone")},
                    onClick={menu=false;onSubtitle()},modifier=Modifier.testTag("assistant-status"))
                DropdownMenuItem(
                    text = { Text("Fils de discussion") },
                    onClick = { menu = false; onOpenConversations() },
                    modifier = Modifier.testTag("assistant-threads"),
                )
                if (alertCount > 0) DropdownMenuItem(
                    text = { Text("Activités à confirmer ($alertCount)") },
                    onClick = { menu = false; onOpenAlerts() },
                    modifier = Modifier.testTag("assistant-alerts"),
                )
                DropdownMenuItem(
                    text = { Text("Réglages de l'Assistant") },
                    onClick = { menu = false; onOpenSettings() },
                    modifier = Modifier.testTag("assistant-settings"),
                )
            }
        }
    }
}

/**
 * Ce que le fil vide propose. Depuis la 0.43 (loi XI), pas seulement des actions : on peut aussi
 * demander une explication ou ce que l'Assistant voit dans ses données, sans rien créer.
 */
@Composable
private fun SuggestionGroup(title: String, suggestions: List<String>, onSuggestion: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        suggestions.forEach { suggestion ->
            Card(onClick = { onSuggestion(suggestion) }, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(suggestion, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Icon(SportIcons.ChevronForward, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
internal fun ChatThread(
    history: List<AssistantTurn>,
    pendingUserText: String?,
    generating: Boolean,
    streamed: String,
    failedText: String?,
    moreOlderAvailable: Boolean,
    diagnostics: Boolean,
    onLoadOlder: () -> Unit,
    onRetry: () -> Unit,
    onAction: (AssistantAction, AssistantTurn) -> Unit,
    onWhy: (AssistantTurn) -> Unit,
    onDiagnostic: (AssistantTurn) -> Unit,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
    resumeViewport: AssistantViewport? = null,
    now: () -> Long = System::currentTimeMillis,
    resumeAfterLongAbsence: Boolean = false,
    onViewport: (AssistantViewport) -> Unit = {},
    onVisibleTurns: (Set<String>) -> Unit = {},
    welcome: com.programmesport.experience.assistant.AssistantWelcomeScene =
        com.programmesport.experience.assistant.AssistantWelcome.scene(hasJournal = false, healthAccess = false),
    /** Le tour où l'on lisait avant une reprise un autre jour : un bouton y ramène. */
    returnToReading: String? = null,
    onResumePlan: (AssistantResume.Plan) -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    /**
     * Arrêt du tour en cours (bouton « Arrêter » du composeur). Il sert aussi au repli de
     * l'attente muette : jamais une bulle vide sans recours pendant que le modèle prépare.
     */
    onStop: (() -> Unit)? = null,
    /** Lecture paresseuse du texte en cours : seule la bulle de rédaction se recompose à chaque fragment. */
    streamedText: (() -> String)? = null,
) {
    if (history.isEmpty() && !generating && pendingUserText == null && failedText == null) {
        Column(
            modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        ) {
            header?.invoke()
            // Assistant 2027 : généraliste d'abord ; les données ensuite, comme un choix (AssistantWelcome).
            SignatureSurface(SignatureTone.AURORA) {
                AssistantOrb2027(Modifier.size(112.dp))
                Text(welcome.titleFr, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text(welcome.introFr, style = MaterialTheme.typography.bodyLarge)
                Text(welcome.privacyFr, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("assistant-welcome-privacy"))
            }
            SuggestionGroup("Sorties et itinéraires", com.programmesport.experience.assistant.AssistantWelcome.OUTINGS, onSuggestion)
            SuggestionGroup("Pour commencer", welcome.everyday, onSuggestion)
            welcome.withDataTitleFr?.let { SuggestionGroup(it, welcome.withData, onSuggestion) }
        }
        return
    }
    val listState = rememberLazyListState()
    val trailing = (if (pendingUserText != null) 1 else 0) + (if (generating) 1 else 0) + (if (failedText != null) 1 else 0)
    val headerCount = if (header != null) 1 else 0
    val leadingCount = headerCount + if (moreOlderAvailable) 1 else 0
    val total = history.size + trailing + leadingCount
    var followLatest by rememberSaveable { mutableStateOf(resumeViewport?.atBottom != false) }
    var positionInitialized by rememberSaveable { mutableStateOf(false) }
    val dragged by listState.interactionSource.collectIsDraggedAsState()
    val currentDragged by rememberUpdatedState(dragged)
    val currentTotal by rememberUpdatedState(total)
    val currentHistory by rememberUpdatedState(history)
    val saveViewport by rememberUpdatedState(onViewport)
    val reportVisible by rememberUpdatedState(onVisibleTurns)
    val clock by rememberUpdatedState(now)
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current
    fun checkpoint() {
        val first = listState.layoutInfo.visibleItemsInfo.firstOrNull { item -> currentHistory.any { it.id == item.key } } ?: return
        val offset = if (first.index == listState.firstVisibleItemIndex) listState.firstVisibleItemScrollOffset else 0
        saveViewport(AssistantViewport(first.key as String,
            offset, currentHistory.size, !listState.canScrollForward,
            clock()))
    }
    suspend fun latest() {
        // Effects can restart while the short-viewport branch is being attached.
        // Wait for the composition to place its LazyColumn before forcing remeasurement.
        withFrameNanos { }
        if (currentTotal == 0) return
        val destination = currentTotal - 1
        listState.scrollToItem(destination)
        withFrameNanos { }
        // A drag beginning while layout settles cancels the follow-up adjustment.
        if (currentDragged || !followLatest) return
        val info = listState.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull() ?: return
        // A semantic scroll to earlier reading can occur during the settling frame too.
        if (last.index != destination) return
        val overflow = last.offset.toLong() + last.size - info.viewportEndOffset
        if (overflow > 0) listState.scrollBy(overflow.coerceAtMost(Int.MAX_VALUE.toLong()).toFloat())
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        // LazyListState already restores its own position across SavedState recreation.
        if (positionInitialized) {
            if (resumeAfterLongAbsence) { followLatest = true; latest() }
            return@LaunchedEffect
        }
        val marker = resumeViewport?.takeIf(AssistantViewportPolicy::valid)
        val at = marker?.anchor?.let { id -> history.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
        if (at != null) {
            val index = at + leadingCount
            listState.scrollToItem(index)
            withFrameNanos { }
            // Offsets refer to one item, never an arbitrary distance through the transcript.
            val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == marker.anchor }
            listState.scrollToItem(index, marker.offset.coerceAtMost((item?.size ?: 1).coerceAtLeast(1) - 1))
        } else { followLatest = true; latest() }
        positionInitialized = true
    }
    var offerReturn by remember(returnToReading) { mutableStateOf(returnToReading) }
    DisposableEffect(owner) {
        var pausedAt: Long? = null
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> { checkpoint(); pausedAt = clock() }
                Lifecycle.Event.ON_RESUME -> pausedAt?.let { paused ->
                    val plan = AssistantResume.plan(java.time.Instant.ofEpochMilli(paused),
                        java.time.Instant.ofEpochMilli(clock()).atZone(java.time.ZoneId.systemDefault()), followLatest, listState.layoutInfo.visibleItemsInfo.isNotEmpty())
                    if (plan.kind == AssistantResume.Kind.BOTTOM_NEW_DAY) {
                        onResumePlan(plan)
                        offerReturn = listState.layoutInfo.visibleItemsInfo.firstOrNull { item -> currentHistory.any { it.id == item.key } }?.key as? String
                        followLatest = true; scope.launch { latest() }
                    }
                    pausedAt = null
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { checkpoint(); owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(listState) {
        var observedScroll = false; var lastCheckpoint = 0L
        snapshotFlow { Triple(listState.layoutInfo, listState.isScrollInProgress, currentDragged) }.collect { (info, scrolling, dragging) ->
            val moving = scrolling || dragging
            if (dragging) followLatest = false
            if (moving) observedScroll = true
            if (observedScroll && !moving) {
                followLatest = !listState.canScrollForward
                observedScroll = false
            }
            if (info.visibleItemsInfo.isNotEmpty()) {
                reportVisible(info.visibleItemsInfo.mapNotNull { item -> (item.key as? String)?.takeIf { id -> currentHistory.any { it.id == id } } }.toSet())
                val at = clock()
                if (positionInitialized && !scrolling && at - lastCheckpoint >= 1000) { checkpoint(); lastCheckpoint = at }
            }
        }
    }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    val readStreamed: () -> String = streamedText ?: { streamed }
    val streamedChunk by remember(streamedText, streamed) { derivedStateOf { readStreamed().length / 40 } }
    LaunchedEffect(total, streamedChunk, imeBottom, listState.layoutInfo.viewportSize) {
        if (positionInitialized && followLatest && !dragged && !listState.isScrollInProgress) latest()
    }
    val lastId = history.lastOrNull()?.id
    LaunchedEffect(pendingUserText) { if (pendingUserText != null) offerReturn = null }
    val motion = rememberForegroundMotion()
    Column(modifier.fillMaxWidth()) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    offerReturn?.let { anchor ->
        val index = history.indexOfFirst { it.id == anchor }
        if (index >= 0) FilledTonalButton(
            onClick = {
                offerReturn = null; followLatest = false
                scope.launch {
                    val target = index + leadingCount
                    if (motion) listState.animateScrollToItem(target) else listState.scrollToItem(target)
                }
            },
            modifier = Modifier.padding(top = 8.dp).testTag("assistant-return-to-reading"),
        ) { Text("Revenir à ma lecture") }
    }
    }
    LazyColumn(
        Modifier.fillMaxSize().testTag("assistant-thread"),
        state = listState,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (header != null) item(key = "conversation-context") { Column { header() } }
        if (moreOlderAvailable) item(key = "load-older") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton({ followLatest = false; onLoadOlder() }) { Text("Messages plus anciens") }
            }
        }
        items(history, key = { it.id }) { turn ->
            val rowWindow = LocalContext.current.healthActivity()?.window
            DisposableEffect(rowWindow, turn.id, turn) {
                val release = if (AssistantPrivacyPolicy.privateTurn(turn)) HealthWindowPrivacy.acquire(rowWindow) else ({})
                onDispose { release() }
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                turn.selectedContext?.let { Text("Contexte joint · ${when(it.kind) { "goal"->"Objectif";"activity"->"Activité";"health_metric"->"Santé";"exercise"->"Exercice";"muscle"->"Muscle";"set"->"Série";"session"->"Séance";"test"->"Test";"route"->"Itinéraire";else->"Période" }}",style=MaterialTheme.typography.labelSmall) }
                UserBubble(turn.userText)
                AssistantBubble(turn, diagnostics, onWhy, onDiagnostic)
                AssistantRouteMemory.byTurn[turn.id]?.let { routes ->
                    AssistantRouteCards2027(routes) { r -> onAction(AssistantAction(AssistantActions.OPEN_ROUTES, "Ouvrir sur la carte", r.id), turn) }
                    // Relances en un toucher, seulement sous la dernière réponse.
                    if (turn.id == lastId && !generating && routes.any { it.points.size >= 2 }) AssistantRouteFollowUps2027(routes.any { it.stage != null }) { label, question ->
                        onAction(AssistantActions.ask(label, question), turn)
                    }
                }
                if (turn.id == lastId && !generating && turn.actions.isNotEmpty()) ActionRow(turn, onAction)
                else if(turn.confirmed) {
                    val destinations=turn.actions.filter { it.kind in AssistantActions.savedDestinations }
                    if(destinations.isNotEmpty())ActionRow(turn.copy(actions=destinations),onAction)
                }
            }
        }
        if (pendingUserText != null) item(key = "pending-user") { UserBubble(pendingUserText) }
        if (generating) item(key = "generating") { StreamingBubble(readStreamed(), onStop) }
        if (failedText != null) item(key = "failed") {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                UserBubble(failedText)
                ErrorBubble(onRetry)
            }
        }
    }

    }
}

private val BubbleMax = 560.dp

@Composable
private fun UserBubble(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(24.dp, 24.dp, 8.dp, 24.dp),
            modifier = Modifier.widthIn(max = BubbleMax),
        ) {
            Text(text, Modifier.padding(horizontal = 18.dp, vertical = 14.dp), color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun AssistantBubble(
    turn: AssistantTurn,
    diagnostics: Boolean,
    onWhy: (AssistantTurn) -> Unit,
    onDiagnostic: (AssistantTurn) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = LocalSportHaptics.current
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Box {
            Surface(
                color = MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.widthIn(max = BubbleMax)
                    .combinedClickable(onClick = { menu = true }, onClickLabel = "Options de la réponse", onLongClick = {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    })
                    .testTag("assistant-reply"),
            ) {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(turn.answer, style = MaterialTheme.typography.bodyLarge)
                    // Lus une fois par tour (pas à chaque recomposition de la conversation).
                    val responder = remember(turn.id, turn.engineReport) { AssistantResponderChoice.responderFr(turn.engineReport.engine.name, turn.engineReport.modelId, turn.engineReport.backend) }
                    val sourcesFr = remember(turn.id, turn.engineFacts) { com.programmesport.experience.assistant.AssistantSources.lineFr(turn.engineFacts) }
                    val explained = remember(turn.id, turn.engineFacts) { turn.engineFacts.any { AssistantHealthAnalysis.VERSION in it || AssistantHealthMetricAnalysis.VERSION in it } }
                    responder.takeIf {it.isNotBlank()}?.let { label ->
                            Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier=Modifier.testTag("assistant-responder"))
                        }
                    // Ce que le tour a lu : l'archive Santé n'est jamais lue en silence (AssistantSources).
                    sourcesFr?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("assistant-sources"))
                    }
                    if(explained)TextButton(onClick={onWhy(turn)}) { Text("Voir pourquoi") }
                    if (turn.confirmed) Text(turn.receipt.ifBlank { "✓ Enregistré" }, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            DropdownMenu(menu, { menu = false }) {
                // C02 : copie marquée sensible (aperçu masqué par le système), geste volontaire.
                DropdownMenuItem(text = { Text("Copier") }, onClick = {
                    menu = false; SensitiveClipboard.copy(context, com.programmesport.experience.assistant.AssistantCopyPolicy.ANSWER_LABEL, turn.answer)
                })
                DropdownMenuItem(text={Text("Partager cet échange")},onClick={
                    menu=false
                    val share=android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type="text/plain";putExtra(android.content.Intent.EXTRA_TEXT,turn.userText+"\n\n"+turn.answer)
                    }
                    context.startActivity(android.content.Intent.createChooser(share,"Partager cet échange"))
                })
                if (turn.engineFacts.isNotEmpty()) DropdownMenuItem(
                    text = { Text("Voir pourquoi") }, onClick = { menu = false; onWhy(turn) },
                    modifier = Modifier.testTag("assistant-why"),
                )
                if (diagnostics) DropdownMenuItem(
                    text = { Text("Diagnostic du tour") }, onClick = { menu = false; onDiagnostic(turn) },
                    modifier = Modifier.testTag("assistant-diagnostic"),
                )
            }
        }
    }
}

/** Les actions de la dernière réponse : quelques boutons compacts, pas des cartes. */
@Composable
private fun ActionRow(turn: AssistantTurn, onAction: (AssistantAction, AssistantTurn) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        turn.actions.forEachIndexed { index, action ->
            if (index == 0) FilledTonalButton({ onAction(action, turn) }, Modifier.testTag("assistant-action-${action.kind}"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) { Text(action.label) }
            else OutlinedButton({ onAction(action, turn) }, Modifier.testTag("assistant-action-${action.kind}"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) { Text(action.label) }
        }
    }
}

@Composable
private fun StreamingBubble(text: String, onStop: (() -> Unit)? = null) {
    // Délai borné (lot GLM 4) : au bout de STREAMING_WAIT_BOUND_MS sans le moindre fragment, la bulle
    // muette devient un repli explicite — le modèle prépare, et l'attente reste interrompable ici,
    // pas seulement dans le composeur. L'écran ne fige jamais : la conversation reste défilable.
    var prolonged by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(STREAMING_WAIT_BOUND_MS); prolonged = true }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
            modifier = Modifier.widthIn(max = BubbleMax).testTag("assistant-streaming"),
        ) {
            if (text.isBlank()) Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AssistantOrb2027(Modifier.size(22.dp), thinking = true, description = "Réponse en préparation")
                    val step = AssistantToolProgress.current.collectAsState().value
                    if (step != null) Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("assistant-streaming-step"))
                    else if (prolonged) Text(
                        "Le modèle local prépare sa réponse (un premier démarrage peut être lent). " +
                            "Tu peux arrêter l'attente et réessayer.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("assistant-streaming-bound"),
                    )
                }
                if (prolonged && onStop != null) TextButton(onStop, Modifier.testTag("assistant-streaming-stop")) { Text("Arrêter l'attente") }
            } else Text(text.trimStart(), Modifier.padding(horizontal = 14.dp, vertical = 9.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Attente muette maximale avant le repli explicite : au-delà, la personne a un recours visible. */
internal const val STREAMING_WAIT_BOUND_MS = 20_000L

@Composable
internal fun ErrorBubble(onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
            modifier = Modifier.widthIn(max = BubbleMax)) {
            Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Message non traité. Il est conservé.", Modifier.weight(1f, fill = false).semantics {
                    // Announce the generic failure, without moving focus or reading the private draft.
                    liveRegion = LiveRegionMode.Polite
                },
                    color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                TextButton(onRetry, modifier = Modifier.testTag("assistant-retry")) { Text("Réessayer") }
            }
        }
    }
}

/**
 * R-01 (D-11) : le retour vers l'objet d'origine reste atteignable quand la conversation défile.
 * Une puce d'une ligne, cible de 48 dp, avec le même testTag que le bouton du bandeau.
 */
@Composable
private fun AssistantOriginReturnChip(origin: AssistantOrigin) {
    TextButton(
        onClick = origin.back,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp).testTag("assistant-origin-back"),
    ) {
        Text(
            "← Revenir à ${origin.titleFr}",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** IME is consumed by AssistantConversationLayout; the field scrolls its complete draft. */
@Composable
internal fun Composer(text: String, onTextChange: (String) -> Unit, generating: Boolean, onSend: () -> Unit, onStop: () -> Unit,
    maxInputHeight: androidx.compose.ui.unit.Dp = 168.dp, compact: Boolean = false,
    leadingAction: (@Composable () -> Unit)? = null) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = if (compact) 4.dp else 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leadingAction?.invoke()
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f).heightIn(max = maxInputHeight).testTag("assistant-input"),
                placeholder = { Text("Poser une question…") },
                shape = RoundedCornerShape(28.dp),
                minLines = 1,
                maxLines = 5,
            )
            if (generating) FilledIconButton(onClick = onStop, modifier = Modifier.testTag("assistant-stop")) {
                Text("■", Modifier.clearAndSetSemantics { contentDescription = "Arrêter l'attente" })
            }
            else FilledIconButton(onClick = onSend, enabled = text.isNotBlank(), modifier = Modifier.size(52.dp).testTag("assistant-send")) {
                Icon(SportIcons.Resume, contentDescription = "Envoyer le message")
            }
        }
    }
}

/** « Voir pourquoi » : ce que le moteur a calculé pour cette réponse, mot pour mot. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhySheet(turn: AssistantTurn, dismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Pourquoi cette réponse", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Ce que l'application a trouvé ou calculé dans ton journal, avant que l'Assistant ne rédige.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val groups = remember(turn.id) { AssistantExplanation.group(turn.engineFacts) }
            if (groups.isEmpty()) Text("Réponse générale : elle ne s'appuie sur aucune donnée de ton journal.",
                style = MaterialTheme.typography.bodyMedium)
            groups.forEach { group ->
                Text(group.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp))
                group.lines.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

/**
 * Diagnostics bêta : le tour en entier — moteur, processeur, temps, jetons, et chaque contrôle
 * avec son étape, sa règle, sa cause et la sortie brute. C'est ce qui remplace « Réponse du
 * modèle refusée ».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TurnDiagnosticSheet(turn: AssistantTurn, dismiss: () -> Unit) {
    val r = turn.engineReport
    val context = LocalContext.current
    val report = remember(turn.id) { turnDiagnostic(turn) }
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Diagnostic du tour", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(AssistantEngineDiagnosis.badge(r), style = MaterialTheme.typography.labelMedium)
            // Pas de sélection libre : la seule copie passe par le presse-papiers marqué sensible (C02).
            Text(report, style = MaterialTheme.typography.bodySmall)
            TextButton({ SensitiveClipboard.copy(context, com.programmesport.experience.assistant.AssistantCopyPolicy.DIAGNOSTIC_LABEL, report) }) {
                Text("Copier le diagnostic")
            }
        }
    }
}

/** Le diagnostic d'un tour en texte, tel qu'il se colle dans un rapport de recette. */
internal fun turnDiagnostic(turn: AssistantTurn): String {
    val r = turn.engineReport
    fun s(ms: Long) = "%.1f s".format(java.util.Locale.ROOT, ms / 1000.0)
    return buildString {
        appendLine("Compris : ${r.intent.ifBlank { "—" }}")
        appendLine("Réponse : ${r.engine}${if (r.reason != AssistantFallbackReason.NONE) " · ${r.reason}" else ""} · modèle ${r.modelId.ifBlank { "—" }}")
        if (r.detail.isNotBlank()) appendLine("Détail : ${r.detail}")
        if (r.backend.isNotBlank()) appendLine("Processeur : ${r.backend}")
        if (r.latencyMs > 0) appendLine("Temps : premier mot ${s(r.firstTokenMs)} · réponse ${s(r.latencyMs)}" +
            (if (r.engineStartMs > 0) " · ouverture du moteur ${s(r.engineStartMs)}" else ""))
        if (r.prefillTokens > 0 || r.decodeTokens > 0) appendLine(
            "Jetons : lus ${r.prefillTokens} (%.0f/s) · écrits ${r.decodeTokens} (%.1f/s) · contexte ${r.contextTokens}"
                .format(java.util.Locale.ROOT, r.prefillTokensPerSecond, r.decodeTokensPerSecond))
        if (r.engine == AssistantEngine.LOCAL_MODEL) appendLine("Conversation du modèle : ${if (r.conversationReused) "reprise" else "construite"}")
        if (r.checks.isEmpty()) appendLine("Contrôles : aucun")
        r.checks.forEach { c ->
            appendLine("Contrôle [${c.stage}] ${c.rule} — ${AssistantTurnRunner.causeLabel(c.cause)}${if (c.blocking) " · bloquant" else ""}")
            appendLine("  ${c.detail}")
            if (c.expected.isNotBlank()) appendLine("  attendu : ${c.expected}")
        }
        if (r.rawOutput.isNotBlank()) {
            appendLine("Sortie brute du modèle :")
            appendLine(r.rawOutput)
        }
        if (turn.engineFacts.isNotEmpty()) {
            appendLine("Faits du moteur :")
            turn.engineFacts.forEach { appendLine("- $it") }
        }
    }.trimEnd()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertsSheet(vm: AppModel, state: Snapshot, dismiss: () -> Unit, onComplete: (Activity) -> Unit, isCurrent: () -> Boolean) {
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AssistantAlerts(vm, state, onComplete, isCurrent)
        }
    }
}

@Composable
private fun AssistantAlerts(vm: AppModel, state: Snapshot, onComplete: (Activity) -> Unit, isCurrent: () -> Boolean) {
    val conflicts = state.activities.filter { it.reviewState == ReviewState.TO_REVIEW }
    if (conflicts.isNotEmpty()) Panel("Conflits à arbitrer") {
        Empty("Choisis la mesure à garder. Aucune moyenne n'est faite, et toutes les mesures d'origine restent enregistrées.")
        conflicts.forEach { activity ->
            Text("${assistantSportLabel(activity.sport)} · ${date(activity.at)}", style = MaterialTheme.typography.titleSmall)
            for ((field, values) in activity.conflicts) {
                Empty(if (field == "distanceM") "Distances incompatibles" else "Durées incompatibles")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    values.forEach { value ->
                        OutlinedButton({ if (isCurrent()) vm.saveActivity(activity, ActivityFusion.resolveConflict(activity, field, value, System.currentTimeMillis())) }, Modifier.weight(1f)) {
                            Text(if (field == "distanceM") "${number(value / 1000)} km" else "${number(value / 60)} min")
                        }
                    }
                }
            }
        }
    }
    val planned = state.activities.filter { it.state == ActivityState.PLANNED }.sortedBy { it.at }
    if (planned.isNotEmpty()) Panel("Activités prévues") {
        planned.forEach { activity ->
            Text("${assistantSportLabel(activity.sport)} · ${date(activity.at)}", style = MaterialTheme.typography.titleSmall)
            Empty("Rien ne compte dans ta progression tant que la séance n’est pas confirmée.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ if (isCurrent()) vm.prepareCapabilityAction(CapabilityRequest.CancelPlannedActivity(activity.id)) }, Modifier.weight(1f)) { Text("Annuler") }
                Button({ if (isCurrent()) onComplete(activity) }, Modifier.weight(1f).testTag("assistant-planned-realize:${activity.id}")) { Text("Réalisée") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationListSheet(vm: AppModel, current: String, dismiss: () -> Unit, onOpen: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var threadsOffset by rememberSaveable { mutableIntStateOf(0) }
    // Texte tapé dans l'Assistant : jamais dans l'état sauvegardé (AssistantDraftPolicy).
    var search by remember { mutableStateOf("") }
    var threads by remember { mutableStateOf<List<ConversationSummary>>(emptyList()) }
    var metas by remember { mutableStateOf<Map<String, ConversationMeta>>(emptyMap()) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var confirmingDelete by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(threadsOffset, reload, search, showArchived) {
        kotlinx.coroutines.delay(250)
        val page = vm.repo.conversations(threadsOffset,query=search,archived=showArchived)
        threads = page
        metas = page.associate { it.id to (vm.repo.conversationMeta(it.id) ?: ConversationMeta()) }
    }
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Conversations", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            OutlinedTextField(search,{search=it.take(200);threadsOffset=0},label={Text("Rechercher une conversation")},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("conversation-search"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!showArchived, { showArchived = false;threadsOffset=0 }, label = { Text("Actives") })
                FilterChip(showArchived, { showArchived = true;threadsOffset=0 }, label = { Text("Archivées") })
            }
            val visible = threads
            if (visible.isEmpty()) Empty("Aucune conversation sur cette page.")
            visible.forEach { thread ->
                val meta = metas[thread.id] ?: ConversationMeta()
                Panel {
                    Text(meta.title ?: thread.excerpt, style = MaterialTheme.typography.titleSmall)
                    Empty("${date(thread.updatedAt)} · ${thread.turnCount} échange(s)")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (thread.id != current || showArchived) TextButton({ onOpen(thread.id) }) { Text("Ouvrir") }
                        TextButton({ renaming = thread.id; renameText = meta.title ?: "" }) { Text("Renommer") }
                        TextButton({
                            // Trois écritures de conversation, trois `scope.launch` nus : la
                            // même forme exacte que celle qui fermait l'application depuis le
                            // Centre de synchronisation. Voir [ScreenAction].
                            scope.launchGuarded(vm, "l'archivage de la conversation") {
                                vm.repo.setConversationMeta(thread.id, meta.copy(archived = !meta.archived)); reload++
                            }
                        }) { Text(if (meta.archived) "Désarchiver" else "Archiver") }
                        TextButton({ confirmingDelete = thread.id }) { Text("Supprimer") }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (threadsOffset > 0) Secondary("Plus récentes") { threadsOffset = (threadsOffset - 11).coerceAtLeast(0) }
                if (threads.size >= 11) Secondary("Plus anciennes") { threadsOffset += 11 }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    renaming?.let { id ->
        FormDialog("Renommer la conversation", { renaming = null }) {
            Field("Titre", renameText, { renameText = it.take(120) })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ renaming = null }, Modifier.weight(1f)) { Text("Annuler") }
                Button({
                    scope.launchGuarded(vm, "le renommage de la conversation") {
                        val meta = metas[id] ?: ConversationMeta()
                        vm.repo.setConversationMeta(id, meta.copy(title = renameText.trim().ifBlank { null }))
                        renaming = null; reload++
                    }
                }, Modifier.weight(1f)) { Text("Enregistrer") }
            }
        }
    }
    confirmingDelete?.let { id ->
        FormDialog("Supprimer cette conversation ?", { confirmingDelete = null }) {
            Empty("Cette action supprime définitivement les échanges de cette conversation sur cet appareil.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ confirmingDelete = null }, Modifier.weight(1f)) { Text("Annuler") }
                Button({
                    scope.launchGuarded(vm, "la suppression de la conversation") {
                        // C04 : une réponse en vol pour ce fil est arrêtée et ne pourra pas le recréer.
                        vm.eraseAssistant(id) { vm.repo.deleteConversation(id) }
                        confirmingDelete = null
                        // Le modèle oublie aussi ce fil : sa conversation ne doit pas survivre
                        // à la suppression de l'historique qui la décrit.
                        if (id == current) { vm.localAssistant.forget(); vm.newAssistantConversation() }
                        reload++
                    }
                }, Modifier.weight(1f)) { Text("Supprimer") }
            }
        }
    }
}

/** Le choix de l'IA qui répond (campagne S25+) et, dessous, ce que la dernière décision a été, en clair. */
@Composable
private fun AssistantResponderPicker(vm: AppModel, enabled: Boolean) {
    val forced by vm.assistantForced.collectAsState()
    val note by vm.assistantRoutingNote.collectAsState()
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box {
            AssistChip({ if (enabled) open = true }, { Text("IA : " + AssistantResponderChoice.labelFr(forced)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("assistant-responder-picker"))
            DropdownMenu(open, { open = false }) {
                AssistantResponderChoice.options.forEach { o ->
                    DropdownMenuItem(text = { Text(o.labelFr + if (o.id == forced) "  ✓" else "") },
                        onClick = { open = false; vm.forceResponder(o.id) }, modifier = Modifier.testTag("assistant-responder-${o.id}"))
                }
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("assistant-routing-note")) }
    }
}
