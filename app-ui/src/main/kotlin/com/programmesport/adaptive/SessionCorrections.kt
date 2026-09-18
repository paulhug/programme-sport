package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.programmesport.*

@Composable
fun ResetStepButton(vm: AppModel, session: Session, step: Step) {
    var confirm by remember { mutableStateOf(false) }
    val count = session.actual.count { it.step == step.id }
    if (count > 0 || step.id in session.done + session.skipped + session.pending) {
        TextButton({ confirm = true }) { Text("Réinitialiser cet exercice") }
        if (confirm)
            Confirm(
                "Réinitialiser ${vm.pack.exercises.find { it.id == step.exercise }?.fr ?: step.exercise} ?",
                "$count résultat(s) seront retirés de cet exercice uniquement. " +
                    (if (session.finished == null)
                        "Vous pourrez le reprendre ; les autres résultats sont conservés."
                    else "La séance restera terminée et vos progrès seront recalculés.") +
                    " La correction reste dans le journal.",
                "Réinitialiser l’exercice",
                { confirm = false },
            ) {
                vm.action(ActionKind.RESET_STEP, target = step.id, sessionId = session.id)
                confirm = false
            }
    }
}

@Composable
fun SessionCorrections(vm: AppModel, session: Session, closed: Boolean = false) {
    var expanded by rememberSaveable(session.id) { mutableStateOf(false) }
    var showResults by rememberSaveable(session.id) { mutableStateOf(false) }
    var editing by rememberSaveable(session.id) { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<ActionKind?>(null) }
    if (closed && session.finished == null) {
        Text("Séance remise au départ. Retrouvez-la dans Aujourd’hui, en pause.")
        return
    }
    TextButton({ expanded = !expanded }) {
        Text(if (expanded) "Masquer les corrections" else "Validation par erreur ?")
    }
    if (expanded)
        Panel("Corriger la séance") {
            if (session.actual.isNotEmpty()) {
                Secondary(
                    if (showResults) "Masquer les séries modifiables"
                    else "Modifier une série enregistrée"
                ) {
                    showResults = !showResults
                }
                if (showResults)
                    session.actual.forEach { result ->
                        val name =
                            vm.pack.exercises.find { it.id == result.exercise }?.fr
                                ?: result.exercise
                        Text("$name · ${blockLabel(result.block)} · série ${result.ordinal}")
                        Text(
                            listOfNotNull(
                                    result.reps?.let { "$it rép." },
                                    result.seconds?.let { "$it s" },
                                    result.distanceM?.let { "${number(it)} m" },
                                )
                                .joinToString(" · ") + " · ${result.load.label()}"
                        )
                        TextButton({ editing = result.id }) { Text("Modifier cette série") }
                    }
            }
            if (!closed && session.actual.isNotEmpty()) {
                val last = session.actual.last()
                Text(
                    "Dernière validation : ${vm.pack.exercises.find { it.id == last.exercise }?.fr ?: last.exercise}, série ${last.ordinal}."
                )
                Secondary("Annuler la dernière validation") { confirm = ActionKind.UNDO_LAST }
            }
            if (closed)
                session.plan.steps
                    .filter { step -> session.actual.any { it.step == step.id } }
                    .forEach { step ->
                        Text(vm.pack.exercises.find { it.id == step.exercise }?.fr ?: step.exercise)
                        ResetStepButton(vm, session, step)
                    }
            else
                Empty(
                    "Pour reprendre un autre exercice, ouvrez « Toute la séance » puis « Réinitialiser cet exercice »."
                )
            Secondary("Réinitialiser toute la séance") { confirm = ActionKind.RESET_SESSION }
        }
    editing?.let { id ->
        session.actual
            .find { it.id == id }
            ?.let { original ->
                val step = session.plan.steps.first { it.id == original.step }
                key(id) {
                    FormDialog("Corriger la série ${original.ordinal}", { editing = null }) {
                        Text(
                            vm.pack.exercises.find { it.id == original.exercise }?.fr
                                ?: original.exercise
                        )
                        Empty(
                            "L’instant du réalisé est conservé. La correction sera enregistrée séparément ; les compteurs et la position dans la séance seront conservés."
                        )
                        val busy by vm.busy.collectAsState()
                        ActualForm(
                            step.copy(
                                reps = original.reps,
                                seconds = original.seconds,
                                distanceM = original.distanceM,
                                load = original.load,
                            ),
                            original.ordinal,
                            busy,
                            original,
                        ) { revised ->
                            vm.action(ActionKind.EDIT_RESULT, revised, original.id, session.id) {
                                editing = null
                            }
                        }
                    }
                }
            }
    }
    confirm?.let { kind ->
        val reset = kind == ActionKind.RESET_SESSION
        Confirm(
            if (reset) "Recommencer cette séance ?" else "Annuler la dernière validation ?",
            if (reset)
                "Les ${session.actual.size} résultats de cette séance seront retirés des calculs. La séance reviendra au départ, en pause, dans Aujourd’hui. Le journal conservera la correction et les autres séances resteront intactes."
            else
                "Seule la dernière série ou étape validée sera retirée. Vous pourrez saisir son réalisé à nouveau ; les autres résultats seront conservés.",
            if (reset) "Remettre la séance au départ" else "Annuler cette validation",
            { confirm = null },
        ) {
            vm.action(kind, sessionId = session.id)
            confirm = null
        }
    }
}
