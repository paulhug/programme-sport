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
import com.programmesport.experience.ambition.ProofSource
import com.programmesport.chemin.c4.PathFacts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.coroutines.coroutineContext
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
    pack: Pack,
    zone: ZoneId = ZoneId.systemDefault(),
    readAmbitionFacts: (suspend () -> PathFacts)? = null,
    ambitionHeadRevisions: Flow<List<String>>? = null,
    readAmbitionRevision: (suspend () -> String)? = null,
    onInspectSource: ((ProofSource) -> Unit)? = null,
) {
    val readFacts by rememberUpdatedState(readAmbitionFacts)
    val readRevision by rememberUpdatedState(readAmbitionRevision)
    val revisions = remember(ambitionHeadRevisions) { ambitionHeadRevisions ?: flowOf(emptyList<String>()) }
    val headIds: List<String>? by revisions.collectAsState(initial = null)
    val ambitions = remember(goals) { AmbitionCapacityFacts.heldAmbitions(goals) }
    var chosenGoal by rememberSaveable { mutableStateOf(ambitions.firstOrNull()?.goalId) }
    LaunchedEffect(ambitions) {
        if (ambitions.none { it.goalId == chosenGoal }) chosenGoal = ambitions.firstOrNull()?.goalId
    }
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
        // Same key-mask boundary as BodyAmbitionHost: no Dashboard payload/revision is trusted.
        val key = remember(pack, goal.id, revisions, headIds, zone, period) { Any() }
        var result by remember { mutableStateOf<Pair<Any, Computed<Pair<AmbitionCapacityFacts.AmbitionRead, Long>>>?>(null) }
        LaunchedEffect(key) {
            result = key to Computed()
            if (headIds == null) return@LaunchedEffect
            val state: Computed<Pair<AmbitionCapacityFacts.AmbitionRead, Long>> = try {
                val loaded = withContext(Dispatchers.Default) {
                    val facts = requireNotNull(readFacts) { "Canonical facts provider absent" }.invoke()
                    require(facts.pack == pack)
                    val head = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goal.id && !it.deleted }
                    val currentGoal = Codec.json.decodeFromString<Goal>(requireNotNull(head).payload)
                    val presentation = requireNotNull(AmbitionCapacityFacts.read(facts, currentGoal, facts.at, zone))
                    coroutineContext.ensureActive()
                    require(requireNotNull(readRevision).invoke() == facts.canonicalRevision) { "Canonical facts changed" }
                    presentation to facts.at
                }
                Computed(value = loaded)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { Computed(error = "Lecture indisponible") }
            result = key to state
        }
        val calculation = result?.takeIf { it.first === key }?.second ?: Computed()
        val read = calculation.value?.first
        if (calculation.error != null) Text("Cette lecture est indisponible pour le moment.")
        else if (read == null) Reading2027("Lecture des relevés…", tag = "progress-ambitions-reading")
        read?.let { ambitionRead ->
            val now = requireNotNull(calculation.value).second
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
                SectionHeader(requirement.labelFr)
                Text(requirement.descriptionFr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                requirement.targetFr?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
                // Faits de la période choisie ; l'historique complet reste listé pour la comparaison.
                val fromMs = period.days?.let { now - it * 86_400_000L }
                val inPeriod = requirement.facts.filter { fromMs == null || it.at >= fromMs }
                val current = requirement.current
                if (current != null) {
                    Text("${factValue(current)} · dernier fait comparable le ${dateFr(current.at, zone)}",
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("progress-requirement-current"))
                    Text("${natureFr(current.nature)} · source : ${current.sourceFr}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FactSources(current, zone, onInspectSource, "progress-current-source")
                } else {
                    Text(requirement.unknownFr ?: "Aucune mesure comparable.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("progress-requirement-unknown"))
                }
                requirement.adoptedStateFr?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RequirementChart(inPeriod.filter { it.nature != AmbitionCapacityFacts.FactNature.DECLARED }, ambitionRead.goalId + requirement.requirementId + requirement.selection.toString(), zone, requirement.lowerIsBetter, onInspectSource)
                // Chaque fait reste daté et sourcé ; un point creux dit sa raison.
                inPeriod.takeLast(12).asReversed().forEach { fact ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(dateFr(fact.at, zone), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${factValue(fact)} · ${natureFr(fact.nature)}${if (fact.comparability == AmbitionCapacityFacts.FactComparability.COMPARABLE) "" else " · hors série"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (fact.comparability == AmbitionCapacityFacts.FactComparability.COMPARABLE) FontWeight.SemiBold else FontWeight.Normal)
                        }
                        Text("source : ${fact.sourceFr}" +
                            (fact.conditionsFr?.takeIf { it.isNotBlank() }?.let { " · conditions : $it" } ?: "") +
                            (fact.reasonFr?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(when (fact.freshness) {
                            CapacityFreshness.CURRENT_BY_RULE -> "Mesure récente selon sa règle."
                            CapacityFreshness.HISTORICAL_BY_RULE -> "Mesure ancienne, gardée en repère."
                            CapacityFreshness.POLICY_UNDECIDED -> "Validité non établie."
                        }, style = MaterialTheme.typography.bodySmall)
                        FactSources(fact, zone, onInspectSource, "progress-fact-source")
                    }
                }
                if (inPeriod.isEmpty()) Text("Rien sur cette période.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RequirementChart(facts: List<AmbitionCapacityFacts.CapacityFact>, requirementId: String, zone: ZoneId, lowerIsBetter: Boolean?, onInspectSource: ((ProofSource) -> Unit)?) {
    if (facts.isEmpty()) return
    val direction = lowerIsBetter ?: run {
        Text("Sens de progression non établi pour cette mesure.", style = MaterialTheme.typography.bodySmall)
        return
    }
    var selected by rememberSaveable(requirementId) { mutableStateOf<String?>(null) }
    val points = facts.map { fact ->
        ChartPoint(pointId(fact), Instant.ofEpochMilli(fact.at), fact.value, factValue(fact),
            dateFr(fact.at, zone), fact.reasonFr,
            comparable = fact.comparability == AmbitionCapacityFacts.FactComparability.COMPARABLE,
            kind = when (fact.nature) {
                AmbitionCapacityFacts.FactNature.ESTIMATED -> PointKind.ESTIMATED
                else -> PointKind.MEASURED
            })
    }
    val unit = facts.first().unit
    val scene = remember(points, zone, direction) {
        ProgressCharts.scene(points, { "$it $unit" }, zone, lowerIsBetter = direction)?.let { scene ->
            // A non-comparable extreme is never announced as the best measurement.
            scene.copy(descriptionFr = "${points.size} relevés datés ; ${points.count { !it.comparable }} hors série. " +
                if (direction) "Pour ce test, une valeur plus petite est meilleure." else "Pour ce test, une valeur plus grande est meilleure.")
        }
    } ?: return
    val currentSelected = selected?.takeIf { id -> scene.points.any { it.point.id == id } } ?: scene.points.lastOrNull { it.point.comparable }?.point?.id ?: scene.points.last().point.id
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (direction) Text("Axe inversé : une valeur plus petite est meilleure pour ce test.", style = MaterialTheme.typography.bodySmall)
        ProgressChart2027(scene, currentSelected) { selected = it.point.id }
        scene.points.firstOrNull { it.point.id == currentSelected }?.let { p ->
            Text(p.point.readingFr, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("progress-requirement-readout").semantics { liveRegion = LiveRegionMode.Polite })
            facts.singleOrNull { pointId(it) == p.point.id }?.let { FactSources(it, zone, onInspectSource, "progress-chart-source") }
        }
    }
}

private fun factValue(fact: AmbitionCapacityFacts.CapacityFact) =
    "${number(fact.value)} ${fact.unit}".trim()

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE)
private fun dateFr(at: Long, zone: ZoneId) = DAY.format(Instant.ofEpochMilli(at).atZone(zone))

private fun natureFr(nature: AmbitionCapacityFacts.FactNature) = when (nature) {
    AmbitionCapacityFacts.FactNature.MEASURED -> "mesuré"
    AmbitionCapacityFacts.FactNature.ESTIMATED -> "estimé"
    AmbitionCapacityFacts.FactNature.DECLARED -> "déclaré"
}

private fun pointId(fact: AmbitionCapacityFacts.CapacityFact) =
    fact.sources.joinToString("|") { "${it.kind}:${it.id}:${it.revision}:${it.at}" }

@Composable
private fun FactSources(fact: AmbitionCapacityFacts.CapacityFact, zone: ZoneId,
    onInspectSource: ((ProofSource) -> Unit)?, prefix: String) {
    fact.sources.forEach { source ->
        if (onInspectSource != null) TextButton({ onInspectSource(ProofSource(source.kind, source.id, source.at,
            source.at?.let { dateFr(it, zone) }, source.revision)) },
            Modifier.heightIn(min = 48.dp).testTag("$prefix-${source.kind}-${source.id}")) { Text("Consulter cette source") }
        else Text("Consultation de cette source indisponible ici.", style = MaterialTheme.typography.bodySmall)
    }
}
