package com.programmesport

import java.text.Normalizer
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/** Narrow deterministic route for requested sessions; unrelated conversation stays with Gemma. */
object AssistantOnDemand {
    fun decode(target: String?): OnDemandConversationState? = target?.takeIf { it.length <= 2000 }?.let {
        runCatching { Codec.json.decodeFromString<OnDemandConversationState>(it) }.getOrNull()
    }

    /**
     * La feuille « préparer cette séance » appartient au fil qui l'a ouverte.
     * Elle reste après une recréation de l'écran. Un autre fil ne la reprend pas.
     */
    fun sheetOwnedBy(ownerConversation: String?, currentConversation: String): Boolean =
        !ownerConversation.isNullOrBlank() && ownerConversation == currentConversation

    fun plan(text: String, world: AssistantWorld, previous: List<AssistantTurn>): AssistantTurnPlan? {
        val mode=AssistantRequestModes.kind(text)
        val correction=mode==AssistantRequestModes.Kind.CORRECTION && previous.lastOrNull()?.actions?.any {
            it.kind==AssistantActions.OPEN_ON_DEMAND && decode(it.target)!=null
        }==true
        if (mode != AssistantRequestModes.Kind.INSTRUCTION && !correction) return null
        if (previous.lastOrNull()?.recalibration?.done == false || AssistantHealthRequests.safetyQuestion(text)) return null
        val flat = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        if (Regex("\\b(comprendre|explique|expliquer|pourquoi|comment)\\b").containsMatchIn(flat)) return null
        // A negated request is not an instruction to open a session preview.
        val requests = Regex("\\b(veux|voudrais|prepare|preparer|propose|proposer|faire|fais|svp|plait)\\b").findAll(flat).toList()
        fun negatedRequest(m: MatchResult): Boolean =
            Regex("\\b(?:ne|n['’])\\s*$").containsMatchIn(flat.substring(0, m.range.first)) &&
                Regex("^\\s+(?:pas|plus|jamais)\\b").containsMatchIn(flat.substring(m.range.last + 1))
        val positiveRequest = requests.any { !negatedRequest(it) }
        if (requests.any(::negatedRequest) && !positiveRequest) return null
        val explicit = Regex("\\b(seance|marche|randonnee|velo|natation|nager|hyrox|ruck|escalade|full body|footing|haut du corps|bas du corps|poussee|tirage|renforcement general|musculation|muscu|entrainement|fractionne|tempo|seuil|sortie longue|vma)\\b").containsMatchIn(flat) &&
            positiveRequest &&
            // V1.1 : « un programme de musculation » est un programme à préparer, pas une séance isolée.
            !Regex("\\b(programme|plan)\\b").containsMatchIn(flat)
        // D-24 : « un programme de 90 min », « une séance d'1h30 ce soir », « programme de 90min de renfo » :
        // une durée de séance avec un mot d'entraînement est une demande de séance, pas le plan d'un objectif.
        val sessionMinutes = DurationWords.minutes(flat.replace('’', '\''))
        val sessionByDuration = sessionMinutes != null && sessionMinutes in 10..300 &&
            Regex("\\b(programme|seance|entrainement|renfo|renforcement|muscu|musculation|course|footing|running|velo|natation|circuit|cardio)\\b").containsMatchIn(flat) &&
            // « 23 km en 1 h 45 » : une distance avec une durée est un objectif de course, pas une séance de 1 h 45.
            !Regex("\\b(semaines?|mois|objectif|marathon|semi|chrono|competition)\\b|\\b\\d+(?:[.,]\\d+)?\\s*(?:km|kilometres?|bornes)\\b").containsMatchIn(flat) &&
            // « Adapte ma séance, j'ai 30 minutes » : la séance du jour à adapter, pas une séance neuve.
            !Regex("\\b(adapte|adapter|modifie|modifier|raccourcis|raccourcir|allege|alleger|ma seance|la seance du jour)\\b").containsMatchIn(flat) &&
            !(requests.any(::negatedRequest) && !positiveRequest)
        val last = previous.lastOrNull()?.actions?.firstOrNull { it.kind == AssistantActions.OPEN_ON_DEMAND }
            ?.let { decode(it.target) }
        val followUp = last != null && Regex("\\b(min|minutes?|heure|heures|marche|randonnee|velo|natation|hyrox|ruck|escalade|fractionne|vallonnee|musculation|muscu|course|mobilite|calisthenics|materiel|machines|halteres|corps|salle|oui|finalement|plutot)\\b")
            .containsMatchIn(flat)
        if (!explicit && !followUp && !sessionByDuration) return null
        val initial = last ?: OnDemandConversationState(startedAt = world.now)
        val (state, turn) = SessionOnDemandConversation.turn(world.pack, world.input, world.now, initial, text, tests = world.tests)
        val carried = state.copy(minutes = state.minutes ?: world.input.settings.coachMaxMinutes)
        val action = AssistantAction(AssistantActions.OPEN_ON_DEMAND, "Voir et préparer cette séance", Codec.json.encodeToString(carried))
        val facts: List<String>
        val answer: String
        when (turn) {
            is OnDemandConversationTurn.Ask -> { facts = listOf(turn.reason); answer = turn.question.label }
            is OnDemandConversationTurn.Refused -> { facts = turn.blockers; answer = turn.summary }
            is OnDemandConversationTurn.Offered -> {
                facts = turn.facts
                answer = turn.summary + "\n\n" + turn.facts.joinToString("\n") +
                    "\n\nLa proposition n'enregistre aucun entraînement. Vérifie le matériel puis choisis Commencer."
            }
        }
        return AssistantTurnPlan(AssistantTopic.ADAPT_SESSION, AssistantProposal(text, emptyList(), emptyList()),
            facts + listOfNotNull(AssistantCalculationPrivacy.fact(world)), listOf(action), answer)
    }
}
