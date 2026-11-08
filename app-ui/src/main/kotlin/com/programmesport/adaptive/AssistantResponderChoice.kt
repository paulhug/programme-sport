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

    /** Compact attribution from the recorded engine/backend, never the selected mode or a file name. */
    fun responderFr(engine: String, modelId: String?, backend: String?): String = when {
        engine == "DETERMINISTIC" -> "Calcul local"
        engine in setOf("LOCAL_MODEL", "CLOUD") && backend == "cloud:anthropic" && !modelId.isNullOrBlank() -> "Claude"
        engine in setOf("LOCAL_MODEL", "CLOUD") && backend == "cloud:mistral" && !modelId.isNullOrBlank() -> "Mistral"
        engine == "LOCAL_MODEL" && backend?.split(" · ")?.contains("AICore") == true -> "Gemini Nano"
        engine == "LOCAL_MODEL" && backend in setOf("CPU", "GPU") && modelId?.startsWith("gemma4-") == true -> "Gemma 4"
        else -> ""
    }

    /** Ce qu'Auto a décidé, et pourquoi, en clair ; ou l'IA imposée et ce qui lui manque. */
    fun noteFr(forced: String, why: String, mistral: Boolean, claude: Boolean, phone: Boolean): String {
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
            "PHONE" -> if (phone) "Gemini Nano seul : aucun repli vers Gemma"
                else "Gemini Nano non disponible : l'application répond seule, sans lancer Gemma"
            "ENGINE" -> "Application seule, sans IA"
            else -> if (why == "ONLINE_READY") "En ligne : Mistral pour le courant, Claude pour l'exigeant ; repli Gemini Nano s'il est disponible"
                else "Hors ligne : $cause. " + if (phone) "Gemini Nano répond ; aucun repli vers Gemma."
                    else "Gemini Nano non disponible : l'application répond seule, sans lancer Gemma."
        }
    }
}
