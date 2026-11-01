package com.programmesport

/**
 * DIRECTION-IA §10 — « qui répond » se décide UNE fois, au début du message, à partir de faits vérifiables.
 * Une seule fonction, sans réseau ni Android, pour qu'aucune autre couche ne rejoue sa propre décision.
 */
object AssistantRouting {
    enum class Responder { ONLINE, PHONE, ENGINE_ONLY }
    enum class Why { ONLINE_READY, OFF_SWITCH, NO_KEY, NO_NETWORK, CEILINGS_REACHED, NO_MODEL_AT_ALL }

    data class Facts(
        val onlineEnabled: Boolean,
        val mistralKey: Boolean,
        val claudeKey: Boolean,
        val network: Boolean,
        val mistralBudget: CloudRouting.Budget,
        val claudeBudget: CloudRouting.Budget,
        val phoneModelInstalled: Boolean,
    )

    /**
     * [prewarmPhone] : charger le modèle du téléphone à l'ouverture de l'Assistant. Jamais quand l'IA en ligne répond :
     * deux moteurs qui se disputent la mémoire et la batterie pour un seul message, c'est le « marcher dessus » interdit.
     */
    data class Decision(val responder: Responder, val why: Why, val prewarmPhone: Boolean, val phoneAsSafetyNet: Boolean)

    fun decide(f: Facts): Decision {
        val why = when {
            !f.onlineEnabled -> Why.OFF_SWITCH
            !f.mistralKey && !f.claudeKey -> Why.NO_KEY
            !f.network -> Why.NO_NETWORK
            !(f.mistralKey && f.mistralBudget.available) && !(f.claudeKey && f.claudeBudget.available) -> Why.CEILINGS_REACHED
            else -> Why.ONLINE_READY
        }
        if (why == Why.ONLINE_READY) return Decision(Responder.ONLINE, why, prewarmPhone = false, phoneAsSafetyNet = f.phoneModelInstalled)
        return if (f.phoneModelInstalled) Decision(Responder.PHONE, why, prewarmPhone = true, phoneAsSafetyNet = false)
        else Decision(Responder.ENGINE_ONLY, if (why == Why.OFF_SWITCH || why == Why.NO_KEY) why else Why.NO_MODEL_AT_ALL, prewarmPhone = false, phoneAsSafetyNet = false)
    }
}
