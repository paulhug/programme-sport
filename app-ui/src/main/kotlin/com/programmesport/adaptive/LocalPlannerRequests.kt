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

    /** Le texte d'un outil, rendu lisible sans modèle : sans les consignes adressées au modèle. */
    fun answerFr(toolText: String): String = toolText.lines()
        .filterNot { l -> listOf("Compare et dis-le", "ne cite AUCUN lieu", "propose la météo", "Utilise preparer_trek", "Cherche un lieu de ce pays")
            .any { l.contains(it) } }
        .joinToString("\n").replace(Regex("\\s*Dates connues : propose la météo de chaque jour\\."), "").trim()
}
