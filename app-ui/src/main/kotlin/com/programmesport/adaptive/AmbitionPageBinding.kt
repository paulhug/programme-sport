package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.ambition.*
import java.time.ZoneId

/** Reads the goal and all inputs from one canonical snapshot, never from the notes of adoption. */
internal object AmbitionPageBinding {
    suspend fun read(repo: Repository, pack: Pack, goalId: String): AmbitionPageScene {
        val facts = repo.ambitionFacts(pack)
        val row = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }
        requireNotNull(row) { "Cette ambition n'est plus présente dans le journal." }
        val goal = Codec.json.decodeFromString<Goal>(row.payload)
        require(AmbitionAdoption.isAmbition(goal)) { "Cet objectif n'est pas une ambition du Chemin." }
        val project = CheminProjector.project(AmbitionUnderstanding.understand(goal.name), facts)
        val findings = PathStructureCritic.check(project, facts)
        require(findings.isEmpty()) { "La lecture du chemin doit être actualisée avant d'afficher des séances." }
        val zone = runCatching { ZoneId.of(facts.journal.input.settings.timeZoneId ?: "UTC") }.getOrDefault(ZoneId.of("UTC"))
        return AmbitionPageScenes.read(goal, facts.canonicalRevision, facts.at, AmbitionPageProjection(goal, project), zone)
    }
}
