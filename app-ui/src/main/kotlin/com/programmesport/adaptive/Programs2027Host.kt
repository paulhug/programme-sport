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
    dismiss: () -> Unit,
    /** Ouvre les tests guidés, sur le protocole demandé quand il y en a un. */
    openTests: (protocolId: String?) -> Unit,
    createGoal: () -> Unit,
    /** Dernier paramètre : le gestionnaire de navigation de `SportApp` s'écrit en lambda final. */
    navigate: (ProgramEntry) -> Unit,
) {
    // « Réessayer » relance le calcul : une clé de plus, rien d'autre ne change.
    var attempt by remember { mutableIntStateOf(0) }
    val calculation = computed(state.entries, attempt) {
        val input = state.input(vm.pack)
        val now = System.currentTimeMillis()
        val live = state.goals.filter(Coach::active)
        val analyses = live.mapNotNull { g ->
            GoalProgress.series(vm.pack, g, input, state.tests, state.observations, now).firstOrNull()?.review?.let { g.id to it }
        }.toMap()
        val roadmaps = live.mapNotNull { g ->
            runCatching { AdaptiveRoadmapEngine.buildForGoal(vm.pack, g, input, state.tests, state.observations, null, now) }.getOrNull()?.let { g.id to it }
        }.toMap()
        ProgramsHub.scene(ProgramsInputs(state.goals, state.goalPrograms, vm.pack.tests, state.tests, analyses, roadmaps,
            state.activities, state.activities.size, Instant.ofEpochMilli(now), ZoneId.systemDefault()))
    }
    var aiming by rememberSaveable { mutableStateOf<String?>(null) }
    val scene = calculation.value
    if (scene == null) {
        Page("Programmes") {
            if (calculation.error != null) Unavailable2027(UNAVAILABLE_FR, { attempt++ }, tag = "programs-unavailable")
            else Reading2027("Lecture de vos objectifs et de leurs tests…", tag = "programs-reading")
        }
        return
    }
    Programs2027(scene, dismiss,
        open = { destination, id -> navigate(ProgramEntry(ProgramFamily.ADAPTIVE_PLAN, id ?: destination, "", "", destination, id)) },
        aim = { aiming = it }, test = { openTests(it) }, createGoal = createGoal)
    aiming?.let { id ->
        val protocol = vm.pack.tests.firstOrNull { it.id == id }
        val save: (Goal) -> Unit = { g -> vm.save("goal", g.id, Codec.json.encodeToString(g)) { aiming = null } }
        if (protocol?.guided?.mode?.isRun == true) RunningGoalForm(null, protocol, { aiming = null }, save)
        else {
            // Même exercice, même mesure, même fenêtre que le test : ses résultats alimenteront l'objectif (GoalProgress).
            val seed = protocol?.guided?.let { g ->
                ExerciseGoalSpec(g.exercise, if (g.mode == BenchmarkMode.HOLD) GoalMeasure.SECONDS else GoalMeasure.REPS,
                    windowSeconds = g.capSeconds.takeIf { g.mode == BenchmarkMode.FIXED_REPS })
            }
            ExerciseGoalForm(null, seed, vm.pack, state.equipment, { aiming = null }, save)
        }
    }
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
    rhythm: @Composable (com.programmesport.experience.progress.ProgressPeriod) -> Unit = {},
) {
    var period by rememberSaveable { mutableStateOf(com.programmesport.experience.progress.ProgressPeriod.MONTHS3) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    androidx.activity.compose.BackHandler(open != null) { open = null }
    // Entrées, accueil et détail : tous calculés hors du fil principal (journal et tests peuvent être longs).
    val calculation = computed(state.entries, period, attempt) {
        val input = state.input(pack)
        val now = System.currentTimeMillis()
        val analyses = state.goals.filter(Coach::active).mapNotNull { g ->
            GoalProgress.series(pack, g, input, state.tests, state.observations, now).firstOrNull()?.review?.let { g.id to it }
        }.toMap()
        val inputs = com.programmesport.experience.progress.ProgressInputs(state.activities, state.tests, pack.tests, state.goals.filter(Coach::active),
            analyses, pack.exercises.associateBy { it.id }, period, Instant.ofEpochMilli(now), ZoneId.systemDefault())
        inputs to com.programmesport.experience.progress.ProgressUniverse.home(inputs)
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
    val key = open
    if (key != null) {
        val detail = computed(state.entries, period, key) {
            when {
                key == "run" -> com.programmesport.experience.progress.ProgressUniverse.runDetail(input)
                key.startsWith("exercise:") -> com.programmesport.experience.progress.ProgressUniverse.exerciseDetail(input, key.removePrefix("exercise:"))
                key.startsWith("test:") -> com.programmesport.experience.progress.ProgressUniverse.testDetail(input, key.removePrefix("test:"))
                else -> com.programmesport.experience.progress.ProgressUniverse.goalDetail(input, key.removePrefix("goal:"))
            }
        }
        val value = detail.value
        if (value != null) { ProgressDetail2027(value) { open = null }; return }
        if (detail.error == null) {
            Page("") { Reading2027("Calcul du détail…", tag = "progress-reading") }
            return
        }
        // Ligne disparue (donnée corrigée ou supprimée entre-temps) : retour à l'accueil, sans écriture pendant la composition.
        LaunchedEffect(key) { open = null }
    }
    Progress2027(scene, { period = it }, { open = it }, history, section, newGoal, tests) { rhythm(period) }
}
