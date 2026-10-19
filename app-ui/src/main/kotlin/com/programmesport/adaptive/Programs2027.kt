@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.experience.programs.*

/**
 * Programmes 2027 : ce qu'on suit (jauge départ → dernière mesure → cible, seulement avec des mesures
 * réelles), ce qu'on peut commencer (tous les programmes de référence, toujours visibles), ce qu'on a
 * mis de côté, et les séances libres. Contrat : PROGRAMS-2027.
 */
@Composable
internal fun Programs2027(
    scene: ProgramsScene,
    back: () -> Unit,
    open: (destination: String, id: String?) -> Unit,
    aim: (protocolId: String) -> Unit,
    test: (protocolId: String) -> Unit,
    createGoal: () -> Unit,
) {
    var showResting by rememberSaveable { mutableStateOf(false) }
    Page("Programmes", "Ce que vous suivez, ce que vous pouvez commencer.") {
        TextButton(back, Modifier.testTag("programs-back")) { Text("Retour") }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("En cours", trailing = { TextButton(createGoal, Modifier.testTag("programs-new-goal")) { Text("Nouvel objectif") } })
            scene.active.forEach { PlanCardView(it, open) }
        }
        if (scene.resting.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("En pause, atteints ou archivés (${scene.resting.size})", trailing = {
                TextButton({ showResting = !showResting }, Modifier.testTag("programs-resting-toggle")) { Text(if (showResting) "Masquer" else "Afficher") }
            })
            Text("Rien n'est effacé : chacun se rouvre ou reprend depuis sa page.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (showResting) scene.resting.forEach { PlanCardView(it, open) }
        }
        scene.catalog.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap), modifier = Modifier.testTag("programs-catalog-${group.titleFr.take(6)}")) {
                SectionHeader(group.titleFr)
                Text(group.introFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                group.items.forEach { CatalogRow(it, aim, test) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("Séance libre")
            scene.free.forEach { e ->
                ListRow("", e.titleFr, e.subtitleFr, Modifier.testTag("program-${e.id}"),
                    icon = if (e.destination == "assistant") SportIcons.Assistant else SportIcons.Edit) { open(e.destination, e.destinationId) }
            }
        }
    }
}

@Composable
private fun PlanCardView(card: PlanCard, open: (String, String?) -> Unit) {
    Surface(onClick = { open(card.destination, card.destinationId) }, shape = RoundedCornerShape(Spacing.panelCorner),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), modifier = Modifier.fillMaxWidth().testTag("program-${card.id}")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Overline(listOfNotNull(card.kind.labelFr, card.statusFr, card.deadlineFr).joinToString(" · "))
            Text(card.titleFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(card.objectiveFr, style = MaterialTheme.typography.bodyMedium)
            card.gauge?.let { g -> GaugeView(g) }
            card.nextMilestoneFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
            card.appreciationFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            // Bêta 0.46 : trois lignes orange « À préciser » par objectif, répétées sur chaque carte. Une ligne discrète,
            // dépliable sur place ; la couleur d'alerte reste aux vrais problèmes.
            if (card.missingFr.isNotEmpty()) MissingDetails(card.id, card.missingFr)
        }
    }
}

/** Départ → dernière mesure → cible : trois valeurs réelles, une position, aucune prévision. */
@Composable
private fun GaugeView(g: Gauge) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = g.descriptionFr }.testTag("program-gauge"),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        g.fraction?.let { f ->
            Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                drawRoundRect(track, Offset.Zero, size, CornerRadius(4f))
                drawRoundRect(primary, Offset.Zero, Size(size.width * f, size.height), CornerRadius(4f))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text("Départ ${g.startFr}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            g.targetFr?.let { Text("Cible $it", style = MaterialTheme.typography.bodySmall) }
        }
        g.latestFr?.let { Text("Dernière mesure : $it" + (g.latestWhenFr?.let { w -> " · $w" } ?: ""), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun CatalogRow(item: CatalogItem, aim: (String) -> Unit, test: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("program-catalog-${item.protocolId}"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.nameFr, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (item.followed) Text("Suivi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Text(item.measuresFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(item.lastFr?.let { "Dernier résultat : $it" + (item.lastWhenFr?.let { w -> " · $w" } ?: "") } ?: "Pas encore de résultat",
            style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!item.followed) TextButton({ aim(item.protocolId) }, Modifier.testTag("program-aim-${item.protocolId}")) { Text("Viser un objectif") }
            TextButton({ test(item.protocolId) }, Modifier.testTag("program-test-${item.protocolId}")) { Text("Passer le test") }
        }
    }
}

/** Ce qui manque pour une prévision : une ligne, le détail sur demande (TalkBack : état déplié / replié). */
@Composable
private fun MissingDetails(id: String, missing: List<String>) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(id) { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().testTag("program-missing-$id")) {
        TextButton({ open = !open }, Modifier.heightIn(min = 48.dp).semantics { stateDescription = if (open) "déplié" else "replié" }
            .testTag("program-missing-toggle-$id"), contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text(if (missing.size > 1) "${missing.size} informations à compléter" else "1 information à compléter",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(if (open) SportIcons.ChevronDown else SportIcons.ChevronForward, null, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) missing.forEach { Text("· $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
