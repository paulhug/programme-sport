package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.CheminVoice
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * D-36 : un seul outil, branché sur la façade C4 de Codex. Compose TOUTES les ambitions adoptées
 * (compréhension confirmée à l'adoption) en un seul appel. Lecture seule : PathProject.writes=false.
 */
internal class CheminTool(
    private val facts: suspend () -> PathFacts,
    private val pack: Pack,
    private val label: (String) -> String,
) : ExternalTool {
    override val spec = ToolSpec("composer_chemin",
        "Compose le chemin commun des ambitions adoptées par la personne (Le Chemin). Rend le verdict, les exigences, " +
            "les mesures à faire et les séances proposées sans horaire. N'écrit rien : le chemin s'adopte dans l'Atelier Ambitions.",
        buildJsonObject { put("type", "object"); put("properties", buildJsonObject {}) })

    override suspend fun run(arguments: JsonObject): ToolOutput {
        val f = facts()
        val goals = f.journal.entries.filter { it.kind == "goal" && !it.deleted }
            .mapNotNull { runCatching { Codec.json.decodeFromString<Goal>(it.payload) }.getOrNull() }
            .filter { AmbitionAdoption.isAmbition(it) && it.status == GoalStatus.ACTIVE }
            .sortedBy { it.id }
        if (goals.isEmpty()) return ToolOutput(CheminVoice.NO_AMBITION)
        if (goals.size > 16) return ToolOutput(CheminToolContract.AMBITION_LIMIT)
        if (!f.understandingConfirmed) return ToolOutput(CheminVoice.NOT_CONFIRMED)
        val specs = goals.map { AmbitionUnderstanding.understand(it.name) }
        // Les précisions confirmées de chaque ambition sont rattachées à son index dans le projet commun.
        val selections = try {
            goals.flatMapIndexed { i, g ->
                AmbitionProtocols.selections(g, pack)
                    .map { (k, v) -> k.replaceFirst(Regex("^a0/"), "a$i/") to v }
            }.toMap()
        } catch (_: IllegalArgumentException) {
            return ToolOutput(CheminToolContract.CONFIGURATION_UNAVAILABLE)
        }
        val project = CheminProjector.project(specs, f, selections)
        check(!project.writes)
        return ToolOutput(CheminVoice.summary(project, label))
    }
}

/**
 * D-36 / C7 : « pourquoi mon chemin a changé ». Pour chaque ambition adoptée et active, rejoue la même
 * évaluation que l'écran Révisions (PathRevisionEngine.assess) et rend sa décision en phrases cadre.
 * Lecture seule : la décision d'adopter reste dans P4.
 */
internal class PourquoiCheminTool(
    private val ambitions: suspend () -> List<Goal>,
    private val assess: suspend (Goal) -> Pair<com.programmesport.chemin.c7.PathRevisionKind, List<String>>?,
) : ExternalTool {
    constructor(repo: Repository, pack: Pack) : this(
        ambitions = {
            repo.ambitionFacts(pack).journal.entries.filter { it.kind == "goal" && !it.deleted }
                .mapNotNull { runCatching { Codec.json.decodeFromString<Goal>(it.payload) }.getOrNull() }
                .filter { AmbitionAdoption.isAmbition(it) && it.status == GoalStatus.ACTIVE }.sortedBy { it.id }
        },
        assess = { goal ->
            val read = repo.readAmbitionPath(goal.id, pack)
            val held = read.current
            val before = read.before
            if (held == null || before == null) null
            else com.programmesport.chemin.c7.PathRevisionEngine.assess(held, before, read.facts,
                AmbitionProtocols.selections(read.goal, pack), read.refusedProposalIds,
                afterAmbitions = listOf(AmbitionUnderstanding.understand(read.goal.name))).let { it.kind to it.reasonsFr }
        })

    override val spec = ToolSpec("pourquoi_chemin_change",
        "Explique si le chemin adopté de chaque ambition doit changer et pourquoi, d'après le journal (nouvelles mesures, " +
            "disponibilité, douleur). N'écrit rien : une révision s'adopte dans la page de l'ambition.",
        buildJsonObject { put("type", "object"); put("properties", buildJsonObject {}) })

    override suspend fun run(arguments: JsonObject): ToolOutput {
        val goals = ambitions()
        if (goals.isEmpty()) return ToolOutput(CheminVoice.NO_AMBITION)
        if (goals.size > 16) return ToolOutput(CheminToolContract.AMBITION_LIMIT)
        val lines = goals.map { g ->
            val r = try { assess(g) } catch (error: Exception) {
                if (error is kotlin.coroutines.cancellation.CancellationException) throw error
                return@map CheminVoice.revisionLine(g.name,
                    com.programmesport.chemin.c7.PathRevisionKind.UNAVAILABLE, emptyList())
            }
            if (r == null) "« ${g.name} » : pas encore de chemin adopté, donc rien à réviser."
            else CheminVoice.revisionLine(g.name, r.first, r.second)
        }
        return ToolOutput(lines.joinToString("\n") +
            "\nRègles : n'ajoute aucune cause ni chiffre ; une révision se relit et s'adopte dans la page de l'ambition ; tu n'écris rien.")
    }
}

/** Runtime refusals: no partial projection, inferred replacement or claim of absent adoption. */
internal object CheminToolContract {
    const val AMBITION_LIMIT = "Limite de lecture : 16 ambitions actives au maximum. Aucune composition partielle n’est présentée."
    const val CONFIGURATION_UNAVAILABLE = "Les précisions confirmées ne sont plus compatibles. Relis-les dans l’Atelier Ambitions avant de composer le chemin."
}
