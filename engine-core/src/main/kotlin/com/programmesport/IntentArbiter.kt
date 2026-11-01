package com.programmesport

import kotlinx.serialization.json.*

/**
 * D-25 (lot IA-3) — en ligne, un modèle rapide lit la phrase AVANT que l'aiguillage par mots-clés ne décide.
 *
 * Défaut visé (retour des bêtas, R3) : « comment améliorer ma foulée ? » devenait le plan de l'objectif 10 km ;
 * une question de fond se transformait en programme. L'arbitre ne fait qu'une chose : dire si la personne
 * demande une ACTION à l'application, pose une QUESTION, ou bavarde (CHAT), et si la réponse exige le web.
 * Il ne peut que RETIRER un aiguillage d'action devenu faux ; il n'ajoute jamais d'action, ne touche ni à
 * la santé, ni aux écritures reconnues, ni au calcul d'allure. Sans réponse (hors ligne, délai, JSON faux),
 * rien ne change.
 */
data class IntentVerdict(val kind: Kind, val needsWeb: Boolean) {
    enum class Kind { ACTION, QUESTION, CHAT }
}

object IntentArbiter {
    const val SYSTEM = "Tu classes le dernier message d'une personne qui parle à l'assistant d'une application sportive. " +
        "Réponds uniquement par un objet JSON {\"kind\":\"ACTION|QUESTION|CHAT\",\"web\":true|false}. " +
        "ACTION : elle demande à l'application de faire quelque chose pour elle maintenant (préparer, adapter ou donner une séance ou un plan, " +
        "enregistrer une activité ou une mesure, fixer, suivre ou mettre en pause un objectif, ouvrir un écran, accepter une proposition). " +
        "QUESTION : elle veut comprendre, apprendre, un conseil, une explication ou une information, même sur le sport, la technique ou la santé, " +
        "sans demander de séance ni de plan. CHAT : salutation, remerciement, bavardage. " +
        "web = true seulement si la réponse exige une information actuelle ou locale : météo, actualité, horaires, résultats récents, " +
        "état d'un lieu ou d'un sentier, prix."

    /** Le message envoyé à l'arbitre : la dernière réponse de l'assistant (pour « oui », « et alors ? ») puis la phrase. */
    fun request(text: String, previousAnswer: String?): String =
        (previousAnswer?.takeIf { it.isNotBlank() }?.let { "Réponse précédente de l'assistant : « ${it.take(400)} »\n" } ?: "") +
            "Message : « ${text.take(1500)} »"

    fun parse(raw: String): IntentVerdict? {
        val json = Regex("\\{.*\\}", RegexOption.DOT_MATCHES_ALL).find(raw)?.value ?: return null
        val o = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: return null
        val kind = when (o["kind"]?.jsonPrimitive?.contentOrNull?.uppercase()) {
            "ACTION" -> IntentVerdict.Kind.ACTION; "QUESTION" -> IntentVerdict.Kind.QUESTION; "CHAT" -> IntentVerdict.Kind.CHAT; else -> return null
        }
        return IntentVerdict(kind, o["web"]?.jsonPrimitive?.booleanOrNull == true)
    }

    /** Les aiguillages qui déclenchent une action ou ramènent un plan : seuls ceux-là peuvent être retirés. */
    private val ACTION_TOPICS = setOf(AssistantTopic.PLAN_REQUEST, AssistantTopic.TODAY_ADVICE, AssistantTopic.ADAPT_SESSION,
        AssistantTopic.RUNNING_GOAL, AssistantTopic.GOAL_FOLLOW_UP, AssistantTopic.INTEGRATE, AssistantTopic.COMEBACK)

    fun arbitrate(plan: AssistantTurnPlan, verdict: IntentVerdict?): AssistantTurnPlan {
        if (verdict == null || verdict.kind == IntentVerdict.Kind.ACTION) return plan
        if (plan.topic !in ACTION_TOPICS || plan.proposal.intents.isNotEmpty() || plan.recalibration != null) return plan
        val topic = if (verdict.kind == IntentVerdict.Kind.CHAT) AssistantTopic.OTHER else AssistantTopic.KNOWLEDGE
        return AssistantTurnPlan(topic, plan.proposal,
            listOf("Pertinence — la personne pose une question, elle ne demande ni séance ni plan : réponds à sa question, " +
                "sans proposer de programme ni ramener son objectif, sauf si elle le relie elle-même."),
            emptyList(),
            "Le modèle d'IA est indisponible pour l'instant : je ne peux pas répondre à cette question sans lui.")
    }
}
