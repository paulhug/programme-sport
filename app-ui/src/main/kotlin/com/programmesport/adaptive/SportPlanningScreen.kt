@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.programmesport.WeeklyBudgets as DomainWeeklyBudgets
import com.programmesport.experience.planning.WeeklyBudgets as BudgetWords
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*
import com.programmesport.experience.planning.*
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** Hôte persistant des composants Claude : les reçus suivent la transaction, jamais une copie optimiste. */
@Composable
internal fun SportPlanningScreen(vm: AppModel, back: () -> Unit, preview: (Plan) -> Unit, nowMillis: () -> Long = System::currentTimeMillis,
    openGoal: (String) -> Unit = {},
    chooseGoals: () -> Unit = {},
    initialDraft: EngagementDraft? = null,
    commitBudget: suspend (DomainWeeklyBudgets.State, Map<Int, Int>?) -> DomainWeeklyBudgets.Write = { expected, minutes -> vm.repo.replaceWeeklyBudgets(expected, minutes) },
) {
    val memory: CentralNavigationMemory = viewModel()
    val epoch by vm.dataEpoch.collectAsState()
    memory.ensureEpoch(epoch)
    val owner = rememberVolatileEditorOwner(memory, "sport-planning")
    VolatileUiStateHost(memory.editorUiState(owner)) {
        SportPlanningEditor(vm, back, preview, nowMillis, openGoal, chooseGoals, initialDraft, commitBudget)
    }
}

@Composable
private fun SportPlanningEditor(vm: AppModel, back: () -> Unit, preview: (Plan) -> Unit, nowMillis: () -> Long,
    openGoal: (String) -> Unit, chooseGoals: () -> Unit, initialDraft: EngagementDraft?,
    commitBudget: suspend (DomainWeeklyBudgets.State, Map<Int, Int>?) -> DomainWeeklyBudgets.Write,
) {
    val snapshot by vm.sportState.collectAsState()
    val busy by vm.busy.collectAsState()
    val settings = snapshot?.input?.settings ?: Settings()
    val clock = rememberCivilClock(settings, now = nowMillis)
    val now = clock.now
    var weekStartText by rememberSaveable { mutableStateOf<String?>(null) }
    var workoutMove by rememberSaveable { mutableStateOf<PlannedWorkoutMoveDraft?>(null) }
    var workoutMoveError by rememberSaveable { mutableStateOf<String?>(null) }
    var recalculation by rememberSaveable { mutableIntStateOf(0) }
    // D-824-02 : les états de l'écran sont déclarés avant tout retour anticipé. Chaque écriture change la révision du
    // journal ; `computed` repart alors de zéro et l'écran repasse un instant par « Calcul du planning… ». Des remember
    // placés après ce retour sortaient de la composition : le reçu et « Annuler la modification » étaient perdus.
    // Leurs valeurs initiales sont constantes et ne dépendent ni de l'instantané ni du calcul : les déplacer est sûr.
    var openUnplacedRequest by rememberSaveable { mutableLongStateOf(0L) }
    var goalKey by rememberSaveable { mutableStateOf<String?>(null) }
    var rowKey by rememberSaveable { mutableStateOf<String?>(null) }
    // A completed write owns only the form reviewed when it started, never a later draft.
    var formOwner by rememberSaveable { mutableLongStateOf(0L) }
    var form by rememberSaveable { mutableStateOf(initialDraft != null) }
    var editing by rememberSaveable { mutableStateOf<Engagement2027?>(null) }
    // The form owns the state actually reviewed, not a newer state emitted while it stays open.
    var editingExpected by rememberSaveable { mutableStateOf<List<SportEngagement>?>(null) }
    var draft by rememberSaveable { mutableStateOf(initialDraft ?: EngagementDraft()) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var move by rememberSaveable { mutableStateOf<PlannedRow?>(null) }
    var moveDraft by rememberSaveable { mutableStateOf(MoveDraft("", "")) }
    var unresolvedMove by rememberSaveable { mutableStateOf<SportPlanner.UnresolvedOccurrence?>(null) }
    var temporalError by rememberSaveable { mutableStateOf<String?>(null) }
    var ending by rememberSaveable { mutableStateOf<PlanningIntent?>(null) }
    var receipt by rememberSaveable { mutableStateOf<String?>(null) }
    var activityEditor by rememberSaveable { mutableStateOf(false) }
    var editedActivityId by rememberSaveable { mutableStateOf<String?>(null) }
    var undoBefore by rememberSaveable { mutableStateOf<List<SportEngagement>?>(null) }
    var undoAfter by rememberSaveable { mutableStateOf<List<SportEngagement>?>(null) }
    val budgetScope = rememberCoroutineScope()
    val budgetStateSaver = remember { listSaver<DomainWeeklyBudgets.State?, String>(
        save = { state -> if (state == null) emptyList() else listOf(state.revision.orEmpty()) + state.minutes.orEmpty().toSortedMap().map { (day, minutes) -> "$day:$minutes" } },
        restore = { if (it.isEmpty()) null else DomainWeeklyBudgets.State(it.first().ifEmpty { null },
            it.drop(1).associate { pair -> pair.substringBefore(':').toInt() to pair.substringAfter(':').toInt() }.takeIf { map -> map.isNotEmpty() }) }) }
    var budgetEdit by rememberSaveable(stateSaver = budgetStateSaver) { mutableStateOf<DomainWeeklyBudgets.State?>(null) }
    var budgetUndo by rememberSaveable { mutableStateOf<DomainWeeklyBudgets.Write?>(null) }
    var budgetReceipt by rememberSaveable { mutableStateOf<String?>(null) }
    var budgetError by rememberSaveable { mutableStateOf<String?>(null) }
    var budgetSaving by remember { mutableStateOf(false) }
    fun saveBudget(expected: DomainWeeklyBudgets.State, target: Map<Int, Int>?, undo: Boolean = false) {
        if (busy || budgetSaving) return
        budgetSaving = true
        budgetError = null
        budgetReceipt = null
        budgetScope.launch {
            try {
                when (val result = WeeklyBudgetPersistence.confirm(expected, target, commitBudget, vm.repo::weeklyBudgetState)) {
                    is WeeklyBudgetPersistence.Outcome.Refused -> {
                        budgetError = result.reason
                        if (undo) budgetUndo = null
                    }
                    is WeeklyBudgetPersistence.Outcome.Saved -> {
                        val change = result.write
                        budgetEdit = null
                        budgetUndo = change.takeIf { it.changed && !undo }
                        budgetReceipt = when {
                            undo -> "Modification du temps disponible annulée"
                            !change.changed -> BudgetWords.NOTHING_CHANGED_FR
                            else -> BudgetWords.receipt(WeeklyBudget2027(change.before.minutes.orEmpty()),
                                WeeklyBudget2027(change.after.minutes.orEmpty()), clock.zone.id).first
                        }
                    }
                }
            } finally { budgetSaving = false }
        }
    }
    fun editBudget() {
        if (busy || budgetSaving) return
        budgetSaving = true; budgetError = null; budgetReceipt = null; budgetUndo = null
        budgetScope.launch {
            try { budgetEdit = vm.repo.weeklyBudgetState() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { budgetError = "Lecture des temps disponibles impossible. Réessaie." }
            finally { budgetSaving = false }
        }
    }
    val current = snapshot
    if (current == null) { Page("Planning") { Secondary("Retour", back); Text("Lecture du journal…") }; return }
    val zone = clock.zone.id
    val projection = computed(current.revision, now / 60_000, zone, clock.refresh, recalculation) { SportPlanningBinding.input(vm.pack, current, now, zone) }
    val ready = projection.value
    if (ready == null) { Page("Planning") { Secondary("Retour", back); Text(projection.error ?: "Calcul du planning…") }; return }
    val today = clock.day
    val currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekStart = weekStartText?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: currentMonday
    val calendar = computed(current.revision, ready.first, weekStart, zone, clock.refresh) {
        SportPlanningBinding.calendarInput(vm.pack, current, ready.first, weekStart, 7)
    }
    val calendarRead = calendar.value
    if (calendarRead == null) { Page("Ma semaine") { Secondary("Retour", back); Text(calendar.error ?: "Lecture de la semaine…") }; return }
    val input = calendarRead.input
    val scene = remember(input, weekStart) { PlanningAgenda.scene(input, weekStart, 7) }
    val rows = scene.days.flatMap { it.rows }
    val workouts = remember(current.entries, zone) { PlannedWorkoutPlanning.rows(SportPlanningBinding.canonicalActivities(current), clock.zone) }
    fun reviewWorkout(draft: PlannedWorkoutMoveDraft, at: Long) {
        if (busy || budgetSaving) return
        val fresh = vm.sportState.value?.let(SportPlanningBinding::canonicalActivities)?.singleOrNull { it.id == draft.expected.id }
        if (fresh != draft.expected) { workoutMove = draft; workoutMoveError = "Cette séance a changé. Ferme cette fiche puis ouvre son nouveau créneau."; return }
        val checked = draft.check(nowMillis())
        if (checked.at != at) { workoutMove = draft; workoutMoveError = checked.error ?: "Relis ce nouvel horaire."; return }
        workoutMove = null; workoutMoveError = null
        vm.prepareAssistantActivityMove(draft.expected, at, draft.zoneId)
    }
    fun openWorkoutMove(row: PlanningWorkoutRow, date: LocalDate) {
        if (busy || budgetSaving || row.protectedReason != null) return
        workoutMoveError = null
        workoutMove = PlannedWorkoutPlanning.draft(row.expected, date, clock.zone)
    }
    fun edit(engagement: Engagement2027) {
        formOwner++
        editing = engagement
        editingExpected = current.engagements.toList()
        draft = PlanningForm.draftOf(engagement, today)
        attempted = false; temporalError = null; form = true
    }
    fun write(intent: PlanningIntent, expected: List<SportEngagement> = current.engagements) {
        if (busy || budgetSaving) return
        val ownerAtWrite = formOwner
        val draftAtWrite = draft
        val moveDraftAtWrite = moveDraft
        val updated = PlanningWrites.apply(input.engagements, intent).map(SportPlanningBinding::domain)
        // Une déclaration civile ne vaut pas choix d'un instant ambigu. Pas d'écriture de remplacement.
        temporalError = SportPlanningBinding.unresolvedChange(vm.pack, current, updated, intent, now, zone)
        if (temporalError != null) return
        vm.run(onError = {
            if (intent is PlanningIntent.EditEngagement && formOwner == ownerAtWrite && draft == draftAtWrite) temporalError = it
        }) {
            vm.repo.replaceSportEngagements(expected, updated, zone)
            val fresh = vm.repo.sportSnapshot(vm.pack)
            val after = SportPlanningBinding.input(vm.pack, fresh, nowMillis(), zone).first
            val savedReceipt = PlanningReceipts.of(intent, input.engagements, zone, input.proposals, after.proposals)
            receipt = savedReceipt.textFr
            // The actual control follows the receipt contract, including a declaration that changed nothing.
            undoBefore = expected.takeIf { savedReceipt.undo != null }
            undoAfter = updated.takeIf { savedReceipt.undo != null }
            if (formOwner == ownerAtWrite && draft == draftAtWrite && moveDraft == moveDraftAtWrite) {
                form = false; rowKey = null; move = null; unresolvedMove = null; temporalError = null
            }
        }
    }
    BackHandler(onBack = back)
    Page("Ma semaine", "Cours, séances prévues, propositions et séances réalisées") {
        val weekLabel = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
        Text("Du ${weekStart.format(weekLabel)} au ${weekStart.plusDays(6).format(weekLabel)} · $zone", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("planning-week-range"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton({ weekStartText = weekStart.minusWeeks(1).toString() }, Modifier.testTag("planning-previous-week")) { Text("Semaine précédente") }
            TextButton({ weekStartText = null }, Modifier.testTag("planning-current-week")) { Text("Cette semaine") }
            TextButton({ weekStartText = weekStart.plusWeeks(1).toString() }, Modifier.testTag("planning-next-week")) { Text("Semaine suivante") }
        }
        Text("Les propositions couvrent les 14 jours à venir. Un jour sans trace ne signifie pas un jour sans activité.", style = MaterialTheme.typography.bodySmall)
        Text("Pour déplacer une séance prévue : appui long vers un jour visible, ou bouton Déplacer. Le changement sera vérifié avant confirmation.", style = MaterialTheme.typography.bodySmall)
        Secondary("Retour", back)
        TextButton({ editedActivityId = null; activityEditor = true }, Modifier.testTag("planning-record-activity")) { Text("Noter une activité réalisée") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        (ready.second.unresolved + calendarRead.unresolved).distinctBy { listOf(it.engagementId, it.subject, it.localDate, it.localStartMinute, it.zoneId) }.forEach { issue ->
            SignatureSurface(SignatureTone.CALM) {
                Text("Horaire à préciser", style = MaterialTheme.typography.titleMedium)
                Text(issue.reason, Modifier.testTag("planning-unresolved-reason"))
                Text("Aucun instant n'a été choisi. Corrige l'heure déclarée ; le reste du planning est conservé.")
                TextButton({
                    temporalError = null; attempted = false
                    if (issue.subject == SportPlanner.UnresolvedOccurrence.Subject.MOVE_TARGET && issue.resolvedOriginStartAt != null) {
                        formOwner++; unresolvedMove = issue
                        val d = issue.localDate
                        moveDraft = MoveDraft("%02d/%02d/%d".format(d.dayOfMonth, d.monthValue, d.year), PlanningWords.hm(issue.localStartMinute))
                    } else {
                        edit(input.engagements.first { it.id == issue.engagementId })
                    }
                }, enabled = !busy, modifier = Modifier.testTag("planning-correct-unresolved")) { Text("Corriger l'horaire") }
            }
        }
        temporalError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("planning-time-error")) }
        goalKey?.let { id -> PlanningGoals.sheet(id, scene, input)?.let { sheet ->
            ModalBottomSheet(onDismissRequest = { goalKey = null }) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    GoalSheet2027(sheet, { row -> goalKey = null; rowKey = row.key }, { goalKey = null; openUnplacedRequest++ },
                        { goalKey = null; openGoal(id) }, { goalKey = null; chooseGoals() })
                }
            }
        } }
        Planning2027(scene,
            openDone = { row -> editedActivityId = row.key.removePrefix("done-"); activityEditor = true },
            onAdd = { formOwner++; editing = null; editingExpected = null; temporalError = null; draft = EngagementDraft(); attempted = false; form = true },
            onRow = { rowKey = it.key },
            onRestore = { write(PlanningIntent.RestoreOn(it.engagementId, it.occurrenceDay)) },
            onResume = { write(PlanningIntent.Resume(it.engagementId)) },
            modifier = Modifier.testTag("sport-planning-live"),
            workouts = workouts,
            onWorkout = { row ->
                val fresh = vm.sportState.value?.let(SportPlanningBinding::canonicalActivities)?.singleOrNull { it.id == row.expected.id }
                if (fresh != null && fresh.state == ActivityState.PLANNED && fresh.targets.isNotEmpty()) preview(WeekActions.adoptedPlan(fresh))
                else vm.message.value = "Cette séance n'est plus prévue. Relis la semaine."
            },
            onMoveWorkout = if (busy || budgetSaving) null else { row -> openWorkoutMove(row, row.date) },
            onDropWorkout = if (busy || budgetSaving) null else { row, date ->
                val draft = PlannedWorkoutPlanning.draft(row.expected, date, clock.zone)
                val checked = draft.check(nowMillis())
                if (checked.at != null) reviewWorkout(draft, checked.at) else openWorkoutMove(row, date)
            },
            budget = BudgetWords.section(input.weeklyBudget ?: WeeklyBudget2027()), onEditBudget = ::editBudget, openUnplacedRequest = openUnplacedRequest)
        WeekReviewEntry()
        CalculatedPlanningActions(busy || budgetSaving) { recalculation++ }
        PlanningGoals.band(input)?.let { GoalsBand2027(it, { goal -> goalKey = goal.goalId }, chooseGoals) }
        TrajectorySimulationPanel(vm,current,now)
        if (budgetSaving) Text("Enregistrement ou lecture du temps disponible…", Modifier.testTag("budget-pending"))
        budgetError?.takeIf { budgetEdit == null }?.let { Text(it, Modifier.testTag("budget-error").semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error) }
        budgetReceipt?.let { text ->
            Column(Modifier.testTag("budget-receipt").semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(text)
                val saved = budgetUndo
                val revision = current.entries.firstOrNull { it.kind == "settings" && it.entity == "preferences" }?.id
                if (saved != null && revision == saved.after.revision && DomainWeeklyBudgets.declared(current.input.settings.weeklyMinutes) == saved.after.minutes)
                    TextButton({ saveBudget(saved.after, saved.before.minutes, undo = true) }, enabled = !busy && !budgetSaving,
                        modifier = Modifier.testTag("budget-undo")) { Text("Annuler") }
            }
        }
        // Sans instant exact, une contradiction ne reçoit pas une heure inventée dans l'agenda.
        input.contradictions.filter { it.originStartAt == null }.forEach { conflict ->
            SignatureSurface(SignatureTone.CALM) {
                Text(conflict.label)
                Text(conflict.reason)
                TextButton({ write(PlanningIntent.RestoreOn(conflict.engagementId,
                    conflict.localDate.atStartOfDay(ZoneId.of(conflict.zoneId)).toInstant().toEpochMilli())) }, enabled = !busy && !budgetSaving) {
                    Text("Rétablir la date")
                }
            }
        }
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
    workoutMove?.let { moving ->
        ModalBottomSheet(onDismissRequest = { if (!busy) { workoutMove = null; workoutMoveError = null } }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                workoutMoveError?.let { Text(it, Modifier.padding(20.dp).testTag("planning-workout-stale"), color = MaterialTheme.colorScheme.error) }
                PlannedWorkoutMoveSheet(moving, now, busy || budgetSaving, { workoutMove = it; workoutMoveError = null },
                    { at -> reviewWorkout(moving, at) }, { workoutMove = null; workoutMoveError = null })
            }
        }
    }
    if (activityEditor) {
        val activity = current.input.activities.firstOrNull { it.id == editedActivityId }
        if (editedActivityId != null && activity == null) {
            LaunchedEffect(editedActivityId) { activityEditor = false; vm.message.value = "Cette activité n'est plus dans le journal." }
        } else ActivityForm(activity, current.input.activities, dismiss = { activityEditor = false },
            courseOptions = vm::activityCourseChoices,
            remove = activity?.let { saved -> { vm.deleteWorkout(saved.id) { activityEditor = false } } }) { saved ->
            vm.saveActivity(saved) { activityEditor = false }
        }
    }
    // D-824-01 : le formulaire dépasse la hauteur de la feuille développée (« Fermer » hors écran en 411×891 dp ;
    // « Enregistrer » inatteignable en 360×640 dp, texte 130 %). L'hôte le rend défilant ; le composant Claude est inchangé.
    val displayedOwner = formOwner
    fun closeDisplayedForm() {
        if (formOwner == displayedOwner) { formOwner++; form = false }
    }
    if (form) ModalBottomSheet(onDismissRequest = ::closeDisplayedForm) { Column(Modifier.verticalScroll(rememberScrollState())) {
        val staleEdit = editing != null && editingExpected?.associateBy { it.id } != current.engagements.associateBy { it.id }
        if (staleEdit) {
            Text("Le planning a changé pendant la modification. Aucun changement du formulaire n’a été enregistré. Relire le cours remplace les champs par sa version actuelle.",
                Modifier.testTag("planning-form-stale").semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
            val latest = input.engagements.firstOrNull { it.id == editing?.id }
            TextButton({ latest?.let(::edit) }, enabled = !busy && latest != null,
                modifier = Modifier.testTag("planning-form-reread")) { Text("Relire le cours actuel") }
        }
        temporalError?.let { Text(it, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("planning-form-error").semantics { liveRegion = LiveRegionMode.Polite }) }
        EngagementForm2027(if (editing == null) PlanningForm.TITLE_ADD else PlanningForm.TITLE_EDIT,
            draft, { draft = it }, if (attempted) PlanningForm.check(draft, today, editing != null) else null,
            "Enregistrer", onSubmit = {
                attempted = true
                val original = editing
                val intent = if (original == null) PlanningForm.toAdd(draft, zone, today) { UUID.randomUUID().toString() }
                    else PlanningForm.toEdit(draft, original, today)
                if (intent != null) {
                    if (original == null) write(intent)
                    else if (staleEdit) temporalError = "Relis le cours actuel avant d’enregistrer une modification."
                    else editingExpected?.let { write(intent, it) }
                }
            }, onClose = ::closeDisplayedForm, editing = editing != null)
    } }
    budgetEdit?.let { expected ->
        ModalBottomSheet(onDismissRequest = { if (!budgetSaving) budgetEdit = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            WeeklyBudgetSheet2027(WeeklyBudget2027(expected.minutes.orEmpty()),
                onSave = { saveBudget(expected, it.budget.minutesByDay) }, onCancel = { if (!budgetSaving) budgetEdit = null },
                modifier = Modifier.verticalScroll(rememberScrollState()), busy = budgetSaving, errorText = budgetError)
        }
    }
    val selected = rows.firstOrNull { it.key == rowKey }
    if (selected is PlannedRow && move == null && !form) ModalBottomSheet(onDismissRequest = { rowKey = null }) {
        CourseSheet2027(PlanningAgenda.courseSheet(selected, input), onAction = { action ->
            when (action) {
                CourseAction.MOVE_DAY -> { formOwner++; move = selected; moveDraft = PlanningForm.moveDraftOf(selected, zone); attempted = false; temporalError = null }
                CourseAction.EDIT -> {
                    edit(input.engagements.first { it.id == selected.engagementId })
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
    move?.let { row -> ModalBottomSheet(onDismissRequest = { formOwner++; move = null }) { Column(Modifier.verticalScroll(rememberScrollState())) {
        temporalError?.let { Text(it, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("planning-move-error").semantics { liveRegion = LiveRegionMode.Polite }) }
        MoveForm2027(PlanningForm.TITLE_MOVE, row.titleFr, moveDraft, { moveDraft = it },
            if (attempted) PlanningForm.checkMove(moveDraft, today) else null,
            onSubmit = { attempted = true; PlanningForm.toMove(moveDraft, row,
                input.engagements.firstOrNull { it.id == row.engagementId }, today) { UUID.randomUUID().toString() }?.let(::write) },
            onClose = { formOwner++; move = null })
    } } }
    unresolvedMove?.let { issue -> ModalBottomSheet(onDismissRequest = { formOwner++; unresolvedMove = null }) {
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
            }, onClose = { formOwner++; unresolvedMove = null })
    } }
    ending?.let { intent -> Confirm("Arrêter ce cours ?", "Les activités réalisées restent dans le journal.", "Arrêter", { ending = null }) {
        write(intent); ending = null
    } }
}
