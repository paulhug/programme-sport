package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.programmesport.*
import com.programmesport.experience.training.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * Choix et proposition de « Changer ma séance ». Mémoire du processus seulement :
 * un Bundle survivrait à la recréation, mais il copierait le matériel et la durée
 * hors du téléphone dans l'état sauvegardé. L'hôte de test n'en passe pas : son
 * cycle de vie local reste celui d'avant.
 */
internal class SessionSwitchRetention {
    // Presence belongs to the mounted review, not to its retained choice or an admitted write.
    val visibleOwnerState = mutableStateOf<Any?>(null)
    var revision = 0L
        private set
    val choiceState = mutableStateOf(SwitchChoice())
    val checkedState = mutableStateOf(false)
    var checkedKey by mutableStateOf<Pair<String?, String?>?>(null)
    val detailState = mutableStateOf(false)
    val startingState = mutableStateOf(false)
    val startedIdState = mutableStateOf<String?>(null)
    val startErrorState = mutableStateOf<String?>(null)
    val controller = SessionChangeController()
    val capturedFactsState = mutableStateOf<OnDemandLocalFacts?>(null)
    var capturedEpoch by mutableStateOf<Long?>(null)
    val typedState = mutableStateOf<OnDemandTypedAdapter.OnDemandBridge?>(null)
    var sawInitial by mutableStateOf(false)
    var initialToken by mutableStateOf<OnDemandConversationState?>(null)

    fun clear() {
        revision++
        choiceState.value = SwitchChoice()
        checkedState.value = false
        checkedKey = null
        detailState.value = false
        startingState.value = false
        startedIdState.value = null
        startErrorState.value = null
        controller.invalidate()
        capturedFactsState.value = null
        capturedEpoch = null
        typedState.value = null
        sawInitial = false
        initialToken = null
    }
}

/** Hôte réel du composant Claude : même contrôleur, même revalidation et même écriture canonique. */
@Composable
internal fun SessionSwitchSheetContent(
    pack: Pack, facts: OnDemandLocalFacts, bodyweightOnly: Boolean, onClose: () -> Unit,
    onStart: (Session, SessionChangeView, (Boolean, String?) -> Unit) -> Unit,
    onEquipmentChoice: (Boolean) -> Unit = {}, resting: Boolean = false, onRestToday: ((Boolean) -> Unit)? = null,
    initialState: OnDemandConversationState? = null, plannedFr: String? = null,
    navigate: (OnDemandAction2027) -> Unit = {}, openOutdoor: () -> Unit = {}, openExercise: (String) -> Unit = {},
    now: () -> Long = System::currentTimeMillis,
    retention: SessionSwitchRetention? = null,
    sourceEpoch: Long? = null,
) {
    val holder = retention ?: remember { SessionSwitchRetention() }
    val gestureCurrent = trainingGestureCurrent()
    val attached = remember(holder) { booleanArrayOf(true) }
    DisposableEffect(attached) {
        holder.visibleOwnerState.value = attached
        onDispose {
            attached[0] = false
            if(holder.visibleOwnerState.value===attached)holder.visibleOwnerState.value=null
        }
    }
    val latestFacts by rememberUpdatedState(facts)
    val latestEpoch by rememberUpdatedState(sourceEpoch)
    val latestPack by rememberUpdatedState(pack)
    val latestBodyweightOnly by rememberUpdatedState(bodyweightOnly)
    var choice by holder.choiceState
    var checked by holder.checkedState
    var detail by holder.detailState
    var starting by holder.startingState
    var startedId by holder.startedIdState
    var startError by holder.startErrorState
    val controller = holder.controller
    var capturedFacts by holder.capturedFactsState
    var typed by holder.typedState
    val gearKey = choice.sport to choice.type
    if (holder.checkedKey != gearKey) {
        holder.checkedKey = gearKey
        checked = choice.sport == "bike" && facts.storedEquipment.any { it.id == "bike" && it.confirmed }
    }
    val zone = ZoneId.of(facts.settings.timeZoneId ?: ZoneId.systemDefault().id)
    val context = sessionContextFingerprint(facts, bodyweightOnly)
    val catalog = computed(facts, context) { SessionSwitchBinding.catalog(pack, facts, now()) }
    val sports = catalog.value
    val demand = SessionSwitchBinding.demand(choice, facts)
    val flavor = SessionSwitchBinding.flavors.firstOrNull { it.id == choice.type }
    val proof = flavor?.let { SessionSwitchBinding.proof(choice, it.kind) } ?: OnDemandTypedAdapter.SessionProof()
    LaunchedEffect(initialState) {
        if (holder.sawInitial && holder.initialToken == initialState) return@LaunchedEffect
        holder.sawInitial = true
        holder.initialToken = initialState
        val initial = initialState ?: return@LaunchedEffect
        val kind = initial.kind ?: return@LaunchedEffect
        val type = SessionSwitchBinding.flavors.firstOrNull { it.kind == kind && (initial.runKind == null || it.run == initial.runKind) && (initial.multisportKind == null || it.multi == initial.multisportKind) && (initial.focus == null || it.focus == initial.focus) }
        // Une demande de l'Assistant ne fournit jamais une confirmation piscine/vélo. Le matériel déjà dit est repris
        // (sans matériel, matériel de la séance, « j'ai tout ») ; la salle équipée seule ne dit pas lequel : question posée.
        val gear = kind in setOf(SessionKind.STRENGTH, SessionKind.CALISTHENICS, SessionKind.HYROX)
        val equipment = when {
            !gear -> null
            initial.fullEquipment == false -> SwitchEquipmentChoice.NONE
            initial.sessionEquipment.isNotEmpty() -> SwitchEquipmentChoice.ON_SITE
            initial.fullEquipment == true -> SwitchEquipmentChoice.SAVED
            else -> null
        }
        choice = SwitchChoice(sport = if (kind == SessionKind.CALISTHENICS) "strength" else kind.sport,
            practice = kind.name.takeIf { kind in setOf(SessionKind.STRENGTH, SessionKind.CALISTHENICS) }, type = type?.id, minutes = initial.minutes,
            equipment = equipment, onSite = if (equipment == SwitchEquipmentChoice.ON_SITE) initial.sessionEquipment else emptySet(),
            onSiteDone = equipment == SwitchEquipmentChoice.ON_SITE)
    }
    val renderedChoice = choice
    val renderedChecked = checked
    val renderedRevision = holder.revision
    fun controlsCurrent() = attached[0] && gestureCurrent() && latestFacts == facts && latestEpoch == sourceEpoch &&
        latestPack == pack && latestBodyweightOnly == bodyweightOnly && holder.revision == renderedRevision &&
        holder.choiceState.value == renderedChoice && holder.checkedState.value == renderedChecked
    fun closeFromGesture() { if (controlsCurrent()) onClose() }
    LaunchedEffect(choice, context, facts, sports, sourceEpoch) {
        val available = sports
        val d = demand
        val keep = retention != null && SessionSwitch.keepReviewedProposal(
            catalogReady = available != null,
            atProposal = available != null && d != null && SessionSwitch.step(available, choice) == SwitchStep.PROPOSAL,
            demandMatches = d != null && controller.displayed?.matchesDemand(d) == true,
            proofMatches = controller.displayed?.confirmationProof == proof,
            factsUnchanged = capturedFacts == facts && holder.capturedEpoch == sourceEpoch,
            bridgeReady = typed != null,
        )
        if (keep) return@LaunchedEffect
        controller.invalidate(); typed = null; capturedFacts = null; holder.capturedEpoch = null; detail = false; startError = null
        if (d == null || available == null) return@LaunchedEffect
        if (SessionSwitch.step(available, choice) != SwitchStep.PROPOSAL) return@LaunchedEffect
        val token = controller.begin(d)
        // Le calcul reste hors Main ; la publication appartient au fil UI, y compris sous le banc Compose non confiné
        // (même règle que computed et prepareVisual). Sur l'appareil, l'effet est déjà sur Main : rien ne change.
        withContext(Dispatchers.Main.immediate) {
            try {
                val result = withContext(Dispatchers.Default) {
                    val v = SessionChange.consult(pack, facts, now(), d.kind, d.minutes, d.bodyweightOnly, d.sessionEquipmentIds,
                        d.excludedSports, d.focus, d.runKind, d.multisportKind).copy(confirmationProof = proof)
                    v to SessionSwitchBinding.bridge(pack, facts, v, v.consultation.proposal.request.at)
                }
                controller.receive(token, d, Result.success(result.first))
                if (controller.displayed === result.first) { typed = result.second; capturedFacts = facts; holder.capturedEpoch = sourceEpoch }
                onEquipmentChoice(d.bodyweightOnly)
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { controller.receive(token, d, Result.failure(IllegalStateException("Le calcul n'a pas abouti. Réessaie."))) }
        }
    }
    DisposableEffect(retention) { onDispose { if (retention == null) controller.invalidate() } }
    val view = controller.displayed?.takeIf { demand != null && it.matchesDemand(demand) && it.confirmationProof == proof && capturedFacts == facts && holder.capturedEpoch == sourceEpoch }
    val bridge = typed.takeIf { view != null }
    val preview = if (view != null && bridge != null) SessionSwitchBinding.preview(pack, view, bridge, zone, now()) else null
    val canStart = !starting && startedId == null && startError == null && demand != null && controller.canStart(demand) && view?.confirmationAllowed() == true && bridge?.confirmation?.missingBeforeStart?.isEmpty() == true
    fun start() {
        val d = demand ?: return
        val shown = view ?: return
        if (!controlsCurrent() || controller.displayed !== shown || capturedFacts != facts ||
            holder.capturedEpoch != sourceEpoch || starting || startedId != null || !canStart || !controller.canStart(d)) return
        val accepted = SessionChange.accept(shown, now())
        val session = SessionChange.sessionToStart(accepted) ?: return
        starting = true; startedId = session.id
        val revision = holder.revision
        onStart(session, accepted) { ok, message ->
            if (holder.revision == revision) {
                starting = false
                if (ok) onClose() else {
                    startedId = null
                    startError = message?.take(220)?.ifBlank { null } ?: "Le départ est refusé. Rien n'est écrit."
                }
            }
        }
    }
    fun action(a: RefusalAction2027) {
        if (!controlsCurrent() || starting) return
        when (a.action) {
            OnDemandAction2027.SEE_EASY_RUN -> choice = choice.copy(type = SessionSwitchBinding.flavors.first { it.kind == SessionKind.RUN && it.run == RunSessionsOnDemand.Kind.EASY }.id, refusedOption = null)
            OnDemandAction2027.SEE_WITH_MINUTES -> a.minutes?.let { choice = choice.copy(minutes = it, refusedOption = null) }
            else -> { onClose(); navigate(a.action) }
        }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)) {
        if (sports == null) Reading2027(catalog.error ?: "Lecture des choix du moteur…")
        else {
            val proposal = when {
                controller.error != null -> SwitchProposal.None(controller.error!!)
                bridge != null && bridge.plan == null -> SwitchProposal.Refused(SessionSwitch.withoutRepeatedDuration(OnDemandTypedAdapter.sessionSwitchScene(bridge), choice.minutes))
                preview != null -> SessionSwitch.ready(preview, choice.minutes).copy(startRefusedFr = startError)
                else -> SwitchProposal.Preparing
            }
            val scene = SessionSwitch.scene(sports, choice, proposal, plannedFr, checked).copy(canStart = canStart)
            fun event(intent: SwitchIntent) { if (!controlsCurrent() || starting) return; controller.invalidate(); typed = null; choice = SessionSwitch.on(sports, choice, intent, checked) ?: run { onClose(); return } }
            SessionSwitch2027(scene, { event(SwitchIntent.Tile(it)) }, { event(SwitchIntent.Back) }, ::start,
                { if (controlsCurrent() && preview != null && !starting) detail = true }, ::closeFromGesture,
                onConfirm = { if (controlsCurrent() && !starting) checked = it }, onContinue = { event(SwitchIntent.Continue) },
                onToggleOnSite = { event(SwitchIntent.ToggleOnSite(it)) }, onOtherMinutes = { event(SwitchIntent.OtherMinutes(it)) },
                onRefusalAction = ::action, onElsewhere = { if (controlsCurrent() && !starting) { onClose(); openOutdoor() } })
        }
        if (starting) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("switch-starting"))
        onRestToday?.let { change -> TextButton({ if (controlsCurrent() && !starting) { change(!resting); onClose() } }) { Text(if (resting) "Revoir les propositions" else "Me reposer aujourd'hui") } }
    }
    if (detail && preview != null) Dialog({ if (controlsCurrent()) detail = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) { TrainingPreview2027(preview, !canStart, startError ?: controller.error, ::start, { if (controlsCurrent()) detail = false },
            { id -> if (controlsCurrent()) openExercise(id) }) }
    }
}
