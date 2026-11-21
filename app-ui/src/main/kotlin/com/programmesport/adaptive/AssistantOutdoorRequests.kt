package com.programmesport.adaptive

import com.programmesport.*

/** One comprehension contract for local requests and structured model proposals. */
internal object AssistantOutdoorRequests {
    /**
     * Recette S21+ (D5) : « plus court » ou « plus long » juste après une demande de boucle reprend cette demande
     * avec une distance réduite ou allongée d'un quart, au lieu de devenir une séance. Rien d'autre n'est deviné.
     */
    fun followUp(text: String, previousText: String?): String? {
        val clean = AssistantSignals.flatten(text).trim(' ', '.', '!', '?')
        val factor = when {
            Regex("^(?:(?:un peu|un|plutot|encore)\\s+)*(?:plus court|moins long|plus courte|moins loin)$").matches(clean) -> 0.75
            Regex("^(?:(?:un peu|un|plutot|encore)\\s+)*(?:plus long|plus longue|plus loin)$").matches(clean) -> 1.25
            else -> return null
        }
        val source = previousText ?: return null
        val resolved = resolve(source)?.intent as? AssistantExecutableIntent.Outdoor ?: return null
        val metres = resolved.distanceM ?: return null
        val km = Regex("(\\d+(?:[.,]\\d+)?)\\s*(km|kilometres?|kilomètres?)\\b", RegexOption.IGNORE_CASE).find(source) ?: return null
        val next = (metres * factor / 1000).let { kotlin.math.round(it * 2) / 2 }.coerceAtLeast(1.0)
        if (next * 1000 == metres) return null
        return source.replaceRange(km.range, "${number(next)} km")
    }

    fun resolve(original: String): AssistantIntentResolution? {
        val clean = AssistantSignals.flatten(original)
        if (!(Regex("\\b(?:itineraire|parcours|trajet|boucle|sortie|circuit|aller[ -]retour)\\b").containsMatchIn(clean) ||
                Regex("\\broute\\b.*\\b(?:depuis|vers)\\b").containsMatchIn(clean)) ||
            !Regex("\\b(?:prepare|preparer|cree|creer|cherche|chercher|propose|proposer|veux|voudrais|souhaite|aimerais|aller|fais|faire|trouve|trouver|calcule|calculer|dessine|dessiner)\\b").containsMatchIn(clean) ||
            Regex("\\b(?:ne|n)\\s+(?:me\\s+)?(?:prepare|cree|cherche|propose|veux|souhaite)\\b.*\\b(?:pas|plus|jamais)\\b|\\b(?:prepare|cree|cherche|propose|veux|souhaite)\\s+(?:pas|jamais)\\b|^(?:pas|jamais)\\s+(?:de|un|une|ce|cette)\\b").containsMatchIn(clean)) return null
        if (Regex("^(?:pourquoi|comment|explique|combien|quel|quelle|est ce)\\b").containsMatchIn(clean)) return null
        val travel = AssistantItineraries.travel(original)
        val words = AssistantOutdoorLanguage.parse(original, travel)
        words.problem?.let { return AssistantIntentResolution(null, it) }
        if (AssistantItineraries.candidate(words.remaining)) {
            return AssistantItineraries.resolve(original, words)
        }
        if (Regex("\\b(?:via|en passant par|aller retour|circuit|etapes?)\\b").containsMatchIn(clean))
            return AssistantIntentResolution(null, "Indique le départ et l’arrivée nommés pour ce trajet par étapes. Aucun point de passage ne sera supprimé pour calculer une simple boucle.")
        val place = Regex("\\b(?:depuis|au départ de|au depart de|à partir de|a partir de|en partant de)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(words.remaining)?.groupValues?.get(1)?.trim(' ', ',', ';', '.', '!', '?')
        if (place.isNullOrBlank() || place.length !in 3..200 || AssistantItineraries.unknownPlace(place))
            return AssistantIntentResolution(null, "Précise un lieu de départ nommé. Choisis ensuite son résultat exact ; aucune position GPS ne sera déduite de « ici » ou « chez moi ».")
        if ((words.distanceM == null) == (words.durationSeconds == null))
            return AssistantIntentResolution(null, "Indique une distance ou une durée pour cette boucle. Une durée demande aussi ton allure prévue en min/km ou ta vitesse vélo en km/h.")
        val seconds = words.durationSeconds
        val preferences = words.preferences
        val plannedPace = preferences.paceSecondsPerKm?.toDouble() ?: preferences.speedKmh?.let { 3600 / it }
        if (seconds != null && (seconds !in 60..RouteMath.maxTargetDurationSeconds(travel) || plannedPace == null))
            return AssistantIntentResolution(null, "Pour une boucle en durée, précise ton allure prévue en min/km ou ta vitesse vélo en km/h, et une durée acceptée par Outdoor. Aucune allure n’a été inventée.")
        val target = words.distanceM ?: (seconds!!.toDouble() / plannedPace!! * 1000)
        if (target !in 500.0..RouteMath.maxTargetDistanceM(travel))
            return AssistantIntentResolution(null, "Cet objectif sort des limites de calcul Outdoor pour ce déplacement. Choisis une boucle entre 0,5 et ${number(RouteMath.maxTargetDistanceM(travel) / 1000)} km.")
        val intent = AssistantExecutableIntent.Outdoor(words.distanceM, place, travel, seconds, preferences)
        val dose = words.distanceM?.let { "${number(it / 1000)} km souhaités" } ?: "${seconds!! / 60} minutes souhaitées, selon l’allure ou la vitesse saisie"
        return AssistantIntentResolution(intent, "Je peux rechercher « $place », puis calculer une boucle selon ces paramètres. Vérifie le tracé et ses valeurs calculées avant toute sortie.",
            listOf("Objectif de boucle : $dose ; la distance calculée peut différer.",
                "Départ nommé : $place ; coordonnées encore inconnues.") + preferences.facts(travel), "Préparer ce parcours")
    }
}
