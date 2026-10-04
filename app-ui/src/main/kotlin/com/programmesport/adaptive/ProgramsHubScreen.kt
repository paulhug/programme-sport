package com.programmesport.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.programmesport.ProgramEntry
import com.programmesport.ProgramFamily
import com.programmesport.TrainingPrograms

/**
 * The single PROGRAMMES entry point the 0.37 recette asked for, with its three usages named.
 *
 * The audit behind it is in [TrainingPrograms]: "Programmes" and "Programmes d'objectifs" were
 * never duplicates, but neither was named for what it does, and a third usage — composing or
 * asking for a one-off session — existed without ever being called a programme. So nothing in
 * the data model moves here; what changes is that the taxonomy is decided once, in engine-core,
 * and this screen only renders it.
 *
 * Each family carries its own one-line explanation, because the distinction between "plan
 * adaptatif" and "plan d'objectif" is a real product decision the person has to make, not
 * vocabulary they should have to infer from a list.
 */
@Composable
fun ProgramsHubScreen(
    state: Snapshot,
    dismiss: () -> Unit,
    navigate: (ProgramEntry) -> Unit,
) {
    // « Maintenant » est capturé une fois pour l'écran : le relire à chaque recomposition
    // ferait varier les échéances affichées sans qu'aucune donnée n'ait changé.
    val now = rememberSaveable { System.currentTimeMillis() }
    val entries = remember(state.goals, state.goalPrograms, state.activities, now) {
        TrainingPrograms.overview(
            goals = state.goals,
            programs = state.goalPrograms,
            now = now,
            activitiesRecorded = state.activities.size,
            activities = state.activities,
        )
    }
    val byFamily = remember(entries) { TrainingPrograms.byFamily(entries) }

    Page("Programmes", "Trois façons de vous entraîner, selon ce que vous cherchez.") {
        Secondary("Retour", dismiss)

        ProgramFamily.entries.forEach { family ->
            val items = byFamily[family].orEmpty()
            Panel {
                SectionHeader(family.title)
                Text(
                    family.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (items.isEmpty()) {
                    // Only ever reachable for GOAL_PLAN: the other two families always offer
                    // something. Saying what is missing beats an empty panel.
                    EmptyState(
                        SportIcons.Goals,
                        "Aucun plan d'objectif pour l'instant",
                        "Un objectif devient un plan dès qu'il porte un résultat à atteindre ou une " +
                            "échéance. Sans cela, c'est le plan adaptatif qui vous suit.",
                        "Créer un objectif",
                    ) { navigate(ProgramEntry(family, "new", "Créer un objectif", "", "coach")) }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.rowGap)) {
                        items.forEach { entry ->
                            ListRow(
                                glyph = "",
                                title = entry.title,
                                subtitle = entry.subtitle.takeIf { it.isNotBlank() },
                                modifier = Modifier.testTag("program-${entry.id}"),
                                icon = when (entry.family) {
                                    ProgramFamily.ADAPTIVE_PLAN -> SportIcons.Programs
                                    ProgramFamily.GOAL_PLAN -> SportIcons.Goals
                                    ProgramFamily.FREE_SESSION -> SportIcons.Edit
                                },
                            ) { navigate(entry) }
                        }
                    }
                }
            }
        }
    }
}
