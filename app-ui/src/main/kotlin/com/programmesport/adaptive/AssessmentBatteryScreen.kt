package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.programmesport.*
import com.programmesport.experience.programs.*
import com.programmesport.experience.progress.*
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.delay

/** Signature historique conservée ; le véritable hub fournit en plus le contexte d'épreuve. */
@Composable
internal fun AssessmentBatteryScreen(vm: AppModel, back: () -> Unit, protocol: (String, Boolean) -> Unit) {
    AssessmentBatteriesHost(vm, back, prepare = { _, id -> protocol(id, false) },
        consult = { protocol(it, true) }, navigate = { vm.message.value = "Ouvre cette rubrique depuis le menu de l'application." })
}

private data class BatteryUndo(val id: String, val revision: String, val restore: AssessmentBattery?)

/** Scènes Claude ; écritures exclusivement dans le dépôt canonique, reçus après relecture. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssessmentBatteriesHost(
    vm: AppModel,
    back: () -> Unit,
    prepare: (BenchmarkBatteryContext, String) -> Unit,
    consult: (String) -> Unit,
    navigate: (BatteryPlace) -> Unit,
    initialId: String? = null,
    initiallyCompose: Boolean = false,
    programs: () -> Unit = back,
) {
    val snapshot by vm.sportState.collectAsState()
    val busy by vm.busy.collectAsState()
    var selected by rememberSaveable(initialId) { mutableStateOf(initialId) }
    var composing by rememberSaveable { mutableStateOf(initiallyCompose) }
    var progress by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by rememberJsonDraft(BatteryDraft())
    var check by remember { mutableStateOf<BatteryCheck?>(null) }
    var receipt by remember { mutableStateOf<String?>(null) }
    var undo by remember { mutableStateOf<BatteryUndo?>(null) }
    val current = snapshot
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(1_000); now = System.currentTimeMillis() }
    }
    val calculation = computed(current?.revision, now / 60_000) {
        current?.batteries.orEmpty().mapNotNull { b -> current?.let { BatteryJournalBinding.read(vm.pack, it, b.id, now) } }
    }
    val inputs = calculation.value
    BackHandler { if (progress != null) progress = null else if (selected != null) selected = null else back() }
    fun write(intent: BatteryIntent) {
        if (busy) return
        vm.run {
            val before = vm.repo.sportSnapshot(vm.pack)
            var old: AssessmentBattery? = null
            var id: String? = null
            var reversible = false
            var confirmedReceipt: String? = null
            when (intent) {
                is BatteryIntent.Create -> {
                    val b = BatteryJournalBinding.canonical(intent.battery)
                    require(before.batteries.none { it.id == b.id })
                    vm.repo.saveAssessmentBattery(vm.pack, b); id = b.id; selected = b.id; composing = false
                    reversible = true; confirmedReceipt = "Batterie créée"
                }
                is BatteryIntent.Interrupt -> {
                    old = before.batteries.single { it.id == intent.batteryId }
                    require(old.status in setOf(AssessmentBattery.Status.PLANNED, AssessmentBattery.Status.IN_PROGRESS))
                    vm.repo.setAssessmentBatteryStatus(old.id, AssessmentBattery.Status.PARTIAL)
                    id = old.id; reversible = true; confirmedReceipt = "Batterie interrompue"
                }
                is BatteryIntent.Resume -> {
                    old = before.batteries.single { it.id == intent.batteryId }
                    require(old.status == AssessmentBattery.Status.PARTIAL)
                    vm.repo.setAssessmentBatteryStatus(old.id, AssessmentBattery.Status.IN_PROGRESS)
                    id = old.id; reversible = true; confirmedReceipt = "Batterie reprise"
                }
                is BatteryIntent.Stop -> {
                    vm.repo.setAssessmentBatteryStatus(intent.batteryId, AssessmentBattery.Status.ABANDONED)
                    confirmedReceipt = "Batterie arrêtée"
                }
                is BatteryIntent.RemoveTrial -> {
                    val b = before.batteries.single { it.id == intent.batteryId }
                    require(before.resultsFor(b.id).none { it.itemId == intent.itemId })
                    require(b.items.single { it.id == intent.itemId }.protocolId !in vm.pack.tests.map { it.id })
                    val items = b.items.filterNot { it.id == intent.itemId }.mapIndexed { index, item -> item.copy(order = index + 1) }
                    require(items.isNotEmpty()) { "Une batterie conserve au moins une épreuve." }
                    vm.repo.saveAssessmentBattery(vm.pack, b.copy(items = items)); confirmedReceipt = "Épreuve retirée de la batterie"
                }
                else -> return@run
            }
            val after = vm.repo.sportSnapshot(vm.pack)
            receipt = confirmedReceipt
            undo = if (reversible && id != null) BatteryUndo(id!!,
                after.entries.single { it.kind == "assessment_battery" && it.entity == id }.id, old) else null
        }
    }
    val dispatch: (BatteryIntent) -> Unit = { intent ->
        when (intent) {
            is BatteryIntent.Prepare -> if (!busy) prepare(BenchmarkBatteryContext(intent.batteryId, intent.itemId), intent.protocolId)
            is BatteryIntent.OpenProgress -> progress = intent.protocolId
            is BatteryIntent.FirstMarkers -> {
                val b = current?.batteries?.firstOrNull { it.id == selected }
                val item = b?.items?.firstOrNull { it.protocolId == intent.protocolId }
                if (b != null && item != null) prepare(BenchmarkBatteryContext(b.id, item.id), intent.protocolId)
            }
            is BatteryIntent.Open -> navigate(intent.place)
            else -> write(intent)
        }
    }
    val progressId = progress
    if (progressId != null && current != null) {
        val detail = computed(current.revision, progressId) {
            ProgressUniverse.testDetail(ProgressInputs(current.input.activities, current.tests, vm.pack.tests,
                current.input.goals, emptyMap(), vm.pack.exercises.associateBy { it.id }, ProgressPeriod.MONTHS3,
                Instant.ofEpochMilli(now), runCatching { ZoneId.of(current.input.settings.timeZoneId ?: ZoneId.systemDefault().id) }.getOrDefault(ZoneId.systemDefault())), progressId)
        }
        val progressDetail = detail.value
        if (progressDetail != null) ProgressDetail2027(progressDetail,
            contextFr = selected?.let { id -> current.batteries.firstOrNull { it.id == id }?.let { "Fait dans la batterie « ${it.name} »" } },
            back = { progress = null })
        else Page("Progrès du test") {
            // Une lecture qui a échoué n'est plus « en cours » : la phrase remplace la barre.
            detail.error?.let { Unavailable2027(it, null, tag = "battery-progress-unavailable") } ?: Reading2027("Lecture des résultats…", tag = "battery-progress-reading")
        }
        return
    }
    Page("Batteries d'évaluation", "Chaque épreuve garde son protocole, sa préparation et ses résultats du journal.") {
        if (inputs == null) {
            calculation.error?.let { Unavailable2027(it, null, tag = "batteries-unavailable") } ?: Reading2027("Lecture des batteries…", tag = "batteries-reading")
        } else {
            val input = inputs.firstOrNull { it.report.battery.id == selected }
            if (input == null) {
                Secondary("Retour à Programmes", programs)
                BatteriesSection2027(Batteries.section(inputs), { selected = it }, { draft = BatteryDraft(); check = null; composing = true })
            } else {
                Battery2027(Batteries.scene(input), dispatch, programs)
                if (current != null) current.benchmarks.filter { run ->
                    run.conditions.battery?.batteryId == selected && run.result != null &&
                        current.tests.any { it.id == run.result!!.id } && current.links.none { it.batteryId == selected && it.testId == run.result!!.id }
                }.forEach { run ->
                    Text("Un résultat de ce test est conservé dans Progrès, sans association à cette batterie. Consulte les relevés avant de modifier un lien.")
                    Secondary("Consulter ce résultat : ${run.protocol.name}") { consult(run.protocol.id) }
                }
                // Association volontaire d'un relevé réellement existant ; aucune mesure présélectionnée.
                if (current != null) current.batteries.firstOrNull { it.id == selected }?.items?.forEach { item ->
                    if (current.resultsFor(selected!!).any { it.itemId == item.id }) Secondary("Consulter ou corriger : ${vm.pack.tests.firstOrNull { it.id == item.protocolId }?.name.orEmpty()}") { consult(item.protocolId) }
                    if (current.resultsFor(selected!!).none { it.itemId == item.id } && input.report.battery.status != com.programmesport.experience.programs.Battery2027.Status.ABANDONED) {
                        current.tests.filter { it.protocol == item.protocolId && BenchmarkReducer.validResult(it) }.sortedByDescending { it.at }.take(5).forEach { result ->
                            Secondary("Associer le relevé du ${date(result.at)} : ${number(result.value)} ${vm.pack.tests.firstOrNull { it.id == result.protocol }?.unit.orEmpty()}") {
                                if (!busy) vm.run {
                                    vm.repo.recordBatteryResult(vm.pack, selected!!, item.id, result)
                                    vm.repo.sportSnapshot(vm.pack)
                                    undo = null; receipt = "Épreuve ${item.order} notée : ${number(result.value)} ${vm.pack.tests.firstOrNull { it.id == result.protocol }?.unit.orEmpty()}"
                                }
                            }
                        }
                    }
                }
            }
        }
        receipt?.let { text ->
            // Le reçu d'une écriture réelle, et son annulation, dans une bande calme plutôt qu'en bas de page brute.
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.inverseSurface, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text, Modifier.weight(1f).padding(vertical = 10.dp).testTag("battery-receipt").semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.bodyMedium)
                    undo?.let { token -> TextButton({
                        if (!busy) vm.run {
                            vm.repo.undoAssessmentBattery(token.id, token.revision, token.restore)
                            vm.repo.sportSnapshot(vm.pack); undo = null; receipt = "Modification annulée"
                            if (token.restore == null) selected = null
                        }
                    }, Modifier.heightIn(min = 48.dp), enabled = !busy) { Text("Annuler", color = MaterialTheme.colorScheme.inversePrimary) } }
                }
            }
        }
    }
    if (composing) ModalBottomSheet(onDismissRequest = { composing = false }) {
        Box(Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState())) {
            BatteryForm2027(draft, { draft = it; check = null }, check, vm.pack.tests,
                onSubmit = {
                    check = BatteryForm.check(draft, vm.pack.tests)
                    if (check?.ok == true && !busy) dispatch(BatteryIntent.Create(BatteryForm.build(draft, vm.pack.tests,
                        UUID.randomUUID().toString(), { UUID.randomUUID().toString() }, System.currentTimeMillis())))
                }, onClose = { composing = false })
        }
    }
}
