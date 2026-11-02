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
            .sortedBy { it.id }.take(16)
        if (goals.isEmpty()) return ToolOutput(CheminVoice.NO_AMBITION)
        if (!f.understandingConfirmed) return ToolOutput(CheminVoice.NOT_CONFIRMED)
        val specs = goals.map { AmbitionUnderstanding.understand(it.name) }
        // Les précisions confirmées de chaque ambition sont rattachées à son index dans le projet commun.
        val selections = goals.flatMapIndexed { i, g ->
            runCatching { AmbitionProtocols.selections(g, pack) }.getOrDefault(emptyMap())
                .map { (k, v) -> k.replaceFirst(Regex("^a0/"), "a$i/") to v }
        }.toMap()
        val project = CheminProjector.project(specs, f, selections)
        check(!project.writes)
        return ToolOutput(CheminVoice.summary(project, label))
    }
}
