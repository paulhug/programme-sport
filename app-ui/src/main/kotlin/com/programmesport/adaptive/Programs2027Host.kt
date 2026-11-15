package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.*
import com.programmesport.experience.programs.ProgramsHub
import com.programmesport.experience.programs.ProgramsInputs
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString

/**
 * Raccord de Programmes 2027 : analyses d'objectif (`GoalProgress`) et feuilles de route
 * (`AdaptiveRoadmapEngine`) calculées hors du fil principal, navigation par les destinations
 * existantes (même gestionnaire que l'ancien hub), création d'objectif par les formulaires
 * existants (course : `RunningGoalForm` du protocole choisi ; force : `ExerciseGoalForm`).
 */
@Composable
internal fun ProgramsHost(
    vm: AppModel,
    state: Snapshot,
    /** Ouvre les tests guidés, sur le protocole demandé quand il y en a un. */
    openTests: (protocolId: String?) -> Unit,
    createGoal: () -> Unit,
    /** Dernier paramètre : le gestionnaire de navigation de `SportApp` s'écrit en lambda final. */
    navigate: (ProgramEntry) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    val calculation = computed(state.entries, attempt) {
        val input = state.input(vm.pack)
        val now = System.currentTimeMillis()
        val goalsResult=CapabilityUi.invoke(CapabilityRequest.Goals,state,vm.pack,now)
        val programsResult=CapabilityUi.invoke(CapabilityRequest.Programs,state,vm.pack,now)
        val goals=(goalsResult.value as? CapabilityValue.Goals)?.rows ?: error(goalsResult.message)
        val programs=(programsResult.value as? CapabilityValue.Programs)?.rows ?: error(programsResult.message)
        val metadata = GoalListMetadata.read(goals, programs)
        val effectiveGoals = metadata.filterNot { it.missingParent }.mapNotNull { it.effective }
        val live = goals.filter(Coach::active)
        val analyses = live.mapNotNull { raw ->
            val g=runCatching {CurrentGoalMetadata.read(raw,input)}.getOrNull() ?: return@mapNotNull null
            GoalProgress.series(vm.pack, g, input, state.tests, state.observations, now).firstOrNull()?.review?.let { g.id to it }
        }.toMap()
        val roadmaps = live.mapNotNull { g ->
            runCatching { AdaptiveRoadmapEngine.buildForGoal(vm.pack, g, input, state.tests, state.observations, null, now) }.getOrNull()?.let { g.id to it }
        }.toMap()
        val scene = ProgramsHub.scene(ProgramsInputs(effectiveGoals, programs, vm.pack.tests, state.tests, analyses, roadmaps,
            state.activities, state.activities.size, Instant.ofEpochMilli(now), ZoneId.of(state.settings.timeZoneId ?: ZoneId.systemDefault().id)))
        val unavailable = GoalListMetadata.unavailableCards(metadata, now)
        scene.copy(active = scene.active + unavailable.filter { card -> goals.single { it.id == card.id }.let(Coach::active) },
            resting = scene.resting + unavailable.filter { card -> !goals.single { it.id == card.id }.let(Coach::active) })
    }
    var aiming by rememberSaveable { mutableStateOf<String?>(null) }
    // The goal editor depends only on the snapshot. Composed after the « Lecture… » early return, saving a goal
    // (new journal entries, so a fresh calculation) removed the open editor before its receipt could close it:
    // it came back as a fresh form with `aiming` still set. It is now composed before the calculation.
    aiming?.let { id ->
        val protocol = vm.pack.tests.firstOrNull { it.id == id }
        GoalEditorWithReceipt(null, null, "programs-aim:$id", { aiming = null }, state.goalPrograms,
            save = { expected, parent, value, failed, accepted ->
                vm.saveGoal(expected, value, expectedProgram = parent, onError = failed, onSaved = accepted)
            }) { source, close, submit ->
            if (protocol?.guided?.mode?.isRun == true) RunningGoalForm(source, protocol, close, submit)
            else {
                // Même exercice, même mesure, même fenêtre que le test : ses résultats alimenteront l'objectif (GoalProgress).
                val seed = protocol?.guided?.let { g ->
                    ExerciseGoalSpec(g.exercise, if (g.mode == BenchmarkMode.HOLD) GoalMeasure.SECONDS else GoalMeasure.REPS,
                        windowSeconds = g.capSeconds.takeIf { g.mode == BenchmarkMode.FIXED_REPS })
                }
                ExerciseGoalForm(source, seed, vm.pack, state.equipment, close, submit)
            }
        }
    }
    val scene = calculation.value
    if (scene == null) {
        Page("Programmes") {
            if (calculation.error != null) Unavailable2027(UNAVAILABLE_FR, { attempt++ }, tag = "programs-unavailable")
            else Reading2027("Lecture de tes objectifs et de leurs tests…", tag = "programs-reading")
        }
        return
    }
    // Sous-onglet de l'espace Entraîner : aucun bouton « Retour » ici — la barre d'onglets et le
    // retour système (MainActivity) ferment déjà le hub.
    Programs2027(scene,
        open = { destination, id -> navigate(ProgramEntry(ProgramFamily.ADAPTIVE_PLAN, id ?: destination, "", "", destination, id)) },
        aim = { aiming = it }, test = { openTests(it) }, createGoal = createGoal, batteries = {
            val journal by vm.sportState.collectAsState()
            val batteries = computed(journal?.revision) {
                journal?.let { snapshot -> snapshot.batteries.mapNotNull { b ->
                    com.programmesport.experience.programs.BatteryJournalBinding.read(vm.pack, snapshot, b.id, System.currentTimeMillis())
                } }.orEmpty()
            }
            batteries.value?.let { inputs -> BatteriesSection2027(com.programmesport.experience.programs.Batteries.section(inputs),
                { openTests("battery:$it") }, { openTests("compose-battery") }) }
        })
}

/**
 * Raccord de Progrès 2027 : analyses d'objectif hors du fil principal, lignes et détails calculés
 * depuis le journal, sections d'analyse existantes conservées (corps, capacités, qualités, exercice,
 * endurance, objectifs et mesures) et rythme des jours (calendrier existant).
 */
@Composable
internal fun Progress2027Host(
    pack: Pack,
    state: Snapshot,
    history: () -> Unit,
    section: (String) -> Unit,
    newGoal: () -> Unit,
    tests: () -> Unit,
    manageGoal: ((String) -> Unit)? = null,
    onOpenProgressSource: ((GoalProgressSourceLease)->Unit)? = null,
    rhythm: @Composable (com.programmesport.experience.progress.ProgressPeriod) -> Unit = {},
) {
    var period by rememberSaveable { mutableStateOf(com.programmesport.experience.progress.ProgressPeriod.MONTHS3) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    androidx.activity.compose.BackHandler(open != null) { open = null }
    // Entrées, accueil et détail : tous calculés hors du fil principal (journal et tests peuvent être longs).
    val clock=rememberCivilClock(state.settings)
    val calculation = computed(state.entries, period, attempt,clock.day,clock.zone.id,clock.refresh) {
        val input = state.input(pack)
        val now = clock.now
        val readableGoals = state.goals.filter(Coach::active)
        val analyses = readableGoals.mapNotNull { raw ->
            val g=runCatching {CurrentGoalMetadata.read(raw,input)}.getOrNull() ?: return@mapNotNull null
            GoalProgress.series(pack, g, input, state.tests, state.observations, now).firstOrNull()?.review?.let { g.id to it }
        }.toMap()
        val inputs = com.programmesport.experience.progress.ProgressInputs(state.activities, state.tests, pack.tests, readableGoals,
            analyses, pack.exercises.associateBy { it.id }, period, Instant.ofEpochMilli(now), clock.zone)
        inputs to com.programmesport.experience.progress.ProgressUniverse.home(inputs.copy(goals = inputs.goals.filter(Coach::active)))
    }
    val ready = calculation.value
    if (ready == null) {
        Page("Progrès", "Lire le chemin parcouru. Choisir la suite.") {
            if (calculation.error != null) Unavailable2027(UNAVAILABLE_FR, { attempt++ }, tag = "progress-unavailable")
            else Reading2027("Lecture du journal et des tests…", tag = "progress-reading")
        }
        return
    }
    val (input, scene) = ready
    val motion = rememberForegroundMotion()
    androidx.compose.animation.AnimatedContent(open, label = "progress-place",
        transitionSpec = { depthTransition(motion, if (targetState != null) 1 else -1) }) { key ->
        holder.SaveableStateProvider(key ?: "progress-home") {
            if (key == null) Progress2027(scene, { period = it }, { open = it }, history, section, newGoal, tests) { rhythm(period) }
            else ProgressPlace(key, input, state, pack, period, manageGoal,onOpenProgressSource) { open = null }
        }
    }
}

@Composable
private fun ProgressPlace(key: String, input: com.programmesport.experience.progress.ProgressInputs,
                          state: Snapshot, pack: Pack, period: com.programmesport.experience.progress.ProgressPeriod,
                          manageGoal: ((String) -> Unit)?, onOpenProgressSource: ((GoalProgressSourceLease)->Unit)?, back: () -> Unit) {
    val detail = computed(state.entries, period, key, input) {
        // Work's durable lifecycle contract: a paused/archived goal remains manageable
        // from its open detail, without reintroducing it into the active home scene.
        val goalId = key.takeIf { it.startsWith("goal:") }?.removePrefix("goal:")
        val goal = state.goals.firstOrNull { it.id == goalId }
        val detailInput = if (goal != null && input.goals.none { it.id == goal.id }) {
            val currentInput=state.input(pack)
            val effective=runCatching {CurrentGoalMetadata.read(goal,currentInput)}.getOrNull()
            val review = effective?.let {GoalProgress.series(pack, it, currentInput, state.tests, state.observations,
                input.now.toEpochMilli()).firstOrNull()?.review}
            input.copy(goals = input.goals + goal,
                analyses = input.analyses + listOfNotNull(review?.let { goal.id to it }).toMap())
        } else input
        when {
            key == "run" -> com.programmesport.experience.progress.ProgressUniverse.runDetail(detailInput)
            key.startsWith("exercise:") -> com.programmesport.experience.progress.ProgressUniverse.exerciseDetail(detailInput, key.removePrefix("exercise:"))
            key.startsWith("test:") -> com.programmesport.experience.progress.ProgressUniverse.testDetail(detailInput, key.removePrefix("test:"))
            else -> com.programmesport.experience.progress.ProgressUniverse.goalDetail(detailInput, key.removePrefix("goal:"))
        }
    }
    val value = detail.value
    when {
        value != null -> ProgressDetail2027(value, manageGoal = if (key.startsWith("goal:") && manageGoal != null)
            ({ manageGoal(key.removePrefix("goal:")) }) else null,
            onOpenSource=onOpenProgressSource?.let {open -> {proof -> open(GoalProgressSourceBinding.lease(proof,state))}},back = back)
        detail.error == null -> Page("") { Reading2027("Calcul du détail…", tag = "progress-reading") }
        else -> LaunchedEffect(key) { back() }
    }
}
