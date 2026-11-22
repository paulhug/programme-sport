package com.programmesport.experience.assistant

/**
 * Assistant 2027 — politiques d'expérience (contrat ASSISTANT-2027) : un assistant généraliste,
 * qui ne lit les données de la personne que quand elle le demande et le dit quand il l'a fait.
 */

/** L'accueil d'un fil vide : généraliste d'abord ; les données ensuite, présentées comme un choix. */
data class AssistantWelcomeScene(
    val titleFr: String,
    val introFr: String,
    val everyday: List<String>,
    /** `null` quand il n'y a encore aucune donnée : on ne propose pas d'explorer un journal vide. */
    val withDataTitleFr: String?,
    val withData: List<String>,
    val privacyFr: String,
)

object AssistantWelcome {
    /** Des demandes ordinaires, sans sport ni santé : l'Assistant est d'abord un assistant. */
    val EVERYDAY = listOf(
        "Explique-moi un sujet simplement.",
        "Aide-moi à écrire un message.",
        "Aide-moi à réfléchir à une décision.",
        "Donne-moi une idée de repas simple pour ce soir.",
    )

    /** Ce que l'assistant planificateur sait faire avec la carte (recette 19/11) : à découvrir d'un toucher. */
    val OUTINGS = listOf(
        "Propose-moi une boucle de 10 km au départ de ma position.",
        "Trouve une piste d'athlétisme près de moi pour du fractionné.",
        "Prépare un trek de 3 jours en montagne, avec refuges et points d'eau.",
        "Une sortie vélo tranquille de 40 km, par des pistes cyclables.",
    )

    fun scene(hasJournal: Boolean, healthAccess: Boolean): AssistantWelcomeScene {
        val withData = buildList {
            if (hasJournal) add("Fais la revue de ma semaine")
            if (hasJournal) add("Explique-moi ma dernière séance.")
            if (healthAccess) add("Comment évolue ma fréquence cardiaque au repos ?")
        }
        return AssistantWelcomeScene(
            titleFr = "Comment puis-je t’aider ?",
            introFr = "Une question, une idée, un texte à écrire, une explication. Ton entraînement et ta santé aussi, quand tu le demandes.",
            everyday = EVERYDAY,
            withDataTitleFr = if (withData.isEmpty()) null else "Avec tes données — seulement quand tu le demandes",
            withData = withData,
            privacyFr = listOfNotNull(
                "Sur ce téléphone",
                "rien n’est modifié sans ta confirmation",
                if (healthAccess) "l’archive Santé n’est lue que si ta question la demande" else "archive Santé non consultée (désactivée dans les réglages)",
            ).joinToString(" · "),
        )
    }
}

/**
 * Ce qu'un tour a lu, dit sous la réponse. Seule la lecture de l'archive Santé est annoncée : c'est la
 * seule donnée qui n'entre pas d'office dans la conversation (le profil sportif, lui, est toujours
 * présent pour le modèle ; dire « journal non consulté » serait faux).
 */
object AssistantSources {
    private val READ_MARKERS = listOf("Calcul local — assistant-health-local-1", "Calcul local — assistant-selected-metric-1")
    private const val NOT_READ_MARKER = "État de lecture — "

    fun lineFr(facts: List<String>): String? = when {
        facts.any { f -> READ_MARKERS.any { f.startsWith(it) } } -> "Archive Santé lue sur ce téléphone, pour cette question"
        facts.any { it.startsWith(NOT_READ_MARKER) } -> "Archive Santé non lue"
        else -> null
    }
}

/**
 * Le brouillon de l'Assistant (relais Work SEC-O1) : texte libre, potentiellement intime.
 *
 * Politique : il vit dans le modèle de vue — il survit à la rotation, au passage par un autre
 * écran et au verrouillage (l'écran de verrouillage le couvre) ; il n'entre **jamais** dans l'état
 * sauvegardé (Bundle) ; il ne survit pas à la mort du processus tant qu'aucun stockage chiffré
 * n'est proposé par la plateforme. Il est effacé quand son fil cesse d'être le fil courant ou
 * disparaît. Même règle pour les recherches tapées dans l'Assistant (fils, contexte).
 */
object AssistantDraftPolicy {
    enum class Event { SENT, NEW_CONVERSATION, OPENED_OTHER, CURRENT_ERASED, OTHER_ERASED, ALL_ERASED, SCREEN_LEFT, ROTATED, LOCKED }

    fun keeps(event: Event): Boolean = when (event) {
        Event.SENT, Event.NEW_CONVERSATION, Event.OPENED_OTHER, Event.CURRENT_ERASED, Event.ALL_ERASED -> false
        Event.OTHER_ERASED, Event.SCREEN_LEFT, Event.ROTATED, Event.LOCKED -> true
    }

    /** L'état sauvegardé (Bundle) ne reçoit jamais de texte tapé dans l'Assistant. */
    const val IN_SAVED_STATE = false
}

/**
 * Copie depuis l'Assistant (relais Work C02) : une réponse ou un diagnostic peut citer des séances,
 * des douleurs ou des mesures de santé ; l'Assistant ne sait pas le garantir au cas par cas. Toute
 * copie est donc marquée sensible (aperçu masqué par le système). C'est un indice de rendu, pas une
 * protection d'accès ; la copie reste un geste volontaire.
 */
object AssistantCopyPolicy {
    const val SENSITIVE = true
    const val ANSWER_LABEL = "Réponse de l’Assistant"
    const val DIAGNOSTIC_LABEL = "Diagnostic de l’Assistant"
}
