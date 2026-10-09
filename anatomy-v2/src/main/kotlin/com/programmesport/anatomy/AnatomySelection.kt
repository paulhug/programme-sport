package com.programmesport.anatomy

/** Règles de latéralité communes à la géométrie, à la sélection et au pont legacy. */
object AnatomySites {
    fun isCompatible(taxonomy: AnatomyTaxonomy, site: BodySite): Boolean {
        val s = taxonomy.find(site.structure) ?: return false
        return if (s.paired) site.side != BodySide.MIDLINE else site.side == BodySide.MIDLINE
    }

    fun requireCompatible(taxonomy: AnatomyTaxonomy, site: BodySite) {
        require(isCompatible(taxonomy, site)) { "Côté ${site.side} incompatible avec ${site.structure}" }
    }

    /**
     * Le site `target` avec le côté d'origine quand c'est possible : une structure paire projetée sur
     * une région médiane devient médiane (le mollet gauche → la jambe gauche, mais l'érecteur gauche
     * → le bas du dos). L'inverse n'existe pas dans la taxonomie (vérifié par test).
     */
    fun withLaterality(taxonomy: AnatomyTaxonomy, target: StructureId, side: BodySide): BodySite {
        val s = taxonomy[target]
        val resolved = when {
            !s.paired -> BodySide.MIDLINE
            side == BodySide.MIDLINE -> throw IllegalArgumentException("$target est pair : un côté est requis")
            else -> side
        }
        return BodySite(target, resolved)
    }

    /** « Mollet, côté gauche » — forme neutre qui reste juste pour tout genre et tout nombre. */
    fun describe(taxonomy: AnatomyTaxonomy, site: BodySite): String {
        val label = taxonomy[site.structure].let { it.commonFr ?: it.labelFr }
        return when (site.side) {
            BodySide.MIDLINE -> label
            BodySide.LEFT -> "$label, côté gauche"
            BodySide.RIGHT -> "$label, côté droit"
        }
    }
}

/**
 * Sélection multi-zone immuable. Une sélection peut mêler granularités (une région et un muscle)
 * et côtés ; elle ne déduit rien (choisir le mollet gauche ne sélectionne pas la cheville).
 *
 * Encodage stable : sites triés, séparés par des virgules (`muscle:soleus@L,region:knee@R`).
 */
class AnatomySelection private constructor(val sites: Set<BodySite>) {
    init {
        require(sites.size <= MAX_SITES) { "Sélection limitée à $MAX_SITES zones" }
    }

    val isEmpty get() = sites.isEmpty()
    val structures: Set<StructureId> get() = sites.map { it.structure }.toSet()

    operator fun contains(site: BodySite) = site in sites

    fun plus(site: BodySite): AnatomySelection = AnatomySelection(sites + site)

    fun minus(site: BodySite): AnatomySelection = AnatomySelection(sites - site)

    fun toggle(site: BodySite): AnatomySelection = if (site in sites) minus(site) else plus(site)

    /** Les deux côtés d'une structure paire (« les deux genoux »). */
    fun bothSides(taxonomy: AnatomyTaxonomy, structure: StructureId): AnatomySelection {
        require(taxonomy[structure].paired) { "$structure n'a pas de côté" }
        return AnatomySelection(sites + BodySite(structure, BodySide.LEFT) + BodySite(structure, BodySide.RIGHT))
    }

    fun encode(): String = sites.map { it.encode() }.sorted().joinToString(",")

    /**
     * Description lisible, de la tête aux pieds : « Mollet des deux côtés, bas du dos et
     * arrière de la cuisse, côté gauche ».
     */
    fun describeFr(taxonomy: AnatomyTaxonomy): String {
        if (sites.isEmpty()) return "Aucune zone choisie"
        val order = taxonomy.structures.withIndex().associate { it.value.id to it.index }
        val regionOrder = { id: StructureId -> order.getValue(taxonomy.broadRegionOf(id)) }
        val parts = sites.groupBy { it.structure }
            .entries.sortedWith(compareBy({ regionOrder(it.key) }, { order.getValue(it.key) }))
            .map { (structure, list) ->
                val s = taxonomy[structure]
                val label = s.commonFr ?: s.labelFr
                val sides = list.map { it.side }.toSet()
                when {
                    !s.paired -> label
                    sides.size == 2 -> "$label des deux côtés"
                    sides.single() == BodySide.LEFT -> "$label, côté gauche"
                    else -> "$label, côté droit"
                }
            }
        val lowered = parts.mapIndexed { i, p -> if (i == 0) p else p.replaceFirstChar { it.lowercase() } }
        val text = if (lowered.size == 1) lowered.single() else lowered.dropLast(1).joinToString(", ") + " et " + lowered.last()
        return text.replaceFirstChar { it.uppercase() }
    }

    override fun equals(other: Any?) = other is AnatomySelection && other.sites == sites
    override fun hashCode() = sites.hashCode()

    /** Ne journalise jamais une localisation de symptôme. */
    override fun toString() = "AnatomySelection(${sites.size} zones)"

    data class Decoded(val selection: AnatomySelection, val rejected: List<String>)

    companion object {
        const val MAX_SITES = 24
        val EMPTY = AnatomySelection(emptySet())

        fun of(taxonomy: AnatomyTaxonomy, vararg sites: BodySite): AnatomySelection {
            sites.forEach { AnatomySites.requireCompatible(taxonomy, it) }
            return AnatomySelection(sites.toSet())
        }

        /** Lecture tolérante : ce qui est reconnu est gardé, le reste est rendu à part, rien n'est deviné. */
        fun decode(text: String, taxonomy: AnatomyTaxonomy): Decoded {
            val accepted = mutableSetOf<BodySite>()
            val rejected = mutableListOf<String>()
            text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
                val raw = BodySite.decode(token)
                val id = raw?.let { taxonomy.resolveStored(it.structure.value) }
                val site = if (raw != null && id != null) BodySite(id, raw.side) else null
                if (site != null && AnatomySites.isCompatible(taxonomy, site) && accepted.size < MAX_SITES) accepted += site else rejected += token
            }
            return Decoded(AnatomySelection(accepted), rejected)
        }
    }
}
