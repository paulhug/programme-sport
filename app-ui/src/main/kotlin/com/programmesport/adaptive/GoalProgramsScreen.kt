package com.programmesport.adaptive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.util.UUID

@Composable
fun GoalProgramsScreen(vm: AppModel, state: Snapshot, dismiss: () -> Unit, initialId: String? = null,
    onOpenAmbition: ((GoalProgram, Goal) -> Unit)? = null, onAsk: ((GoalProgram) -> Unit)? = null) {
    // Navigation identity may survive process recreation; titles, forms and source facts stay in RAM.
    val selection: MutableState<String?> = rememberSaveable(initialId) { mutableStateOf(initialId) }
    val memory: CentralNavigationMemory = androidx.lifecycle.viewmodel.compose.viewModel()
    val owner = rememberVolatileEditorOwner(memory, "goal-programs")
    VolatileUiStateHost(memory.editorUiState(owner)) {
        GoalProgramsScreenContent(vm, state, { memory.releaseEditor(owner); dismiss() }, initialId, selection, onOpenAmbition, onAsk)
    }
}

@Composable
private fun GoalProgramsScreenContent(vm: AppModel, state: Snapshot, dismiss: () -> Unit, initialId: String?, selection: MutableState<String?>, onOpenAmbition: ((GoalProgram, Goal) -> Unit)?, onAsk: ((GoalProgram) -> Unit)?) {
    val busy by vm.busy.collectAsState()
    val civil = rememberCivilClock(state.settings)
    var selectedId by selection
    var editing by rememberSaveable { mutableStateOf<GoalProgramEditDraft?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var creationError by rememberSaveable(creating) { mutableStateOf<String?>(null) }
    if (creating) GoalProgramComposer(state, vm.pack, { creating = false }, busy = busy, failure = creationError,
        submit = { ticket, failed, committed ->
            creationError = null
            vm.saveGoalProgram(ticket.program, ticket.goals, ticket.expected, onError = failed, done = committed)
        },
        onCreated = { programId -> creating = false; selectedId = programId },
        onOpenExisting = { programId -> creating = false; selectedId = programId },
    ) { _, _, _ -> error("La création utilise son accusé d’enregistrement.") }

    val childNavigation = rememberSaveable(selectedId) { ProgramGoalNavigation(selectedId.orEmpty()) }
    val opened = childNavigation.source
    if (opened?.destination == ProgramGoalNavigation.Destination.EDIT)
        ProgramGoalEditor2027(vm, state, opened) { childNavigation.close(opened) }
    if (opened?.destination == ProgramGoalNavigation.Destination.ROADMAP) {
        ProgramGoalRoadmap2027(vm, state, childNavigation, opened) { childNavigation.close(opened) }
        return
    }
    val selected = state.goalPrograms.find { it.id == selectedId }
    editing?.let { draft ->
        GoalProgramEdit2027(vm, state, draft, { editing = null }, { editing = it })
    }
    // Même feuille de cycle de vie que pour un objectif : modifier, pause, archiver,
    // supprimer, au même endroit et avec les mêmes mots (EntityLifecycle). La suppression
    // passe par `deleteGoalProgram`, qui détache ses objectifs dans la même transaction —
    // sans quoi ils gardaient un `programId` orphelin et disparaissaient de la vue
    // d'entraînement tout en existant encore.
    var managing by rememberSaveable { mutableStateOf<ProgramActionsSelection?>(null) }
    managing?.let { opened -> key(opened.token) {
        GoalProgramActionsSheet(vm, opened.source, state.goals,
            dismiss = { if (managing === opened) managing = null },
            currentProgram = state.goalPrograms.singleOrNull { it.id == opened.source.id },
            onEditSource = { expected -> editing = GoalProgramEditDraft(expected, state.goals) }, onEdit = {})
    } }
    if (selected != null) {
        val closeDetail = { selectedId = null; if (initialId != null) dismiss() }
        BackHandler(onBack = closeDetail)
        key(selected.id) {
            GoalProgramDetail(vm, state, selected, closeDetail, { managing = ProgramActionsSelection(selected) }, { editing = it },
                openChild = { goal, destination -> childNavigation.open(selected, goal, destination) },
                onOpenAmbition = onOpenAmbition, onAsk = onAsk)
        }
        return
    }
    if (selectedId != null) {
        Page(if (state.loaded) "Programme indisponible" else "Lecture du programme") {
            Text(if (state.loaded) "Ce programme n’est plus disponible. Les objectifs et les saisies ouverts restent conservés ; aucun autre programme ne le remplace."
                else "Lecture du programme sélectionné…", Modifier.testTag("program-parent-unavailable"))
            Secondary("Retour aux programmes") { selectedId = null; if (initialId != null) dismiss() }
        }
        return
    }
    Page("Programmes d’objectifs", "Plusieurs objectifs. Une destination commune.") {
        Secondary("Retour", dismiss)
        SignatureSurface(SignatureTone.AURORA) {
            Overline("Tes trajectoires")
            Text("Dessiner ton cap.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("Rassemble les performances et les capacités qui comptent pour toi. Chaque objectif garde ses propres repères.",
                style = MaterialTheme.typography.bodyLarge)
        }
        if (state.goalPrograms.isEmpty()) EmptyState(SportIcons.Programs, "Ton premier ensemble d’objectifs",
            "Les objectifs déjà enregistrés restent disponibles. Regroupe-les pour suivre une même destination.")
        state.goalPrograms.sortedByDescending { it.modified }.forEach { program ->
            val progress = GoalPrograms.progress(program, state.goals)
            Card(onClick = { selectedId = program.id }, shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().testTag("goal-program-${program.id}")) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(programStatus(program.status), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Icon(SportIcons.ChevronForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(program.title, style = MaterialTheme.typography.headlineSmall)
                    TextButton({ managing = ProgramActionsSelection(program) },Modifier.testTag("program-list-actions-${program.id}")) {Text("Modifier, archiver ou supprimer")}
                    program.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (progress.total > 0) {
                        LinearProgressIndicator(progress = { progress.complete.toFloat() / progress.total }, modifier = Modifier.fillMaxWidth())
                        Text("${progress.complete}/${progress.total} atteint(s)" +
                            (progress.active.takeIf { it > 0 && program.status == GoalProgramStatus.ACTIVE }?.let { " · $it actif(s)" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium)
                    } else Text("Aucun objectif rattaché", style = MaterialTheme.typography.bodyMedium)
                    program.defaultDeadline?.let { Text("Échéance · ${GoalDates.display(it, civil.zone)}", style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
        WideButton("Créer un programme") {
            creating = true
        }
    }
}

@Composable
private fun GoalProgramDetail(vm: AppModel, state: Snapshot, program: GoalProgram, back: () -> Unit,
    manage: () -> Unit, review: (GoalProgramEditDraft) -> Unit,
    openChild: (Goal, ProgramGoalNavigation.Destination) -> Unit,
    onOpenAmbition: ((GoalProgram, Goal) -> Unit)?, onAsk: ((GoalProgram) -> Unit)?) {
    var selected by rememberSaveable(program.id) { mutableStateOf(setOf<String>()) }
    var history by remember {mutableStateOf<List<GoalProgramRevision>?>(null)}
    var showingProgramRoadmap by rememberSaveable { mutableStateOf(false) }
    val children=GoalPrograms.children(program,state.goals)
    val civil = rememberCivilClock(state.settings)

    if (showingProgramRoadmap) {
        val roadmap = computed(program, state.entries) {
            AdaptiveRoadmapEngine.buildForProgram(
                pack = vm.pack,
                program = program,
                goals = state.goals,
                input = state.input(vm.pack),
                tests = state.tests,
                observations = state.observations,
                trajectory = null,
                now = System.currentTimeMillis()
            )
        }
        val closeRoadmap = { showingProgramRoadmap = false }
        BackHandler(onBack = closeRoadmap)
        val readyRoadmap = roadmap.value
        if (readyRoadmap != null) AdaptiveRoadmapScreen(readyRoadmap, closeRoadmap)
        else Page("Feuille de route adaptative") {
            Secondary("Retour", closeRoadmap)
            if (roadmap.error != null) Text(roadmap.error!!) else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        return
    }


    Page(program.title, program.description ?: "Ta trajectoire, objectif par objectif.") {
        Secondary("Retour aux programmes", back)
        onAsk?.let { ask -> TextButton({ ask(program) }, Modifier.testTag("program-ask-assistant")) { Text("Demander à l’IA") } }

        val progress = GoalPrograms.progress(program, state.goals)
        SignatureSurface(SignatureTone.AURORA) {
            Overline(programStatus(program.status))
            Text(if (progress.total > 0) "${progress.complete} / ${progress.total}" else "Ton prochain cap",
                style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            Text(if (progress.total > 0) "objectifs marqués atteints" else "Ajoute ou rattache tes objectifs pour suivre cet ensemble.",
                style = MaterialTheme.typography.bodyMedium)
            if (progress.total > 0) LinearProgressIndicator(progress = { progress.complete.toFloat() / progress.total }, modifier = Modifier.fillMaxWidth())
            Text(ProgramLifecyclePresentation.programEffect(program, children), style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("program-participation"))
            Text(program.defaultDeadline?.let { "Échéance commune : ${GoalDates.display(it, civil.zone)}" } ?: "Échéance commune non définie",
                style = MaterialTheme.typography.titleMedium)
            WideButton("Feuille de route adaptative du programme") { showingProgramRoadmap = true }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(manage, Modifier.weight(1f)) { Text("Modifier, archiver ou supprimer") }
            TextButton({ vm.run { history = vm.repo.goalProgramHistory(program.id) } }, Modifier.weight(1f)) { Text("Historique des modifications") }
        }
        program.defaultPriority?.let { Text("Priorité commune : ${ProgrammingPriority.from(it).label}", style = MaterialTheme.typography.bodyMedium) }
        Panel("Objectifs") {
            if(children.isEmpty()) Empty("Aucun objectif rattaché.")
            children.forEach { goal ->
                val resolved=GoalPrograms.resolve(program,goal)
                val composite = com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(goal.id in selected,{checked -> selected=if(checked) selected+goal.id else selected-goal.id},
                        Modifier.testTag("program-select-${goal.id}").semantics { contentDescription = "Sélectionner ${goal.name}" })
                    Column(Modifier.weight(1f)) {
                        Text(if (composite) "Ambition confirmée" else goal.name, style = MaterialTheme.typography.titleSmall)
                        Text("Statut propre : ${goalLabel(goal.status)}", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Priorité ${ProgrammingPriority.from(resolved.priority).label} · " +
                            if (resolved.priorityInherited) "héritée du programme" else "propre à l’objectif",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tokens.priorityColor(ProgrammingPriority.from(resolved.priority)))
                        Text((resolved.deadline?.let { "Échéance ${GoalDates.display(it, civil.zone)}" } ?: "Échéance non définie") +
                            if (resolved.deadlineInherited) " · héritée du programme" else " · propre à l’objectif",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(ProgramLifecyclePresentation.participation(program, goal), style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("program-child-participation-${goal.id}"))
                    }
                }
                if (composite) CompositeProgramAxes2027(goal, state, vm.pack,
                    openTag = "program-goal-ambition-${goal.id}",
                    onOpenAmbition = onOpenAmbition?.let { open -> { open(program, goal) } })
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton({ openChild(goal, ProgramGoalNavigation.Destination.EDIT) }, Modifier.testTag("program-goal-edit-${goal.id}")) { Text("Réglages de l’objectif") }
                        if (!composite) TextButton({ openChild(goal, ProgramGoalNavigation.Destination.ROADMAP) }, Modifier.testTag("program-goal-roadmap-${goal.id}")) { Text("Feuille de route") }
                        TextButton({ review(GoalProgramEditDraft(program, children, ProgramEditKind.DETACH, setOf(goal.id)).also {
                            it.detachment(System.currentTimeMillis())
                        }) }, Modifier.testTag("program-detach-${goal.id}")) { Text("Retirer du programme") }
                }
            }
            if(selected.isNotEmpty()) {
                if (selected.any { id -> children.none { it.id == id } }) Text("La sélection contient un objectif qui n’est plus rattaché. Efface-la avant de refaire un choix.")
                Secondary("Modifier ${selected.size} objectif(s)") {
                    review(GoalProgramEditDraft(program, children, ProgramEditKind.BATCH, selected))
                }
                TextButton({ selected = emptySet() }) { Text("Effacer la sélection") }
            }
        }
        val available=state.goals.filter {it.programId==null}
        if(available.isNotEmpty()) Panel("Objectifs non classés") {
            available.forEach {goal -> Secondary("Ajouter · ${goal.name}") {
                review(GoalProgramEditDraft(program, children, ProgramEditKind.ATTACH, external = goal).also {
                    it.attachment(System.currentTimeMillis())
                })
            }}
        }
    }
    history?.let {rows -> FormDialog("Historique du programme",{history=null}) {
        if(rows.isEmpty()) Empty("Aucun changement pour l'instant.")
        rows.forEach {row ->
            Text(date(row.recorded),style=MaterialTheme.typography.titleSmall)
            Empty("${row.program.title} · ${programStatus(row.program.status)}"+
                (row.program.defaultDeadline?.let {" · échéance ${GoalDates.display(it, civil.zone)}"} ?: ""))
            HorizontalDivider()
        }
    }}
}

@Composable
internal fun GoalBatchDialog(program:GoalProgram,goals:List<Goal>,selected:Set<String>,dismiss:()->Unit,failure:String?=null,reviewOnly:Boolean=false,save:(List<Goal>)->Unit) {
    var priority by rememberSaveable {mutableStateOf("")}
    var deadline by rememberSaveable {mutableStateOf("")}
    var editPriority by rememberSaveable {mutableStateOf(false)}
    var editDeadline by rememberSaveable {mutableStateOf(false)}
    var error by remember {mutableStateOf(false)}
    var discard by rememberSaveable { mutableStateOf(false) }
    fun dirtyNow() = priority.isNotBlank() || deadline.isNotBlank() || editPriority || editDeadline
    val close = { if (dirtyNow()) discard = true else dismiss() }
    FormDialog("Modification groupée",close) {
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {Checkbox(editPriority,{editPriority=it});Text("Modifier la priorité")}
        Choose("Priorité",priority,linkedMapOf("0.5" to "FAIBLE","1.0" to "MOYENNE","1.5" to "HAUTE")){priority=it;editPriority=true}
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {Checkbox(editDeadline,{editDeadline=it});Text("Modifier l’échéance")}
        ProgramDateField("Échéance",deadline,{deadline=it;editDeadline=true})
        Empty("Les objectifs sélectionnés deviennent des exceptions individuelles ; les autres conservent leur héritage.")
        if(error) Text("Choisis au moins une modification valide.",color=MaterialTheme.colorScheme.error)
        failure?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        WideButton(if (reviewOnly) "Relire les changements de ${selected.size} objectif(s)" else "Appliquer à ${selected.size} objectif(s)") {
            try {
                require(editPriority || editDeadline)
                save(GoalPrograms.bulkEdit(goals,selected,System.currentTimeMillis(),priority.toDoubleOrNull(),GoalDates.parse(deadline),editPriority,editDeadline))
            } catch(_:Exception) {error=true}
        }
    }
    if (discard) Confirm("Abandonner la modification groupée ?", "Les choix de priorité et d’échéance non confirmés seront abandonnés. Les objectifs enregistrés restent inchangés.",
        "Abandonner", { discard = false }, dismiss)
}

@Composable
internal fun GoalProgramForm(old:GoalProgram?,dismiss:()->Unit,reviewOnly:Boolean=false,save:(GoalProgram,Boolean,Boolean)->Unit) {
    var title by rememberSaveable {mutableStateOf(old?.title ?: "")}
    var description by rememberSaveable {mutableStateOf(old?.description ?: "")}
    var status by rememberSaveable {mutableStateOf(old?.status?.name ?: GoalProgramStatus.ACTIVE.name)}
    var priority by rememberSaveable {mutableStateOf(old?.defaultPriority?.toString() ?: "")}
    var deadline by rememberSaveable {mutableStateOf(old?.defaultDeadline?.let(GoalDates::display) ?: "")}
    var applyPriority by rememberSaveable {mutableStateOf(false)}
    var applyDeadline by rememberSaveable {mutableStateOf(false)}
    var error by rememberSaveable {mutableStateOf(false)}
    var discard by rememberSaveable { mutableStateOf(false) }
    fun dirtyNow() = title != (old?.title ?: "") || description != (old?.description ?: "") ||
        status != (old?.status?.name ?: GoalProgramStatus.ACTIVE.name) ||
        priority != (old?.defaultPriority?.toString() ?: "") ||
        deadline != (old?.defaultDeadline?.let(GoalDates::display) ?: "") || applyPriority || applyDeadline
    val close = { if (dirtyNow()) discard = true else dismiss() }
    FormDialog(if (old?.title.isNullOrBlank()) "Nouveau programme" else "Modifier le programme", close, actions = {
        if (error) Text("Vérifie le titre, la priorité et l’échéance.", color = MaterialTheme.colorScheme.error)
        Text(if (reviewOnly) "La relecture présentera le programme et les objectifs concernés avant de confirmer l’ensemble."
            else if (applyPriority || applyDeadline) "Enregistrer confirme le programme et les valeurs communes cochées."
            else "Enregistrer confirme les paramètres de ce programme.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        WideButton(if (reviewOnly) "Relire les changements" else "Enregistrer") {
            try {
                val now=System.currentTimeMillis()
                val p=(old ?: GoalProgram(UUID.randomUUID().toString(),title,created=now,modified=now)).copy(
                    title=title.trim(),description=description.trim().ifBlank {null},status=GoalProgramStatus.valueOf(status),
                    defaultPriority=priority.toDoubleOrNull(),defaultDeadline=if (old != null && deadline == old.defaultDeadline?.let(GoalDates::display).orEmpty()) old.defaultDeadline else GoalDates.parse(deadline),modified=now)
                require(GoalPrograms.valid(p));save(p,applyPriority,applyDeadline)
            } catch(_:Exception) {error=true}
        }
    }) {
        SignatureSurface(SignatureTone.CALM) {
            Overline("Ta destination commune")
            Text(title.ifBlank { "Rassembler tes objectifs." }, style = MaterialTheme.typography.headlineSmall)
            Text(programStatus(GoalProgramStatus.valueOf(status)), style = MaterialTheme.typography.titleMedium)
            Text("Priorité commune : ${priorityChoices[priority] ?: "aucune"}", style = MaterialTheme.typography.bodyMedium)
            Text(if (deadline.isBlank()) "Échéance commune non renseignée" else "Échéance saisie : $deadline",
                style = MaterialTheme.typography.bodyMedium)
        }
        SectionHeader("Le programme")
        Field("Titre", title, { title = it })
        Field("Description facultative", description, { description = it }, singleLine = false, maxLines = 8)
        Choose("État", status, GoalProgramStatus.entries.associate { it.name to programStatus(it) }) { status = it }
        SectionHeader("Valeurs communes")
        Choose("Priorité commune facultative", priority, linkedMapOf("" to "Aucune", "0.5" to "FAIBLE", "1.0" to "MOYENNE", "1.5" to "HAUTE")) { priority = it }
        ProgramDateField("Échéance commune facultative", deadline, { deadline = it })
        Empty("Ces valeurs servent de défaut. Chaque objectif peut conserver une exception.")
        if (old?.title?.isNotBlank() == true) {
            SectionHeader("Application aux objectifs")
            Text("Coche les valeurs à appliquer à tous les objectifs rattachés. Les autres exceptions restent conservées.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(applyPriority, { applyPriority = it })
                Text("Appliquer la priorité à tous", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(applyDeadline, { applyDeadline = it })
                Text("Appliquer l’échéance à tous", Modifier.weight(1f))
            }
        }
    }
    if (discard) Confirm("Abandonner les modifications ?", "La description, les valeurs communes et leur application n’ont pas été enregistrées.",
        "Abandonner", { discard = false }, dismiss)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProgramDateField(label:String,value:String,change:(String)->Unit) {
    var open by rememberSaveable {mutableStateOf(false)}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {Field(label,value,change,"JJ/MM/AAAA")}
        OutlinedButton({open=true},Modifier.padding(top=8.dp)) {Text("Calendrier")}
    }
    if(open) {
        val picker=rememberDatePickerState(initialSelectedDateMillis=ProgramDatePicker.toPicker(value))
        DatePickerDialog({open=false},{TextButton({picker.selectedDateMillis?.let {change(ProgramDatePicker.fromPicker(it))};open=false}){Text("Choisir")}}) {
            DatePicker(picker)
        }
    }
}

/**
 * Le calendrier Material compte ses jours en minuit UTC ; l'échéance s'écrit en jour civil de l'appareil.
 * Passer l'un pour l'autre décalait la date d'un jour dès que l'appareil n'est pas en UTC.
 */
internal object ProgramDatePicker {
    private val utc=java.time.ZoneOffset.UTC
    fun toPicker(text:String):Long?=text.takeIf {it.isNotBlank()}?.let {runCatching {GoalDates.parse(it,utc)}.getOrNull()}
    fun fromPicker(utcMidnight:Long):String=GoalDates.display(utcMidnight,utc)
}

private fun programStatus(status:GoalProgramStatus)=when(status) {
    GoalProgramStatus.ACTIVE -> "Actif"
    GoalProgramStatus.PAUSED -> "En pause"
    GoalProgramStatus.COMPLETE -> "Terminé"
    GoalProgramStatus.ARCHIVED -> "Archivé"
}
