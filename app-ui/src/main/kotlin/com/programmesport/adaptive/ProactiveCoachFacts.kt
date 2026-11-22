package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant

/** One source-based next gesture. Health observations never become a readiness score. */
internal data class ProactiveCoachProposal(
    val id: String, val title: String, val explanation: String, val evidence: List<String>,
    val prompt: String, val context: AssistantContextSelection?, val resolution: AssistantIntentResolution,
    val heads: Set<String>, val day: String, val zone: String,
) {
    override fun toString() = "ProactiveCoachProposal(REDACTED)"
}

internal object ProactiveCoachFacts {
    fun of(world: AssistantWorld, sourceSessionId: String? = null): ProactiveCoachProposal? {
        val permitted = AssistantModelPrivacy.world(world)
        val today = Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate()
        fun day(at: Long) = Instant.ofEpochMilli(at).atZone(world.zone).toLocalDate()
        fun proposal(id: String, title: String, explanation: String, facts: List<String>,
            prompt: String, context: AssistantContextSelection? = null): ProactiveCoachProposal? {
            val resolution = AssistantIntentOrchestrator.resolve(prompt, permitted, context) ?: return null
            if (resolution.intent == null) return null
            return ProactiveCoachProposal(id, title, explanation, facts, prompt, context, resolution,
                world.journalRevisions.toSet(), today.toString(), world.zone.id)
        }
        fun next(session: Session): ProactiveCoachProposal? {
            if (session.finished == null || session.finished!! > world.now) return null
            val performed = SessionReducer.activity(session, world.zone.id)
            return proposal("after:${session.id}", "Préparer ta prochaine séance",
                "Partons de ce que tu as réellement effectué. Choisis ton temps disponible, puis vérifie la proposition avant de commencer.",
                listOf("${session.plan.name} : ${ActivityFacts.sentenceFr(performed.state)}.",
                    "${session.actual.size} séries validées ; ${session.corrections.size} corrections conservées.",
                    "Aucune hausse de charge ni séance de rattrapage n’est ajoutée automatiquement."),
                "À partir de cette séance, prépare une prochaine séance compatible avec ce que j’ai réellement effectué. Demande ce qui manque avant de préparer une proposition à vérifier.",
                AssistantContextSelection("session", session.id))
        }
        if (sourceSessionId != null) return world.input.sessions.singleOrNull { it.id == sourceSessionId }?.let(::next)
        val opened = world.input.sessions.filter { it.finished == null }
        if (opened.size > 1) return null
        opened.singleOrNull()?.let { live ->
            return proposal("live:${live.id}", "Retrouver ta séance en cours",
                "Ta séance est encore ouverte. Reprends son état actuel avant de préparer une autre séance.",
                listOf("${live.plan.name} : séance commencée, encore ouverte.", "Les étapes à venir ne sont pas du réalisé."),
                "Ouvre cette séance", AssistantContextSelection("session", live.id))
        }
        world.input.sessions.filter { it.finished != null && it.finished!! <= world.now && day(it.finished!!) == today }
            .maxByOrNull { it.finished!! }?.let { return next(it) }
        val planned = world.activities.filter { it.state == ActivityState.PLANNED }
        planned.filter { day(it.at) == today }.minByOrNull { it.at }?.let { activity ->
            return proposal("today:${activity.id}", "Vérifier ta séance du jour",
                "Cette séance figure dans ton programme aujourd’hui. Vérifie son contenu avant de la commencer.",
                listOf("Activité prévue le $today dans le fuseau ${world.zone.id}.",
                    "Une séance prévue ne compte pas comme une séance réalisée."),
                "Ouvre cette activité", AssistantContextSelection("activity", activity.id))
        }
        // An old planned record is an unresolved intention, never proof that someone missed it.
        val unresolved = planned.filter { day(it.at) < today && day(it.at) >= today.minusDays(7) }
            .maxByOrNull { it.at }
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        if (unresolved != null && day(unresolved.at) < monday)
            return proposal("unresolved:${unresolved.id}", "Vérifier la séance restée prévue",
                "Cette séance d’une semaine passée reste prévue. Ouvre sa fiche exacte pour vérifier ce qui s’est passé avant de modifier la suite.",
                listOf("Séance du ${day(unresolved.at)} toujours marquée prévue.",
                    "Aucun résultat n’est déduit de ce statut ; aucun rattrapage n’est créé."),
                "Ouvre cette activité", AssistantContextSelection("activity", unresolved.id))
        if (unresolved != null && world.goals.any { it.status == GoalStatus.ACTIVE })
            return proposal("unresolved:${unresolved.id}", "Revoir la suite de ta semaine",
                "Une séance antérieure reste prévue dans le journal. Vérifie la suite selon tes disponibilités actuelles ; aucun rattrapage n’est imposé.",
                listOf("Séance du ${day(unresolved.at)} toujours marquée prévue.",
                    "Ce statut ne prouve pas qu’elle a été manquée ; un résultat peut manquer dans le journal."),
                "Fais le bilan de ma semaine")
        if (world.goals.any { it.status == GoalStatus.ACTIVE })
            return proposal("week:$today", "Préparer la suite de ton programme",
                "Aucune séance adoptée n’est prévue aujourd’hui dans le journal. Le moteur peut proposer une semaine compatible à vérifier.",
                listOf("Au moins une ambition active est suivie.", "La proposition ne devient ton programme qu’après confirmation."),
                "Prépare ma semaine")
        return null
    }
}
