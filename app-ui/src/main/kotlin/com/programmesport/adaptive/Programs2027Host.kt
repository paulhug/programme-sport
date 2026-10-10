package com.programmesport.adaptive

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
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
    val calculation = computed(state.entries) {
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
            if (calculation.error != null) Text(calculation.error!!) else LinearProgressIndicator(Modifier.fillMaxWidth())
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
    manageGoal: ((String) -> Unit)? = null,
    rhythm: @Composable (com.programmesport.experience.progress.ProgressPeriod) -> Unit = {},
) {
    var period by rememberSaveable { mutableStateOf(com.programmesport.experience.progress.ProgressPeriod.MONTHS3) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(open != null) { open = null }
    // Entrées, accueil et détail : tous calculés hors du fil principal (journal et tests peuvent être longs).
    val calculation = computed(state.entries, period, open) {
        val input = state.input(pack)
        val now = System.currentTimeMillis()
        val detailGoal = open?.takeIf { it.startsWith("goal:") }?.removePrefix("goal:")
        val readableGoals = state.goals.filter { Coach.active(it) || it.id == detailGoal }
        val analyses = readableGoals.mapNotNull { g ->
            GoalProgress.series(pack, g, input, state.tests, state.observations, now).firstOrNull()?.review?.let { g.id to it }
        }.toMap()
        val inputs = com.programmesport.experience.progress.ProgressInputs(state.activities, state.tests, pack.tests, readableGoals,
            analyses, pack.exercises.associateBy { it.id }, period, Instant.ofEpochMilli(now), ZoneId.systemDefault())
        inputs to com.programmesport.experience.progress.ProgressUniverse.home(inputs.copy(goals = inputs.goals.filter(Coach::active)))
    }
    val ready = calculation.value
    if (ready == null) {
        Page("Progrès", "Lire le chemin parcouru. Choisir la suite.") {
            if (calculation.error != null) Text(calculation.error!!) else LinearProgressIndicator(Modifier.fillMaxWidth())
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
        if (value != null) {
            ProgressDetail2027(value, manageGoal = if (key.startsWith("goal:") && manageGoal != null)
                ({ manageGoal(key.removePrefix("goal:")) }) else null) { open = null }
            return
        }
        if (detail.error == null) {
            Page("") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            return
        }
        // Ligne disparue (donnée corrigée ou supprimée entre-temps) : retour à l'accueil, sans écriture pendant la composition.
        LaunchedEffect(key) { open = null }
    }
    Progress2027(scene, { period = it }, { open = it }, history, section, newGoal, tests) { rhythm(period) }
}
