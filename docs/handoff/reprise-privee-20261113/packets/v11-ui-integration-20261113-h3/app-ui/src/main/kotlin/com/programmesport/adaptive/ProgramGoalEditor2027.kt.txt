package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption

/** The parent and raw Goal shown at the opening gesture remain the CAS source through rotation. */
@Composable
internal fun ProgramGoalEditor2027(vm: AppModel, state: Snapshot, opened: ProgramGoalNavigation.Source, close: () -> Unit) {
    val currentClose by rememberUpdatedState(close)
    key(opened.token) {
        GoalEditorContinuityHost(opened.goal, state.goals.singleOrNull { it.id == opened.goal.id },
            "program-goal:${opened.program.id}", { if (!opened.pending) currentClose() }, { _, _ -> },
            ownerIdentity = opened.goal.id, programs = state.goalPrograms,
            parentAnchor = GoalEditorParentAnchor(opened.program),
            saveWithReceipt = { expected, parent, value, failed, accepted ->
                if (!opened.pending && !opened.saved) {
                    opened.pending = true
                    vm.saveGoal(expected, value, expectedProgram = parent,
                        onError = { reason -> opened.pending = false; failed(reason) },
                        onSaved = { opened.pending = false; opened.saved = true; accepted() })
                } else failed("Cette ouverture possède déjà une demande en cours ou enregistrée.")
            },
        ) { source, dismiss, save ->
            if (source != null && AmbitionAdoption.isAmbition(source))
                AmbitionProgramMetadataForm(source, dismiss, draftOnly = false, save = save)
            else GoalForm(source, vm.pack, dismiss, save)
        }
        // The shared Goal host retains private fields and delivers this exact receipt only to
        // the current resumed owner. Its single progress dialog owns the pending stage.
    }
}

@Composable
internal fun ProgramGoalRoadmap2027(vm: AppModel, state: Snapshot, navigation: ProgramGoalNavigation,
    opened: ProgramGoalNavigation.Source, close: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = close)
    val current = navigation.roadmapGoal(opened, state.goalPrograms, state.goals)
    val parent = state.goalPrograms.singleOrNull { it.id == opened.program.id }
    var acceptedGoal by androidx.compose.runtime.saveable.rememberSaveable(opened.token) { mutableStateOf(opened.goal) }
    var acceptedParent by androidx.compose.runtime.saveable.rememberSaveable(opened.token) { mutableStateOf(opened.program) }
    val notice = navigation.notice(opened, state.goalPrograms, state.goals)
    if (current == null || parent == null || current != acceptedGoal || parent != acceptedParent) {
        Page("Le contexte de cet objectif a changé") {
            Text(notice ?: "Les données de cet objectif ont changé.", Modifier.testTag("program-goal-context-changed"))
            Secondary("Retour au programme d’origine", close)
            if (current != null && parent != null) Secondary("Lire les données actuelles") {
                acceptedGoal = current; acceptedParent = parent
            }
        }
        return
    }
    val roadmap = computed(current, parent, state.entries) {
        AdaptiveRoadmapEngine.buildForGoal(pack = vm.pack, goal = current, input = state.input(vm.pack),
            tests = state.tests, observations = state.observations, trajectory = null, now = System.currentTimeMillis())
    }
    val ready = roadmap.value
    if (ready != null) AdaptiveRoadmapScreen(ready, close)
    else Page("Feuille de route de l’objectif") {
        Secondary("Retour au programme d’origine", close)
        if (roadmap.error != null) Text(roadmap.error!!) else LinearProgressIndicator()
    }
}
