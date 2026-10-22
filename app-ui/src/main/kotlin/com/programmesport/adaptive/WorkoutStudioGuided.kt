package com.programmesport.adaptive

import androidx.compose.material3.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Modifier
import com.programmesport.*

@Composable
internal fun WorkoutStudioGuided(draft: WorkoutDraft, busy: Boolean, change: (WorkoutDraft) -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    val target = remember { BringIntoViewRequester() }
    LaunchedEffect(draft.guidedEditing) { if (draft.guidedEditing != null) target.bringIntoView() }
    Box(Modifier.bringIntoViewRequester(target)) {
        StudioSection(if (draft.guidedEditing == null) "Ajouter une phase guidée" else "Modifier la phase guidée",
            "Le modèle garde votre demande. Les doses, allures, restrictions et matériels sont revérifiés à chaque utilisation. Le budget comprend la préparation et le retour au calme ; l’aperçu montre la durée réellement proposée.") {}
    }
    Text("Discipline guidée", style = MaterialTheme.typography.labelLarge)
    ChoiceTiles(WorkoutGuidedSport.entries, draft.guidedSport, { it.label }, { "studio-guided-${it.name}" }, { when (it) {
        WorkoutGuidedSport.SWIM -> OutdoorIcons2027.Wave
        WorkoutGuidedSport.BIKE -> OutdoorIcons2027.Transfer
        WorkoutGuidedSport.RUN, WorkoutGuidedSport.WALK -> SportIcons.Routes
    } }) { change(draft.copy(guidedSport = it)) }
    Field("Budget de la phase (minutes)", draft.guidedMinutes, { change(draft.copy(guidedMinutes = it.take(200))) },
        keyboardType = KeyboardType.Number, help = "De 10 à 180 minutes ; 180 minutes au plus pour l’ensemble des phases.")
    if (draft.guidedSport == WorkoutGuidedSport.RUN) {
        Choose("Type de course du Studio", draft.guidedRunKind, RunSessionsOnDemand.Kind.entries.associate { it.name to it.label }) {
            change(draft.copy(guidedRunKind = it))
        }
        QuietNote("Une allure facile personnelle est nécessaire, y compris pour l’échauffement. Les allures spécifiques exigent une référence de test admissible. Dans un enchaînement, la course reste facile.")
    }
    if (draft.guidedSport == WorkoutGuidedSport.SWIM) {
        QuietNote("Bassin surveillé uniquement. La durée ne mesure ni une distance, ni un niveau technique. Les pauses au bord restent possibles.")
        Choose("Objectif de natation", draft.swimFocus, SwimSchool.focuses) { change(draft.copy(swimFocus = it)) }
        if (draft.swimFocus != "ENDURANCE") {
            QuietNote("École de natation : trois passages courts avec un seul point technique, issus de la fiche crawl. Réservé aux personnes sachant déjà nager en autonomie ; l’apprentissage initial nécessite un enseignant.")
            Field("Longueur réelle du bassin (mètres)", draft.poolLength, { change(draft.copy(poolLength = it.take(200))) },
                keyboardType = KeyboardType.Decimal)
        }
    }
    if (draft.guidedSport == WorkoutGuidedSport.BIKE)
        QuietNote("Vélo d’intérieur à confirmer avant l’aperçu. Une sortie extérieure utilise Outdoor.")
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    WideButton(if (draft.guidedEditing == null) "Ajouter cette phase guidée" else "Enregistrer cette phase guidée", !busy) {
        try {
            val minutes = requireNotNull(draft.guidedMinutes.toIntOrNull()) { "Saisissez une durée entière." }
            require(minutes in 10..180) { "Budget de phase : 10 à 180 minutes." }
            val id = draft.guidedEditing ?: java.util.UUID.randomUUID().toString()
            val part = WorkoutGuidedPart(id, draft.guidedSport, minutes,
                if (draft.guidedSport == WorkoutGuidedSport.RUN) draft.guidedRunKind else "EASY",
                swimFocus = if (draft.guidedSport == WorkoutGuidedSport.SWIM) draft.swimFocus else "ENDURANCE",
                poolLengthM = if (draft.guidedSport == WorkoutGuidedSport.SWIM && draft.swimFocus != "ENDURANCE")
                    requireNotNull(draft.poolLength.replace(',', '.').toDoubleOrNull()) { "Renseignez la longueur réelle du bassin." } else null)
            val next = draft.copy(
                steps = if (draft.guidedEditing == null) draft.steps + WorkoutStudio.anchor(part)
                    else draft.steps.map { if (it.id == id) WorkoutStudio.anchor(part) else it },
                guided = draft.guided.filterNot { it.stepId == id } + part, guidedEditing = null,
            )
            require(WorkoutStudio.valid(next)) { "Maximum 12 phases, 180 minutes demandées au total et 100 entrées dans le modèle." }
            change(next); error = null
        } catch (e: Exception) { error = e.message ?: "Vérifiez la phase." }
    }
    if (draft.guidedEditing != null) Secondary("Annuler la modification de phase") { change(draft.copy(guidedEditing = null)); error = null }
}
