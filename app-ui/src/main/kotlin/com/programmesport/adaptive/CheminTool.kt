package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.CheminVoice
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c7.PathRevisionEngine
import com.programmesport.chemin.c7.PathRevisionKind
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** D43/D28: the only repository reads here are the canonical authorized projections. */
internal class CheminTool(
    private val repo: Repository,
    private val pack: Pack,
    private val label: (String) -> String,
    private val healthAllowed: () -> Boolean,
    private val publicationAllowed: suspend () -> Boolean = { healthAllowed() },
) : ExternalTool {
    override val spec = ToolSpec("composer_chemin",
        "Compose le chemin commun des ambitions adoptées. Lecture seule : exigences et propositions sans horaire. " +
            "Le chemin se relit et s'adopte dans Ambitions, après validation de la personne.",
        buildJsonObject { put("type", "object"); put("properties", buildJsonObject {}) })

    override suspend fun run(arguments: JsonObject): ToolOutput { return try {
        val revision=repo.ambitionRevision()
        val authorized=healthAllowed() && publicationAllowed()
        val readAllowed={authorized && healthAllowed()}
        val facts = repo.authorizedAmbitionFacts(pack, readAllowed)
        check(facts.assistantHealthAuthorized != null)
        if(facts.assistantHealthAuthorized!=true && facts.journal.input.pain.any {it.status!="resolved" && (it.until==null || it.until!!>facts.at)})
            return ToolOutput(CheminToolContract.UNAVAILABLE + "\n" + CheminToolContract.HEALTH_UNKNOWN)
        val all = facts.journal.input.goals.filter { AmbitionAdoption.isAmbition(it) && it.status == GoalStatus.ACTIVE }
            .sortedBy { it.id }
        val result=if (all.isEmpty()) ToolOutput(CheminVoice.NO_AMBITION)
        else if (!facts.understandingConfirmed) ToolOutput(CheminVoice.NOT_CONFIRMED)
        else {
            val goals = all.take(16)
            val selections = try {
                goals.flatMapIndexed { index, goal -> AmbitionProtocols.selections(goal, facts)
                    .map { (key, value) -> key.replaceFirst(Regex("^a0/"), "a$index/") to value } }.toMap()
            } catch (_: IllegalArgumentException) { return ToolOutput(CheminToolContract.STALE_CONFIGURATION) }
            val project = CheminProjector.project(goals.map { AmbitionUnderstanding.understand(it.name) }, facts, selections)
            check(!project.writes)
            val summary = CheminVoice.summary(project, label) { id -> pack.tests.singleOrNull { it.id == id }?.name }
            ToolOutput((if (all.size > 16) CheminToolContract.AMBITION_LIMIT + "\n" else "") + summary +
                (if (facts.assistantHealthAuthorized == false) "\n" + CheminToolContract.HEALTH_UNKNOWN else ""))
        }
        publishCheminRead(repo,revision,authorized,healthAllowed,publicationAllowed,result)
    } catch (cancelled: CancellationException) { throw cancelled }
      catch (_: Exception) { ToolOutput(CheminToolContract.UNAVAILABLE +
          if (healthAllowed()) "" else "\n" + CheminToolContract.HEALTH_UNKNOWN) }
    }
}

/** C7 is recomputed from authorized current and baseline facts; no held-path prose goes to a model. */
internal class PourquoiCheminTool(
    private val repo: Repository,
    private val pack: Pack,
    private val label: (String) -> String,
    private val healthAllowed: () -> Boolean,
    private val publicationAllowed: suspend () -> Boolean = { healthAllowed() },
) : ExternalTool {
    override val spec = ToolSpec("pourquoi_chemin_change",
        "Explique si un chemin adopté doit être relu, depuis les causes typées du moteur. Lecture seule, aucune adoption.",
        buildJsonObject { put("type", "object"); put("properties", buildJsonObject {}) })

    override suspend fun run(arguments: JsonObject): ToolOutput { return try {
        val revision=repo.ambitionRevision()
        val authorized=healthAllowed() && publicationAllowed()
        val readAllowed={authorized && healthAllowed()}
        val facts = repo.authorizedAmbitionFacts(pack, readAllowed)
        if(facts.assistantHealthAuthorized!=true && facts.journal.input.pain.any {it.status!="resolved" && (it.until==null || it.until!!>facts.at)})
            return ToolOutput(CheminToolContract.UNAVAILABLE + "\n" + CheminToolContract.HEALTH_UNKNOWN)
        val all = facts.journal.input.goals.filter { AmbitionAdoption.isAmbition(it) && it.status == GoalStatus.ACTIVE }
            .sortedBy { it.id }
        val result=if (all.isEmpty()) ToolOutput(CheminVoice.NO_AMBITION)
        else {
            val lines = all.take(16).map { goal ->
                val read = repo.readAuthorizedAmbitionPath(goal.id, pack, readAllowed)
                if(read.facts.assistantHealthAuthorized!=true && read.before?.input?.pain.orEmpty().any {it.status!="resolved"})
                    return ToolOutput(CheminToolContract.UNAVAILABLE + "\n" + CheminToolContract.HEALTH_UNKNOWN)
                val held = read.current
                val before = read.before
                when {
                    read.staleConfiguration -> CheminToolContract.STALE_CONFIGURATION
                    !read.hasAdoptedPath -> "Pas encore de chemin adopté, donc rien à réviser."
                    read.healthSourcesWithheld -> CheminVoice.revisionFrame(PathRevisionKind.UNAVAILABLE)
                    held == null || before == null -> CheminVoice.revisionFrame(PathRevisionKind.UNAVAILABLE)
                    else -> {
                        val assessment = PathRevisionEngine.assess(held, before, read.facts,
                            AmbitionProtocols.selections(read.goal, read.facts), read.refusedProposalIds,
                            afterAmbitions = listOf(AmbitionUnderstanding.understand(read.goal.name)))
                        val labels = held.requirements.map { label(it.selection.capacityId) }.distinct()
                        CheminVoice.revisionLine(assessment.kind, assessment.causeKinds, labels)
                    }
                }
            }
            ToolOutput((if (all.size > 16) CheminToolContract.AMBITION_LIMIT + "\n" else "") +
                lines.joinToString("\n") + "\nRègles : aucune cause ni chiffre ajouté ; la révision se relit et s'adopte dans Ambitions ; tu n'écris rien." +
                (if (facts.assistantHealthAuthorized == false) "\n" + CheminToolContract.HEALTH_UNKNOWN else ""))
        }
        publishCheminRead(repo,revision,authorized,healthAllowed,publicationAllowed,result)
    } catch (cancelled: CancellationException) { throw cancelled }
      catch (_: Exception) { ToolOutput(CheminToolContract.UNAVAILABLE +
          if (healthAllowed()) "" else "\n" + CheminToolContract.HEALTH_UNKNOWN) }
    }
}

private suspend fun publishCheminRead(repo:Repository,revision:String,authorized:Boolean,
    healthAllowed:()->Boolean,publicationAllowed:suspend ()->Boolean,result:ToolOutput):ToolOutput {
    if(authorized && (!publicationAllowed() || !healthAllowed()) || repo.ambitionRevision()!=revision || authorized && !healthAllowed())
        return ToolOutput(CheminToolContract.UNAVAILABLE + "\n" + CheminToolContract.HEALTH_UNKNOWN)
    return result
}

internal object CheminToolContract {
    const val AMBITION_LIMIT = "Je compose tes 16 premières ambitions actives."
    const val STALE_CONFIGURATION = "Ton chemin adopté doit être relu : ses conditions ont changé."
    const val HEALTH_UNAVAILABLE = "Ton chemin utilise des données Santé que tu n'as pas autorisées pour l'Assistant. Ouvre-le dans Ambitions."
    const val HEALTH_UNKNOWN = "Je n'utilise pas tes données Santé (non autorisées pour l'Assistant) : ce qui en dépend reste inconnu."
    const val UNAVAILABLE = "Je ne peux pas relire ton chemin pour l'instant. Ouvre-le dans Ambitions."
}
