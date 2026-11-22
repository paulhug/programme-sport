package com.programmesport.experience.body

import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.LegacyBodyBridge
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.StructureId
import com.programmesport.cerveau.RegionAtlas
import com.programmesport.cerveau.RegionState
import com.programmesport.cerveau.RegionalLoadModel
import com.programmesport.cerveau.Recovery
import com.programmesport.EvidenceStatus
import com.programmesport.experience.copilot.SelfWorld

/**
 * La taxonomie anatomique réelle, vue par le cerveau de coaching (docs/CERVEAU-COACHING.md §2).
 * Régions larges de la taxonomie ; part d'un exercice = rôle le plus fort d'un de ses muscles
 * dans la région (principal 1, secondaire ½, stabilisateur ¼ : la convention du Corps numérique).
 * Pur et immuable.
 */
class AnatomyRegionAtlas(private val catalog: ExerciseAnatomyCatalog) : RegionAtlas {
    private val taxonomy = catalog.taxonomy

    override val regions: List<String> = taxonomy.broadRegions.map { it.id.value }.sorted()

    private fun broad(id: StructureId): String? = runCatching { taxonomy.broadRegionOf(id).value }.getOrNull()

    private val sharesByExercise: Map<String, Map<String, Double>> = catalog.exerciseIds.associateWith { id ->
        catalog[id]!!.muscles.entries.mapNotNull { (muscle, role) -> broad(muscle)?.let { it to weight(role) } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.max() }.toSortedMap()
    }

    private val touchedByExercise: Map<String, Set<String>> = catalog.exerciseIds.associateWith { id ->
        sharesByExercise.getValue(id).keys + catalog[id]!!.joints.mapNotNull(::broad)
    }

    override fun shares(exerciseId: String): Map<String, Double>? = sharesByExercise[exerciseId]

    override fun touches(exerciseId: String): Set<String>? = touchedByExercise[exerciseId]

    /** Identifiant anatomique stocké, sinon zone historique de `BodyLocation`. « Autre » ou inconnu : `null`. */
    override fun painRegions(zone: String): Set<String>? {
        taxonomy.resolveStored(zone)?.let { id -> return broad(id)?.let(::setOf) }
        val imported = LegacyBodyBridge.fromLegacy(taxonomy, zone, "bilateral")
        if (imported.unlocalized) return null
        return imported.selection.structures.mapNotNull(::broad).toSet().takeIf { it.isNotEmpty() }
    }

    override fun nameFr(region: String): String =
        runCatching { taxonomy.find(StructureId(region)) }.getOrNull()?.let { it.commonFr ?: it.labelFr } ?: region

    companion object {
        fun weight(role: MuscleRole): Double = when (role) { MuscleRole.PRIMARY -> 1.0; MuscleRole.SECONDARY -> .5; MuscleRole.STABILIZER -> .25 }
    }
}

/**
 * Le plus petit branchement du cerveau dans l'expérience : l'état de récupération estimé d'une
 * région, lu depuis les activités réalisées du journal. Rien n'est écrit ; rien n'est mesuré.
 */
object RegionCoaching {
    /** `null` tant que le journal réalisé ne contient rien sur la région : aucune phrase n'est inventée. */
    fun state(w: SelfWorld, regionId: String): RegionState? {
        val catalog = w.anatomy ?: return null
        val atlas = AnatomyRegionAtlas(catalog)
        if (regionId !in atlas.regions) return null
        val ledger = RegionalLoadModel.ledger(w.activities, atlas, w.now, w.zone)
        if (ledger.of(regionId).isEmpty()) return null
        return RegionalLoadModel.state(ledger, atlas, regionId)
    }

    fun lineFr(state: RegionState): String = "Récupération estimée : " + when (state.recovery) {
        Recovery.DISPONIBLE -> "disponible"
        Recovery.EN_RECUPERATION -> "en cours"
        Recovery.CHARGEE -> "encore chargée"
    } + if (state.status == EvidenceStatus.INSUFFISANT) " (peu de séances)" else ""
}
