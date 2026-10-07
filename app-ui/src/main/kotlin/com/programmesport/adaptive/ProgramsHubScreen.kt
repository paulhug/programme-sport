package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.ProgramEntry
import com.programmesport.ProgramFamily
import com.programmesport.TrainingPrograms

/** Discovery and saved plans share the canonical taxonomy; no duplicate programme is created. */
@Composable
fun ProgramsHubScreen(state: Snapshot, dismiss: () -> Unit, navigate: (ProgramEntry) -> Unit) {
    val now = rememberSaveable { System.currentTimeMillis() }
    val entries = remember(state.goals, state.goalPrograms, state.activities, now) {
        TrainingPrograms.overview(state.goals, state.goalPrograms, now, state.activities.size, state.activities)
    }
    val byFamily = remember(entries) { TrainingPrograms.byFamily(entries) }
    Page("Programmes", "Votre cap, votre rythme, votre liberté.") {
        Secondary("Retour", dismiss)
        SignatureSurface(SignatureTone.AURORA) {
            Overline("UN MÊME SYSTÈME, PLUSIEURS FAÇONS D’AVANCER")
            Text("Construire la suite.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("Le plan adaptatif vous accompagne au jour le jour. Un objectif précise la destination. Une séance libre garde toute sa place.",
                style = MaterialTheme.typography.bodyLarge)
        }
        ProgramFamily.entries.forEachIndexed { index, family ->
            val items = byFamily[family].orEmpty()
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("0${index + 1}", style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(family.title, style = MaterialTheme.typography.headlineSmall)
                    Text(when (family) {
                        ProgramFamily.ADAPTIVE_PLAN -> "Évoluer avec vos séances réelles"
                        ProgramFamily.GOAL_PLAN -> "Viser une performance ou une échéance"
                        ProgramFamily.FREE_SESSION -> "Décider de votre séance du jour"
                    }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(family.explanation, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (items.isEmpty()) {
                EmptyState(SportIcons.Goals, "Aucun plan d'objectif pour l'instant",
                    "Fixez un résultat ou une échéance pour dessiner votre première trajectoire.", "Créer un objectif") {
                    navigate(ProgramEntry(family, "new", "Créer un objectif", "", "coach"))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items.forEach { entry ->
                        Card(onClick = { navigate(entry) }, modifier = Modifier.fillMaxWidth().testTag("program-${entry.id}"),
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Icon(when (entry.family) {
                                    ProgramFamily.ADAPTIVE_PLAN -> SportIcons.Programs
                                    ProgramFamily.GOAL_PLAN -> SportIcons.Goals
                                    ProgramFamily.FREE_SESSION -> SportIcons.Edit
                                }, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(entry.title, style = MaterialTheme.typography.titleLarge)
                                    if (entry.subtitle.isNotBlank()) Text(entry.subtitle, style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("→", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}
