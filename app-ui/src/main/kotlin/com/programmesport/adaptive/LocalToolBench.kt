package com.programmesport.adaptive

import kotlinx.serialization.json.jsonPrimitive

/**
 * « Comparer les modèles locaux » : 20 demandes d'outil reprises du banc réel du 19/11, jouées sur le modèle du téléphone
 * avec le catalogue de [LocalToolRouter]. Chaque cas attend un outil et des arguments clés ; le score est calculé ici.
 */
internal object LocalToolBench {
    data class Case(val text: String, val tool: String, val expect: Map<String, String>)
    data class Score(val modelId: String, val validJson: Int, val rightTool: Int, val rightArgs: Int, val total: Int,
        val medianTokensPerSecond: Double?, val medianFirstTokenMs: Long?, val peakPssMb: Long)

    val CASES = listOf(
        Case("Un parcours de 10 km à Lille", "calculer_itineraire", mapOf("depart" to "lille", "distance_km" to "10")),
        Case("Propose-moi 10 km depuis ma position", "calculer_itineraire", mapOf("depart" to "ma position", "distance_km" to "10")),
        Case("Trouve-moi un lieu pour du fractionné près de moi", "trouver_lieux", mapOf("categorie" to "piste", "autour_de" to "ma position")),
        Case("Où faire du fractionné à Lille ?", "trouver_lieux", mapOf("categorie" to "piste", "autour_de" to "lille")),
        Case("Une boucle vélo de 40 km depuis Annecy", "calculer_itineraire", mapOf("depart" to "annecy", "distance_km" to "40", "pratique" to "velo")),
        Case("Un trail de 15 km depuis Chamonix", "calculer_itineraire", mapOf("depart" to "chamonix", "distance_km" to "15", "pratique" to "trail")),
        Case("Trek de Ceillac à Briançon en 3 jours", "preparer_trek", mapOf("depart" to "ceillac", "arrivee" to "brian", "jours" to "3")),
        Case("Strasbourg à Kehl en courant", "calculer_itineraire", mapOf("depart" to "strasbourg", "arrivee" to "kehl")),
        Case("Des agrès de street workout près de Bercy à Paris", "trouver_lieux", mapOf("categorie" to "agres")),
        Case("Un parc pour courir à Berlin", "trouver_lieux", mapOf("categorie" to "parc", "autour_de" to "berlin")),
        Case("Une rando de 12 km autour de Cortina d'Ampezzo", "calculer_itineraire", mapOf("depart" to "cortina", "distance_km" to "12")),
        Case("Un parcours de 45 minutes depuis Annecy", "calculer_itineraire", mapOf("depart" to "annecy", "duree_min" to "45")),
        Case("Quelle météo demain à Chamonix ?", "meteo", mapOf("lieu" to "chamonix")),
        Case("Un point d'eau près de moi", "trouver_lieux", mapOf("categorie" to "point_eau", "autour_de" to "ma position")),
        Case("Un stade d'athlétisme à Lyon", "trouver_lieux", mapOf("categorie" to "piste", "autour_de" to "lyon")),
        Case("Une forêt pour courir près de Lille", "trouver_lieux", mapOf("categorie" to "foret", "autour_de" to "lille")),
        Case("Un refuge près de Ceillac", "trouver_lieux", mapOf("categorie" to "hebergement", "autour_de" to "ceillac")),
        Case("Un parcours de 5 km à Sydney", "calculer_itineraire", mapOf("depart" to "sydney", "distance_km" to "5")),
        Case("Bikepacking de Lille à Bruges en 2 jours", "preparer_trek", mapOf("depart" to "lille", "arrivee" to "bruges", "jours" to "2")),
        Case("Va-t-il pleuvoir à Annecy ce week-end ?", "meteo", mapOf("lieu" to "annecy")),
    )

    /** (JSON valide, bon outil, arguments clés justes) pour une sortie brute du modèle. */
    fun grade(case: Case, output: String): Triple<Boolean, Boolean, Boolean> {
        val call = LocalToolRouter.parse(output) ?: return Triple(output.contains("{") && output.contains("\"outil\""), false, false)
        val right = call.tool == case.tool
        val args = right && case.expect.all { (k, v) ->
            val got = call.arguments[k]?.jsonPrimitive?.content?.lowercase() ?: return@all false
            got.contains(v) || got.toDoubleOrNull()?.let { n -> v.toDoubleOrNull()?.let { kotlin.math.abs(it - n) < .01 } } == true
        }
        return Triple(true, right, args)
    }

    fun systemPrompt(): String = LocalToolRouter.catalog()
}
