package com.programmesport.adaptive

/**
 * Campagne S25+ du 01/11 : « je suis incapable de savoir quand c'est Gemma, Mistral, Claude ou Nano ».
 * Le sélecteur de l'Assistant (une IA imposée, ou Auto), et le nom de l'IA qui a réellement répondu, sous chaque réponse.
 */
internal object AssistantResponderChoice {
    data class Option(val id: String, val labelFr: String)
    val options = listOf(
        Option("AUTO", "Auto (le téléphone d'abord, gratuit ; en ligne s'il n'y a pas de modèle local)"),
        Option("MISTRAL", "Mistral seul"),
        Option("CLAUDE", "Claude seul"),
        Option("PHONE", "Modèle du téléphone seul"),
        Option("ENGINE", "Application seule, sans IA"),
    )
    fun labelFr(id: String) = options.firstOrNull { it.id == id }?.labelFr ?: options.first().labelFr

    /** Compact attribution from the recorded engine/backend, never the selected mode or a file name. */
    /**
     * Qui a écrit la réponse, toujours affiché (décision du propriétaire, 19/11 : « je dois toujours savoir qui parle »).
     * Jamais un nom qui n'est pas prouvé : faute de preuve, un libellé honnête plutôt qu'un vide ou un faux nom.
     */
    fun responderFr(engine: String, modelId: String?, backend: String?): String = when {
        engine == "DETERMINISTIC" -> "Application · sans IA"
        engine in setOf("LOCAL_MODEL", "CLOUD") && backend == "cloud:anthropic" && !modelId.isNullOrBlank() -> "Claude · en ligne"
        engine in setOf("LOCAL_MODEL", "CLOUD") && backend == "cloud:mistral" && !modelId.isNullOrBlank() -> "Mistral · en ligne"
        engine == "LOCAL_MODEL" && backend?.split(" · ")?.contains("AICore") == true -> "Gemini Nano · sur le téléphone"
        engine == "LOCAL_MODEL" && backend in setOf("CPU", "GPU") && modelId?.startsWith("gemma4-") == true -> "Gemma 4 · sur le téléphone"
        engine == "LOCAL_MODEL" && backend?.startsWith("repli") == true -> "Modèle du téléphone · relais après un échec en ligne"
        engine == "LOCAL_MODEL" && backend in setOf("CPU", "GPU") -> "Modèle du téléphone"
        else -> "Origine non confirmée"
    }

    /** Ce qu'Auto a décidé, et pourquoi, en clair ; ou l'IA imposée et ce qui lui manque. */
    fun noteFr(forced: String, why: String, mistral: Boolean, claude: Boolean, phone: Boolean, phoneName: String = "Gemini Nano"): String {
        val selectedOn = when (forced) { "MISTRAL" -> mistral; "CLAUDE" -> claude; else -> true }
        val cause = when (if (!selectedOn && why == "ONLINE_READY") "NO_KEY" else why) {
            "OFF_SWITCH" -> "« Assistant en ligne » est désactivé"
            "NO_KEY" -> "fournisseur sans clé enregistrée, ou à l'arrêt"
            "NO_NETWORK" -> "Android ne signale pas de connexion Internet validée"
            "CEILINGS_REACHED" -> "plafond du mois atteint"
            else -> "fournisseur indisponible"
        }
        return when (forced) {
            "MISTRAL", "CLAUDE" -> {
                val provider = if (forced == "MISTRAL") "Mistral" else "Claude"
                if (why == "ONLINE_READY" && selectedOn) "$provider seul : aucun repli vers un autre fournisseur ou le téléphone"
                else "$provider seul, sans réponse : $cause. L'application répond seule."
            }
            "PHONE" -> if (phone) "$phoneName seul, sur le téléphone : aucun appel en ligne"
                else "Aucun modèle du téléphone disponible (ni Gemma installé, ni Gemini Nano) : l'application répond seule"
            "ENGINE" -> "Application seule, sans IA"
            else -> when {
                why == "LOCAL_FIRST" -> "$phoneName répond, sur le téléphone : gratuit, sans appel en ligne. Choisis Mistral ou Claude pour répondre en ligne."
                why == "ONLINE_READY" -> "En ligne : aucun modèle du téléphone n'est installé. Mistral pour le courant, Claude pour l'exigeant"
                else -> "Hors ligne : $cause. Aucun modèle du téléphone disponible : l'application répond seule."
            }
        }
    }
}
