package com.programmesport.anatomy

import com.programmesport.BodyLocation
import com.programmesport.Exercise
import com.programmesport.Pain

/**
 * Pont exact entre la localisation legacy de Work (`BodyLocation` : 19 zones, 4 côtés, 2 vues) et
 * la sélection V2. Il garantit que l'adoption du moteur V2 ne change **aucune** restriction
 * d'exercice : la décision reste `BodyLocation.affects` appliquée aux zones legacy.
 */
object LegacyBodyBridge {
    /** Zone legacy → région(s) V2. « dos » ne dit pas la hauteur : les deux régions, signalé imprécis. */
    private val regionsByZone: Map<String, List<String>> = mapOf(
        "epaule" to listOf("shoulder"),
        "coude" to listOf("elbow"),
        "poignet" to listOf("wrist_hand"),
        "dos" to listOf("upper_back", "lower_back"),
        "hanche" to listOf("hip"),
        "genou" to listOf("knee"),
        "cheville" to listOf("ankle_foot"),
        "cuisse" to listOf("thigh_front"),
        "adducteurs" to listOf("thigh_inner"),
        "ischios" to listOf("thigh_back"),
        "fessiers" to listOf("glute"),
        "mollet" to listOf("calf"),
        "tibia" to listOf("shin"),
        "thorax" to listOf("chest"),
        "abdos" to listOf("abdomen"),
        "nuque" to listOf("neck"),
        "bras" to listOf("upper_arm"),
        "avant_bras" to listOf("forearm"),
    )

    /** Zones médianes en V2 mais latéralisées dans l'ancienne saisie (« dos gauche »). */
    private val sidedVariant: Map<String, List<String>> = mapOf(
        "dos" to listOf("scapula", "lower_back_side"),
        "abdos" to listOf("flank"),
        "nuque" to listOf("neck_side"),
    )

    data class Imported(
        val selection: AnatomySelection,
        /** Faux si la saisie legacy ne permettait pas de savoir précisément où (« dos », côté « central » sur un genou…). */
        val precise: Boolean,
        /** Vrai pour « other » ou une zone inconnue : la restriction legacy suspend les propositions, comme aujourd'hui. */
        val unlocalized: Boolean,
    ) {
        override fun toString() = "Imported(${selection.sites.size} zones, precise=$precise, unlocalized=$unlocalized)"
    }

    fun fromPain(taxonomy: AnatomyTaxonomy, pain: Pain): Imported = fromLegacy(taxonomy, pain.zone, pain.side)

    fun fromLegacy(taxonomy: AnatomyTaxonomy, zone: String, side: String): Imported {
        val regions = regionsByZone[zone] ?: return Imported(AnatomySelection.EMPTY, precise = false, unlocalized = true)
        val sided = side == "gauche" || side == "droit"
        val sides = when (side) {
            "gauche" -> listOf(BodySide.LEFT)
            "droit" -> listOf(BodySide.RIGHT)
            else -> listOf(BodySide.LEFT, BodySide.RIGHT)
        }
        val keys = if (sided && zone in sidedVariant) sidedVariant.getValue(zone) else regions
        val sites = keys.map { StructureId.region(it) }.flatMap { id ->
            if (taxonomy[id].paired) sides.map { BodySite(id, it) } else listOf(BodySite(id, BodySide.MIDLINE))
        }
        val paired = keys.all { taxonomy[StructureId.region(it)].paired }
        // « central » ou « les deux » sur une zone paire : les deux côtés, mais l'endroit exact n'est pas connu.
        val precise = regions.size == 1 && (sided || !paired || side == "bilateral") && !(sided && zone == "dos")
        return Imported(AnatomySelection.of(taxonomy, *sites.toTypedArray()), precise, unlocalized = false)
    }

    /** Toutes les zones legacy que représente la sélection (structures et parties de groupe). */
    fun legacyZones(taxonomy: AnatomyTaxonomy, selection: AnatomySelection): Set<String> =
        selection.structures.flatMap { taxonomy.legacyZones(it) }.toSet()

    /**
     * La règle de Work, inchangée : un exercice est concerné si l'une des zones legacy de la
     * sélection l'est selon `BodyLocation.affects` sur `Exercise.zones` du catalogue.
     */
    fun affects(taxonomy: AnatomyTaxonomy, selection: AnatomySelection, exercise: Exercise): Boolean =
        legacyZones(taxonomy, selection).any { BodyLocation.affects(it, exercise.zones) }

    data class LegacyLocation(val zone: String, val side: String, val view: String, val coversWholeSelection: Boolean)

    /**
     * Projection sur les champs actuels de `Pain` (zone, côté, vue) du site principal (le premier de
     * la tête aux pieds). `coversWholeSelection` faux signale à Work qu'il faut aussi persister les
     * sites encodés : une seule zone legacy ne peut pas représenter une sélection multiple.
     */
    fun primaryLegacy(taxonomy: AnatomyTaxonomy, selection: AnatomySelection): LegacyLocation? {
        if (selection.isEmpty) return null
        val order = taxonomy.structures.withIndex().associate { it.value.id to it.index }
        val first = selection.sites.minWith(compareBy({ order.getValue(taxonomy.broadRegionOf(it.structure)) }, { order.getValue(it.structure) }))
        val zone = taxonomy[first.structure].legacyZone
        val sameZone = selection.sites.filter { taxonomy[it.structure].legacyZone == zone }
        val sides = sameZone.map { it.side }.toSet()
        val side = when {
            BodySide.LEFT in sides && BodySide.RIGHT in sides -> "bilateral"
            sides == setOf(BodySide.LEFT) -> "gauche"
            sides == setOf(BodySide.RIGHT) -> "droit"
            else -> "central"
        }
        val covers = selection.sites.all { taxonomy[it.structure].legacyZone == zone }
        return LegacyLocation(zone, side, BodyLocation.preferredView(zone), covers)
    }

    /** Les 19 clés de `BodyLocation.zones` : contrôle d'alignement avec le fichier réel de Work. */
    fun workZones(): Set<String> = BodyLocation.zones.keys
}
