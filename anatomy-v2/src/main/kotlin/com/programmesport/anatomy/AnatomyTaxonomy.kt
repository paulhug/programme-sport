package com.programmesport.anatomy

/**
 * Index immuable de la taxonomie : recherche, hiérarchie des régions, groupes musculaires,
 * structures contenues dans une région. Thread-safe (aucun état mutable après construction).
 */
class AnatomyTaxonomy(val structures: List<AnatomyStructure>) {
    private val byId: Map<StructureId, AnatomyStructure> = structures.associateBy { it.id }
    private val byLegacyReplace: Map<String, StructureId> =
        structures.flatMap { s -> s.replaces.map { it to s.id } }.toMap()
    private val partsByGroup: Map<StructureId, List<AnatomyStructure>> =
        structures.filter { it.group != null }.groupBy { it.group!! }
    private val childrenByRegion: Map<StructureId, List<AnatomyStructure>> =
        structures.filter { it.kind == StructureKind.REGION && it.regionLevel == RegionLevel.FINE }.groupBy { it.region }
    private val containedByRegion: Map<StructureId, List<AnatomyStructure>> =
        structures.filter { it.kind != StructureKind.REGION }.groupBy { it.region }

    init {
        val problems = validate()
        require(problems.isEmpty()) { "Taxonomie anatomique invalide : " + problems.joinToString("; ") }
    }

    operator fun get(id: StructureId): AnatomyStructure =
        byId[id] ?: throw NoSuchElementException("Structure inconnue : $id")

    fun find(id: StructureId): AnatomyStructure? = byId[id]

    /** Lit une valeur stockée, y compris un identifiant remplacé (jamais de renommage silencieux). */
    fun resolveStored(value: String): StructureId? {
        if (!StructureId.PATTERN.matches(value)) return null
        val id = StructureId(value)
        return if (id in byId) id else byLegacyReplace[value]
    }

    fun contains(id: StructureId) = id in byId

    val regions: List<AnatomyStructure> get() = structures.filter { it.kind == StructureKind.REGION }
    val broadRegions: List<AnatomyStructure> get() = regions.filter { it.regionLevel == RegionLevel.BROAD }

    /** Parties d'un groupe musculaire (`muscle:quadriceps` → vastes, droit fémoral). */
    fun parts(group: StructureId): List<AnatomyStructure> = partsByGroup[group].orEmpty()

    /** Le groupe, puis le groupe du groupe… */
    fun groupChain(id: StructureId): List<StructureId> =
        generateSequence(byId[id]?.group) { byId[it]?.group }.toList()

    /** Région FINE (ou BROAD si aucune fine) qui contient la structure ; une région se rend elle-même. */
    fun fineRegionOf(id: StructureId): StructureId {
        val s = get(id)
        return if (s.kind == StructureKind.REGION) s.id else s.region
    }

    /** Région BROAD qui contient la structure. */
    fun broadRegionOf(id: StructureId): StructureId {
        val fine = get(fineRegionOf(id))
        return if (fine.regionLevel == RegionLevel.BROAD) fine.id else fine.region
    }

    /** Sous-régions FINE d'une région BROAD. */
    fun childRegions(broad: StructureId): List<AnatomyStructure> = childrenByRegion[broad].orEmpty()

    /**
     * Structures situées dans une région (elle-même, ses sous-régions, et leurs muscles,
     * articulations, tissus), superficielles d'abord. **Ce sont des structures présentes à cet
     * endroit, pas des causes** : aucune hiérarchie de vraisemblance n'est exprimée.
     */
    fun structuresIn(region: StructureId): List<AnatomyStructure> {
        val r = get(region)
        require(r.kind == StructureKind.REGION) { "$region n'est pas une région" }
        val areas = listOf(r.id) + childRegions(r.id).map { it.id }
        return areas.flatMap { containedByRegion[it].orEmpty() }
            .distinctBy { it.id }
            .sortedWith(compareBy<AnatomyStructure> { it.depth }.thenBy { it.kind }.thenBy { it.labelFr })
    }

    /** Zones legacy couvertes par une structure : la sienne et celles de ses parties. */
    fun legacyZones(id: StructureId): Set<String> =
        (listOf(get(id)) + parts(id)).map { it.legacyZone }.toSet()

    /**
     * Arbre accessible pour la sélection par liste : grandes familles → régions larges → régions
     * fines et structures. La figure n'est jamais le seul chemin pour choisir une zone.
     */
    fun selectableTree(): List<TreeNode> =
        BodyArea.entries.map { area ->
            TreeNode(
                labelFr = area.labelFr,
                structure = null,
                children = broadRegions.filter { it.area == area }.map { broad ->
                    TreeNode(
                        labelFr = broad.labelFr,
                        structure = broad.id,
                        children = (childRegions(broad.id) + structuresIn(broad.id).filter { it.kind != StructureKind.REGION })
                            .distinctBy { it.id }
                            .map { TreeNode(it.labelFr, it.id, emptyList()) },
                    )
                },
            )
        }

    data class TreeNode(val labelFr: String, val structure: StructureId?, val children: List<TreeNode>)

    /** Contrôles de cohérence ; vide si la taxonomie est saine. */
    fun validate(): List<String> {
        val problems = mutableListOf<String>()
        val duplicates = structures.groupBy { it.id }.filter { it.value.size > 1 }.keys
        if (duplicates.isNotEmpty()) problems += "identifiants en double : $duplicates"
        structures.forEach { s ->
            if (s.labelFr.isBlank()) problems += "${s.id} sans libellé"
            val region = byId[s.region]
            if (region == null || region.kind != StructureKind.REGION) problems += "${s.id} : région ${s.region} inconnue"
            if (s.kind == StructureKind.REGION) {
                if (s.regionLevel == null) problems += "${s.id} : niveau de région absent"
                if (s.regionLevel == RegionLevel.BROAD && s.region != s.id) problems += "${s.id} : une région large est sa propre racine"
                if (s.regionLevel == RegionLevel.FINE && byId[s.region]?.regionLevel != RegionLevel.BROAD) problems += "${s.id} : parent non large"
            } else if (s.regionLevel != null) problems += "${s.id} : seul une région a un niveau"
            s.group?.let { g ->
                val group = byId[g]
                if (group == null || group.kind != s.kind) problems += "${s.id} : groupe $g inconnu ou d'un autre genre"
                if (group != null && group.laterality != s.laterality) problems += "${s.id} : latéralité différente de son groupe"
            }
            if (s.kind == StructureKind.TISSUE && s.tissueKind == null) problems += "${s.id} : type de tissu absent"
            if (s.kind != StructureKind.TISSUE && s.tissueKind != null) problems += "${s.id} : type de tissu hors tissu"
            if (s.depth == Depth.DEEP && s.views.isNotEmpty()) problems += "${s.id} : une structure profonde n'est pas dessinée"
            if (s.legacyZone !in LEGACY_ZONES) problems += "${s.id} : zone legacy ${s.legacyZone} inconnue"
            if (s.synonymsFr.any { it != it.lowercase() || it.isBlank() }) problems += "${s.id} : synonymes en minuscules attendus"
        }
        structures.forEach { s ->
            val seen = mutableSetOf(s.id)
            var g = s.group
            while (g != null) {
                if (!seen.add(g)) { problems += "${s.id} : cycle de groupes"; break }
                g = byId[g]?.group
            }
        }
        return problems
    }

    companion object {
        /** Les 19 clés de `BodyLocation.zones` du HEAD Work observé (vérifiées par test contre le fichier réel). */
        val LEGACY_ZONES = setOf(
            "epaule", "coude", "poignet", "dos", "hanche", "genou", "cheville", "cuisse", "adducteurs", "ischios",
            "fessiers", "mollet", "tibia", "thorax", "abdos", "nuque", "bras", "avant_bras", "other",
        )
    }
}
