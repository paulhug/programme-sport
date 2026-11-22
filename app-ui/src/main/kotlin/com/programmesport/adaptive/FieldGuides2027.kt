package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.programmesport.FieldGuides

/**
 * D-30 — les fiches terrain, hors ligne : la liste (favoris d'abord), une recherche sans modèle, la fiche entière.
 * Aucun réseau, aucune IA : c'est le savoir pratique qui reste quand rien ne capte.
 */
@Composable
internal fun FieldGuides2027(favorites: Set<String>, toggleFavorite: (String) -> Unit, dismiss: () -> Unit, initial: String? = null) {
    var open by rememberSaveable { mutableStateOf(initial) }
    var query by rememberSaveable { mutableStateOf("") }
    val guide = open?.let(FieldGuides::byId)
    FormDialog(guide?.titleFr ?: "Fiches terrain", { if (guide != null) open = null else dismiss() }) {
        if (guide == null) {
            Text("Consultables sans réseau. Mets en favori celles dont tu auras besoin sur le terrain.", style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(query, { query = it.take(80) }, Modifier.fillMaxWidth().testTag("field-guides-search"),
                label = { Text("Chercher (eau, feu, orage…)") }, singleLine = true)
            val shown = if (query.isBlank()) FieldGuides.all.sortedBy { if (it.id in favorites) 0 else 1 } else FieldGuides.search(query, limit = 10)
            if (shown.isEmpty()) Text("Aucune fiche sur ce sujet.", modifier = Modifier.testTag("field-guides-empty"))
            shown.forEach { g ->
                Surface(onClick = { open = g.id }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("field-guide-${g.id}")) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(g.themeFr.replaceFirstChar { it.titlecase(java.util.Locale.FRENCH) }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(g.titleFr, style = MaterialTheme.typography.titleMedium)
                            Text(g.summaryFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (g.id in favorites) Text("★", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            val favorite = guide.id in favorites
            OutlinedButton({ toggleFavorite(guide.id) }, Modifier.heightIn(min = 48.dp).testTag("field-guide-favorite")
                .semantics { stateDescription = if (favorite) "En favori" else "Pas en favori" }) {
                Text(if (favorite) "★ Retirer des favoris" else "☆ Mettre en favori")
            }
            Text(guide.summaryFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("field-guide-summary"))
            guide.sections.forEach { s ->
                Text(s.titleFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
                s.points.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
            Text("Sources : ${guide.sourcesFr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(FieldGuides.REVIEWED_FR, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("field-guide-emergency"))
        }
    }
}
