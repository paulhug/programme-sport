@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.programmesport.adaptive

import com.programmesport.experience.training.SessionScores
import com.programmesport.experience.today.DayActions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.training.*

/** Destinations de l'univers Entraînement (mêmes clés que la navigation de l'application). */
object TrainingPlaces {
    const val GOALS = "coach"; const val PROGRAMS = "programs"; const val ROUTES = "routes"; const val EXERCISES = "exercises"
    const val BUILDER = "builder"; const val RUNNING = "running-program"; const val TESTS = "tests"; const val EQUIPMENT = "equipment"; const val BODY = "body"
}

/**
 * Accueil Entraînement 2027 : ce qui se passe, ce qui vient, ce qui a été fait, puis tout
 * l'univers (programmes, Outdoor, bibliothèque, composer, objectifs, tests, repères, matériel,
 * douleurs, activité libre, historique). Contrat : TRAINING-2027 §1.
 */
@Composable
internal fun TrainingHome2027(
    scene: TrainingHomeScene,
    resumeLive: () -> Unit,
    preview: (String) -> Unit,
    openRecap: (String) -> Unit,
    history: () -> Unit,
    navigate: (String) -> Unit,
    activity: () -> Unit,
    calibration: () -> Unit,
    retry: () -> Unit,
    chooseSession: () -> Unit = {},
    aquatic: (() -> Unit)? = null,
) {
    var why by rememberSaveable { mutableStateOf(false) }
    Page("Entraînement") {
        Text(scene.weekFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("training-home-week"))
        scene.live?.let { live ->
            Surface(shape = RoundedCornerShape(Spacing.panelCorner), color = MaterialTheme.colorScheme.primaryContainer,
                onClick = resumeLive, modifier = Modifier.fillMaxWidth().testTag("training-home-live")) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Overline("Séance en cours · ${live.momentFr}")
                    Text(live.nameFr, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Bar(live.fraction, MaterialTheme.colorScheme.primary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(live.progressFr, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Button(resumeLive, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("training-home-resume")) {
                        Text(DayActions.RESUME_FR)
                    }
                }
            }
        }
        Column(Modifier.testTag("training-next-session"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (scene.live != null) Text("La prochaine séance sera proposée après celle en cours.",
            Modifier.testTag("training-home-held"), style = MaterialTheme.typography.bodyMedium)
        else when (val hero = scene.hero) {
            is TrainingHero.Next -> Column(Modifier.testTag("training-home-next"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Overline("Prochaine séance")
                FitText(hero.nameFr, MaterialTheme.typography.headlineMedium, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold)
                Text(hero.metaFr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                hero.goalsFr?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                // La partition de la séance : son rythme prévu, parcourable ; la frise reste le repli sans rythme connu.
                val score = remember(hero.planId, hero.blocks) { SessionScores.of(hero.blocks) }
                if (score != null) SessionScore2027(score, compact = true, tag = "training-home-score") else MiniFrieze(hero.blocks)
                hero.issuesFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                WideButton(DayActions.VIEW_SESSION_FR) { preview(hero.planId) }
                if (hero.reasonsFr.isNotEmpty()) {
                    TextButton({ why = !why }, Modifier.testTag("training-why")) { Text(if (why) "Masquer les raisons" else "Pourquoi cette séance ?") }
                    if (why) hero.reasonsFr.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                }
            }
            is TrainingHero.Computing -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Overline("Prochaine séance")
                Text(hero.messageFr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            is TrainingHero.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Overline("Prochaine séance")
                Text(hero.messageFr, style = MaterialTheme.typography.bodyLarge)
                TextButton(retry) { Text("Réessayer le calcul") }
            }
            is TrainingHero.Empty -> EmptyState(SportIcons.Goals, "Pas encore de séance proposée", hero.messageFr, hero.actionFr) { navigate(TrainingPlaces.GOALS) }
        }
            DayActions.available((scene.hero as? TrainingHero.Next)?.nameFr, scene.live != null,
                scene.hero is TrainingHero.Computing)?.let { entry ->
                // Un seul geste plein par héros (« Voir la séance complète ») ; changer de séance a la même forme qu'Aujourd'hui.
                FilledTonalButton(chooseSession, Modifier.heightIn(min = 48.dp).testTag("training-home-choose-session")) {
                    Icon(SportIcons.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(entry.labelFr)
                }
            }
        }
        if (scene.live == null && scene.trajectory.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
            SectionHeader("Ensuite", trailing = { TextButton({ navigate(TrainingPlaces.GOALS) }) { Text("Trajectoire") } })
            scene.trajectoryNoteFr?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                scene.trajectory.forEach { item ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { preview(item.planId) }
                        .padding(vertical = 8.dp).testTag("training-home-trajectory-${item.rank}"),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            Text("${item.rank}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(item.nameFr, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.metaFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
        SectionHeader("Dernières séances", trailing = { TextButton(history, Modifier.testTag("training-home-history")) { Text("Historique") } })
        if (scene.recent.isEmpty()) Text("Aucune séance guidée enregistrée pour l'instant.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        scene.recent.forEach { r ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { openRecap(r.sessionId) }.padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) { }.testTag("training-home-recent-${r.sessionId}"),
                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val titleLine = with(androidx.compose.ui.platform.LocalDensity.current) { MaterialTheme.typography.titleMedium.lineHeight.toDp() }
                Box(Modifier.heightIn(min = titleLine), contentAlignment = Alignment.Center) { OutcomeDot(r.outcome) }
                Column(Modifier.weight(1f)) {
                    Text(r.nameFr, style = MaterialTheme.typography.titleMedium)
                    Text("${r.dayFr} · ${r.outcomeFr} · ${r.setsFr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.headingGap)) {
        SectionHeader("L'univers Entraînement")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2) {
            Place("Programmes", "Adaptatif, course, objectifs", SportIcons.Programs, Modifier.weight(1f).testTag("training-place-programmes")) { navigate(TrainingPlaces.PROGRAMS) }
            Place("Outdoor", "Boucle, A → B, trek", SportIcons.Routes, Modifier.weight(1f)) { navigate(TrainingPlaces.ROUTES) }
            Place("Bibliothèque d’exercices", "Technique, repères, matériel", SportIcons.Library, Modifier.weight(1f)) { navigate(TrainingPlaces.EXERCISES) }
            Place("Composer une séance", "Exercices, séries, charges, repos", SportIcons.Edit, Modifier.weight(1f)) { navigate(TrainingPlaces.BUILDER) }
        }
        // P1-3 : les quatre lieux sont des tuiles ; la liste ne répète aucune tuile et se range en trois familles.
        Overline("S’entraîner autrement", Modifier.padding(top = 8.dp).semantics { heading() })
        ListRow("", "Programme de course adaptatif", "Progression guidée, sans semaine à rattraper", icon = SportIcons.Programs) { navigate(TrainingPlaces.RUNNING) }
        ListRow("", "Tests physiques", "Course, force et qualités", icon = SportIcons.Tests) { navigate(TrainingPlaces.TESTS) }
        aquatic?.let { ListRow("", "Natation · mon parcours aquatique", "Préparer avant la piscine, faire le bilan après", icon = OutdoorIcons2027.Wave, onClick = it) }
        ListRow("", "Prendre des repères sur un exercice", "Une séance sous-maximale guidée", icon = SportIcons.Tests, onClick = calibration)
        Overline("Suivre", Modifier.padding(top = 8.dp).semantics { heading() })
        ListRow("", "Objectifs et trajectoire", "Plusieurs objectifs, une même progression", icon = SportIcons.Goals) { navigate(TrainingPlaces.GOALS) }
        ListRow("", "Historique des séances", "Bilans, corrections, séances à reprendre", icon = SportIcons.Archive, onClick = history)
        ListRow("", "Enregistrer une activité libre", "Garder aussi les séances partielles", icon = SportIcons.Today, onClick = activity)
        Overline("Matériel et corps", Modifier.padding(top = 8.dp).semantics { heading() })
        ListRow("", "Matériel et charges", "Vos équipements disponibles", icon = SportIcons.Settings) { navigate(TrainingPlaces.EQUIPMENT) }
        ListRow("", "Douleurs et restrictions", "Carte corporelle et adaptations", icon = SportIcons.Body) { navigate(TrainingPlaces.BODY) }
        }
    }
}

@Composable
private fun Bar(fraction: Float, color: androidx.compose.ui.graphics.Color) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(6.dp)) {
        drawRoundRect(track, Offset.Zero, size, CornerRadius(3f))
        if (fraction > 0f) drawRoundRect(color, Offset.Zero, Size(size.width * fraction, size.height), CornerRadius(3f))
    }
}

@Composable
private fun MiniFrieze(blocks: List<PreviewBlock>) {
    val colors = blocks.map { blockColor(it.block) }
    Canvas(Modifier.fillMaxWidth().height(10.dp).semantics { contentDescription = "Déroulé estimé : " + blocks.joinToString(", ") { "${it.blockFr} ${it.minutesFr}" } }) {
        val gap = 3.dp.toPx()
        blocks.forEachIndexed { i, b ->
            drawRoundRect(colors[i], Offset(size.width * b.start, 0f), Size((size.width * (b.end - b.start) - gap).coerceAtLeast(2f), size.height), CornerRadius(5f))
        }
    }
}

@Composable
internal fun OutcomeDot(outcome: ActivityOutcome, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Box(modifier.size(10.dp).clip(CircleShape).border(1.5.dp, if (outcome.setsAreFacts) c.primary else c.outline, CircleShape)) {
        when {
            outcome.countsAsSession -> Box(Modifier.matchParentSize().background(c.primary))
            outcome.setsAreFacts -> Box(Modifier.fillMaxHeight().fillMaxWidth(.5f).background(c.primary))
        }
    }
}

@Composable
private fun Place(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(Spacing.panelCorner),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
