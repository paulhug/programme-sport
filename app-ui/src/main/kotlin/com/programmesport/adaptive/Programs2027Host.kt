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
    navigate: (ProgramEntry) -> Unit,
    openTests: () -> Unit,
    createGoal: () -> Unit,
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
        aim = { aiming = it }, test = { openTests() }, createGoal = createGoal)
    aiming?.let { id ->
        val protocol = vm.pack.tests.firstOrNull { it.id == id }
        val save: (Goal) -> Unit = { g -> vm.save("goal", g.id, Codec.json.encodeToString(g)) { aiming = null } }
        if (protocol?.guided?.mode?.isRun == true) RunningGoalForm(null, protocol, { aiming = null }, save)
        else ExerciseGoalForm(null, vm.pack, state.equipment, { aiming = null }, save)
    }
}
