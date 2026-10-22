@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.rotate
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
    batteries: @Composable () -> Unit = {},
) {
    var showResting by rememberSaveable { mutableStateOf(false) }
    // P1-5 : une ligne par test ; une seule fiche ouverte à la fois, gardée au retour d'un protocole.
    var openTest by rememberSaveable { mutableStateOf<String?>(null) }
    Page("Programmes", "Ce que vous suivez, ce que vous pouvez commencer.") {
        TextButton(back, Modifier.testTag("programs-back")) { Text("Retour") }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("En cours", trailing = { TextButton(createGoal, Modifier.testTag("programs-new-goal")) { Text("Nouvel objectif") } })
            scene.active.forEach { PlanCardView(it, open) }
        }
        batteries()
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
                group.items.forEach { item ->
                    CatalogRow(item, openTest == item.protocolId, { openTest = if (openTest == item.protocolId) null else item.protocolId }, aim, test)
                }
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

/**
 * Un test du catalogue (P1-5, bêta 0.46) : une ligne compacte — nom, dernier résultat et sa date, ou « Pas encore de
 * résultat » — qui ouvre sa fiche ; la fiche dit ce que le test mesure et propose les deux choix volontaires, viser un
 * objectif (si aucun objectif ne le suit déjà) ou passer le test. Mêmes rappels qu'avant : `aim`, `test`.
 */
@Composable
private fun CatalogRow(item: CatalogItem, open: Boolean, onToggle: () -> Unit, aim: (String) -> Unit, test: (String) -> Unit) {
    val result = item.lastFr?.let { "Dernier résultat : $it" + (item.lastWhenFr?.let { w -> " · $w" } ?: "") } ?: "Pas encore de résultat"
    Surface(shape = RoundedCornerShape(20.dp), color = if (open) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("program-catalog-${item.protocolId}")) {
        Column {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClickLabel = if (open) "Fermer la fiche" else "Ouvrir la fiche", onClick = onToggle)
                .semantics { stateDescription = if (open) "fiche ouverte" else "fiche fermée" }
                .testTag("program-catalog-open-${item.protocolId}").padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.nameFr, style = MaterialTheme.typography.titleMedium)
                    Text(result, style = MaterialTheme.typography.bodySmall,
                        color = if (item.lastFr == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                }
                if (item.followed) Text("Suivi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Icon(SportIcons.ChevronDown, null, Modifier.size(20.dp).rotate(if (open) 180f else 0f), MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (open) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.measuresFr, style = MaterialTheme.typography.bodyMedium)
                if (item.followed) Text("Un objectif actif suit déjà ce test.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ test(item.protocolId) }, Modifier.heightIn(min = 48.dp).testTag("program-test-${item.protocolId}")) { Text("Passer le test") }
                    if (!item.followed) OutlinedButton({ aim(item.protocolId) }, Modifier.heightIn(min = 48.dp).testTag("program-aim-${item.protocolId}")) { Text("Viser un objectif") }
                }
            }
        }
    }
}

/** Ce qui manque pour une prévision : une ligne, le détail sur demande (TalkBack : état déplié / replié). */
@Composable
private fun MissingDetails(id: String, missing: List<String>) {
    var open by rememberSaveable(id) { mutableStateOf(false) }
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
