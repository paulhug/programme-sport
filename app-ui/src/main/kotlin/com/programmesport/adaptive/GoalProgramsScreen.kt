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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.util.UUID

@Composable
fun GoalProgramsScreen(vm: AppModel, state: Snapshot, dismiss: () -> Unit, initialId: String? = null) {
    val busy by vm.busy.collectAsState()
    var selectedId by rememberSaveable(initialId) { mutableStateOf(initialId) }
    var editing by rememberJsonDraft<GoalProgram?>(null)
    var creating by rememberSaveable { mutableStateOf(false) }
    var creationError by rememberSaveable(creating) { mutableStateOf<String?>(null) }
    if (creating) GoalProgramComposer(state, vm.pack, { creating = false }, busy = busy, failure = creationError) { program, goals, expected ->
        creationError = null
        vm.saveGoalProgram(program, goals, expected, onError = { creationError = it }) { creating = false; selectedId = program.id }
    }
    val selected = state.goalPrograms.find { it.id == selectedId }
    if (editing != null) {
        GoalProgramForm(editing, { editing = null }) { program, applyPriority, applyDeadline ->
            val existing=state.goalPrograms.find {it.id==program.id}
            val changed=if(existing==null) emptyList() else GoalPrograms.changeDefaults(
                existing,state.goals,System.currentTimeMillis(),program.defaultPriority,program.defaultDeadline,applyPriority,applyDeadline).second
                .filter {it.programId==program.id}
            vm.saveGoalProgram(program, changed) { editing = null; selectedId = program.id }
        }
    }
    // Même feuille de cycle de vie que pour un objectif : modifier, pause, archiver,
    // supprimer, au même endroit et avec les mêmes mots (EntityLifecycle). La suppression
    // passe par `deleteGoalProgram`, qui détache ses objectifs dans la même transaction —
    // sans quoi ils gardaient un `programId` orphelin et disparaissaient de la vue
    // d'entraînement tout en existant encore.
    var managing by rememberSaveable { mutableStateOf(false) }
    var managingFromList by rememberSaveable { mutableStateOf<String?>(null) }
    state.goalPrograms.find { it.id==managingFromList }?.let { program ->
        GoalProgramActionsSheet(vm,program,state.goals,{managingFromList=null}) { editing=program }
    }
    if (selected != null) {
        val closeDetail = { selectedId = null; if (initialId != null) dismiss() }
        BackHandler(onBack = closeDetail)
        GoalProgramDetail(vm,state,selected,closeDetail) { managing = true }
        if (managing) GoalProgramActionsSheet(vm, selected, state.goals, { managing = false }) { editing = selected }
        return
    }
    Page("Programmes d’objectifs", "Plusieurs objectifs. Une destination commune.") {
        Secondary("Retour", dismiss)
        SignatureSurface(SignatureTone.AURORA) {
            Overline("VOS TRAJECTOIRES")
            Text("Dessiner votre cap.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("Rassemblez les performances et les capacités qui comptent pour vous. Chaque objectif garde ses propres repères.",
                style = MaterialTheme.typography.bodyLarge)
        }
        if (state.goalPrograms.isEmpty()) EmptyState(SportIcons.Programs, "Votre premier ensemble d’objectifs",
            "Les objectifs déjà enregistrés restent disponibles. Regroupez-les pour suivre une même destination.")
        state.goalPrograms.sortedByDescending { it.modified }.forEach { program ->
            val progress = GoalPrograms.progress(program, state.goals)
            Card(onClick = { selectedId = program.id }, shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().testTag("goal-program-${program.id}")) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(programStatus(program.status), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text("→", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(program.title, style = MaterialTheme.typography.headlineSmall)
                    TextButton({managingFromList=program.id},Modifier.testTag("program-list-actions-${program.id}")) {Text("Modifier, archiver ou supprimer")}
                    program.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (progress.total > 0) {
                        LinearProgressIndicator(progress = { progress.complete.toFloat() / progress.total }, modifier = Modifier.fillMaxWidth())
                        Text("${progress.complete}/${progress.total} atteint(s)" +
                            (progress.active.takeIf { it > 0 && program.status == GoalProgramStatus.ACTIVE }?.let { " · $it actif(s)" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium)
                    } else Text("Aucun objectif rattaché", style = MaterialTheme.typography.bodyMedium)
                    program.defaultDeadline?.let { Text("Échéance · ${GoalDates.display(it)}", style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
        WideButton("Créer un programme") {
            creating = true
        }
    }
}

@Composable
private fun GoalProgramDetail(vm:AppModel,state:Snapshot,program:GoalProgram,back:()->Unit,manage:()->Unit) {
    var selected by rememberSaveable(program.id) { mutableStateOf(setOf<String>()) }
    var batch by rememberSaveable { mutableStateOf(false) }
    var history by remember {mutableStateOf<List<GoalProgramRevision>?>(null)}
    var showingProgramRoadmap by rememberSaveable { mutableStateOf(false) }
    var goalRoadmapId by rememberSaveable { mutableStateOf<String?>(null) }
    val children=GoalPrograms.children(program,state.goals)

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
        else Page("Feuille de Route Adaptative") {
            Secondary("Retour", closeRoadmap)
            if (roadmap.error != null) Text(roadmap.error!!) else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        return
    }

    val activeGoalRoadmap = state.goals.find { it.id == goalRoadmapId }
    if (activeGoalRoadmap != null) {
        val roadmap = computed(activeGoalRoadmap, state.entries) {
            AdaptiveRoadmapEngine.buildForGoal(
                pack = vm.pack,
                goal = activeGoalRoadmap,
                input = state.input(vm.pack),
                tests = state.tests,
                observations = state.observations,
                trajectory = null,
                now = System.currentTimeMillis()
            )
        }
        val closeRoadmap = { goalRoadmapId = null }
        BackHandler(onBack = closeRoadmap)
        val readyRoadmap = roadmap.value
        if (readyRoadmap != null) AdaptiveRoadmapScreen(readyRoadmap, closeRoadmap)
        else Page("Feuille de Route Adaptative") {
            Secondary("Retour", closeRoadmap)
            if (roadmap.error != null) Text(roadmap.error!!) else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        return
    }

    Page(program.title, program.description ?: "Votre trajectoire, objectif par objectif.") {
        Secondary("Retour aux programmes", back)
        val progress = GoalPrograms.progress(program, state.goals)
        SignatureSurface(SignatureTone.AURORA) {
            Overline(programStatus(program.status))
            Text(if (progress.total > 0) "${progress.complete} / ${progress.total}" else "Votre prochain cap",
                style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            Text(if (progress.total > 0) "objectifs atteints" else "Ajoutez ou rattachez vos objectifs pour suivre cet ensemble.",
                style = MaterialTheme.typography.bodyMedium)
            if (progress.total > 0) LinearProgressIndicator(progress = { progress.complete.toFloat() / progress.total }, modifier = Modifier.fillMaxWidth())
            if (program.status != GoalProgramStatus.ACTIVE) Text("Les objectifs sont conservés. Réactivez le programme pour reprendre ses propositions d’entraînement.",
                style = MaterialTheme.typography.bodyMedium)
            program.defaultDeadline?.let { Text("Échéance commune : ${GoalDates.display(it)}", style = MaterialTheme.typography.titleMedium) }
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
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(goal.id in selected,{checked -> selected=if(checked) selected+goal.id else selected-goal.id})
                    Column(Modifier.weight(1f)) {
                        Text(goal.name,style=MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text(
                                goalLabel(goal.status),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                "· ${ProgrammingPriority.from(resolved.priority).label}",
                                color = Tokens.priorityColor(ProgrammingPriority.from(resolved.priority)),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                (resolved.deadline?.let {"· ${GoalDates.display(it)}"} ?: "")+
                                    (if(resolved.priorityInherited || resolved.deadlineInherited) " · héritage actif" else " · exception"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    TextButton({ goalRoadmapId = goal.id }) { Text("Feuille de route") }
                }
            }
            if(selected.isNotEmpty()) Secondary("Modifier ${selected.size} objectif(s)") {batch=true}
        }
        val available=state.goals.filter {it.programId==null}
        if(available.isNotEmpty()) Panel("Objectifs non classés") {
            available.forEach {goal -> Secondary("Ajouter · ${goal.name}") {
                vm.saveGoalProgram(program,listOf(GoalPrograms.attach(program,goal,System.currentTimeMillis())))
            }}
        }
    }
    if(batch) GoalBatchDialog(program,children,selected,{batch=false}) {changed ->
        vm.saveGoalProgram(program,changed) {batch=false;selected=emptySet()}
    }
    history?.let {rows -> FormDialog("Historique du programme",{history=null}) {
        if(rows.isEmpty()) Empty("Aucune révision disponible.")
        rows.forEach {row ->
            Text(date(row.recorded),style=MaterialTheme.typography.titleSmall)
            Empty("${row.program.title} · ${programStatus(row.program.status)}"+
                (row.program.defaultDeadline?.let {" · échéance ${GoalDates.display(it)}"} ?: ""))
            HorizontalDivider()
        }
    }}
}

@Composable
internal fun GoalBatchDialog(program:GoalProgram,goals:List<Goal>,selected:Set<String>,dismiss:()->Unit,save:(List<Goal>)->Unit) {
    var priority by rememberSaveable {mutableStateOf("")}
    var deadline by rememberSaveable {mutableStateOf("")}
    var editPriority by rememberSaveable {mutableStateOf(false)}
    var editDeadline by rememberSaveable {mutableStateOf(false)}
    var error by remember {mutableStateOf(false)}
    FormDialog("Modification groupée",dismiss) {
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {Checkbox(editPriority,{editPriority=it});Text("Modifier la priorité")}
        Choose("Priorité",priority,linkedMapOf("0.5" to "FAIBLE","1.0" to "MOYENNE","1.5" to "HAUTE")){priority=it;editPriority=true}
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {Checkbox(editDeadline,{editDeadline=it});Text("Modifier l’échéance")}
        ProgramDateField("Échéance",deadline,{deadline=it;editDeadline=true})
        Empty("Les objectifs sélectionnés deviennent des exceptions individuelles ; les autres conservent leur héritage.")
        if(error) Text("Choisissez au moins une modification valide.",color=MaterialTheme.colorScheme.error)
        WideButton("Appliquer à ${selected.size} objectif(s)") {
            try {
                require(editPriority || editDeadline)
                save(GoalPrograms.bulkEdit(goals,selected,System.currentTimeMillis(),priority.toDoubleOrNull(),GoalDates.parse(deadline),editPriority,editDeadline))
            } catch(_:Exception) {error=true}
        }
    }
}

@Composable
internal fun GoalProgramForm(old:GoalProgram?,dismiss:()->Unit,save:(GoalProgram,Boolean,Boolean)->Unit) {
    var title by rememberSaveable {mutableStateOf(old?.title ?: "")}
    var description by rememberSaveable {mutableStateOf(old?.description ?: "")}
    var status by rememberSaveable {mutableStateOf(old?.status?.name ?: GoalProgramStatus.ACTIVE.name)}
    var priority by rememberSaveable {mutableStateOf(old?.defaultPriority?.toString() ?: "")}
    var deadline by rememberSaveable {mutableStateOf(old?.defaultDeadline?.let(GoalDates::display) ?: "")}
    var applyPriority by rememberSaveable {mutableStateOf(false)}
    var applyDeadline by rememberSaveable {mutableStateOf(false)}
    var error by rememberSaveable {mutableStateOf(false)}
    var discard by rememberSaveable { mutableStateOf(false) }
    val dirty = title != (old?.title ?: "") || description != (old?.description ?: "") ||
        status != (old?.status?.name ?: GoalProgramStatus.ACTIVE.name) ||
        priority != (old?.defaultPriority?.toString() ?: "") ||
        deadline != (old?.defaultDeadline?.let(GoalDates::display) ?: "") || applyPriority || applyDeadline
    val close = { if (dirty) discard = true else dismiss() }
    FormDialog(if (old?.title.isNullOrBlank()) "Nouveau programme" else "Modifier le programme", close, actions = {
        if (error) Text("Vérifiez le titre, la priorité et l’échéance.", color = MaterialTheme.colorScheme.error)
        Text(if (applyPriority || applyDeadline) "Enregistrer confirme le programme et les valeurs communes cochées."
            else "Enregistrer confirme les paramètres de ce programme.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        WideButton("Enregistrer") {
            try {
                val now=System.currentTimeMillis()
                val p=(old ?: GoalProgram(UUID.randomUUID().toString(),title,created=now,modified=now)).copy(
                    title=title.trim(),description=description.trim().ifBlank {null},status=GoalProgramStatus.valueOf(status),
                    defaultPriority=priority.toDoubleOrNull(),defaultDeadline=GoalDates.parse(deadline),modified=now)
                require(GoalPrograms.valid(p));save(p,applyPriority,applyDeadline)
            } catch(_:Exception) {error=true}
        }
    }) {
        SignatureSurface(SignatureTone.CALM) {
            Overline("VOTRE DESTINATION COMMUNE")
            Text(title.ifBlank { "Rassembler vos objectifs." }, style = MaterialTheme.typography.headlineSmall)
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
            Text("Cochez les valeurs à appliquer à tous les objectifs rattachés. Les autres exceptions restent conservées.",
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
        val picker=rememberDatePickerState(initialSelectedDateMillis=value.takeIf {it.isNotBlank()}?.let {runCatching {GoalDates.parse(it)}.getOrNull()})
        DatePickerDialog({open=false},{TextButton({picker.selectedDateMillis?.let {change(GoalDates.display(it))};open=false}){Text("Choisir")}}) {
            DatePicker(picker)
        }
    }
}

private fun programStatus(status:GoalProgramStatus)=when(status) {
    GoalProgramStatus.ACTIVE -> "Actif"
    GoalProgramStatus.PAUSED -> "En pause"
    GoalProgramStatus.COMPLETE -> "Terminé"
    GoalProgramStatus.ARCHIVED -> "Archivé"
}
