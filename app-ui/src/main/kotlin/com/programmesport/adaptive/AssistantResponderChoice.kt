package com.programmesport.adaptive

/**
 * Campagne S25+ du 01/11 : « je suis incapable de savoir quand c'est Gemma, Mistral, Claude ou Nano ».
 * Le sélecteur de l'Assistant (une IA imposée, ou Auto), et le nom de l'IA qui a réellement répondu, sous chaque réponse.
 */
internal object AssistantResponderChoice {
    data class Option(val id: String, val labelFr: String)
    val options = listOf(
        Option("AUTO", "Auto (Mistral, Claude, puis le téléphone)"),
        Option("MISTRAL", "Mistral seul"),
        Option("CLAUDE", "Claude seul"),
        Option("PHONE", "Modèle du téléphone seul"),
        Option("ENGINE", "Application seule, sans IA"),
    )
    fun labelFr(id: String) = options.firstOrNull { it.id == id }?.labelFr ?: options.first().labelFr

    /** L'IA qui a répondu, d'après l'identité rendue par le modèle ; jamais le modèle simplement installé. */
    fun responderFr(engine: String, modelId: String?, backend: String?): String {
        val m = modelId.orEmpty().lowercase()
        val who = when {
            engine != "LOCAL_MODEL" && engine != "CLOUD" -> "Application, sans IA"
            m.startsWith("mistral-large") -> "Mistral Large"
            m.startsWith("mistral-small") -> "Mistral Small"
            m.startsWith("mistral") -> "Mistral"
            m.contains("sonnet") -> "Claude Sonnet"
            m.contains("haiku") -> "Claude Haiku"
            m.contains("claude") -> "Claude"
            m.contains("nano") || m.contains("aicore") -> "Gemini Nano (téléphone)"
            m.contains("gemma") -> "Gemma (téléphone)"
            m.isBlank() -> "Modèle inconnu"
            else -> "$modelId (téléphone)"
        }
        val fallback = backend?.takeIf { it.startsWith("repli : ") }?.removePrefix("repli : ")
        return "Répondu par : $who" + (fallback?.let { " · en ligne indisponible ($it)" } ?: "")
    }

    /** Ce qu'Auto a décidé, et pourquoi, en clair ; ou l'IA imposée et ce qui lui manque. */
    fun noteFr(forced: String, why: String, mistral: Boolean, claude: Boolean, phone: Boolean): String = when (forced) {
        "MISTRAL" -> if (mistral) "Mistral imposé" else "Mistral imposé, mais sans clé ou à l'arrêt : l'application répond seule"
        "CLAUDE" -> if (claude) "Claude imposé" else "Claude imposé, mais sans clé ou à l'arrêt : l'application répond seule"
        "PHONE" -> if (phone) "Modèle du téléphone imposé" else "Aucun modèle sur le téléphone : l'application répond seule"
        "ENGINE" -> "Application seule, sans IA"
        else -> when (why) {
            "ONLINE_READY" -> "En ligne : Mistral pour le courant, Claude pour l'exigeant"
            "OFF_SWITCH" -> "Hors ligne : « Assistant en ligne » est désactivé"
            "NO_KEY" -> "Hors ligne : aucune clé Mistral ou Claude enregistrée (ou fournisseurs à l'arrêt)"
            "NO_NETWORK" -> "Hors ligne : Android ne signale pas de connexion Internet validée"
            "CEILINGS_REACHED" -> "Hors ligne : plafonds du mois atteints"
            else -> "Hors ligne, et aucun modèle sur le téléphone : l'application répond seule"
        }
    }
}
