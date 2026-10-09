package com.programmesport.experience.pedagogy

import com.programmesport.Exercise
import com.programmesport.Pack

/**
 * Méthode pédagogique généralisable (contrat PEDAGOGY-2027).
 *
 * Trois niveaux, un seul format de fiche :
 * - **Guide complet 2027** : consignes ancrées sur une posture dessinée et vérifiée, explorateur
 *   interactif (5 aujourd'hui, `exercise-visual-2027`).
 * - **Fiche essentielle 2027** : installation, geste, repères, respiration, erreurs et corrections,
 *   sensations, quand s'arrêter, plus facile / plus difficile — rédigée exercice par exercice.
 * - **Fiche du catalogue** : la technique du catalogue, présentée dans le même ordre ; c'est le
 *   plancher, jamais caché.
 *
 * Ordre de rédaction : **prescrit** (modèles de séance et tests du catalogue) → **complexe**
 * (au moins trois articulations, ou bras au-dessus de la tête) → **chargé** (barre, haltères,
 * kettlebell, machines guidées, poulies, traîneau, balles lestées) → **sujet aux erreurs** (impact,
 * bras au-dessus de la tête, dos sollicité sous charge) → le reste.
 */
enum class PedagogyTier(val labelFr: String) {
    FULL("Guide complet 2027"),
    ESSENTIAL("Fiche essentielle 2027"),
    CATALOGUE("Fiche du catalogue"),
}

data class PedagogyEntry(
    val exercise: Exercise,
    val tier: PedagogyTier,
    val prescribed: Boolean,
    val complex: Boolean,
    val loaded: Boolean,
    val errorProne: Boolean,
    val priority: Int,
) {
    val reasonsFr: List<String> get() = listOfNotNull(
        "prescrit par les séances ou les tests".takeIf { prescribed }, "geste complexe".takeIf { complex },
        "chargé".takeIf { loaded }, "sujet aux erreurs".takeIf { errorProne },
    )
}

data class PedagogyCoverage(val entries: List<PedagogyEntry>) {
    fun count(tier: PedagogyTier) = entries.count { it.tier == tier }
    /** Exercices prescrits encore sans fiche essentielle ni guide complet (doit rester vide). */
    val prescribedOnCatalogue: List<PedagogyEntry> get() = entries.filter { it.prescribed && it.tier == PedagogyTier.CATALOGUE }
    /** Les prochains exercices à rédiger, dans l'ordre de la méthode. */
    fun next(n: Int): List<PedagogyEntry> = entries.filter { it.tier == PedagogyTier.CATALOGUE }.take(n)
    val summaryFr: String get() =
        "${count(PedagogyTier.FULL)} guides complets · ${count(PedagogyTier.ESSENTIAL)} fiches essentielles · " +
            "${count(PedagogyTier.CATALOGUE)} fiches du catalogue sur ${entries.size} exercices"
}

object PedagogyPlan {
    val LOADED_EQUIPMENT = setOf(
        "bar20", "ez", "dumbbells", "single_db", "kettlebell", "rack", "trapbar", "landmine", "cable", "dual_cable", "smith",
        "sled", "wallball", "slam_ball", "hack_machine", "leg_press_machine", "chest_press_machine", "lat_machine",
        "leg_curl_machine", "leg_extension_machine", "lying_curl_machine", "calf_machine", "pecdeck_machine", "shoulder_machine",
        "abduction_machine", "adduction_machine", "preacher", "neutral_bar",
    )

    /** Exercices réellement prescrits par le catalogue : modèles de séance et tests guidés. */
    fun prescribed(pack: Pack): Set<String> =
        pack.templates.flatMap { p -> p.steps.map { it.exercise } }.toSet() + pack.tests.mapNotNull { it.guided?.exercise }

    fun complex(e: Exercise) = e.zones.size >= 3 || e.overhead
    fun loaded(e: Exercise) = e.equipment.any { it in LOADED_EQUIPMENT }
    fun errorProne(e: Exercise) = e.impact || e.overhead || ("dos" in e.zones && loaded(e))

    fun priority(e: Exercise, prescribed: Set<String>): Int =
        (if (e.id in prescribed) 1000 else 0) + (if (complex(e)) 300 else 0) + (if (loaded(e)) 200 else 0) + (if (errorProne(e)) 100 else 0)

    fun tier(id: String, fullGuides: Set<String>, essentials: Set<String>) = when (id) {
        in fullGuides -> PedagogyTier.FULL
        in essentials -> PedagogyTier.ESSENTIAL
        else -> PedagogyTier.CATALOGUE
    }

    fun coverage(pack: Pack, fullGuides: Set<String>, essentials: Set<String> = EssentialGuides.IDS.toSet()): PedagogyCoverage {
        val prescribed = prescribed(pack)
        return PedagogyCoverage(pack.exercises.map { e ->
            PedagogyEntry(e, tier(e.id, fullGuides, essentials), e.id in prescribed, complex(e), loaded(e), errorProne(e), priority(e, prescribed))
        }.sortedWith(compareByDescending<PedagogyEntry> { it.priority }.thenBy { it.exercise.id }))
    }
}
