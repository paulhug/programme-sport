package com.programmesport.adaptive

import com.programmesport.*

/** Only parameters consumed by RouteService/RouteMath/RouteDuration. No road-class exclusion API exists. */
internal data class AssistantRoutePreferences(val mode: RunMode = RunMode.EASY,
    val paceSecondsPerKm: Int? = null, val speedKmh: Double? = null, val desiredAscentM: Double? = null,
    val easyIntensity: Boolean = false) {
    fun apply(request: RouteRequest) = request.copy(mode = mode, paceSecondsPerKm = paceSecondsPerKm,
        speedKmh = speedKmh, desiredAscentM = desiredAscentM)
    fun acceptsCalculated(route: RunningRoute, travel: TravelMode): Boolean = route.travel == travel && route.mode == mode &&
        (desiredAscentM == null || route.ascentM?.let { it.isFinite() && it >= desiredAscentM } == true)
    fun facts(travel: TravelMode = TravelMode.RUN): List<String> = buildList {
        if (travel == TravelMode.BIKE && mode in setOf(RunMode.ROAD, RunMode.TRAIL)) {
            add(if (mode == RunMode.ROAD) "Profil vélo route à trafic réduit ; des portions restent partagées avec les véhicules." else
                "Profil vélo balade / chemins roulants ; la difficulté technique VTT n’est pas évaluée.")
        } else when (mode) {
            RunMode.TRAIL -> add("Type trail demandé : préférence pour le réseau non carrossable, sans garantie de parcours entièrement sur sentiers.")
            RunMode.ROAD -> add("Type route demandé : le profil pédestre exclut sentiers, chemins et escaliers ; il n’exclut pas spécifiquement les routes nationales.")
            RunMode.HILLS -> add("Type côtes demandé : le relief calculé devra être vérifié.")
            else -> Unit
        }
        if (easyIntensity) add("Rythme tranquille demandé : c’est une intensité, pas un relief ; le tracé n’est pas choisi plus plat ni plus facile.")
        paceSecondsPerKm?.let { add("Allure explicitement saisie : ${PaceInput.explanation(it)} ; repère indicatif, hors pauses et difficulté.") }
        speedKmh?.let { add("Vitesse explicitement saisie : ${number(it)} km/h ; repère indicatif, hors relief, circulation et pauses.") }
        desiredAscentM?.let { add("Dénivelé positif souhaité : ${number(it)} m. Une valeur inconnue ou inférieure ne sera pas présentée comme atteinte.") }
    }
}

internal data class AssistantOutdoorWords(val remaining: String, val preferences: AssistantRoutePreferences,
    val distanceM: Double?, val durationSeconds: Int?, val problem: String? = null)

internal object AssistantOutdoorLanguage {
    private fun flat(text: String) = AssistantSignals.flatten(text)
    private val options = RegexOption.IGNORE_CASE
    private val pace = Regex("(?<![\\d:])([−-]?\\d{1,2}(?::\\d{1,2}|[.,]\\d+)?)\\s*(?:min(?:utes?)?)\\s*/\\s*km\\b", options)
    private val speed = Regex("(?<![\\d.,])([−-]?\\d+(?:[.,]\\d+)?)\\s*km\\s*/\\s*h\\b", options)
    private val ascent = Regex("(?:([−-]?\\d+(?:[.,]\\d+)?)\\s*(?:m|mètres?|metres?)\\s*(?:D\\+|de dénivelé(?: positif)?|de denivele(?: positif)?|de montée|de montee)|(?:D\\+|dénivelé(?: positif)?|denivele(?: positif)?)\\s*(?:de\\s*)?([−-]?\\d+(?:[.,]\\d+)?)\\s*(?:m|mètres?|metres?)?)", options)
    private val distance = Regex("(?<![\\d.,])([−-]?\\d+(?:[.,]\\d+)?)\\s*(km|kilomètres?|kilometres?|m|mètres?|metres?)\\b", options)
    private val unsupported = Regex("\\b(?:nationales?|autoroutes?|circulation|voitures?|eclaire|eclairage|securise|securisee|sans risque|accessible|poussette|fauteuil|ombrage|ombre|ravitaillement|point d eau|points d eau|boue|meteo|neige|verglas|interdit|prive|privee|vtt|fractionne|navette|navettes|intervalle|intervalles|terrain|gravier|sable|goudron|asphalte|bitume|pave|paves|technique|techniques|facile|faciles|dur|dure|durs|dures|calme|calmes|difficile|difficiles|plat|plate|plats|plates|raide|raides|obligatoirement|uniquement|exclusivement|entierement)\\b")
    private val bounded = Regex("\\b(?:maximum|maxi|max|minimum|au plus|au moins|moins de|plus de|pas plus|avant|exactement|en moins de|entre|ou|soit)\\b")

    fun parse(original: String, travel: TravelMode): AssistantOutdoorWords {
        var remaining = original
        var preferences = AssistantRoutePreferences()
        fun rejected(message: String) = AssistantOutdoorWords(remaining, preferences, null, null, message)
        if (Regex("\\b(?:demain|aujourd hui|ce soir|week end|lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche|si|s il|sauf|en cas)\\b|\\b\\d{4}-\\d{2}-\\d{2}\\b").containsMatchIn(flat(original)))
            return rejected("Ce calcul prépare un tracé ; il ne programme pas une sortie à une date et ne vérifie pas une condition future. Précise le tracé à préparer, puis programme ta sortie séparément.")
        if (unsupported.containsMatchIn(flat(original))) return rejected(
            "Le moteur ne permet pas de garantir cette exclusion ou cette condition de terrain/sécurité. Précise si tu veux un profil route ou trail, ou prépare le trajet dans Outdoor en vérifiant les tronçons. La contrainte n’a pas été supprimée pour lancer un autre calcul.")
        if (bounded.containsMatchIn(flat(original)) || Regex("\\b\\d+(?:[.,]\\d+)?\\s*(?:à|a|et|[-–])\\s*\\d+", options).containsMatchIn(original)) return rejected(
            "Une limite maximale, minimale ou exacte ne peut pas être garantie par ce calcul. Une durée de parcours reste indicative et ne garantit pas une heure d’arrivée. Indique un objectif approximatif de distance ou de durée, ou retire explicitement cette limite.")
        fun stripRange(range: IntRange) {
            val lead = Regex("(?:(?<![\\p{L}\\p{N}_])(?:avec (?:une )?(?:allure|vitesse)(?: de)?|à une allure de|a une allure de|allure(?: de)?|vitesse(?: de)?|avec|à|a|de|pendant|durant|pour|en))\\s*$", options)
                .find(remaining.substring(0, range.first))
            remaining = remaining.replaceRange((lead?.range?.first ?: range.first)..range.last, " ")
        }
        fun strip(match: MatchResult) = stripRange(match.range)
        // V1.1 lot 5 : «tranquille», «en endurance» disent l'intensité, jamais le terrain.
        val intensity = Regex("(?<![\\p{L}\\p{N}_])(?:tranquilles?|tranquillement|en endurance|en aisance|à allure facile|a allure facile|cool)(?![\\p{L}\\p{N}_])", options)
        if (intensity.containsMatchIn(remaining)) {
            preferences = preferences.copy(easyIntensity = true)
            while (true) { val found = intensity.find(remaining) ?: break; remaining = remaining.replaceRange(found.range, " ") }
        }
        val clean = flat(original)
        val bike = Regex("\\b(?:velo|cyclisme|cyclable|pedaler)\\b").containsMatchIn(clean)
        val pedestrian = Regex("\\b(?:pied|marche|marchant|randonnee|course|courant|footing)\\b").containsMatchIn(clean)
        if (bike && pedestrian) return rejected("Choisis un seul déplacement pour ce calcul : course, marche ou vélo.")
        val paces = pace.findAll(remaining).toList()
        if (paces.size > 1) return rejected("Indique une seule allure prévue pour le calcul ; les allures par segment se préparent dans le programme.")
        paces.singleOrNull()?.let { match ->
            val value = runCatching { PaceInput.parseMinutes(match.groupValues[1], travel) }.getOrNull()
                ?: return rejected(if (travel == TravelMode.BIKE) "À vélo, indique une vitesse en km/h, pas une allure en min/km." else PaceInput.rangeLabel(travel))
            preferences = preferences.copy(paceSecondsPerKm = value)
            strip(match)
        }
        val speeds = speed.findAll(remaining).toList()
        if (speeds.size > 1) return rejected("Indique une seule vitesse prévue.")
        speeds.singleOrNull()?.let { match ->
            val value = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (travel != TravelMode.BIKE || value == null || value !in 3.0..60.0)
                return rejected("La vitesse en km/h est prévue pour le vélo, entre 3 et 60 km/h. À pied, indique une allure en min/km.")
            preferences = preferences.copy(speedKmh = value)
            strip(match)
        }
        val ascents = ascent.findAll(remaining).toList()
        if (ascents.size > 1) return rejected("Indique un seul dénivelé positif souhaité.")
        ascents.singleOrNull()?.let { match ->
            val value = match.groupValues[1].ifBlank { match.groupValues[2] }.replace(',', '.').toDoubleOrNull()
            if (value == null || value !in 0.0..5000.0) return rejected("Indique un dénivelé positif souhaité entre 0 et 5 000 m.")
            preferences = preferences.copy(desiredAscentM = value)
            strip(match)
        }
        val modes = listOf(
            Regex("\\b(?:trail|sur sentiers?|sur chemins?)\\b", options) to RunMode.TRAIL,
            Regex("\\b(?:sur route|en mode route)\\b", options) to RunMode.ROAD,
            Regex("(?<![\\p{L}\\p{N}_])(?:en côtes|en cotes|avec des côtes|avec des cotes|vallonnée?s?|avec du dénivelé|avec du denivele|avec des montées|avec des montees|qui grimpe)(?![\\p{L}\\p{N}_])", options) to RunMode.HILLS)
        val matchedModes = modes.filter { it.first.containsMatchIn(remaining) }
        if (matchedModes.map { it.second }.distinct().size > 1) return rejected("Choisis un seul type de parcours : route, trail ou côtes.")
        if (travel == TravelMode.BIKE && matchedModes.any { it.second == RunMode.HILLS })
            return rejected("Le profil côtes ne pilote pas un dénivelé cible à vélo. Choisis un profil vélo route ou chemins roulants dans Outdoor.")
        matchedModes.singleOrNull()?.let { (pattern, mode) ->
            preferences = preferences.copy(mode = mode)
            while (true) { val found = pattern.find(remaining) ?: break; strip(found) }
        }
        if (preferences.desiredAscentM != null) {
            if (travel == TravelMode.BIKE || preferences.mode !in setOf(RunMode.EASY, RunMode.HILLS))
                return rejected("Le dénivelé souhaité est vérifié pour les boucles pédestres en mode côtes. Choisis ce mode ou retire explicitement cet objectif de dénivelé.")
            preferences = preferences.copy(mode = RunMode.HILLS)
        }
        val distances = distance.findAll(remaining).toList()
        if (distances.size > 1) return rejected("Indique une seule distance souhaitée pour ce calcul.")
        val metres = distances.singleOrNull()?.let { match ->
            val quantity = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            val value = quantity?.times(if (flat(match.groupValues[2]).startsWith("k")) 1000 else 1)
            if (value == null || !value.isFinite() || value <= 0) return rejected("Indique une distance positive explicite.")
            strip(match)
            value
        }
        val minutes = DurationWords.minutes(remaining)
        if (minutes != null) {
            // Locate the exact words admitted by the shared duration parser; never infer from a bare number.
            val tokens = Regex("\\S+").findAll(remaining).toList()
            val span = tokens.indices.flatMap { start ->
                (start until minOf(tokens.size, start + 8)).map { end -> tokens[start].range.first..tokens[end].range.last }
            }.filter { range ->
                val part = remaining.substring(range)
                Regex("(?:\\b(?:min|minutes?|heures?)\\b|\\d+h\\d*)", options).containsMatchIn(part) && DurationWords.minutes(part) == minutes
            }.minByOrNull { it.last - it.first }
            if (span == null || minutes <= 0) return rejected("Précise la durée souhaitée avec son unité, par exemple 45 minutes.")
            stripRange(span)
        }
        if (metres != null && minutes != null) return rejected("Choisis une distance ou une durée souhaitée pour la boucle ; le moteur ne peut pas imposer les deux simultanément.")
        if (remaining.contains("D+", ignoreCase = true) || Regex("\\d+\\s*/\\s*\\d+").containsMatchIn(remaining) ||
            Regex("\\b(?:avec|sans|eviter|éviter|evite|évite|exclure)\\s+\\p{L}", options).containsMatchIn(remaining) ||
            Regex("\\b\\d+(?:[.,]\\d+)?\\s*(?:km|m|mn|mph|h|%)", options).containsMatchIn(remaining))
            return rejected("Une contrainte supplémentaire n’est pas reliée à un paramètre du moteur. Précise-la ou retire-la explicitement avant de calculer ; elle ne sera pas ignorée.")
        // A leftover numeric/unit or qualifier is not allowed to become part of a geocoded label.
        if (Regex("\\b(?:D\\+|dénivelé|denivele|allure|vitesse|minute|minutes|heures?|km/h|min/km|sans|évite|evite)\\b", options).containsMatchIn(remaining))
            return rejected("Une contrainte n’est pas comprise précisément. Reformule avec un type route/trail/côtes, une distance ou durée, et une allure min/km ou vitesse vélo km/h explicites. Aucun calcul n’a été lancé.")
        remaining = remaining.replace(Regex("(?<![\\p{L}\\p{N}_])(?:à pied|a pied|à vélo|a velo|en vélo|en velo|en courant|en marchant)(?![\\p{L}\\p{N}_])", options), " ")
            .replace(Regex("\\b(?:avec une allure de|avec une vitesse de|à une allure de|a une allure de|allure de|vitesse de)\\s*(?=[,;.!?]|$)", options), " ")
            .replace(Regex("\\s+"), " ").trim()
        return AssistantOutdoorWords(remaining, preferences, metres, minutes?.times(60))
    }
}
