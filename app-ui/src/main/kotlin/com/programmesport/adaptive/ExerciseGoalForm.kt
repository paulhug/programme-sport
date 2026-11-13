package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
fun ExerciseGoalForm(old: Goal?, pack: Pack, inventory: List<Equipment>, dismiss: () -> Unit, save: (Goal) -> Unit) =
    ExerciseGoalForm(old, null, pack, inventory, dismiss, save)

/** The seed is an explicit protocol choice; an unseeded creation never selects an exercise for the user. */
@Composable
fun ExerciseGoalForm(old: Goal?, seed: ExerciseGoalSpec?, pack: Pack, inventory: List<Equipment>, dismiss: () -> Unit, save: (Goal) -> Unit) {
    key(seed) {
        GoalEditorContinuityHost(old, old, "exercise-goal", dismiss, { _, value -> save(value) }) { source, close, submit ->
            val zone = LocalGoalFormZone.current
            val draft = rememberSaveable { ExerciseGoalDraft(source, seed, pack, zone) }
            ExerciseGoalEditor(draft, inventory, dismiss = close, save = submit)
        }
    }
}

private val exerciseLoadLabels = linkedMapOf(
    LoadKind.BODYWEIGHT to "Poids du corps",
    LoadKind.BODYWEIGHT_PLUS to "Poids du corps avec lest",
    LoadKind.BAR_TOTAL to "Total barre comprise",
    LoadKind.PAIR to "Par main",
    LoadKind.OBJECT to "Par objet",
    LoadKind.MACHINE to "Charge affichée sur une machine",
    LoadKind.BAND to "Élastique identifié",
    LoadKind.ADDED_UNKNOWN_TARE to "Charge ajoutée, poids de la barre inconnu",
    LoadKind.EQUIPMENT_UNKNOWN to "Matériel identifié, charge inconnue",
)

@Composable
private fun ExerciseGoalEditor(draft: ExerciseGoalDraft, inventory: List<Equipment>, dismiss: () -> Unit, save: (Goal) -> Unit) {
    val exercise = draft.exercise
    val measure = draft.selectedMeasure
    val kind = draft.kind
    val metadata = rememberGoalInheritedMetadata(draft.old)
    val close: () -> Unit = { if (draft.changed || metadata.changed) draft.discard = true else dismiss() }
    FormDialog(if (draft.old == null) "Objectif par exercice" else "Modifier l’objectif par exercice", close, actions = {
        val clearInput = rememberClearInputFocus()
        draft.error?.let { Text(it, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("exercise-goal-error").semantics { liveRegion = LiveRegionMode.Polite }) }
        Text("Enregistrer garde cet objectif. Cela ne crée ni séance ni performance.", style = MaterialTheme.typography.bodySmall)
        WideButton("Enregistrer l’objectif", exercise != null && measure != null) {
            clearInput()
            try { save(draft.goal(inventory)) }
            catch (e: IllegalArgumentException) { draft.error = e.message ?: "Vérifie les valeurs de l’objectif." }
            catch (e: java.time.DateTimeException) { draft.error = "Vérifie l’échéance saisie." }
        }
    }) {
        Text("Choisis une performance à suivre. Ton niveau actuel vient des séries enregistrées, jamais de la cible.",
            style = MaterialTheme.typography.bodyLarge)
        Text("Dates dans le fuseau ${draft.civilTime.zone.id}", style = MaterialTheme.typography.labelMedium)
        SectionHeader("Le mouvement")
        Field("Rechercher un exercice", draft.query, { draft.query = it }, "Nom français ou anglais")
        val matches = draft.pack.exercises.filter {
            searchText(it.fr + " " + it.en + " " + it.aliases.joinToString()).contains(searchText(draft.query))
        }.take(30)
        val options = (listOfNotNull(exercise) + matches).distinctBy { it.id }.associate { it.id to it.fr }.toMutableMap()
        if (exercise == null && draft.exerciseId.isNotBlank())
            options[draft.exerciseId] = "Exercice enregistré, absent de ce catalogue"
        Choose("Exercice", draft.exerciseId, mapOf("" to "Choisir un exercice") + options, draft::selectExercise)
        if (exercise == null && draft.exerciseId.isNotEmpty()) Text("L’exercice enregistré n’est plus dans ce catalogue. Choisis explicitement son remplacement.")
        if (exercise != null) {
            Choose("Performance suivie", draft.measure,
                mapOf("" to "Choisir la quantité à suivre") + GoalMeasure.entries.associate { it.name to it.label }, draft::selectMeasure)
            if (exercise.unilateral || draft.existing?.perSide == true) {
                Choose("Quantité comptée", draft.side, linkedMapOf("" to "Préciser le comptage", "false" to "Pour le mouvement entier", "true" to "Par côté"), draft::selectSide)
                Text("Le nombre saisi garde son sens. Il n’est jamais doublé ou divisé.")
            } else Text("La quantité correspond à une série du mouvement entier.", style = MaterialTheme.typography.bodyMedium)
        }
        draft.notice?.let { Text(it, Modifier.testTag("exercise-goal-change-notice"), style = MaterialTheme.typography.bodyMedium) }
        if (exercise != null && measure != null) {
            val choices = exerciseLoadLabels.filter { (convention, _) -> measure != GoalMeasure.LOAD ||
                convention in setOf(LoadKind.BODYWEIGHT_PLUS, LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.OBJECT, LoadKind.MACHINE) || convention == kind }
            Choose("Comment compter la charge", draft.loadKind,
                mapOf("" to "Choisir les conditions de comparaison") + choices.mapKeys { it.key.name }, draft::selectKind)
            if (kind != null && kind != LoadKind.BODYWEIGHT) {
                val available = (inventory + draft.pack.equipment).distinctBy { it.id }.filter {
                    kind == LoadKind.EQUIPMENT_UNKNOWN && it.kind != LoadKind.BODYWEIGHT || it.kind == kind
                }.associate { it.id to it.name }.toMutableMap()
                if (draft.gear.isNotBlank() && draft.gear !in available)
                    available[draft.gear] = "Matériel enregistré, absent de la liste actuelle"
                Choose("Matériel de référence", draft.gear, mapOf("" to "Choisir le matériel") + available, draft::selectEquipment)
                Text("Le matériel sert à comparer les séries. Sa présence dans la liste ne dit pas qu’il est disponible pour une séance.", style = MaterialTheme.typography.bodySmall)
            }
            SectionHeader("Ce que tu veux suivre")
            Choose("But du suivi", if (draft.withoutTarget) "progress" else "target", linkedMapOf(
                "target" to "Atteindre une valeur", "progress" to "Suivre l’amélioration sans cible chiffrée")) {
                draft.withoutTarget = it == "progress"; draft.error = null
            }
            if (!draft.withoutTarget) Field("Cible · ${measure.unit}", draft.target, draft::updateTarget,
                keyboardType = if (measure == GoalMeasure.REPS) KeyboardType.Number else KeyboardType.Decimal)
            if (kind == LoadKind.BAND) Field("Élastique utilisé", draft.band, { draft.band = it }, "Son repère ou sa couleur")
            if (kind != null && kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND, LoadKind.EQUIPMENT_UNKNOWN) &&
                (measure != GoalMeasure.LOAD || draft.withoutTarget)) {
                Field(if (measure == GoalMeasure.LOAD) "Charge de référence · kg" else "Charge fixe des séries · kg",
                    draft.kg, { draft.kg = it }, keyboardType = KeyboardType.Decimal)
                Text(if (measure == GoalMeasure.LOAD) "Cette référence identifie les conditions de comparaison. Elle ne déclare aucun niveau actuel."
                    else "Les séries seront comparées à cette charge, avec le même matériel et le même comptage.", style = MaterialTheme.typography.bodyMedium)
            }
            if (measure == GoalMeasure.LOAD) {
                Field("Répétitions dans la série de référence", draft.reps, { draft.reps = it }, keyboardType = KeyboardType.Number)
                Text(when (kind) {
                    LoadKind.PAIR -> "La cible en kg est indiquée par main ; aucun total n’est calculé."
                    LoadKind.BAR_TOTAL -> "La cible en kg comprend la barre. Le poids de la barre vient du matériel choisi."
                    LoadKind.BODYWEIGHT_PLUS -> "La cible en kg est le lest ajouté au poids du corps."
                    LoadKind.MACHINE -> "La cible est la charge affichée par cette machine. Elle n’est pas convertie vers une autre machine."
                    else -> "La cible ne mesure pas ton niveau actuel et ne prescrit pas une charge de séance."
                })
            }
            if (measure in setOf(GoalMeasure.REPS, GoalMeasure.DENSITY))
                Field("Fenêtre chronométrée · secondes · facultatif", draft.window, { draft.window = it },
                    "Vide : aucune fenêtre imposée", KeyboardType.Number)
            if (measure == GoalMeasure.DENSITY) Text("La cible est en répétitions par minute. Elle n’est pas déduite d’une durée saisie.")
            draft.old?.baseline?.let { value ->
                Text("Repère déclaré de l’objectif : ${number(value)} ${draft.old.unit}" +
                    (draft.old.baselineAt?.let { " · ${date(it)}" } ?: " · date non renseignée"))
                Text("Si les conditions changent, ce repère ne sera pas converti dans le nouveau suivi.", style = MaterialTheme.typography.bodySmall)
            }
            Surface(Modifier.fillMaxWidth().testTag("exercise-goal-preview"), shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(exercise.fr, style = MaterialTheme.typography.titleLarge)
                    Text(if (draft.withoutTarget) "Suivi sans cible chiffrée" else if (draft.target.isBlank()) "Cible à renseigner"
                        else "Cible saisie : ${draft.target} ${measure.unit}")
                    Text(when (draft.side) {
                        "true" -> "Quantité par côté, sur une série."
                        "false" -> "Quantité pour le mouvement entier, sur une série."
                        else -> "Le comptage par côté reste à préciser."
                    })
                }
            }
            SectionHeader("Nom et place dans ton programme")
            Field("Nom de l’objectif", draft.name, { draft.name = it }, exercise.fr)
            GoalInheritedMetadataNotice(metadata)
            Choose("Priorité", metadata.priority, priorityChoices, metadata::choosePriority)
            Field("Échéance facultative", metadata.deadline, metadata::editDeadline, "JJ/MM/AAAA")
            Choose("Statut", draft.status, GoalStatus.entries.associate { it.name to goalLabel(it) }) { draft.status = it }
        }
    }
    if (draft.discard) Confirm("Abandonner les saisies ?", "Les saisies non enregistrées seront abandonnées. L’objectif enregistré reste inchangé.",
        "Abandonner", { draft.discard = false }, dismiss)
}
