package com.programmesport.anatomy

import com.programmesport.Pack

/**
 * Écarts entre l'anatomie V2 d'un exercice et les zones legacy du catalogue de Work.
 *
 * Seul le sens qui compte pour la sécurité est retenu : une articulation que le mouvement
 * mobilise selon V2, mais dont la zone legacy manque à `Exercise.zones`. Avec une douleur
 * déclarée dans cette zone, `BodyLocation.affects` ne signalera pas l'exercice. Le moteur V2 ne
 * corrige rien de lui-même : il rapporte, Work décide (catalogue et restrictions lui appartiennent).
 * L'autre sens (zone du catalogue sans articulation V2) est plus prudent que nécessaire et reste
 * sans effet indésirable ; il n'est que compté.
 */
object CatalogueDiscrepancies {
    data class Discrepancy(val exerciseId: String, val missingZone: String, val joints: List<StructureId>) {
        fun line() = "$exerciseId|$missingZone|${joints.joinToString(" ") { it.key }}"
    }

    fun compute(anatomy: AnatomyV2, pack: Pack): List<Discrepancy> =
        pack.exercises.flatMap { ex ->
            val ea = anatomy.exercises[ex.id] ?: return@flatMap emptyList()
            ea.joints.groupBy { anatomy.taxonomy[it].legacyZone }
                .filterKeys { it !in ex.zones }
                .map { (zone, joints) -> Discrepancy(ex.id, zone, joints.sortedBy { it.value }) }
        }.sortedWith(compareBy({ it.exerciseId }, { it.missingZone }))

    /** Nombre de zones du catalogue qu'aucune articulation V2 ne justifie (sens prudent, sans risque). */
    fun overListedCount(anatomy: AnatomyV2, pack: Pack): Int =
        pack.exercises.sumOf { ex -> (ex.zones - anatomy.exercises.legacyJointZones(ex.id)).size }
}
