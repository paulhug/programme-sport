package com.programmesport.adaptive

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Assistant sans modèle en ligne (Gemma ou aucun modèle) : les demandes de parcours, de lieux et de trek sont comprises
 * ici, sans LLM, et confiées directement aux mêmes outils que l'Assistant en ligne (calculer_itineraire, trouver_lieux,
 * preparer_trek). Les outils font des calculs réseau (IGN, BRouter, OpenStreetMap), jamais un appel à un modèle.
 * « ma position », « ici », « chez moi » désignent la position du téléphone, lue seulement si la localisation est autorisée.
 */
internal object LocalPlannerRequests {
    data class Call(val tool: String, val arguments: JsonObject)

    private fun flat(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        .lowercase().replace('’', '\'').replace(Regex("\\s+"), " ").trim()

    private const val HERE = "(?:ma position|ici|chez moi|autour de moi|pres de moi|depuis ici|ma localisation)"
    private val placeKinds = listOf(
        "piste" to "\\b(?:fractionne|fractionnes|vma|piste|pistes|athletisme|tour de piste|intervalles?)\\b",
        "stade" to "\\bstades?\\b", "parc" to "\\bparcs?\\b|\\bjardin\\b", "agres" to "\\bagres\\b|street ?workout|\\bfitness exterieur\\b",
        "foret" to "\\bforets?\\b|\\bbois\\b", "hebergement" to "\\brefuges?\\b|\\bgites?\\b|\\bcampings?\\b|\\bbivouac\\b",
        "point_eau" to "\\bpoints? d'eau\\b|\\bfontaines?\\b|\\beau potable\\b",
    )

    /** Le lieu de départ ou de recherche : « ma position » si la demande la désigne, sinon le nom après depuis/à/autour de. */
    private fun place(original: String, clean: String): String? {
        if (Regex("\\b$HERE\\b").containsMatchIn(clean)) return "ma position"
        val m = Regex("(?:^|\\s)(?:[Dd]epuis|au départ de|au depart de|à partir de|a partir de|autour de|près de|pres de|vers|à|a|au|en|sur|dans)\\s+((?:\\p{Lu}|l'|le |la |les )[\\p{L}' -]{1,60})")
            .findAll(original).map { it.groupValues[1].trim(' ', ',', '.', '!', '?') }.lastOrNull { it.length >= 3 }
        return m
    }

    /**
     * Une demande sans lieu (« un parcours de 10 km ») reprend le lieu déjà donné dans le fil au lieu de redemander ou
     * de supposer la position du téléphone. Une demande qui nomme un lieu ou « ma position » est gardée telle quelle.
     */
    fun withThreadPlace(call: Call, original: String, previous: Call?): Call {
        val key = if (call.tool == "trouver_lieux") "autour_de" else "depart"
        val prevPlace = previous?.arguments?.let { (it["depart"] ?: it["autour_de"]) as? kotlinx.serialization.json.JsonPrimitive }?.content ?: return call
        val clean = flat(original)
        if (place(original, clean) != null) return call
        return Call(call.tool, JsonObject(call.arguments + (key to kotlinx.serialization.json.JsonPrimitive(prevPlace))))
    }

    /** La demande désigne-t-elle la position du téléphone ? (lue alors une seule fois, à l'envoi) */
    fun mentionsHere(original: String): Boolean = Regex("\\b$HERE\\b").containsMatchIn(flat(original))

    fun parse(original: String): Call? {
        val clean = flat(original)
        if (clean.length !in 4..300 || Regex("^(?:pourquoi|comment ca marche|explique)\\b").containsMatchIn(clean)) return null
        // Un récit, une déclaration au journal ou une question sur le passé reste au moteur du journal.
        if (Regex("\\b(?:j'ai|jai|ajoute|ajouter|enregistre|enregistrer|note|noter|declare|declarer|hier|ce matin|cet apres midi|la semaine derniere|supprime|modifie|seance|programme|objectif)\\b").containsMatchIn(clean)) return null
        val km = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:km|kilometres?)\\b").find(clean)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        val minutes = Regex("(\\d+)\\s*(?:min|minutes)\\b").find(clean)?.groupValues?.get(1)?.toDoubleOrNull()
            ?: Regex("(\\d+(?:[.,]\\d+)?)\\s*h(?:eures?)?\\b(?!\\s*\\d)").find(clean)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()?.times(60)
        val pratique = when {
            Regex("\\b(?:bikepacking)\\b").containsMatchIn(clean) -> "bikepacking"
            Regex("\\b(?:velo|vtt|gravel|cyclisme)\\b").containsMatchIn(clean) -> "velo"
            Regex("\\b(?:trail)\\b").containsMatchIn(clean) -> "trail"
            Regex("\\b(?:rando|randonnee|marche|trek|trekking)\\b").containsMatchIn(clean) -> "randonnee"
            else -> "course"
        }

        // 0. Itinéraires balisés (GR, PR, véloroutes).
        if (Regex("\\b(?:gr ?\\d*|pr|grp|balise|balises|veloroute|eurovelo|sentier balise|itineraire balise)\\b").containsMatchIn(clean) &&
            !Regex("\\b(?:\\d+) (?:jours|etapes)\\b").containsMatchIn(clean))
            return Call("parcours_balises", buildJsonObject { put("autour_de", place(original, clean) ?: "ma position")
                put("pratique", when (pratique) { "velo" -> "velo"; "course" -> "randonnee"; else -> "randonnee" }) })
        // 1. Trek de plusieurs jours.
        if (Regex("\\b(?:trek|trekking|itinerance|bikepacking|tour de|(\\d+) (?:jours|etapes))\\b").containsMatchIn(clean)) {
            val days = Regex("(\\d+)\\s*(?:jours|j|etapes)\\b").find(clean)?.groupValues?.get(1)?.toIntOrNull()
            val between = Regex("(?i)\\b(?:de|depuis|entre)\\s+([\\p{L}' -]{3,60}?)\\s+(?:à|a|au|jusqu'à|jusqu'a|vers|et)\\s+([\\p{L}' -]{3,60})").find(original)
            val start = between?.groupValues?.get(1)?.trim() ?: place(original, clean)
            val end = between?.groupValues?.get(2)?.trim()?.trimEnd('.', '!', '?')
            return Call("preparer_trek", buildJsonObject {
                put("depart", start ?: "ma position"); end?.let { put("arrivee", it) }; days?.let { put("jours", it) }
                put("pratique", if (pratique == "course") "randonnee" else pratique)
            })
        }
        // 2. Un lieu pour s'entraîner.
        val kind = placeKinds.firstOrNull { Regex(it.second).containsMatchIn(clean) }?.first
        val asksPlace = Regex("\\b(?:ou|lieu|lieux|endroit|endroits|coin|spot|trouve|trouver|cherche|y a ?t ?il|connais)\\b").containsMatchIn(clean)
        if (kind != null && asksPlace && km == null) return Call("trouver_lieux", buildJsonObject {
            put("categorie", kind); put("autour_de", place(original, clean) ?: "ma position")
            Regex("(\\d+)\\s*km").find(clean)?.groupValues?.get(1)?.let { put("rayon_km", it.toInt()) }
        })
        // 3. Un parcours (boucle) : une distance ou une durée, depuis un lieu ou ma position.
        val wantsRoute = Regex("\\b(?:parcours|boucle|itineraire|circuit|sortie|tracer?|courir|footing|run|rando|balade|faire)\\b").containsMatchIn(clean)
        if ((km != null || minutes != null) && (wantsRoute || Regex("\\b$HERE\\b|\\bdepuis\\b").containsMatchIn(clean))) {
            val end = Regex("(?i)\\b(?:jusqu'à|jusqu'a|vers)\\s+((?:\\p{Lu})[\\p{L}' -]{2,60})").find(original)?.groupValues?.get(1)?.trim()
            return Call("calculer_itineraire", buildJsonObject {
                put("depart", place(original, clean)?.takeIf { it != end } ?: "ma position")
                km?.let { put("distance_km", it) } ?: minutes?.let { put("duree_min", it) }
                put("pratique", pratique)
                end?.let { put("arrivee", it) }
            })
        }
        return null
    }

    /**
     * Une relance courte dans le même fil reprend la dernière demande de parcours ou de trek : « et en vélo ? »,
     * « plus court », « plus long », « en 1 h », « depuis Annecy ». Null si ce n'est pas une relance ou s'il n'y a rien à reprendre.
     */
    /** La demande renvoie-t-elle à la proposition précédente du fil ? (« ce parcours », « la même chose », relance courte) */
    fun refersToPrevious(original: String): Boolean = Regex("\\b(?:ce parcours|cette boucle|ce trajet|ce trek|ces etapes|cette sortie|variante|la meme chose|le meme|la meme|plus court|plus long|plus courte|plus longue|en velo|a velo)\\b")
        .containsMatchIn(flat(original))

    fun followUp(original: String, previous: Call?): Call? {
        previous ?: return null
        val clean = flat(original)
        if (clean.length > 120 || previous.tool == "trouver_lieux" && !Regex("\\b(?:plus loin|plus large|plus pres)\\b").containsMatchIn(clean)) return null
        val args = previous.arguments.toMutableMap()
        var changed = false
        fun set(k: String, v: kotlinx.serialization.json.JsonElement) { args[k] = v; changed = true }
        when {
            Regex("\\b(?:velo|vtt|gravel)\\b").containsMatchIn(clean) -> set("pratique", kotlinx.serialization.json.JsonPrimitive("velo"))
            Regex("\\b(?:a pied|en courant|course|footing)\\b").containsMatchIn(clean) -> set("pratique", kotlinx.serialization.json.JsonPrimitive("course"))
            Regex("\\b(?:rando|randonnee|marche|en marchant)\\b").containsMatchIn(clean) -> set("pratique", kotlinx.serialization.json.JsonPrimitive("randonnee"))
            Regex("\\btrail\\b").containsMatchIn(clean) -> set("pratique", kotlinx.serialization.json.JsonPrimitive("trail"))
        }
        fun scale(k: String, f: Double) = (args[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull()?.let { set(k, kotlinx.serialization.json.JsonPrimitive(Math.round(it * f * 10) / 10.0)) }
        when {
            Regex("\\b(?:plus court|moins long|moins loin|plus courte|plus courtes)\\b").containsMatchIn(clean) -> { scale("distance_km", .7); scale("duree_min", .7); scale("km_par_jour", .75) }
            Regex("\\b(?:plus long|plus loin|plus longue|plus longues)\\b").containsMatchIn(clean) -> { scale("distance_km", 1.4); scale("duree_min", 1.4); scale("km_par_jour", 1.3) }
            Regex("\\b(?:plus large|plus pres)\\b").containsMatchIn(clean) && previous.tool == "trouver_lieux" ->
                set("rayon_km", kotlinx.serialization.json.JsonPrimitive(if (clean.contains("large") || clean.contains("loin")) 15 else 2))
        }
        Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:km|kilometres?)\\b").find(clean)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
            ?.takeIf { previous.tool == "calculer_itineraire" }?.let { args.remove("duree_min"); set("distance_km", kotlinx.serialization.json.JsonPrimitive(it)) }
        Regex("(\\d+)\\s*(?:min|minutes)\\b").find(clean)?.groupValues?.get(1)?.toDoubleOrNull()
            ?.takeIf { previous.tool == "calculer_itineraire" }?.let { args.remove("distance_km"); set("duree_min", kotlinx.serialization.json.JsonPrimitive(it)) }
        place(original, clean)?.takeIf { Regex("\\b(?:depuis|au depart de|plutot)\\b").containsMatchIn(clean) || it == "ma position" }
            ?.let { set(if (previous.tool == "trouver_lieux") "autour_de" else "depart", kotlinx.serialization.json.JsonPrimitive(it)) }
        if (!changed || !(Regex("^(?:et|plutot|plus|moins|en|a|depuis|sinon|pareil|meme|la meme|le meme|et si|version)\\b").containsMatchIn(clean) ||
                refersToPrevious(original))) return null
        return Call(previous.tool, JsonObject(args))
    }

    /** Le texte d'un outil, rendu lisible sans modèle : sans les consignes adressées au modèle. */
    fun answerFr(toolText: String): String = toolText.lines()
        .filterNot { l -> listOf("Compare et dis-le", "ne cite AUCUN lieu", "propose la météo", "Utilise preparer_trek", "Cherche un lieu de ce pays")
            .any { l.contains(it) } }
        .joinToString("\n").replace(Regex("\\s*Dates connues : propose la météo de chaque jour\\."), "").trim()
}
