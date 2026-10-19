package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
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

private val ChoiceSaver = listSaver<SwitchChoice, String>(
    save = { listOf(it.sport.orEmpty(), it.type.orEmpty(), it.minutes?.toString().orEmpty(), it.practice.orEmpty(),
        it.confirmed?.toString().orEmpty(), it.equipment?.name.orEmpty(), it.onSiteDone.toString(), it.refusedOption.orEmpty(), it.otherDuration.toString()) + it.onSite.sorted() },
    restore = { SwitchChoice(it[0].ifEmpty { null }, it[1].ifEmpty { null }, it[2].toIntOrNull(), it[3].ifEmpty { null },
        it[4].toBooleanStrictOrNull(), it[5].takeIf(String::isNotEmpty)?.let(SwitchEquipmentChoice::valueOf),
        it.drop(9).toSet(), it[6].toBoolean(), it[7].ifEmpty { null }, it[8].toBoolean()) })

/** Hôte réel du composant Claude : même contrôleur, même revalidation et même écriture canonique. */
@Composable
internal fun SessionSwitchSheetContent(
    pack: Pack, facts: OnDemandLocalFacts, bodyweightOnly: Boolean, onClose: () -> Unit,
    onStart: (Session, SessionChangeView, (Boolean, String?) -> Unit) -> Unit,
    onEquipmentChoice: (Boolean) -> Unit = {}, resting: Boolean = false, onRestToday: ((Boolean) -> Unit)? = null,
    initialState: OnDemandConversationState? = null, plannedFr: String? = null,
    navigate: (OnDemandAction2027) -> Unit = {}, openOutdoor: () -> Unit = {}, openExercise: (String) -> Unit = {},
    now: () -> Long = System::currentTimeMillis,
) {
    var choice by rememberSaveable(stateSaver = ChoiceSaver) { mutableStateOf(SwitchChoice()) }
    var checked by remember(choice.sport, choice.type) { mutableStateOf(choice.sport == "bike" && facts.storedEquipment.any { it.id == "bike" && it.confirmed }) }
    var detail by remember { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }
    var startedId by remember { mutableStateOf<String?>(null) }
    // Un départ refusé ne remplace pas la proposition : elle reste lisible, non lançable, avec le refus dessous.
    var startError by remember { mutableStateOf<String?>(null) }
    val controller = remember { SessionChangeController() }
    var capturedFacts by remember { mutableStateOf<OnDemandLocalFacts?>(null) }
    var typed by remember { mutableStateOf<OnDemandTypedAdapter.OnDemandBridge?>(null) }
    val zone = ZoneId.of(facts.settings.timeZoneId ?: ZoneId.systemDefault().id)
    val context = sessionContextFingerprint(facts, bodyweightOnly)
    val catalog = computed(facts, context) { SessionSwitchBinding.catalog(pack, facts, now()) }
    val sports = catalog.value
    val demand = SessionSwitchBinding.demand(choice, facts)
    val flavor = SessionSwitchBinding.flavors.firstOrNull { it.id == choice.type }
    val proof = flavor?.let { SessionSwitchBinding.proof(choice, it.kind) } ?: OnDemandTypedAdapter.SessionProof()
    LaunchedEffect(initialState) {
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
    LaunchedEffect(choice, context, facts, sports) {
        controller.invalidate(); typed = null; capturedFacts = null; detail = false; startError = null
        val d = demand ?: return@LaunchedEffect
        val available = sports ?: return@LaunchedEffect
        if (SessionSwitch.step(available, choice) != SwitchStep.PROPOSAL) return@LaunchedEffect
        val token = controller.begin(d)
        try {
            val result = withContext(Dispatchers.Default) {
                val v = SessionChange.consult(pack, facts, now(), d.kind, d.minutes, d.bodyweightOnly, d.sessionEquipmentIds,
                    d.excludedSports, d.focus, d.runKind, d.multisportKind).copy(confirmationProof = proof)
                v to SessionSwitchBinding.bridge(pack, facts, v, v.consultation.proposal.request.at)
            }
            controller.receive(token, d, Result.success(result.first))
            if (controller.displayed === result.first) { typed = result.second; capturedFacts = facts }
            onEquipmentChoice(d.bodyweightOnly)
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { controller.receive(token, d, Result.failure(IllegalStateException("Le calcul n'a pas abouti. Réessayez."))) }
    }
    DisposableEffect(Unit) { onDispose { controller.invalidate() } }
    val view = controller.displayed?.takeIf { demand != null && it.matchesDemand(demand) && it.confirmationProof == proof && capturedFacts == facts }
    val bridge = typed.takeIf { view != null }
    val preview = if (view != null && bridge != null) SessionSwitchBinding.preview(pack, view, bridge, zone, now()) else null
    val canStart = !starting && startedId == null && startError == null && demand != null && controller.canStart(demand) && view?.confirmationAllowed() == true && bridge?.confirmation?.missingBeforeStart?.isEmpty() == true
    fun start() {
        val d = demand ?: return
        val shown = view ?: return
        if (!canStart || !controller.canStart(d)) return
        val accepted = SessionChange.accept(shown, now())
        val session = SessionChange.sessionToStart(accepted) ?: return
        starting = true; startedId = session.id
        onStart(session, accepted) { ok, message -> starting = false; if (ok) onClose() else { startedId = null; startError = message?.take(220)?.ifBlank { null } ?: "Le départ est refusé. Rien n'est écrit." } }
    }
    fun action(a: RefusalAction2027) {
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
            fun event(intent: SwitchIntent) { if (starting) return; controller.invalidate(); typed = null; choice = SessionSwitch.on(sports, choice, intent, checked) ?: run { onClose(); return } }
            SessionSwitch2027(scene, { event(SwitchIntent.Tile(it)) }, { event(SwitchIntent.Back) }, ::start,
                { if (preview != null) detail = true }, onClose,
                onConfirm = { checked = it }, onContinue = { event(SwitchIntent.Continue) },
                onToggleOnSite = { event(SwitchIntent.ToggleOnSite(it)) }, onOtherMinutes = { event(SwitchIntent.OtherMinutes(it)) },
                onRefusalAction = ::action, onElsewhere = { onClose(); openOutdoor() })
        }
        if (starting) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("switch-starting"))
        onRestToday?.let { change -> TextButton({ change(!resting); onClose() }) { Text(if (resting) "Revoir les propositions" else "Me reposer aujourd'hui") } }
    }
    if (detail && preview != null) Dialog({ detail = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) { TrainingPreview2027(preview, !canStart, startError ?: controller.error, ::start, { detail = false }, openExercise) }
    }
}
