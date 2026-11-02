package com.programmesport.adaptive

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import com.programmesport.*
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.experience.ambition.AmbitionScenes
import com.programmesport.experience.body.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** Only navigation is saveable; never a goal phrase, measurement, source or scene. */
@Stable
internal class BodyAmbitionNavigation(layer: String, goalId: String?) {
    var layerName by mutableStateOf(layer)
    var goalId by mutableStateOf(goalId)
}

@Composable
internal fun rememberBodyAmbitionNavigation(): BodyAmbitionNavigation {
    return rememberSaveable(saver = listSaver<BodyAmbitionNavigation, String>(
        save = { listOf(it.layerName, it.goalId.orEmpty()) },
        restore = { BodyAmbitionNavigation(it[0], it[1].takeIf(String::isNotEmpty)) },
    )) { BodyAmbitionNavigation(BodyLayer.LOAD.name, null) }
}

internal sealed interface BodyAmbitionState {
    data object Reading : BodyAmbitionState
    data class Read(val scene: BodyAmbitionScene) : BodyAmbitionState
    data object Unavailable : BodyAmbitionState
}

/** Read-only canonical boundary. No P4 preview, dose, source promotion or journal write. */
internal object BodyAmbitionBinding {
    suspend fun read(repo: Repository, pack: Pack, taxonomy: AnatomyTaxonomy): BodyAmbitionScene {
        val facts = repo.ambitionFacts(pack)
        val current = facts.journal.input.goals.filter(AmbitionAdoption::isAmbition)
        // Creation order belongs to the identity, not its latest re-adoption.
        // With a truncated history, use a neutral tint instead of guessing the old slot.
        val deleted = facts.journal.entries.filter { it.kind == "goal" && it.deleted && it.entity.startsWith("ambition-") }
        val ids = (current.map { it.id } + deleted.map { it.entity }).distinct()
        val histories = if (ids.size <= 32) ids.associateWith { repo.goalHistory(it, limit = 100) } else emptyMap()
        val stableOrderKnown = ids.size <= 32 && histories.values.all { it.isNotEmpty() && it.size < 100 }
        val order = if (stableOrderKnown) histories.map { (id, rows) ->
            id to rows.minWith(compareBy<GoalRevision> { it.recorded }.thenBy { it.event }).goal.created
        }.sortedWith(compareBy<Pair<String, Long>> { it.second }.thenBy { it.first }).map { it.first } else emptyList()
        val zone = ZoneId.of(facts.journal.input.settings.timeZoneId ?: ZoneId.systemDefault().id)
        val goals = current.filter { it.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN) }.map { goal ->
            coroutineContext.ensureActive()
            val tint = if (stableOrderKnown) order.indexOfFirst { it == goal.id }.takeIf { it in 0..3 } else null
            try {
                val spec = goal.heldPath?.let { HeldPathCodec.readProject(it).ambitions.single { ambition -> ambition.phrase == goal.name } }
                    ?: AmbitionUnderstanding.understand(goal.name)
                require(spec.phrase == goal.name && spec.qualification.proceeds)
                // Resolve references against this same canonical read; stale sources never become defaults.
                val selections = AmbitionProtocols.selections(goal, facts)
                val requirements = CheminProjector.requirements(listOf(spec), pack, selections).map { requirement ->
                    if (goal.ambitionConfiguration == null) requirement.copy(selection = requirement.selection.copy(
                        scopeId = null, metric = null, conditions = emptyMap())) else requirement
                }
                val labels = AmbitionScenes.atelier(spec).demands.rows.associate { it.id to it.labelFr }
                val report = AmbitionCapacityReadBinding.read(facts,
                    requirements.map { it.selection }, CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(facts.at), zone),
                        zone, CapacityReadWindow(0, facts.at + 1), facts.canonicalRevision))
                require("RECORD_BOUND_EXCEEDED" !in report.limits)
                BodyAmbitionGoal(goal.id, goal.name, tint, requirements.map { requirement ->
                    BodyAmbitionDemand(requirement.id, labels[requirement.id] ?: "Exigence à préciser", requirement.selection,
                        BodyAmbitionLocations.regions(requirement.selection.capacityId, taxonomy),
                        report.states.singleOrNull { it.selection == requirement.selection })
                })
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: IllegalArgumentException) {
                BodyAmbitionGoal(goal.id, goal.name, tint, emptyList(),
                    "Les exigences de cette ambition ne peuvent pas être relues exactement. Ouvre l'Atelier pour vérifier sa compréhension et ses choix.")
            }
        }
        coroutineContext.ensureActive()
        require(repo.ambitionRevision() == facts.canonicalRevision) { "Canonical facts changed" }
        return BodyAmbitionScene(facts.canonicalRevision, facts.at, zone.id, goals)
    }
}

/** Changing a head immediately hides the previous scene, before asynchronous reading starts. */
@Composable
internal fun BodyAmbitionHost(repo: Repository, pack: Pack, taxonomy: AnatomyTaxonomy,
    canonicalHeads: List<Entry>, content: @Composable (BodyAmbitionState) -> Unit) {
    // Dashboard rows omit route/raw_activity and are not the C6 revision boundary.
    // Observe only opaque head IDs (including tombstones), without loading raw payloads.
    val revisions = remember(repo) {
        repo.objectSearchRevisions(Journal.kinds - setOf("assistant_turn", "conversation_meta"))
    }
    val headIds: List<String>? by revisions.collectAsState(initial = null)
    val key = remember(repo, pack, taxonomy, headIds) { Any() }
    var result by remember { mutableStateOf<Pair<Any, BodyAmbitionState>?>(null) }
    LaunchedEffect(key) {
        result = key to BodyAmbitionState.Reading
        if (headIds == null) return@LaunchedEffect
        val state = try { withContext(Dispatchers.Default) { BodyAmbitionState.Read(BodyAmbitionBinding.read(repo, pack, taxonomy)) } }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { BodyAmbitionState.Unavailable }
        result = key to state
    }
    content(result?.takeIf { it.first === key }?.second ?: BodyAmbitionState.Reading)
}
