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
    chooseGoals: (() -> Unit)? = null,
    initialDraft: EngagementDraft? = null,
    onOpenGoalSource: ((Goal, GoalProgram?) -> Unit)? = null,
    commitBudget: suspend (DomainWeeklyBudgets.State, Map<Int, Int>?) -> DomainWeeklyBudgets.Write = { expected, minutes -> vm.repo.replaceWeeklyBudgets(expected, minutes) },
) {
    val memory: CentralNavigationMemory = viewModel()
    val epoch by vm.dataEpoch.collectAsState()
    memory.ensureEpoch(epoch)
    val owner = rememberVolatileEditorOwner(memory, "sport-planning")
    VolatileUiStateHost(memory.editorUiState(owner)) {
        SportPlanningEditor(vm, back, preview, nowMillis, openGoal, chooseGoals, initialDraft, onOpenGoalSource, commitBudget)
    }
}

@Composable
private fun SportPlanningEditor(vm: AppModel, back: () -> Unit, preview: (Plan) -> Unit, nowMillis: () -> Long,
    openGoal: (String) -> Unit, chooseGoals: (() -> Unit)?, initialDraft: EngagementDraft?,
    onOpenGoalSource: ((Goal, GoalProgram?) -> Unit)?,
    commitBudget: suspend (DomainWeeklyBudgets.State, Map<Int, Int>?) -> DomainWeeklyBudgets.Write,
) {
    val snapshot by vm.sportState.collectAsState()
    val busy by vm.busy.collectAsState()
    val settings = snapshot?.input?.settings ?: Settings()
    val clock = rememberCivilClock(settings, now = nowMillis)
    val now = clock.now
    var weekStartText by rememberSaveable { mutableStateOf<String?>(null) }
    var workoutMove by rememberSaveable { mutableStateOf<PlannedWorkoutMoveDraft?>(null) }
    val workoutReview = rememberSaveable { PlanningWorkoutReviewContinuity() }
    var workoutMoveError by workoutReview.error
    var recalculation by rememberSaveable { mutableIntStateOf(0) }
    // D-824-02 : les états de l'écran sont déclarés avant tout retour anticipé. Chaque écriture change la révision du
    // journal ; `computed` repart alors de zéro et l'écran repasse un instant par « Calcul du planning… ». Des remember
    // placés après ce retour sortaient de la composition : le reçu et « Annuler la modification » étaient perdus.
    // Leurs valeurs initiales sont constantes et ne dépendent ni de l'instantané ni du calcul : les déplacer est sûr.
    var openUnplacedRequest by rememberSaveable { mutableLongStateOf(0L) }
    var goalSelection by rememberSaveable { mutableStateOf<PlanningGoalSelection?>(null) }
    var rowSelection by rememberSaveable { mutableStateOf<PlanningRowSelection?>(null) }
    // A completed write owns only the form reviewed when it started, never a later draft.
    var formOwner by rememberSaveable { mutableLongStateOf(0L) }
    var form by rememberSaveable { mutableStateOf(initialDraft != null) }
    var editing by rememberSaveable { mutableStateOf<Engagement2027?>(null) }
    // The form owns the state actually reviewed, not a newer state emitted while it stays open.
    var editingExpected by rememberSaveable { mutableStateOf<List<SportEngagement>?>(null) }
    var draft by rememberSaveable { mutableStateOf(initialDraft ?: EngagementDraft()) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var move by rememberSaveable { mutableStateOf<PlannedRow?>(null) }
    var moveSelection by rememberSaveable { mutableStateOf<PlanningRowSelection?>(null) }
    var moveDraft by rememberSaveable { mutableStateOf(MoveDraft("", "")) }
    var unresolvedMove by rememberSaveable { mutableStateOf<SportPlanner.UnresolvedOccurrence?>(null) }
    val writeState = rememberSaveable { PlanningWriteContinuity() }
    var temporalError by writeState.error
    SideEffect { writeState.currentOwner = formOwner }
    var receipt by writeState.receipt
    var activityEditor by rememberSaveable { mutableStateOf(false) }
    var editedActivityId by rememberSaveable { mutableStateOf<String?>(null) }
    var activitySource by rememberSaveable { mutableStateOf<Activity?>(null) }
    var undoBefore by writeState.undoBefore
    var undoAfter by writeState.undoAfter
    val epoch by vm.dataEpoch.collectAsState()
    val gestures = rememberConsentSettingsGestures(epoch to formOwner) { vm.dataEpoch.value to formOwner }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val startedSession = rememberSaveable { PlanningSessionStartContinuity() }
    val currentBack by rememberUpdatedState(back)
    val sessionReturn = startedSession.completed
    LaunchedEffect(sessionReturn?.id, lifecycleState) {
        if (sessionReturn != null && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            if (startedSession.consume(formOwner, rowSelection?.token)) { formOwner++; rowSelection = null; currentBack() }
        }
    }
    val completion = writeState.completed
    val reviewedWorkout = workoutReview.ready
    LaunchedEffect(reviewedWorkout?.id, lifecycleState) {
        if (reviewedWorkout != null && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            if (formOwner == reviewedWorkout.owner && workoutMove == reviewedWorkout.draft) { formOwner++; workoutMove = null; workoutMoveError = null }
            workoutReview.consumed(reviewedWorkout)
        }
    }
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
    // The activity editor depends only on the journal snapshot. It is composed before the planning calculation:
    // each write changes the revision and the screen passes through « Calcul du planning… » ; composed after that
    // early return, the open editor left the composition at that moment, lost its owner token and its receipt, then
    // came back as a fresh form with activityEditor still true (and « Semaine suivante » silently ignored).
    if (activityEditor) {
        val source = activitySource
        val latest = source?.let { expected -> SportPlanningBinding.canonicalActivities(current).singleOrNull { it.id == expected.id } }
            ?.takeIf { it.state == ActivityState.COMPLETED || it.state == ActivityState.PARTIAL }
        ActivityFormWithReceipt(source, latest, current.input.activities, dismiss = { activityEditor = false },
            canonicalSource = source, courseOptions = vm::activityCourseChoices,
            remove = source?.let { saved -> { vm.deleteWorkout(saved.id) { activityEditor = false } } }) { expected, value, failed, accepted ->
            vm.saveActivity(expected, value, onError = failed, onSaved = accepted)
        }
    }
    val zone = clock.zone.id
    // The move sheet only needs the selected source, its draft and the clock: it stays composed while the planning is
    // recalculated (after a write, an external change, a recreation or a new minute). Before, composed after the
    // « Calcul… » early return, it vanished and came back during each recalculation, so a confirmation could hit
    // nothing. While the current rows are not known yet, a confirmation is refused with the existing message and no write.
    var moveRows: List<PlanningRow>? = null
    var moveWrite: ((PlanningIntent, List<SportEngagement>) -> Unit)? = null
    move?.let { row -> ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismissRequest = { formOwner++; move = null }) { Column(Modifier.verticalScroll(rememberScrollState())) {
        temporalError?.let { Text(it, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("planning-move-error").semantics { liveRegion = LiveRegionMode.Polite }) }
        MoveForm2027(PlanningForm.TITLE_MOVE, row.titleFr, moveDraft, { moveDraft = it },
            if (attempted) PlanningForm.checkMove(moveDraft, moveSelection?.expectedEngagements?.singleOrNull { it.id == row.engagementId }
                ?.let { Instant.ofEpochMilli(nowMillis()).atZone(ZoneId.of(it.zoneId)).toLocalDate() } ?: clock.day) else null,
            onSubmit = {
                attempted = true
                val source = moveSelection
                val course = source?.expectedEngagements?.singleOrNull { it.id == row.engagementId }
                val shownRows = moveRows
                val send = moveWrite
                if (source == null || course == null || shownRows == null || send == null ||
                    !source.current(shownRows, current.revision, zone, clock.day))
                    temporalError = "Ce cours ou son contexte civil a changé. Tes champs restent conservés ; ferme puis rouvre sa source avant de confirmer."
                else PlanningForm.toMove(moveDraft, row, SportPlanningBinding.experience(course),
                    Instant.ofEpochMilli(nowMillis()).atZone(ZoneId.of(course.zoneId)).toLocalDate()) { UUID.randomUUID().toString() }
                    ?.let { send(it, source.expectedEngagements) }
            },
            onClose = { formOwner++; move = null; moveSelection = null },
            zoneId = moveSelection?.expectedEngagements?.singleOrNull { it.id == row.engagementId }?.zoneId)
    } } }
    // Recreation keeps the exact projection of the same revision, minute and zone (RAM, never a Bundle): restored
    // sheets, selections and confirmations are composed in the first frame instead of after a background read.
    val projection = retainedComputed(vm, "sport-planning-projection", epoch, current.revision, now / 60_000, zone, clock.refresh, recalculation) { SportPlanningBinding.input(vm.pack, current, now, zone) }
    val ready = projection.value
    if (ready == null) { Page("Planning") { Secondary("Retour", back); Text(projection.error ?: "Calcul du planning…") }; return }
    val today = clock.day
    val currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekStart = weekStartText?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: currentMonday
    val calendar = retainedComputed(vm, "sport-planning-calendar", epoch, current.revision, ready.first, weekStart, zone, clock.refresh) {
        SportPlanningBinding.calendarInput(vm.pack, current, ready.first, weekStart, 7)
    }
    val calendarRead = calendar.value
    if (calendarRead == null) { Page("Ma semaine") { Secondary("Retour", back); Text(calendar.error ?: "Lecture de la semaine…") }; return }
    val input = calendarRead.input
    val scene = remember(input, weekStart) { PlanningAgenda.scene(input, weekStart, 7) }
    val rows = scene.days.flatMap { it.rows }
    moveRows = rows
    LaunchedEffect(completion?.id, lifecycleState, current.revision, rows) {
        if (completion != null && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            // The receipt is published by the write itself, the new snapshot by the repository observer: either can
            // arrive first. While this screen still shows the revision the write started from, the receipt waits
            // (this effect is keyed on the revision) instead of being consumed against the old head, which used to
            // drop the newer draft's continuation and refuse its explicit confirmation (CI only, under load).
            if (completion.writtenRevision != current.revision && completion.baseRevision == current.revision) return@LaunchedEffect
            if (formOwner == completion.owner && rowSelection?.token == completion.selection) {
                if (draft == completion.draft && moveDraft == completion.move) {
                    formOwner++; form = false; rowSelection = null; move = null; moveSelection = null; unresolvedMove = null; temporalError = null
                } else if (move != null && completion.writtenRevision == current.revision &&
                    moveSelection?.zoneId == zone && moveSelection?.civilDay == today) {
                    // A newer target entered while OUR write was pending can continue from that exact acknowledged head.
                    // External updates never receive this authority.
                    val acknowledged = rows.filterIsInstance<PlannedRow>().singleOrNull { it.key == move?.key }
                    if (acknowledged != null) {
                        val continued = PlanningRowSelection(acknowledged, current.revision, zone, today, current.engagements, null)
                        move = acknowledged; moveSelection = continued; rowSelection = continued
                    }
                }
            }
            writeState.consumed(completion)
        }
    }
    val workouts = remember(current.entries, zone) { PlannedWorkoutPlanning.rows(SportPlanningBinding.canonicalActivities(current), clock.zone) }
    fun liveContextCurrent(): Boolean {
        val live = vm.sportState.value ?: return false
        val liveZone = AmbitionPathFeedClock.presentationZone(live.input.settings)
        return live.revision == current.revision && liveZone.id == zone &&
            Instant.ofEpochMilli(nowMillis()).atZone(liveZone).toLocalDate() == today
    }
    fun liveSelectionCurrent(source: PlanningRowSelection): Boolean {
        val live = vm.sportState.value ?: return false
        val liveZone = AmbitionPathFeedClock.presentationZone(live.input.settings)
        return rowSelection?.token == source.token && source.revision == live.revision && source.zoneId == liveZone.id &&
            source.civilDay == Instant.ofEpochMilli(nowMillis()).atZone(liveZone).toLocalDate()
    }
    fun selectRow(row: PlanningRow) {
        gestures.bind {
            if (!liveContextCurrent() || rows.none { it == row }) vm.message.value = "Ce cours ou cette proposition a changé. Relis la semaine avant de l’ouvrir."
            else {
                formOwner++
                val proposal = (row as? ProposedRow)?.let { shown -> ready.second.proposals.singleOrNull {
                    it.slot.startAt == shown.startAt && it.proposal.plan?.plan?.id == shown.planId
                } }
                rowSelection = PlanningRowSelection(row, current.revision, zone, today, current.engagements, proposal)
            }
        }()
    }
    fun dismissRow(source: PlanningRowSelection) {
        if (rowSelection?.token == source.token) { formOwner++; rowSelection = null }
    }
    fun liveGoalSelectionCurrent(source: PlanningGoalSelection): Boolean = goalSelection?.token == source.token &&
        vm.sportState.value?.let { source.current(it, nowMillis()) } == true
    fun dismissGoal(source: PlanningGoalSelection) {
        if (goalSelection?.token == source.token) { formOwner++; goalSelection = null }
    }
    fun changeWeek(value: String?) {
        if (rowSelection == null && goalSelection == null && !form && move == null && !activityEditor &&
            workoutMove == null && writeState.pending == null && !budgetSaving) {
            formOwner++
            weekStartText = value
        }
    }
    fun reviewWorkout(draft: PlannedWorkoutMoveDraft, at: Long) {
        gestures.bind {
            if (!busy && !budgetSaving && workoutReview.pending == null) {
                val fresh = vm.sportState.value?.let(SportPlanningBinding::canonicalActivities)?.singleOrNull { it.id == draft.expected.id }
                val checked = draft.check(nowMillis())
                when {
                    fresh != draft.expected -> { workoutMove = draft; workoutMoveError = "Cette séance a changé. Ferme cette fiche puis ouvre son nouveau créneau." }
                    checked.at != at -> { workoutMove = draft; workoutMoveError = checked.error ?: "Relis ce nouvel horaire." }
                    else -> workoutReview.begin(formOwner, draft)?.let { ticket ->
                        vm.prepareAssistantActivityMove(draft.expected, at, draft.zoneId,
                            onError = { workoutReview.fail(ticket, it) }, onPrepared = { workoutReview.prepared(ticket) })
                    }
                }
            }
        }.invoke()
    }
    fun openWorkoutMove(row: PlanningWorkoutRow, date: LocalDate) {
        if (busy || budgetSaving || workoutReview.pending != null || row.protectedReason != null) return
        formOwner++
        workoutMoveError = null
        workoutMove = PlannedWorkoutPlanning.draft(row.expected, date, clock.zone)
    }
    fun edit(engagement: Engagement2027) {
        if (busy || writeState.pending != null) return
        formOwner++
        editing = engagement
        editingExpected = current.engagements.toList()
        draft = PlanningForm.draftOf(engagement, today)
        attempted = false; temporalError = null; form = true
    }
    fun performWrite(intent: PlanningIntent, expected: List<SportEngagement>) {
        if (busy || budgetSaving || writeState.pending != null) return
        if (!liveContextCurrent()) {
            temporalError = "Ce cours ou le contexte de la semaine a changé. Relis sa source avant de confirmer."
            return
        }
        val ticket = writeState.begin(formOwner, draft, moveDraft, rowSelection?.token, current.revision) ?: return
        val sourceEpoch = epoch
        val before = expected.map(SportPlanningBinding::experience)
        val requestedAt = nowMillis()
        vm.run(onError = { writeState.fail(ticket, it) { late -> vm.message.value = late } }) {
            val updated = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                PlanningWrites.apply(before, intent).map(SportPlanningBinding::domain)
            }
            val issue = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                SportPlanningBinding.unresolvedChange(vm.pack, current, updated, intent, requestedAt, zone)
            }
            if (issue != null) { writeState.fail(ticket, issue) { late -> vm.message.value = late }; return@run }
            vm.repo.replaceSportEngagements(expected, updated, zone, verifySource = {
                require(vm.dataEpoch.value == sourceEpoch) { "Les données ont changé. Rouvre le planning avant de confirmer." }
            })
            val fresh = vm.repo.sportSnapshot(vm.pack)
            val receiptAt = nowMillis()
            val after = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                SportPlanningBinding.input(vm.pack, fresh, receiptAt, zone).first
            }
            val savedReceipt = PlanningReceipts.of(intent, before, zone, input.proposals, after.proposals)
            if (vm.dataEpoch.value == sourceEpoch) writeState.accepted(ticket, savedReceipt.textFr,
                expected.takeIf { savedReceipt.undo != null }, updated.takeIf { savedReceipt.undo != null }, fresh.revision)
        }
    }
    fun write(intent: PlanningIntent, expected: List<SportEngagement> = current.engagements) {
        gestures.bind { performWrite(intent, expected) }.invoke()
    }
    moveWrite = { intent, expected -> write(intent, expected) }
    BackHandler(onBack = gestures.bind { currentBack() })
    Page("Ma semaine", "Cours, séances prévues, propositions et séances réalisées") {
        val weekLabel = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
        Text("Du ${weekStart.format(weekLabel)} au ${weekStart.plusDays(6).format(weekLabel)} · $zone", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("planning-week-range"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(gestures.bind { changeWeek(weekStart.minusWeeks(1).toString()) }, Modifier.testTag("planning-previous-week")) { Text("Semaine précédente") }
            TextButton(gestures.bind { changeWeek(null) }, Modifier.testTag("planning-current-week")) { Text("Cette semaine") }
            TextButton(gestures.bind { changeWeek(weekStart.plusWeeks(1).toString()) }, Modifier.testTag("planning-next-week")) { Text("Semaine suivante") }
        }
        Text("Les propositions couvrent les 14 jours à venir. Un jour sans trace ne signifie pas un jour sans activité.", style = MaterialTheme.typography.bodySmall)
        Text("Pour déplacer une séance prévue : appui long vers un jour visible, ou bouton Déplacer. Le changement sera vérifié avant confirmation.", style = MaterialTheme.typography.bodySmall)
        Secondary("Retour", back)
        TextButton({ formOwner++; editedActivityId = null; activitySource = null; activityEditor = true }, Modifier.testTag("planning-record-activity")) { Text("Noter une activité réalisée") }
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
        goalSelection?.let { source ->
            ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismissRequest = gestures.bind { dismissGoal(source) }) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    if (!source.current(current, nowMillis())) {
                        Text(source.sheet.titleFr, style = MaterialTheme.typography.titleMedium)
                        source.sheet.programFr?.let { Text(it) }
                        Text("Jour relu : ${source.civilDay} (${source.zoneId})")
                        Text("Cet objectif, son programme ou les propositions ont changé. Aucun autre programme ne remplace cette fiche ; reviens à la semaine pour relire sa source.", Modifier.testTag("planning-goal-selection-stale"))
                    } else GoalSheet2027(source.sheet,
                        { row -> gestures.bind { if (liveGoalSelectionCurrent(source)) { goalSelection = null; selectRow(row) } }() },
                        gestures.bind { if (liveGoalSelectionCurrent(source)) { dismissGoal(source); openUnplacedRequest++ } },
                        gestures.bind { if (liveGoalSelectionCurrent(source)) {
                            dismissGoal(source)
                            if (onOpenGoalSource != null) onOpenGoalSource(source.goal, source.parent) else openGoal(source.goal.id)
                        } },
                        chooseGoals?.let { choose -> gestures.bind { if (liveGoalSelectionCurrent(source)) { dismissGoal(source); choose() } } })
                    TextButton(gestures.bind { dismissGoal(source) }, Modifier.testTag("planning-goal-selection-close")) { Text("Revenir à la semaine") }
                }
            }
        }
        Planning2027(scene,
            openDone = { row -> gestures.bind {
                val shown = current.input.activities.singleOrNull { it.id == row.key.removePrefix("done-") }
                val latest = vm.sportState.value?.let(SportPlanningBinding::canonicalActivities)?.singleOrNull { it.id == shown?.id }
                if (!liveContextCurrent() || shown == null || latest != shown || !ActivityFacts.isCompleted(shown))
                    vm.message.value = "Cette activité réalisée a changé. Relis sa source avant de la corriger."
                else { formOwner++; editedActivityId = shown.id; activitySource = shown; activityEditor = true }
            }() },
            onAdd = { formOwner++; editing = null; editingExpected = null; temporalError = null; draft = EngagementDraft(); attempted = false; form = true },
            onRow = ::selectRow,
            onRestore = { write(PlanningIntent.RestoreOn(it.engagementId, it.occurrenceDay)) },
            onResume = { write(PlanningIntent.Resume(it.engagementId)) },
            modifier = Modifier.testTag("sport-planning-live"),
            workouts = workouts,
            onWorkout = { row -> gestures.bind {
                val fresh = vm.sportState.value?.let(SportPlanningBinding::canonicalActivities)?.singleOrNull { it.id == row.expected.id }
                when {
                    !liveContextCurrent() -> vm.message.value = "Le jour ou le contexte de cette séance a changé. Relis la semaine."
                    fresh != row.expected -> vm.message.value = "Cette séance a changé. Relis la semaine avant d’ouvrir son aperçu."
                    fresh == null || fresh.state != ActivityState.PLANNED -> vm.message.value = "Cette activité n’est plus une séance prévue."
                    fresh.targets.isEmpty() -> vm.message.value = "Cette activité prévue ne contient pas de prescription de séance à afficher."
                    else -> preview(WeekActions.adoptedPlan(fresh))
                }
            }.invoke() },
            onMoveWorkout = if (busy || budgetSaving) null else { row -> openWorkoutMove(row, row.date) },
            onDropWorkout = if (busy || budgetSaving) null else { row, date ->
                val draft = PlannedWorkoutPlanning.draft(row.expected, date, clock.zone)
                val checked = draft.check(nowMillis())
                if (checked.at != null) reviewWorkout(draft, checked.at) else openWorkoutMove(row, date)
            },
            budget = BudgetWords.section(input.weeklyBudget ?: WeeklyBudget2027()), onEditBudget = ::editBudget, openUnplacedRequest = openUnplacedRequest)
        WeekReviewEntry()
        CalculatedPlanningActions(busy || budgetSaving) { recalculation++ }
        PlanningGoals.band(input)?.let { GoalsBand2027(it, { goal -> gestures.bind {
            if (liveContextCurrent()) {
                val source = PlanningGoalSelection.read(goal.goalId, current, scene, input, today, clock.zone)
                if (source != null) { formOwner++; goalSelection = source }
                else vm.message.value = "Cet objectif ou son programme n’est plus disponible. Relis sa source."
            } else vm.message.value = "Le contexte de cet objectif a changé. Relis la semaine."
        }() }, chooseGoals?.let { choose -> gestures.bind { if (liveContextCurrent()) { formOwner++; choose() } } }) }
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
        if (undoable) TextButton(gestures.bind {
            val before = undoBefore ?: return@bind
            val expected = undoAfter ?: return@bind
            val sourceEpoch = epoch
            vm.run(onError = { temporalError = it }) {
                // Pour annuler un ajout, conserver son identité avec le statut ENDED, sans effacer son historique.
                val restore = before + expected.filter { e -> before.none { it.id == e.id } }.map { it.copy(status = SportEngagement.Status.ENDED) }
                vm.repo.replaceSportEngagements(expected, restore, zone, verifySource = { require(vm.dataEpoch.value == sourceEpoch) { "Les données ont changé. Relis le planning." } })
                undoBefore = null; undoAfter = null; receipt = "Modification annulée"
            }
        }, enabled = !busy) { Text("Annuler la modification") }
    }
    workoutMove?.let { moving ->
        ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismissRequest = { if (!busy && workoutReview.pending == null) { workoutMove = null; workoutMoveError = null } }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                workoutMoveError?.let { Text(it, Modifier.padding(20.dp).testTag("planning-workout-stale"), color = MaterialTheme.colorScheme.error) }
                if (workoutReview.pending != null) Text("Vérification du déplacement…", Modifier.padding(20.dp).testTag("planning-workout-preparing"))
                PlannedWorkoutMoveSheet(moving, now, busy || budgetSaving || workoutReview.pending != null, { if (workoutReview.pending == null) { workoutMove = it; workoutMoveError = null } },
                    { at -> reviewWorkout(moving, at) }, { workoutMove = null; workoutMoveError = null })
            }
        }
    }
    // D-824-01 : le formulaire dépasse la hauteur de la feuille développée (« Fermer » hors écran en 411×891 dp ;
    // « Enregistrer » inatteignable en 360×640 dp, texte 130 %). L'hôte le rend défilant ; le composant Claude est inchangé.
    val displayedOwner = formOwner
    fun closeDisplayedForm() {
        if (formOwner == displayedOwner) { formOwner++; form = false }
    }
    if (form) ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismissRequest = ::closeDisplayedForm) { Column(Modifier.verticalScroll(rememberScrollState())) {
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
    val selectedSource = rowSelection
    val selectionCurrent = selectedSource != null && selectedSource.current(rows, current.revision, zone, today) &&
        (selectedSource.row !is ProposedRow || selectedSource.proposal(ready.second.proposals) != null)
    val selected = selectedSource?.row
    if (selectedSource != null && !selectionCurrent && writeState.pending == null && writeState.completed == null && move == null && !form) {
        ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismissRequest = gestures.bind { dismissRow(selectedSource) }) {
            Column(Modifier.padding(20.dp)) {
                Text(selectedSource.row.titleFr, style = MaterialTheme.typography.titleMedium)
                Text("${GoalDates.display(selectedSource.row.startAt, ZoneId.of(selectedSource.zoneId))} · ${selectedSource.row.timeFr} (${selectedSource.zoneId})")
                Text("Cette proposition ou ce cours a changé. Aucun autre candidat ne remplace ta sélection ; ferme cette fiche puis ouvre la source actuelle.", Modifier.testTag("planning-selection-stale"))
                TextButton(gestures.bind { dismissRow(selectedSource) }) { Text("Revenir à la semaine") }
            }
        }
    }
    // The course confirmation lives at screen level: a modal sheet does not restore its own saved state.
    // Saved with its course token: the selection itself comes back a frame later after recreation.
    val savedCourseConfirmation = rememberSaveable { mutableStateOf<String?>(null) }
    val confirmationToken = selectedSource?.token?.toString()
    val courseConfirmation = remember(confirmationToken) { object : MutableState<CourseAction?> {
        override var value: CourseAction?
            get() = savedCourseConfirmation.value?.takeIf { confirmationToken != null && it.substringBefore('|') == confirmationToken }
                ?.substringAfter('|')?.let { name -> CourseAction.entries.firstOrNull { it.name == name } }
            set(action) { savedCourseConfirmation.value = action?.let { "$confirmationToken|${it.name}" } }
        override fun component1() = value
        override fun component2(): (CourseAction?) -> Unit = { value = it }
    } }
    if (selectionCurrent && selected is PlannedRow && move == null && !form) ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismissRequest = gestures.bind { dismissRow(requireNotNull(selectedSource)) }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        val openedCourse = requireNotNull(selectedSource)
        TextButton(gestures.bind { dismissRow(openedCourse) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-course-close")) { Text("Revenir à la semaine") }
        Text("Horaires affichés dans ${openedCourse.zoneId}", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
        key(openedCourse.token) { CourseSheet2027(PlanningAgenda.courseSheet(selected, input), confirmationState = courseConfirmation, onAction = { action ->
            gestures.bind {
            if (!liveSelectionCurrent(openedCourse)) vm.message.value = "Ce cours a changé ou sa fiche a été fermée. Relis la semaine avant d’agir."
            else when (action) {
                CourseAction.MOVE_DAY -> {
                    if (!busy && writeState.pending == null) {
                        val source = requireNotNull(selectedSource)
                        val course = source.expectedEngagements.single { it.id == selected.engagementId }
                        formOwner++; move = selected; moveSelection = source
                        moveDraft = PlanningForm.moveDraftOf(selected, course.zoneId); attempted = false; temporalError = null
                    }
                }
                CourseAction.EDIT -> {
                    edit(input.engagements.first { it.id == selected.engagementId })
                }
                else -> PlanningAgenda.intentFor(selected, action) { UUID.randomUUID().toString() }?.let {
                    write(it, requireNotNull(selectedSource).expectedEngagements)
                }
            }
            }()
        }) }
        }
    }
    if (selectionCurrent && selected is ProposedRow) ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismissRequest = gestures.bind { dismissRow(requireNotNull(selectedSource)) }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        val openedProposal = requireNotNull(selectedSource)
        TextButton(gestures.bind { dismissRow(openedProposal) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("planning-proposal-close")) { Text("Revenir à la semaine") }
        Text("Horaires affichés dans ${openedProposal.zoneId}", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
        val proposed = openedProposal.proposal(ready.second.proposals)
        ProposalSheet2027(PlanningAgenda.proposalSheet(selected, input),
            onView = { gestures.bind {
                if (liveSelectionCurrent(openedProposal)) proposed?.proposal?.plan?.plan?.let(preview)
                else vm.message.value = "Cette proposition a changé. Relis la semaine avant d’ouvrir son aperçu."
            }.invoke() },
            onStart = { gestures.bind {
                if (liveSelectionCurrent(openedProposal)) proposed?.let { p ->
                    if (!vm.busy.value) {
                        val ticket = startedSession.begin(formOwner, openedProposal.token)
                        vm.startPlannedSession(p.slot, p.proposal) { startedSession.accepted(ticket) }
                    }
                } else vm.message.value = "Cette proposition a changé. Relis la semaine avant de commencer."
            }.invoke() })
        }
    }
    unresolvedMove?.let { issue -> ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismissRequest = { formOwner++; unresolvedMove = null }) {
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
            }, onClose = { formOwner++; unresolvedMove = null }, zoneId = issue.zoneId)
    } }

}
