package com.programmesport.adaptive
/**
 * Points d'appel des hôtes 2027 **recopiés à l'identique** depuis `MainActivity.kt` (SportApp) et
 * `ExerciseProgressScreen.kt` : le banc vérifie qu'ils correspondent aux signatures des hôtes
 * (ordre des paramètres, lambda final, paramètres nommés). Ces deux fichiers ne sont pas compilés
 * par le banc ; un appel `ProgramsHost(…, createGoal = …) { entry -> … }` incompatible y est passé
 * inaperçu une fois. À recopier à chaque changement d'un de ces appels. Jamais exécuté.
 */
import androidx.compose.runtime.*
import com.programmesport.*

@Composable
internal fun SportAppCallSites(
    vm: AppModel, state: Snapshot, busy: Boolean, pack: Pack,
    showPlan: (Plan) -> Unit, selectFeature: (String) -> Unit, showExercise: (Exercise) -> Unit, showRoutes: (Plan?) -> Unit,
    history: () -> Unit, newGoal: () -> Unit, tests: () -> Unit,
) {
    var programsHubOpen by remember { mutableStateOf(false) }
    var testsOpen by remember { mutableStateOf(false) }
    var testRequest by remember { mutableStateOf<String?>(null) }
    var trainingRecapId by remember { mutableStateOf<String?>(null) }
    var modal by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var activity by remember { mutableStateOf<Activity?>(null) }
    var section by remember { mutableStateOf("summary") }
    var historyOpen by remember { mutableStateOf(false) }

    // MainActivity.kt — Programmes 2027.
    ProgramsHost(vm, state, { programsHubOpen = false },
        openTests = { id -> programsHubOpen = false; testRequest = id; testsOpen = true },
        createGoal = { programsHubOpen = false; selectFeature("coach") }) { entry ->
        programsHubOpen = false
        when (entry.destination) {
            "activity" -> state.activities.firstOrNull { it.id == entry.destinationId }?.let { activity = it; modal = "activity" }
            else -> selectFeature(entry.destination)
        }
    }
    // MainActivity.kt — séance vivante.
    state.live?.let {
        TrainingLiveHost(
            vm,
            state,
            state.live!!,
            busy,
            showExercise,
            { showRoutes(state.live?.plan) },
            {
                modal = "pain"
            },
            finished = { trainingRecapId = it },
        )
    }
    // MainActivity.kt — onglet Entraînement.
    TrainingHomeHost(vm, state, showPlan, selectFeature,
        history = { historyOpen = true; tab = 1 }, activity = { modal = "activity" }, calibration = { modal = "calibration" },
        resumeLive = { tab = 0 }, openRecap = { trainingRecapId = it })
    // MainActivity.kt — aperçu avant démarrage.
    state.sessions.firstOrNull()?.plan?.let { p ->
        var startError by remember { mutableStateOf<String?>(null) }
        TrainingPreviewHost(
            vm,
            p,
            busy,
            error = startError,
            onDismiss = { },
            onStart = { startError = null },
            exercise = showExercise,
            route = { showRoutes(p) },
        )
    }
    // MainActivity.kt — bilan.
    trainingRecapId?.let { id ->
        state.sessions.firstOrNull { it.id == id && it.finished != null }?.let { session ->
            TrainingRecapHost(vm, state, session, busy, { trainingRecapId = null }, showExercise,
                editActivity = state.activities.firstOrNull { it.id == id }?.let { saved -> { trainingRecapId = null; activity = saved; modal = "activity" } })
        }
    }
    // ExerciseProgressScreen.kt — accueil Progrès.
    Progress2027Host(pack, state, history, { section = it }, newGoal, tests) { period -> RhythmProbe(state, period) }
}

@Composable private fun RhythmProbe(state: Snapshot, period: com.programmesport.experience.progress.ProgressPeriod) {}
