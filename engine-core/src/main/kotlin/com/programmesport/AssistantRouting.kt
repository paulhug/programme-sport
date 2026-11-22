package com.programmesport

/**
 * DIRECTION-IA §10 — « qui répond » se décide UNE fois, au début du message, à partir de faits vérifiables.
 * Une seule fonction, sans réseau ni Android, pour qu'aucune autre couche ne rejoue sa propre décision.
 */
object AssistantRouting {
    enum class Responder { ONLINE, PHONE, ENGINE_ONLY }
    enum class Choice { AUTO, MISTRAL, CLAUDE, PHONE, ENGINE }
    enum class Why { ONLINE_READY, OFF_SWITCH, NO_KEY, NO_NETWORK, CEILINGS_REACHED, NO_MODEL_AT_ALL, APPLICATION_ONLY, LOCAL_FIRST }

    data class Facts(
        val onlineEnabled: Boolean,
        val mistralKey: Boolean,
        val claudeKey: Boolean,
        val network: Boolean,
        val mistralBudget: CloudRouting.Budget,
        val claudeBudget: CloudRouting.Budget,
        val phoneModelInstalled: Boolean,
        val choice: Choice = Choice.AUTO,
        /** La demande a besoin d'outils réels (itinéraire, lieu, trek, météo, web) que seul le mode en ligne sait appeler. */
        val needsTools: Boolean = false,
    )

    /**
     * [prewarmPhone] : charger le modèle du téléphone à l'ouverture de l'Assistant. Jamais quand l'IA en ligne répond :
     * deux moteurs qui se disputent la mémoire et la batterie pour un seul message, c'est le « marcher dessus » interdit.
     */
    data class Decision(val responder: Responder, val why: Why, val prewarmPhone: Boolean, val phoneAsSafetyNet: Boolean)

    private fun onlineReady(f: Facts): Boolean = f.onlineEnabled && f.network &&
        ((f.mistralKey && f.mistralBudget.available) || (f.claudeKey && f.claudeBudget.available))

    /** Demande qui appelle des outils réels : itinéraire, lieu, trek, météo, recherche web. Lecture simple et prudente. */
    fun needsTools(text: String): Boolean = TOOL_WORDS.containsMatchIn(text)
    private val TOOL_WORDS = Regex("""(?i)\b(itin[ée]raire|parcours|boucle|trac[ée]|trek|randonn[ée]e|rando|bivouac|refuge|sortie (v[ée]lo|course|trail|rando)|""" +
        """v[ée]lo (jusqu|vers|de|depuis)|piste (d.athl[ée]tisme|cyclable)|o[uù] (courir|faire|aller)|autour de (moi|chez)|pr[eè]s de (moi|chez)|""" +
        """m[ée]t[ée]o|cherche sur (internet|le web)|lien|site|road ?trip|[ée]tapes?|\d+\s?km)\b""")

    fun decide(f: Facts): Decision {
        if (f.choice == Choice.ENGINE) return Decision(Responder.ENGINE_ONLY, Why.APPLICATION_ONLY, false, false)
        if (f.choice == Choice.PHONE) return Decision(if (f.phoneModelInstalled) Responder.PHONE else Responder.ENGINE_ONLY,
            if (f.phoneModelInstalled) Why.OFF_SWITCH else Why.NO_MODEL_AT_ALL, false, false)
        // V1.1 lot 2 : en Auto, le modèle du téléphone répond d'abord (gratuit, hors ligne). L'IA en ligne répond
        // quand aucun modèle local n'est installé, ou quand la personne choisit Mistral ou Claude.
        // Recette 19/11 : sauf pour une demande qui a besoin d'outils (itinéraire, lieu, trek, météo, web) quand l'IA en ligne
        // est prête : le téléphone ne sait pas les appeler, et répondre sans eux ne sert à rien. Le reste reste gratuit, sur le téléphone.
        if (f.choice == Choice.AUTO && f.phoneModelInstalled && !(f.needsTools && onlineReady(f)))
            return Decision(Responder.PHONE, Why.LOCAL_FIRST, prewarmPhone = true, phoneAsSafetyNet = false)
        val mistral = f.mistralKey && f.choice != Choice.CLAUDE
        val claude = f.claudeKey && f.choice != Choice.MISTRAL
        val why = when {
            !f.onlineEnabled -> Why.OFF_SWITCH
            !mistral && !claude -> Why.NO_KEY
            !f.network -> Why.NO_NETWORK
            !(mistral && f.mistralBudget.available) && !(claude && f.claudeBudget.available) -> Why.CEILINGS_REACHED
            else -> Why.ONLINE_READY
        }
        if (why == Why.ONLINE_READY) return Decision(Responder.ONLINE, why, prewarmPhone = false, phoneAsSafetyNet = f.phoneModelInstalled && f.choice == Choice.AUTO)
        if (f.choice != Choice.AUTO) return Decision(Responder.ENGINE_ONLY, why, false, false)
        return if (f.phoneModelInstalled) Decision(Responder.PHONE, why, prewarmPhone = true, phoneAsSafetyNet = false)
        else Decision(Responder.ENGINE_ONLY, why, prewarmPhone = false, phoneAsSafetyNet = false)
    }
}
