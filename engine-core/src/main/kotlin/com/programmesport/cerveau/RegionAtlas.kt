package com.programmesport.cerveau

/**
 * Ce que le cerveau de coaching demande à la taxonomie anatomique (docs/CERVEAU-COACHING.md §2).
 *
 * `engine-core` ne dépend pas d'`anatomy-v2` : l'adaptateur vers le catalogue réel vit dans
 * `experience-2027` (`AnatomyRegionAtlas`). Une implémentation doit être pure et stable : le
 * même identifiant rend toujours la même réponse.
 */
interface RegionAtlas {
    /** Identifiants stables des régions, sans doublon. */
    val regions: List<String>

    /**
     * Part de chaque région dans un exercice (ou un sport) : 1 principal, 0,5 secondaire,
     * 0,25 stabilisateur. `null` : aucune correspondance anatomique connue — la dose reste
     * non localisée, jamais répartie au hasard.
     */
    fun shares(exerciseId: String): Map<String, Double>?

    /**
     * Régions qu'un exercice met en jeu au sens de la douleur : celles de ses muscles et celles
     * des articulations qu'il charge. Une douleur de genou concerne un squat même si aucun muscle
     * « du genou » n'existe. `null` : exercice inconnu.
     */
    fun touches(exerciseId: String): Set<String>? = shares(exerciseId)?.keys

    /**
     * Régions rattachées à une zone de douleur déclarée. `null` : zone non reconnue — le
     * cerveau tient alors toutes les régions pour douloureuses.
     */
    fun painRegions(zone: String): Set<String>?

    fun nameFr(region: String): String
}

/** Atlas porté par des données : tests, et tout appelant qui a déjà ses correspondances. */
class MapRegionAtlas(
    private val exerciseShares: Map<String, Map<String, Double>>,
    private val painZones: Map<String, Set<String>> = emptyMap(),
    private val names: Map<String, String> = emptyMap(),
    extraRegions: Collection<String> = emptyList(),
    /** Régions des articulations chargées par un exercice, en plus de celles de ses muscles. */
    private val joints: Map<String, Set<String>> = emptyMap(),
) : RegionAtlas {
    init {
        exerciseShares.forEach { (exercise, shares) ->
            require(shares.values.all { it.isFinite() && it > 0.0 && it <= 1.0 }) { "$exercise : part hors de ]0 ; 1]" }
        }
    }

    override val regions: List<String> =
        (exerciseShares.values.flatMap { it.keys } + painZones.values.flatten() + joints.values.flatten() + extraRegions).distinct().sorted()

    override fun shares(exerciseId: String): Map<String, Double>? = exerciseShares[exerciseId]

    override fun touches(exerciseId: String): Set<String>? = exerciseShares[exerciseId]?.let { it.keys + joints[exerciseId].orEmpty() }

    override fun painRegions(zone: String): Set<String>? = painZones[zone]

    override fun nameFr(region: String): String = names[region] ?: region
}
