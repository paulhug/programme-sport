@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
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
import androidx.compose.ui.graphics.Color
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
 *
 * Programmes est un SOUS-ONGLET de l'espace Entraîner (Séances · Programmes · Exercices) : ce n'est
 * pas une page de premier niveau, donc aucun bouton « Retour » n'est rendu ici. La navigation est
 * déjà portée par la barre d'onglets de l'espace et par le retour système, qui ferment le hub
 * exactement comme le faisait l'ancien bouton. Un « Retour » supplémentaire serait un second
 * chemin artificiel vers la même sortie.
 */
@Composable
internal fun Programs2027(
    scene: ProgramsScene,
    open: (destination: String, id: String?) -> Unit,
    aim: (protocolId: String) -> Unit,
    test: (protocolId: String) -> Unit,
    createGoal: () -> Unit,
    batteries: @Composable () -> Unit = {},
) {
    var showResting by rememberSaveable { mutableStateOf(false) }
    // P1-5 : une ligne par test ; une seule fiche ouverte à la fois, gardée au retour d'un protocole.
    var openTest by rememberSaveable { mutableStateOf<String?>(null) }
    Page("Programmes", "Ce que tu suis, ce que tu peux commencer.") {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("En cours", trailing = { TextButton(createGoal, Modifier.testTag("programs-new-goal")) { Text("Créer") } })
            scene.active.forEachIndexed { i, card -> PlanCardView(card, open, featured = i == 0) }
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
private fun PlanCardView(card: PlanCard, open: (String, String?) -> Unit, featured: Boolean = false) {
    // Le programme suivi en premier est un objet braise (refonte 26/10) ; les suivants restent sur une teinte calme.
    val u = universe(Universe.TRAINING)
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (featured) 30.dp else Spacing.panelCorner)
    Surface(onClick = { open(card.destination, card.destinationId) }, shape = shape,
        color = if (featured) Color.Transparent else u.tint, contentColor = if (featured) u.onHero else u.onTint,
        modifier = Modifier.fillMaxWidth().testTag("program-${card.id}")) {
        val body: @Composable () -> Unit = {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(listOfNotNull(card.kind.labelFr, card.statusFr, card.deadlineFr).joinToString(" · ").replaceFirstChar { it.titlecase(java.util.Locale.FRENCH) }, style = SportType.overline,
                    color = LocalContentColor.current.copy(alpha = .8f))
                Text(card.titleFr, style = if (featured) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(card.objectiveFr, style = MaterialTheme.typography.bodyMedium)
                card.gauge?.let { g -> GaugeView(g, onHero = featured) }
                card.nextMilestoneFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
                card.appreciationFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = .8f)) }
                if (card.missingFr.isNotEmpty()) MissingDetails(card.id, card.missingFr)
            }
        }
        if (featured) HeroBackground(u) {
            MaterialTheme(colorScheme = colors.copy(onSurface = u.onHero, onSurfaceVariant = u.onHeroMuted, primary = u.onHero,
                outlineVariant = u.onHero.copy(alpha = .3f))) { body() }
        } else MaterialTheme(colorScheme = colors.copy(onSurface = u.onTint, onSurfaceVariant = u.onTint.copy(alpha = .75f), primary = u.accent)) { body() }
    }
}

/** Départ → dernière mesure → cible : trois valeurs réelles, une position, aucune prévision. */
@Composable
private fun GaugeView(g: Gauge, onHero: Boolean = false) {
    // La jauge porte la braise ; sur le héros elle est blanche.
    val hero = if (onHero) listOf(Color.White, Color.White) else universe(Universe.TRAINING).hero
    val track = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = g.descriptionFr }.testTag("program-gauge"),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        g.fraction?.let { f ->
            // Le chemin parcouru se lit d'abord en chiffre (tableau de bord), puis sur la jauge, qui se remplit à l'ouverture.
            val motion = rememberSportMotion()
            val fill = remember(f) { androidx.compose.animation.core.Animatable(if (motion) 0f else f) }
            LaunchedEffect(f, motion) { if (motion) fill.animateTo(f, androidx.compose.animation.core.tween(900, 120, androidx.compose.animation.core.FastOutSlowInEasing)) }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${(fill.value * 100).roundToInt()} %", style = SportType.metric.copy(fontSize = 34.sp, lineHeight = 34.sp),
                    color = if (onHero) Color.White else MaterialTheme.colorScheme.onSurface)
                Text("du chemin", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp),
                    color = if (onHero) Color.White.copy(alpha = .75f) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(if (onHero) Color.White.copy(alpha = .25f) else track, Offset.Zero, size, r)
                drawRoundRect(androidx.compose.ui.graphics.Brush.horizontalGradient(hero), Offset.Zero, Size(size.width * fill.value, size.height), r)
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
                    Button({ test(item.protocolId) }, Modifier.heightIn(min = 48.dp).testTag("program-test-${item.protocolId}"),
                        colors = ButtonDefaults.buttonColors(containerColor = universe(Universe.TRAINING).accent, contentColor = universe(Universe.TRAINING).onAccent)) { Text("Passer le test") }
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
