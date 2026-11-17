@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.StructureId
import com.programmesport.experience.body.*
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun BodyAmbition2027(state: BodyAmbitionState, navigation: BodyAmbitionNavigation,
    taxonomy: AnatomyTaxonomy, openRegion: (String?) -> Unit, openGoal: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("body-ambitions"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Exigences de tes ambitions · ce n'est pas une mesure de ton corps",
            style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        when (state) {
            BodyAmbitionState.Reading -> Text("Lecture des exigences…", Modifier.testTag("body-ambitions-reading"))
            BodyAmbitionState.Unavailable -> Text("Les exigences ne peuvent pas être relues pour le moment. Reviens dans cette vue pour réessayer.",
                Modifier.testTag("body-ambitions-unavailable"))
            is BodyAmbitionState.Read -> {
                val scene = state.scene
                // Deleted/inactive selection stays visible as unavailable, never silently switches to All.
                val selected = navigation.goalId
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected == null, { navigation.goalId = null }, { Text("Toutes") }, Modifier.heightIn(min = 48.dp).testTag("body-ambition-all"))
                    scene.goals.forEach { goal ->
                        FilterChip(selected == goal.id, { navigation.goalId = goal.id }, { Text(goal.nameFr) },
                            Modifier.heightIn(min = 48.dp).testTag("body-ambition-filter-${goal.id}"),
                            colors = FilterChipDefaults.filterChipColors(labelColor = ambitionTint(goal.tintOrdinal),
                                selectedLabelColor = ambitionTint(goal.tintOrdinal),
                                selectedContainerColor = ambitionTint(goal.tintOrdinal).copy(alpha = .18f)))
                    }
                }
                if (scene.goals.isEmpty()) Text("Aucune ambition active enregistrée. Les exigences apparaîtront après confirmation d'une ambition dans l'Atelier.")
                else if (selected != null && scene.goals.none { it.id == selected }) Text("Cette ambition n'est plus active. Choisis une autre ambition ou Toutes.")
                val marks = remember(scene, selected) { scene.regionMarks(selected) }
                var figure by remember(scene, selected) { mutableStateOf<BodyAmbitionFigure?>(null) }
                var figureReading by remember(scene, selected) { mutableStateOf(true) }
                LaunchedEffect(scene, selected) {
                    try {
                        figure = withContext(Dispatchers.Default) {
                            try { BodyAmbitionFigure.compile(marks) }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { null }
                        }
                    } finally { figureReading = false }
                }
                // The old figure is never shown under another ambition's name.
                key(scene, selected) {
                    val currentFigure = figure
                    if (currentFigure != null && marks.isNotEmpty()) Canvas(Modifier.fillMaxWidth().height(290.dp)
                        .semantics { contentDescription = "Régions demandées par les ambitions sélectionnées. Détails accessibles dans la liste des régions." }
                        .testTag("body-ambition-figure")) {
                        drawIntoCanvas { currentFigure.draw(it.nativeCanvas, size.width, size.height) }
                    }
                }
                if (marks.isNotEmpty() && figure == null) Text(if (figureReading) "Figure en cours de chargement. Les exigences sont en dessous." else "Figure indisponible. Les exigences sont en dessous.")
                Text("Or plein : mesuré. Hachures : estimé. Pointillés : pas encore mesuré, mesure trop ancienne, ou comparaison / validité non établie.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("body-ambition-legend"))
                Text("La carte situe des grandes régions. Elle ne mesure pas tes muscles.",
                    style = MaterialTheme.typography.bodySmall)
                marks.keys.forEach { region ->
                    OutlinedButton({ openRegion(region) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("body-ambition-region-$region")) {
                        Text(taxonomy[StructureId(region)].let { it.commonFr ?: it.labelFr })
                    }
                }
                if (figure?.missingRegions?.isNotEmpty() == true) Text("Certaines régions n'ont pas de contour disponible. Leurs exigences restent dans la liste.")
                scene.filtered(selected).forEach { goal ->
                    Text(goal.nameFr, style = MaterialTheme.typography.titleMedium)
                    goal.unavailableFr?.let { Text(it) }
                    goal.demands.forEach { demand ->
                        BodyAmbitionProof(goal, demand, scene.zoneId, if (demand.regions.isEmpty()) "Pas de région précise sur le corps." else null)
                    }
                    TextButton({ openGoal(goal.id) }, Modifier.heightIn(min = 48.dp).testTag("body-ambition-open-${goal.id}")) { Text("Voir cette ambition") }
                }
            }
        }
    }
}

@Composable
internal fun BodyAmbitionRegion(state: BodyAmbitionState, region: String, goalId: String?, openGoal: (String) -> Unit) {
    // Rien à dire pour cette région : la section disparaît au lieu d'expliquer pourquoi elle est vide.
    if (state is BodyAmbitionState.Read && state.scene.inRegion(region, goalId).isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("body-region-ambitions")) {
        Text("Pour tes objectifs", style = MaterialTheme.typography.titleMedium)
        when (state) {
            BodyAmbitionState.Reading -> Text("Lecture des exigences…")
            BodyAmbitionState.Unavailable -> Text("Exigences indisponibles pour le moment.")
            is BodyAmbitionState.Read -> {
                val rows = state.scene.inRegion(region, goalId)
                rows.forEach { (goal, demand) ->
                    BodyAmbitionProof(goal, demand, state.scene.zoneId)
                    TextButton({ openGoal(goal.id) }, Modifier.heightIn(min = 48.dp)) { Text("Voir cette ambition") }
                }
            }
        }
    }
}

@Composable
private fun BodyAmbitionProof(goal: BodyAmbitionGoal, demand: BodyAmbitionDemand, zoneId: String, locationFr: String? = null) {
    Column(Modifier.fillMaxWidth().testTag("body-ambition-proof-${goal.id}-${demand.id}"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(demand.displayLabelFr, style = MaterialTheme.typography.titleSmall)
        Text(goal.nameFr, style = MaterialTheme.typography.bodySmall)
        locationFr?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        val proof = demand.proof
        val value = proof?.value
        Text(if (value == null) "Aucune mesure comparable établie." else
            "${when (proof.nature) { CapacityNature.MEASUREMENT -> "Mesuré"; CapacityNature.ESTIMATION -> "Estimé"; CapacityNature.DECLARATION -> "Déclaré"; CapacityNature.UNKNOWN -> "Inconnu" }} : ${BigDecimal.valueOf(value.value).stripTrailingZeros().toPlainString()} ${value.unit}")
        Text(when (proof?.comparison) {
            CapacityComparison.EXACT -> "Comparable."
            CapacityComparison.DIFFERENT -> "Faite dans d'autres conditions."
            else -> "Pas sûr que ce soit comparable."
        }, style = MaterialTheme.typography.bodySmall)
        Text(when (proof?.freshness) {
            CapacityFreshness.CURRENT_BY_RULE -> if (proof.nature == CapacityNature.MEASUREMENT) "Mesure récente." else "Repère récent."
            CapacityFreshness.HISTORICAL_BY_RULE -> if (proof.nature == CapacityNature.MEASUREMENT) "Mesure ancienne, gardée en repère." else "Repère ancien, gardé en référence."
            else -> "Validité non établie."
        }, style = MaterialTheme.typography.bodySmall)
        val formatter = remember(zoneId) { DateTimeFormatter.ofPattern("d MMMM yyyy à HH:mm XXX", Locale.FRENCH).withZone(ZoneId.of(zoneId)) }
        proof?.observedAt?.let { Text("Relevé le ${formatter.format(Instant.ofEpochMilli(it))}", style = MaterialTheme.typography.bodySmall) }
        proof?.sources.orEmpty().forEach { source ->
            Text("${when (source.kind) { "test" -> "Test enregistré"; "set" -> "Série enregistrée"; "activity" -> "Activité enregistrée"; "observation" -> "Observation enregistrée"; else -> "Source enregistrée" }} · ${source.id}" +
                (source.at?.let { " · ${formatter.format(Instant.ofEpochMilli(it))}" } ?: " · date non fournie"), style = MaterialTheme.typography.bodySmall)
        }
        if (demand.selection.conditions.isNotEmpty()) Text("Conditions demandées", style = MaterialTheme.typography.labelMedium)
        demand.selection.conditions.forEach { (key, value) -> Text("${conditionName(key)} : ${conditionValue(value)}", style = MaterialTheme.typography.bodySmall) }
        proof?.evidence.orEmpty().forEach { reading ->
            val evidence = reading.evidence
            Column(Modifier.fillMaxWidth().testTag("body-ambition-evidence-${goal.id}-${demand.id}-${evidence.id}"),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Relevé conservé", style = MaterialTheme.typography.labelMedium)
                evidence.data.forEach { datum ->
                    Text("Valeur du relevé : ${BigDecimal.valueOf(datum.value).stripTrailingZeros().toPlainString()} ${datum.unit}",
                        style = MaterialTheme.typography.bodySmall)
                }
                evidence.sources.forEach { source ->
                    Text("${when (source.kind) { "test" -> "Test enregistré"; "set" -> "Série enregistrée"; "activity" -> "Activité enregistrée"; "observation" -> "Observation enregistrée"; else -> "Source enregistrée" }} · ${source.id}" +
                        (source.at?.let { " · ${formatter.format(Instant.ofEpochMilli(it))}" } ?: " · date non fournie"),
                        style = MaterialTheme.typography.bodySmall)
                }
                Text(when (reading.comparison) {
                    CapacityComparison.EXACT -> "Comparable."
                    CapacityComparison.DIFFERENT -> "Faite dans d'autres conditions."
                    CapacityComparison.UNRESOLVED -> "Pas sûr que ce soit comparable."
                }, style = MaterialTheme.typography.bodySmall)
                evidence.conditions.forEach { (key, value) ->
                    Text("${conditionName(key)} : ${conditionValue(value)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (proof?.nature == CapacityNature.DECLARATION) Text("Une déclaration ne vaut pas mesure réalisée.", style = MaterialTheme.typography.bodySmall)
    }
}

private fun conditionName(key: String): String = when (key) {
    "protocol" -> "Protocole"; "protocol_version" -> "Version du protocole"; "side" -> "Côté"; "surface" -> "Sol"
    "terrain" -> "Terrain"; "grip" -> "Prise"; "grip_category" -> "Largeur de prise"; "load" -> "Charge"
    "strict" -> "Traction stricte"; "kipping" -> "Avec élan"; "description" -> "Conditions déclarées"
    "modality" -> "Déplacement"; "segment_id" -> "Segment"; else -> "Autre condition déclarée"
}
private fun conditionValue(value: String): String = when (value) {
    "left" -> "Gauche"; "right" -> "Droit"; "road" -> "Route"; "flat" -> "Plat"; "trail" -> "Sentier"; "track" -> "Piste"
    "treadmill" -> "Tapis"; "bodyweight" -> "Poids du corps"; "true" -> "Oui"; "false" -> "Non"; "walk" -> "Marche"; "run" -> "Course"
    "narrow" -> "Serrée"; "shoulder" -> "Largeur des épaules"; "wider" -> "Plus large que les épaules"; else -> value
}
@Composable
private fun ambitionTint(index: Int?): Color {
    val dark = MaterialTheme.colorScheme.background.red < .5f
    return when (index) {
        0 -> if (dark) Color(0xFF5ED6CF) else Color(0xFF0E7C79)
        1 -> if (dark) Color(0xFF8BD47F) else Color(0xFF2E7A28)
        2 -> if (dark) Color(0xFF7FB8FF) else Color(0xFF1A6FB0)
        3 -> if (dark) Color(0xFFF29BC0) else Color(0xFFA33468)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}
