package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.ambition.*
import java.time.ZoneId

/** Reads the goal, exact adopted document and current facts consistently; never interprets adoption notes. */
internal object AmbitionPageBinding {
    suspend fun read(repo: Repository, pack: Pack, goalId: String): AmbitionPageScene {
        val read = try { repo.readAmbitionPath(goalId, pack) }
        catch (e: IllegalArgumentException) {
            // A corrupt/unsupported held document never silently becomes an unconfigured legacy path.
            val facts = repo.ambitionFacts(pack)
            val row = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }
            val goal = Codec.json.decodeFromString<Goal>(requireNotNull(row) { "Cette ambition n'est plus présente dans le journal." }.payload)
            require(AmbitionAdoption.isAmbition(goal)) { "Cet objectif n'est pas une ambition du Chemin." }
            if (goal.heldPath == null) throw e
            return unavailable(goal, facts.canonicalRevision, facts.at,
                facts.journal.input.settings.timeZoneId, e.message ?: "Le document adopté ne peut pas être relu exactement.",
                pack.tests.associate { it.id to it.name })
        }
        val facts = read.facts
        val goal = read.goal
        require(AmbitionAdoption.isAmbition(goal)) { "Cet objectif n'est pas une ambition du Chemin." }
        val zone = runCatching { ZoneId.of(facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id) }.getOrDefault(ZoneId.of("UTC"))
        try { AmbitionProtocols.selections(goal, facts) }
        catch (e: IllegalArgumentException) {
            if (goal.ambitionConfiguration == null) throw e
            return unavailable(goal, facts.canonicalRevision, facts.at,
                facts.journal.input.settings.timeZoneId,
                (e.message ?: "Les choix de protocole doivent être relus.") + " Précise à nouveau les conditions de l'ambition.",
                pack.tests.associate { it.id to it.name })
        }
        val canonical = com.programmesport.programme.CanonicalProgramContext.read(goal.id, facts, zone)
        if (!canonical.view.trainingEnabled) return unavailable(goal, facts.canonicalRevision, facts.at, zone.id,
            "Ce programme ou cette ambition est en pause ; aucune nouvelle séance n’est proposée.",
            pack.tests.associate { it.id to it.name }).copy(destinationFr = canonical.view.factsFr.take(2).joinToString(" "))
        val exact = com.programmesport.programme.CanonicalProgramContext.projectExact(canonical, facts)
        val fresh = com.programmesport.programme.CanonicalProgramContext.decorate(exact, canonical.view)
        require(PathStructureCritic.check(fresh, facts).isEmpty()) {
            "La lecture du chemin doit être actualisée avant d'afficher des séances."
        }
        val page = AmbitionPageScenes.read(goal, facts.canonicalRevision, facts.at,
            AmbitionPageProjection(goal, fresh), zone, protocolNames = pack.tests.associate { it.id to it.name })
        return AmbitionRevisionBinding.page(read, fresh, page.copy(
            destinationFr = canonical.view.factsFr.take(2).joinToString(" "),
            limitsFr = (page.limitsFr + canonical.view.factsFr.drop(2)).distinct()), exact)
    }

    private fun unavailable(goal: Goal, revision: String, at: Long, zoneId: String?, reason: String,
        protocolNames: Map<String, String>): AmbitionPageScene {
        val zone = runCatching { ZoneId.of(zoneId ?: java.time.ZoneId.systemDefault().id) }.getOrDefault(ZoneId.of("UTC"))
        val page = AmbitionPageScenes.read(goal, revision, at, null, zone, protocolNames = protocolNames)
        return page.copy(limitsFr = page.limitsFr + reason,
            path = page.path.copy(waitingFr = reason, unknownsFr = page.path.unknownsFr + reason))
    }
}
