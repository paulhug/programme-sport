package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.util.UUID
import kotlinx.serialization.encodeToString

fun runningGoalValue(p: TestProtocol, value: Double): String = when (p.guided!!.mode) {
    BenchmarkMode.RUN_TIME -> {
        val hours = value.toInt() / 3600
        val minutes = value.toInt() / 60 % 60
        val seconds = java.math.BigDecimal.valueOf(value)
            .remainder(java.math.BigDecimal.valueOf(60)).stripTrailingZeros().toPlainString()
        val paddedSeconds = if (value.toInt() % 60 < 10) "0$seconds" else seconds
        "$hours:${minutes.toString().padStart(2, '0')}:$paddedSeconds"
    }
    BenchmarkMode.SHUTTLE -> if (value % 1.0 == 0.0 && value in 0.0..ShuttleBenchmark.legs.size.toDouble()) {
        val s = ShuttleBenchmark.result(value.toInt())
        "Palier ${s.stage} · navette ${s.shuttle} (${s.total} au total)"
    } else "${number(value)} navettes"
    else -> "${number(value)} m"
}

@Composable
fun RunningGoalFacts(goal: Goal, pack: Pack, results: List<TestResult>) {
    val p = RunningGoals.protocol(pack, goal) ?: return
    val review = RunningGoals.review(pack, goal, results, System.currentTimeMillis())
    Text(goal.target?.let { "Cible : ${runningGoalValue(p, it)}" } ?: "Cible libre · sans valeur imposée")
    if (review.latest == null) Empty(if (p.id.startsWith("custom-distance-"))
        "Distance libre : aucun test standardisé n’existe pour cette distance. Une cible ne remplace pas un résultat."
        else "Aucun résultat standardisé exploitable pour cette épreuve. Une cible ne remplace pas un résultat.")
    else {
        Text("Dernier repère : ${runningGoalValue(p, review.latest!!.value)} · ${date(review.latest!!.at)}")
        review.best?.let { Text("Meilleur résultat aux mêmes conditions : ${runningGoalValue(p, it.value)} · ${date(it.at)}") }
        review.remaining?.let {
            Empty(if (it == 0.0) "La cible est atteinte dans ce relevé. Le statut de l’objectif reste à ton choix."
                else "Écart constaté à la cible : ${number(it)} ${RunningGoals.unit(p)}. Ce n’est pas une prévision.")
        }
    }
}

/** Courses réalisées comparables (série `realized:run`), distinctes des tests standardisés. Libellés à revoir par Claude. */
@Composable
fun RunningGoalRealizedFacts(goal: Goal, pack: Pack, input: Input, observations: List<Observation>) {
    val view = RunningGoalRealizedRuns.of(pack, goal, input, observations, System.currentTimeMillis()) ?: return
    Column(Modifier.testTag("running-goal-realized-${goal.id}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Courses réalisées sur ${RunningGoalRealizedRuns.km(view.distanceM)} km", style = MaterialTheme.typography.titleSmall)
        val latest = view.latest
        if (latest == null) Empty(RunningGoalRealizedRuns.absence(view.distanceM))
        else {
            Text("Dernière course comparable : ${RunningGoalRealizedRuns.line(latest)}")
            view.previous.forEach { Text("Course comparable antérieure : ${RunningGoalRealizedRuns.line(it)}", style = MaterialTheme.typography.bodySmall) }
            view.evolution?.let { Text("Évolution : $it") }
            Empty(RunningGoalRealizedRuns.NOT_A_TEST)
        }
    }
}

@Composable
fun RunningGoalsScreen(vm: AppModel, state: Snapshot, back: () -> Unit, prepare: ((String) -> Unit)?) {
    val protocols = remember(vm.pack) { RunningGoals.protocols(vm.pack) }
    var selected by rememberSaveable { mutableStateOf(protocols.first().id) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var customOpen by rememberSaveable { mutableStateOf(false) }
    var managing by rememberSaveable { mutableStateOf<String?>(null) }
    val protocol = protocols.first { it.id == selected }
    val preparationGestures = rememberConsentSettingsGestures(selected) { selected }
    val goals = state.goals.filter { RunningGoals.protocol(vm.pack, it) != null }.sortedByDescending { it.modified }
    val journal = remember(state, vm.pack) { state.input(vm.pack) }
    Page("Objectifs de course", "Un objectif choisi, des repères réellement enregistrés") {
        Secondary("Retour", back)
        SignatureSurface(SignatureTone.AURORA, Modifier.testTag("running-goals-v2")) {
            Overline("Course · tes objectifs")
            Text("Une épreuve. Ta trajectoire.", style = MaterialTheme.typography.displaySmall)
            Text("${goals.size} objectifs enregistrés", style = MaterialTheme.typography.titleLarge)
            Text("Choisis ce que tu vises. Les résultats enregistrés restent les seuls repères de ton niveau actuel.")
        }
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionHeader("Créer un objectif pour une épreuve")
                Choose("Épreuve", selected, protocols.associate { it.id to it.name }) { selected = it }
                WideButton("Définir un objectif") { creating = true }
                prepare?.let { open ->
                    WideButton("Préparer le test", modifier = Modifier.testTag("running-goal-prepare-test"),
                        onClick = preparationGestures.bind { open(selected) })
                    Empty("Ouvre le test choisi pour relire les consignes et confirmer sa préparation. Aucun résultat n’est créé.")
                }
            }
        }
        SignatureSurface(SignatureTone.WARM) {
            Overline("Une autre distance ?")
            Text("Un parcours qui te ressemble", style = MaterialTheme.typography.headlineSmall)
            Text("Définis une distance libre, un temps cible facultatif et ton échéance.")
            WideButton("Créer un objectif sur une distance libre") { customOpen = true }
        }
        SectionHeader("Mes objectifs")
        if (goals.isEmpty()) EmptyState(SportIcons.Goals, "Aucun objectif de course enregistré",
            "Une cible ne remplace pas un résultat. Choisis une épreuve pour créer ton premier objectif.", "Créer mon premier objectif", { creating = true })
        goals.forEach { goal ->
            Surface(Modifier.fillMaxWidth().testTag("running-goal-${goal.id}"), shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Overline(RunningGoals.protocol(vm.pack, goal)?.name ?: "Course")
                    Text(goal.name, style = MaterialTheme.typography.headlineSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${goalLabel(goal.status)} · priorité", style = MaterialTheme.typography.bodyMedium)
                        Text(ProgrammingPriority.from(goal.priority).label,
                            color = Tokens.priorityColor(ProgrammingPriority.from(goal.priority)), style = MaterialTheme.typography.bodyMedium)
                    }
                    goal.deadline?.let { Empty("Échéance choisie : ${GoalDates.display(it)}") }
                    RunningGoalFacts(goal, vm.pack, state.tests)
                    RunningGoalRealizedFacts(goal, vm.pack, journal, state.observations)
                    Secondary("Gérer : ${goal.name}") { managing = goal.id }
                }
            }
        }
        Empty("Une course réalisée sur la distance exacte d’un objectif apparaît comme course comparable, jamais comme test standardisé. Les autres distances et les anciennes versions de protocole restent dans le journal sans servir de repères ici.")
        Empty("Tes objectifs alimentent le programme de course adaptatif. Échéance facultative ; aucun test lancé automatiquement.")
    }
    if (creating) GoalEditorWithReceipt(null, null, "running-create:${protocol.id}", { creating = false }, state.goalPrograms,
        save = { expected, parent, value, failed, accepted ->
            vm.saveGoal(expected, value, expectedProgram = parent, onError = failed, onSaved = accepted)
        }) { source, close, submit -> RunningGoalForm(source, protocol, close, submit) }
    editing?.let { id ->
        val old = state.goals.find { it.id == id }
        GoalFormWithReceipt(old, old, state.goalPrograms, vm.pack, { editing = null }, ownerIdentity = id) { expected, parent, value, failed, accepted ->
            vm.saveGoal(expected, value, expectedProgram = parent, onError = failed, onSaved = accepted)
        }
    }
    if (customOpen) GoalEditorWithReceipt(null, null, "running-custom-create", { customOpen = false }, state.goalPrograms,
        save = { expected, parent, value, failed, accepted ->
            vm.saveGoal(expected, value, expectedProgram = parent, onError = failed, onSaved = accepted)
        }) { _, close, submit -> CustomRunningGoalForm(vm.pack, close, submit) }
    managing?.let { id -> state.goals.find { it.id == id }?.let { goal ->
        GoalActionsSheet(vm, goal, state.goalPrograms, { managing = null }) { editing = goal.id }
    } }

}

@Composable
fun RunningGoalForm(old: Goal?, protocol: TestProtocol, dismiss: () -> Unit, save: (Goal) -> Unit) {
    GoalEditorContinuityHost(old, old, "running-goal:${protocol.id}", dismiss,
        { _, value -> save(value) }) { source, close, submit ->
        RunningGoalEditor(source, protocol, close, submit)
    }
}

@Composable
private fun RunningGoalEditor(
    old: Goal?, protocol: TestProtocol, dismiss: () -> Unit, save: (Goal) -> Unit,
    additionalDraft: Boolean = false, backToDistance: (() -> Unit)? = null,
) {
    val metadata = rememberGoalInheritedMetadata(old)
    val civilTime = metadata.civilTime
    val priority = metadata.priority
    val deadline = metadata.deadline
    val newGoalId = rememberSaveable { UUID.randomUUID().toString() }
    val newGoalCreated = rememberSaveable { System.currentTimeMillis() }
    val mode = protocol.guided!!.mode
    val score = old?.target?.takeIf { mode == BenchmarkMode.SHUTTLE && RunningGoals.validTarget(protocol, it) }?.let { ShuttleBenchmark.result(it.toInt()) }
    val initialTarget = old?.target?.let {
        if (mode == BenchmarkMode.RUN_TIME) runningGoalValue(protocol, it)
        else if (mode == BenchmarkMode.SHUTTLE) score?.stage?.toString() ?: it.toString() else java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString()
    } ?: ""
    var name by rememberSaveable { mutableStateOf(old?.name ?: protocol.name) }
    var target by rememberSaveable { mutableStateOf(initialTarget) }
    var shuttle by rememberSaveable { mutableStateOf(score?.shuttle?.toString() ?: "") }
    var status by rememberSaveable { mutableStateOf(old?.status?.name ?: "ACTIVE") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var previousProtocolName by rememberSaveable { mutableStateOf(protocol.name) }
    LaunchedEffect(protocol.name) {
        if(backToDistance!=null && name==previousProtocolName) name=protocol.name
        previousProtocolName=protocol.name
    }
    val changed=additionalDraft || metadata.changed || listOf(name,target,shuttle,status)!=listOf(
        old?.name ?: protocol.name,initialTarget,score?.shuttle?.toString() ?: "", old?.status?.name ?: "ACTIVE")
    val close:()->Unit={if(changed) discard=true else dismiss()}
    FormDialog(if (old == null) "Objectif de course" else "Modifier l’objectif de course", close,actions={
        error?.let { Text(it,color=MaterialTheme.colorScheme.error,modifier=Modifier.testTag("running-goal-error")) }
        Text("${goalLabel(GoalStatus.valueOf(status))} · ${ProgrammingPriority.from(priority.toDouble()).label}"+
            if(deadline.isBlank()) " · sans échéance" else " · échéance saisie : $deadline",
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        WideButton("Enregistrer l’objectif") {
            try {
                require(name.isNotBlank()) { "Donne un nom à l’objectif." }
                val value = RunningGoals.target(protocol, target, shuttle)
                val due = old?.deadline // Shared metadata intent preserves exact source instants.
                val now = System.currentTimeMillis()
                val base = old ?: Goal(newGoalId, name, "run", protocol.metric, null, RunningGoals.unit(protocol), 1.0, null, GoalStatus.ACTIVE, newGoalCreated, now)
                save(base.copy(name=name.trim(), target=value, priority=old?.priority ?: priority.toDouble(), deadline=due, inheritProgramPriority=old?.inheritProgramPriority == true, inheritProgramDeadline=old?.inheritProgramDeadline == true && due == old.deadline, status=GoalStatus.valueOf(status), modified=now))
            } catch (e: Exception) { error = e.message ?: "Vérifie la cible et la date." }
        }
        backToDistance?.let { Secondary("Revenir à la distance",it) }
    }) {
        SignatureSurface(SignatureTone.CALM) {
            Overline(if(backToDistance==null) "Épreuve choisie" else "Étape 2 sur 2 · ta cible")
            Text(protocol.name, style = MaterialTheme.typography.headlineSmall)
            Text(when {
                target.isBlank() && shuttle.isBlank() -> "Cible libre · sans valeur imposée"
                mode==BenchmarkMode.RUN_TIME -> "Temps saisi · $target"
                mode==BenchmarkMode.RUN_DISTANCE -> "Distance saisie · $target m en 12 min"
                mode==BenchmarkMode.SHUTTLE -> "Palier saisi · ${target.ifBlank { "à renseigner" }} · navette ${shuttle.ifBlank { "à renseigner" }}"
                else -> "Cible à renseigner"
            },style=MaterialTheme.typography.titleMedium)
            Text("La cible décrit ton intention. Elle ne crée aucun résultat ni séance réalisée.", style = MaterialTheme.typography.bodySmall)
        }
        SignatureSurface(SignatureTone.WARM) {
            SectionHeader("Ta cible")
            Field("Nom de l’objectif", name, { name = it })
            when (mode) {
                BenchmarkMode.RUN_TIME -> Field("Temps visé · facultatif", target, { target = it }, "Ex. : 3:30:00", help="h:mm:ss, mm:ss ou secondes pour la distance exacte de cette épreuve.")
                BenchmarkMode.RUN_DISTANCE -> Field("Distance visée en 12 min · mètres · facultatif", target, { target = it }, keyboardType=KeyboardType.Decimal)
                BenchmarkMode.SHUTTLE -> {
                    Field("Palier visé · facultatif", target, { target = it }, keyboardType=KeyboardType.Number)
                    Field("Navette visée dans ce palier", shuttle, { shuttle = it }, keyboardType=KeyboardType.Number,
                        help=target.toIntOrNull()?.takeIf { it in 1..ShuttleBenchmark.STAGES }?.let { "De 1 à ${ShuttleBenchmark.count(it)} ; ${ShuttleBenchmark.count(it)} signifie palier entièrement terminé." }
                            ?: "Indique le palier et la dernière navette entièrement réussie, ou laisse les deux champs vides.")
                }
                else -> Unit
            }
        }
        SectionHeader("Place dans tes programmes")
        GoalInheritedMetadataNotice(metadata)
        Choose("Priorité", priority, linkedMapOf("0.5" to "FAIBLE", "1.0" to "MOYENNE", "1.5" to "HAUTE")) { metadata.choosePriority(it) }
        Text("Dates dans le fuseau ${civilTime.zone.id}", style = MaterialTheme.typography.labelSmall)
        Field("Échéance facultative", deadline, metadata::editDeadline, "JJ/MM/AAAA")
        Choose("Statut", status, GoalStatus.entries.associate { it.name to goalLabel(it) }) { status = it }
        Empty("Cette saisie définit ton objectif. Elle ne crée aucun résultat ni séance réalisée.")
    }
    if(discard) Confirm("Abandonner les saisies ?","Les saisies de cet objectif seront abandonnées. Les objectifs déjà enregistrés restent inchangés.",
        "Abandonner",{discard=false},dismiss)
}

@Composable
fun CustomRunningGoalForm(pack: Pack, dismiss: () -> Unit, save: (Goal) -> Unit) {
    GoalEditorContinuityHost(null, null, "custom-running-goal", dismiss, { _, value -> save(value) }) { _, close, submit ->
        CustomRunningGoalEditor(pack, close, submit)
    }
}

@Composable
private fun CustomRunningGoalEditor(pack: Pack, dismiss: () -> Unit, save: (Goal) -> Unit) {
    var distance by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf<Double?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var visitedTarget by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val drafts=rememberSaveableStateHolder()
    val close:()->Unit={if(distance.isNotBlank() || visitedTarget) discard=true else dismiss()}
    if (chosen != null) {
        drafts.SaveableStateProvider("custom-running-target") {
            RunningGoalEditor(null,RunningGoals.customProtocol(pack,chosen!!),dismiss,save,additionalDraft=true,
                backToDistance={chosen=null})
        }
    } else {
        FormDialog("Distance libre",close,actions={
            error?.let { Text(it,color=MaterialTheme.colorScheme.error,modifier=Modifier.testTag("running-distance-error")) }
            WideButton("Continuer vers l’objectif") {
                val metres=decimal(distance)?.times(1000)
                if (metres == null || metres !in 100.0..200000.0) error="Distance attendue entre 0,1 et 200 km."
                else {error=null;visitedTarget=true;chosen=metres}
            }
        }) {
            SignatureSurface(SignatureTone.WARM) {
                Overline("Étape 1 sur 2 · ta distance")
                Text("Ton parcours. Ta cible.",style=MaterialTheme.typography.headlineSmall)
                Text("Choisis ta distance, puis ton temps cible et ton échéance. Ce choix ne crée pas un test standardisé.")
            }
            SectionHeader("Distance du parcours")
            Field("Distance en kilomètres", distance, { distance=it }, "Ex. : 7,5 ou 21,0975", keyboardType=KeyboardType.Decimal,
                help="Entre 0,1 et 200 km. Ton temps cible reste facultatif.")
            if(visitedTarget) Empty("Ta cible et les autres saisies sont conservées pour la suite. Tu peux ajuster la distance et continuer.")
        }
    }
    if(discard) Confirm("Abandonner les saisies ?","La distance et les saisies de cet objectif seront abandonnées. Aucun objectif n’a été enregistré.",
        "Abandonner",{discard=false},dismiss)
}
