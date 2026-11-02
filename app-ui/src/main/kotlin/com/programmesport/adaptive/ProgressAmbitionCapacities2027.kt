package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.experience.progress.AmbitionCapacityFacts
import com.programmesport.experience.progress.ChartPoint
import com.programmesport.experience.progress.PointKind
import com.programmesport.experience.progress.ProgressCharts
import com.programmesport.experience.progress.ProgressPeriod
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * « Mes ambitions et mes capacités » dans l'univers Progrès : pour chaque ambition détenue
 * (chemin confirmé à l'adoption), ce qui a réellement été mesuré, démontré ou demeure inconnu,
 * avec l'historique exact au même graphe-instrument que le reste de Progrès. Deux ambitions se
 * consultent sans jamais attribuer les preuves de l'une à l'autre. La vue n'écrit rien : les
 * corrections et suppressions empruntent les parcours existants.
 */
@Composable
internal fun ProgressAmbitionCapacities2027(
    goals: List<Goal>,
    tests: List<TestResult>,
    observations: List<Observation>,
    pack: Pack,
    history: () -> Unit,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val ambitions = remember(goals) { AmbitionCapacityFacts.heldAmbitions(goals) }
    var chosenGoal by rememberSaveable(goals.joinToString("|") { it.id }) { mutableStateOf(ambitions.firstOrNull()?.goalId) }
    var period by rememberSaveable { mutableStateOf(ProgressPeriod.MONTHS3) }

    Page("Mes ambitions et mes capacités", "Ce qui a été mesuré, démontré ou reste inconnu, exigence par exigence.") {
        if (ambitions.isEmpty()) {
            Text("Aucune ambition confirmée pour l'instant. Confirme une ambition depuis son espace dédié : ses capacités exigées apparaîtront ici avec leurs mesures réelles.",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("progress-ambitions-empty"))
            return@Page
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("progress-ambitions-choices")) {
            items(ambitions) { ambition ->
                FilterChip(selected = ambition.goalId == chosenGoal, onClick = { chosenGoal = ambition.goalId },
                    label = { Text(ambition.phrase) }, modifier = Modifier.testTag("progress-ambition-${ambition.goalId.take(16)}"))
            }
        }
        val goal = goals.firstOrNull { it.id == chosenGoal } ?: ambitions.first().let { a -> goals.first { g -> g.id == a.goalId } }
        val read = remember(goal, tests, observations, now / 60_000L) {
            AmbitionCapacityFacts.read(pack, goal, tests, observations, now, zone)
        }
        read?.let { ambitionRead ->
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("progress-ambitions-periods")) {
                items(listOf(ProgressPeriod.WEEKS4, ProgressPeriod.MONTHS3, ProgressPeriod.YEAR)) { p ->
                    FilterChip(selected = p == period, onClick = { period = p }, label = { Text(p.labelFr) })
                }
            }
            Text(ambitionRead.phrase, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, modifier = Modifier.testTag("progress-ambition-title").semantics { heading() })
            Text(ambitionRead.summaryFr, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("progress-ambition-summary"))
            ambitionRead.limitsFr.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            ambitionRead.requirements.forEach { requirement ->
                SectionHeader(requirement.capacityId + (requirement.facetsFr.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
                Text(requirement.descriptionFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                requirement.targetFr?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
                // Faits de la période choisie ; l'historique complet reste listé pour la comparaison.
                val fromMs = period.days?.let { now - it * 86_400_000L }
                val inPeriod = requirement.facts.filter { fromMs == null || it.at >= fromMs }
                val current = requirement.current
                if (current != null) {
                    Text("${factValue(current)} · dernier fait comparable le ${dateFr(current.at, zone)}",
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("progress-requirement-current"))
                    Text("nature : ${current.nature.name.lowercase(Locale.FRANCE)} · source : ${current.sourceFr}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(requirement.unknownFr ?: "Aucune mesure comparable.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("progress-requirement-unknown"))
                }
                requirement.adoptedStateFr?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RequirementChart(inPeriod, requirement.requirementId, zone)
                // Chaque fait reste daté et sourcé ; un point creux dit sa raison.
                inPeriod.takeLast(12).asReversed().forEach { fact ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(dateFr(fact.at, zone), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${factValue(fact)}${if (fact.comparability == AmbitionCapacityFacts.FactComparability.COMPARABLE) "" else " · hors série"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (fact.comparability == AmbitionCapacityFacts.FactComparability.COMPARABLE) FontWeight.SemiBold else FontWeight.Normal)
                        }
                        Text("source : ${fact.sourceFr}" +
                            (fact.conditionsFr?.takeIf { it.isNotBlank() }?.let { " · conditions : $it" } ?: "") +
                            (fact.reasonFr?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (inPeriod.isEmpty()) Text("Aucun fait sur cette période : rien n'est inventé pour combler.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(history, Modifier.testTag("progress-ambitions-history")) { Text("Explorer les preuves dans l'historique →") }
        }
    }
}

@Composable
private fun RequirementChart(facts: List<AmbitionCapacityFacts.CapacityFact>, requirementId: String, zone: ZoneId) {
    if (facts.isEmpty()) return
    var selected by remember(requirementId, facts.size) { mutableStateOf<String?>(null) }
    val points = facts.map { fact ->
        ChartPoint(fact.id, Instant.ofEpochMilli(fact.at), fact.value, factValue(fact),
            dateFr(fact.at, zone), fact.reasonFr,
            comparable = fact.comparability == AmbitionCapacityFacts.FactComparability.COMPARABLE,
            kind = when (fact.nature) {
                AmbitionCapacityFacts.FactNature.ESTIMATED -> PointKind.ESTIMATED
                else -> PointKind.MEASURED
            })
    }
    val unit = facts.first().unit
    val scene = remember(points) { ProgressCharts.scene(points, { "$it $unit" }, zone) } ?: return
    val currentSelected = selected ?: scene.points.lastOrNull { it.point.comparable }?.point?.id ?: scene.points.last().point.id
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ProgressChart2027(scene, currentSelected) { selected = it.point.id }
        scene.points.firstOrNull { it.point.id == currentSelected }?.let { p ->
            Text(p.point.readingFr, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("progress-requirement-readout").semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

private fun factValue(fact: AmbitionCapacityFacts.CapacityFact) =
    "${number(fact.value)} ${fact.unit}".trim()

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE)
private fun dateFr(at: Long, zone: ZoneId) = DAY.format(Instant.ofEpochMilli(at).atZone(zone))
