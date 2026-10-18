@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
internal fun SportPlanningScreen(vm: AppModel, back: () -> Unit, preview: (Plan) -> Unit, nowMillis: () -> Long = System::currentTimeMillis) {
    val snapshot by vm.sportState.collectAsState()
    val busy by vm.busy.collectAsState()
    var now by remember { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); now = nowMillis() } }
    // D-824-02 : les états de l'écran sont déclarés avant tout retour anticipé. Chaque écriture change la révision du
    // journal ; `computed` repart alors de zéro et l'écran repasse un instant par « Calcul du planning… ». Des remember
    // placés après ce retour sortaient de la composition : le reçu et « Annuler la modification » étaient perdus.
    // Leurs valeurs initiales sont constantes et ne dépendent ni de l'instantané ni du calcul : les déplacer est sûr.
    var rowKey by remember { mutableStateOf<String?>(null) }
    var form by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Engagement2027?>(null) }
    var draft by remember { mutableStateOf(EngagementDraft()) }
    var attempted by remember { mutableStateOf(false) }
    var move by remember { mutableStateOf<PlannedRow?>(null) }
    var moveDraft by remember { mutableStateOf(MoveDraft("", "")) }
    var unresolvedMove by remember { mutableStateOf<SportPlanner.UnresolvedOccurrence?>(null) }
    var temporalError by remember { mutableStateOf<String?>(null) }
    var ending by remember { mutableStateOf<PlanningIntent?>(null) }
    var receipt by remember { mutableStateOf<String?>(null) }
    var undoBefore by remember { mutableStateOf<List<SportEngagement>?>(null) }
    var undoAfter by remember { mutableStateOf<List<SportEngagement>?>(null) }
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
    fun write(intent: PlanningIntent) {
        if (busy) return
        val expected = current.engagements
        val updated = PlanningWrites.apply(input.engagements, intent).map(SportPlanningBinding::domain)
        // Une déclaration civile ne vaut pas choix d'un instant ambigu. Pas d'écriture de remplacement.
        temporalError = SportPlanningBinding.unresolvedChange(vm.pack, current, updated, intent, now, zone)
        if (temporalError != null) return
        vm.run {
            vm.repo.replaceSportEngagements(expected, updated, zone)
            val fresh = vm.repo.sportSnapshot(vm.pack)
            val after = SportPlanningBinding.input(vm.pack, fresh, nowMillis(), zone).first
            receipt = PlanningReceipts.of(intent, input.engagements, zone, input.proposals, after.proposals).textFr
            undoBefore = if (intent is PlanningIntent.End) null else expected
            undoAfter = updated
            form = false; rowKey = null; move = null; unresolvedMove = null; temporalError = null
        }
    }
    BackHandler(onBack = back)
    Page(scene.titleFr, scene.subtitleFr) {
        Secondary("Retour", back)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        ready.second.unresolved.forEach { issue ->
            SignatureSurface(SignatureTone.CALM) {
                Text("Horaire à préciser", style = MaterialTheme.typography.titleMedium)
                Text(issue.reason, Modifier.testTag("planning-unresolved-reason"))
                Text("Aucun instant n'a été choisi. Corrigez l'heure déclarée ; le reste du planning est conservé.")
                TextButton({
                    temporalError = null; attempted = false
                    if (issue.subject == SportPlanner.UnresolvedOccurrence.Subject.MOVE_TARGET && issue.resolvedOriginStartAt != null) {
                        unresolvedMove = issue
                        val d = issue.localDate
                        moveDraft = MoveDraft("%02d/%02d/%d".format(d.dayOfMonth, d.monthValue, d.year), PlanningWords.hm(issue.localStartMinute))
                    } else {
                        editing = input.engagements.first { it.id == issue.engagementId }
                        draft = PlanningForm.draftOf(editing!!, today); form = true
                    }
                }, enabled = !busy, modifier = Modifier.testTag("planning-correct-unresolved")) { Text("Corriger l'horaire") }
            }
        }
        temporalError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("planning-time-error")) }
        Planning2027(scene,
            onAdd = { editing = null; draft = EngagementDraft(); attempted = false; form = true },
            onRow = { rowKey = it.key },
            onRestore = { write(PlanningIntent.RestoreOn(it.engagementId, it.occurrenceDay)) },
            onResume = { write(PlanningIntent.Resume(it.engagementId)) },
            modifier = Modifier.testTag("sport-planning-live"))
        receipt?.let { Text(it, Modifier.testTag("planning-receipt")) }
        // L'annulation ne vaut que pour l'état exact écrit par cet écran : si le journal a changé ailleurs, elle disparaît.
        val undoable = undoBefore != null && undoAfter?.associateBy { it.id } == current.engagements.associateBy { it.id }
        if (undoable) TextButton({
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
    // D-824-01 : le formulaire dépasse la hauteur de la feuille développée (« Fermer » hors écran en 411×891 dp ;
    // « Enregistrer » inatteignable en 360×640 dp, texte 130 %). L'hôte le rend défilant ; le composant Claude est inchangé.
    if (form) ModalBottomSheet(onDismissRequest = { form = false }) { Column(Modifier.verticalScroll(rememberScrollState())) {
        temporalError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        EngagementForm2027(if (editing == null) PlanningForm.TITLE_ADD else PlanningForm.TITLE_EDIT,
            draft, { draft = it }, if (attempted) PlanningForm.check(draft, today, editing != null) else null,
            "Enregistrer", onSubmit = {
                attempted = true
                val original = editing
                val intent = if (original == null) PlanningForm.toAdd(draft, zone, today) { UUID.randomUUID().toString() }
                    else PlanningForm.toEdit(draft, original, today)
                if (intent != null) write(intent)
            }, onClose = { form = false }, editing = editing != null)
    } }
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
            p.slot.startAt == selected.startAt }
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
    unresolvedMove?.let { issue -> ModalBottomSheet(onDismissRequest = { unresolvedMove = null }) {
        val courseZone = ZoneId.of(issue.zoneId)
        val courseToday = Instant.ofEpochMilli(now).atZone(courseZone).toLocalDate()
        temporalError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        MoveForm2027("Corriger l'horaire du déplacement", issue.label, moveDraft, { moveDraft = it },
            if (attempted) PlanningForm.checkMove(moveDraft, courseToday) else null,
            onSubmit = {
                attempted = true
                if (PlanningForm.checkMove(moveDraft, courseToday).ok) {
                    val origin = requireNotNull(issue.resolvedOriginStartAt)
                    val originDay = Instant.ofEpochMilli(origin).atZone(courseZone).toLocalDate()
                    val targetDay = requireNotNull(PlanningForm.parseDate(moveDraft.dateText, courseToday))
                    val minute = requireNotNull(PlanningForm.parseTime(moveDraft.timeText))
                    write(PlanningIntent.MoveOn(issue.engagementId, CivilInstant.startOfDay(originDay, courseZone),
                        CivilInstant.startOfDay(targetDay, courseZone), minute, UUID.randomUUID().toString()))
                }
            }, onClose = { unresolvedMove = null })
    } }
    ending?.let { intent -> Confirm("Arrêter ce cours ?", "Les activités réalisées restent dans le journal.", "Arrêter", { ending = null }) {
        write(intent); ending = null
    } }
}
