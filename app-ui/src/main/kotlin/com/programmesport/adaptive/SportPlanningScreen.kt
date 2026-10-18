@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*
import com.programmesport.experience.planning.*
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** Hôte persistant des composants Claude : les reçus suivent la transaction, jamais une copie optimiste. */
@Composable
internal fun SportPlanningScreen(vm: AppModel, back: () -> Unit, preview: (Plan) -> Unit) {
    val snapshot by vm.sportState.collectAsState()
    val busy by vm.busy.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); now = System.currentTimeMillis() } }
    val current = snapshot
    if (current == null) { Page("Planning") { Secondary("Retour", back); Text("Lecture du journal…") }; return }
    val zone = current.input.settings.timeZoneId ?: ZoneId.systemDefault().id
    val projection = computed(current.revision, now / 60_000, zone) { SportPlanningBinding.input(vm.pack, current, now, zone) }
    val ready = projection.value
    if (ready == null) { Page("Planning") { Secondary("Retour", back); Text(projection.error ?: "Calcul du planning…") }; return }
    val input = ready.first
    val scene = remember(input) { PlanningAgenda.scene(input) }
    val rows = scene.days.flatMap { it.rows }
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.of(zone)).toLocalDate()
    var rowKey by remember { mutableStateOf<String?>(null) }
    var form by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Engagement2027?>(null) }
    var draft by remember { mutableStateOf(EngagementDraft()) }
    var attempted by remember { mutableStateOf(false) }
    var move by remember { mutableStateOf<PlannedRow?>(null) }
    var moveDraft by remember { mutableStateOf(MoveDraft("", "")) }
    var ending by remember { mutableStateOf<PlanningIntent?>(null) }
    var receipt by remember { mutableStateOf<String?>(null) }
    var undoBefore by remember { mutableStateOf<List<SportEngagement>?>(null) }
    var undoAfter by remember { mutableStateOf<List<SportEngagement>?>(null) }
    fun write(intent: PlanningIntent) {
        if (busy) return
        val expected = current.engagements
        val updated = PlanningWrites.apply(input.engagements, intent).map(SportPlanningBinding::domain)
        vm.run {
            vm.repo.replaceSportEngagements(expected, updated, zone)
            val fresh = vm.repo.sportSnapshot(vm.pack)
            val after = SportPlanningBinding.input(vm.pack, fresh, System.currentTimeMillis(), zone).first
            receipt = PlanningReceipts.of(intent, input.engagements, zone, input.proposals, after.proposals).textFr
            undoBefore = if (intent is PlanningIntent.End) null else expected
            undoAfter = updated
            form = false; rowKey = null; move = null
        }
    }
    BackHandler(onBack = back)
    Page(scene.titleFr, scene.subtitleFr) {
        Secondary("Retour", back)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Planning2027(scene,
            onAdd = { editing = null; draft = EngagementDraft(); attempted = false; form = true },
            onRow = { rowKey = it.key },
            onRestore = { write(PlanningIntent.RestoreOn(it.engagementId, it.occurrenceDay)) },
            onResume = { write(PlanningIntent.Resume(it.engagementId)) },
            modifier = Modifier.testTag("sport-planning-live"))
        receipt?.let { Text(it, Modifier.testTag("planning-receipt")) }
        if (undoBefore != null && undoAfter != null) TextButton({
            val before = undoBefore ?: return@TextButton
            val expected = undoAfter ?: return@TextButton
            vm.run {
                // Pour annuler un ajout, conserver son identité avec le statut ENDED, sans effacer son historique.
                val restore = before + expected.filter { e -> before.none { it.id == e.id } }.map { it.copy(status = SportEngagement.Status.ENDED) }
                vm.repo.replaceSportEngagements(expected, restore, zone)
                undoBefore = null; undoAfter = null; receipt = "Modification annulée"
            }
        }, enabled = !busy) { Text("Annuler la modification") }
    }
    if (form) ModalBottomSheet(onDismissRequest = { form = false }) {
        EngagementForm2027(if (editing == null) PlanningForm.TITLE_ADD else PlanningForm.TITLE_EDIT,
            draft, { draft = it }, if (attempted) PlanningForm.check(draft, today, editing != null) else null,
            "Enregistrer", onSubmit = {
                attempted = true
                val original = editing
                val intent = if (original == null) PlanningForm.toAdd(draft, zone, today) { UUID.randomUUID().toString() }
                    else PlanningForm.toEdit(draft, original, today)
                if (intent != null) write(intent)
            }, onClose = { form = false }, editing = editing != null)
    }
    val selected = rows.firstOrNull { it.key == rowKey }
    if (selected is PlannedRow && move == null && !form) ModalBottomSheet(onDismissRequest = { rowKey = null }) {
        CourseSheet2027(PlanningAgenda.courseSheet(selected, input), onAction = { action ->
            when (action) {
                CourseAction.MOVE_DAY -> { move = selected; moveDraft = PlanningForm.moveDraftOf(selected, zone); attempted = false }
                CourseAction.EDIT -> {
                    editing = input.engagements.first { it.id == selected.engagementId }
                    draft = PlanningForm.draftOf(editing!!, today); attempted = false; form = true
                }
                else -> PlanningAgenda.intentFor(selected, action) { UUID.randomUUID().toString() }?.let {
                    if (action == CourseAction.END) ending = it else write(it)
                }
            }
        })
    }
    if (selected is ProposedRow) ModalBottomSheet(onDismissRequest = { rowKey = null }) {
        val proposed = ready.second.proposals.firstOrNull { p -> p.proposal.plan?.plan?.id == selected.planId &&
            p.slot.dayAt + p.slot.startMinute * 60_000L == selected.startAt }
        ProposalSheet2027(PlanningAgenda.proposalSheet(selected, input),
            onView = { proposed?.proposal?.plan?.plan?.let(preview) },
            onStart = { proposed?.let { p -> vm.startPlannedSession(p.slot, p.proposal) { rowKey = null; back() } } })
    }
    move?.let { row -> ModalBottomSheet(onDismissRequest = { move = null }) {
        MoveForm2027(PlanningForm.TITLE_MOVE, row.titleFr, moveDraft, { moveDraft = it },
            if (attempted) PlanningForm.checkMove(moveDraft, today) else null,
            onSubmit = { attempted = true; PlanningForm.toMove(moveDraft, row,
                input.engagements.firstOrNull { it.id == row.engagementId }, today) { UUID.randomUUID().toString() }?.let(::write) },
            onClose = { move = null })
    } }
    ending?.let { intent -> Confirm("Arrêter ce cours ?", "Les activités réalisées restent dans le journal.", "Arrêter", { ending = null }) {
        write(intent); ending = null
    } }
}
