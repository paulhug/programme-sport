package com.programmesport.experience.pedagogy

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Fiche essentielle 2027 : de quoi exécuter seul un exercice qui n'a pas (encore) de guide complet
 * illustré. Données (JSON, une ressource par exercice, `resources/pedagogy/<exerciseId>.json`), même
 * schéma pour tout le catalogue. Contrat PEDAGOGY-2027.
 *
 * Ce que la fiche ne fait jamais : prescrire (séries, répétitions, charges, allures et repos sont ceux
 * de la séance), promettre un effet médical, attribuer une consigne à une personne ou une marque.
 * Provenance : synthèse de repères d'entraînement usuels, **non relue par un professionnel** — la
 * fiche le dit.
 */
@Serializable
data class EssentialGuide(
    val schema: Int,
    /** Identifiant du catalogue (`content/base-fr.json`). */
    val exerciseId: String,
    /** À quoi sert l'exercice, en une phrase. */
    val purposeFr: String,
    /** Installation, dans l'ordre (2 à 4 étapes). */
    val setup: List<String>,
    /** Le geste, dans l'ordre (2 à 5 étapes). */
    val execution: List<String>,
    /** Respiration propre à CE geste. */
    val breathingFr: String,
    /** Rythme par défaut quand la séance n'en prescrit pas ; `null` si sans objet (maintien, marche…). */
    val tempoFr: String? = null,
    /** Points à vérifier pendant le geste (2 à 4). */
    val keyPoints: List<String>,
    /** Erreurs fréquentes et leur correction (2 à 4). */
    val errors: List<EssentialError>,
    /** Où l'effort doit se sentir. */
    val feelFr: String,
    /** Quand s'arrêter ou adapter. */
    val stopFr: String,
    val easierFr: String,
    val harderFr: String,
    val provenance: String,
    /**
     * Geste à apprendre accompagné (à vide ou très léger) avant toute charge ou tout chrono. Vrai
     * au moins quand le catalogue le demande : une fiche ne retire jamais cette prudence.
     */
    val coached: Boolean = false,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = false }
        fun parse(text: String): EssentialGuide = json.decodeFromString(serializer(), text)
    }
}

@Serializable
data class EssentialError(val errorFr: String, val fixFr: String)

/** Fiches essentielles embarquées, chargées à la demande, une fois. */
object EssentialGuides {
    const val PROVENANCE = "Synthèse de repères d’entraînement usuels (Programme Sport, 2026-10), non relue par un professionnel."

    /** Index des fiches (`resources/pedagogy/index.txt`, un identifiant par ligne). */
    val IDS: List<String> by lazy {
        EssentialGuides::class.java.getResourceAsStream("/pedagogy/index.txt")?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() && !it.startsWith("#") }.orEmpty()
    }

    private val cache = java.util.concurrent.ConcurrentHashMap<String, EssentialGuide>()

    fun of(exerciseId: String): EssentialGuide? {
        if (exerciseId !in IDS) return null
        return cache.getOrPut(exerciseId) {
            val text = requireNotNull(EssentialGuides::class.java.getResourceAsStream("/pedagogy/$exerciseId.json")) { "Fiche essentielle absente : $exerciseId" }
                .use { it.readBytes().toString(Charsets.UTF_8) }
            EssentialGuide.parse(text)
        }
    }
}
