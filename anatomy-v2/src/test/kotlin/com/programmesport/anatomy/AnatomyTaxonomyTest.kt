package com.programmesport.anatomy

import com.programmesport.BodyLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnatomyTaxonomyTest {
    private val anatomy = AnatomyV2.default
    private val taxonomy = anatomy.taxonomy

    @Test
    fun `la taxonomie publiee est saine`() {
        assertEquals(emptyList<String>(), taxonomy.validate())
        assertTrue(taxonomy.structures.size >= 120)
    }

    @Test
    fun `les identifiants publies ne disparaissent jamais`() {
        // Un identifiant stocké chez la personne doit rester lisible : la liste publiée ne peut que
        // grandir (renommer = ajouter le nouveau avec `replaces`). Ajouter un identifiant impose de
        // mettre à jour cette liste, délibérément.
        val published = checkNotNull(javaClass.getResourceAsStream("/anatomy-ids-v2.txt")).bufferedReader().readLines()
            .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        val current = taxonomy.structures.map { it.id.value }.toSet()
        val missing = published.filter { taxonomy.resolveStored(it) == null }
        assertEquals("Identifiants publiés introuvables", emptyList<String>(), missing)
        assertEquals("Nouveaux identifiants à ajouter à anatomy-ids-v2.txt", emptySet<String>(), current - published.toSet())
    }

    @Test
    fun `les zones legacy sont exactement celles de BodyLocation chez Work`() {
        assertEquals(BodyLocation.zones.keys, AnatomyTaxonomy.LEGACY_ZONES)
        assertEquals(BodyLocation.zones.keys, LegacyBodyBridge.workZones())
    }

    @Test
    fun `une structure mediane n est jamais rangee dans une region paire`() {
        taxonomy.structures.filter { !it.paired && it.kind != StructureKind.REGION }.forEach {
            assertTrue("${it.id} médiane dans ${it.region}", !taxonomy[it.region].paired)
        }
        taxonomy.regions.filter { it.regionLevel == RegionLevel.FINE && !it.paired }.forEach {
            assertTrue("${it.id} : région fine médiane sous une région paire", !taxonomy[it.region].paired)
        }
    }

    @Test
    fun `chaque structure est joignable par la liste accessible`() {
        val inTree = mutableSetOf<StructureId>()
        fun walk(nodes: List<AnatomyTaxonomy.TreeNode>) { nodes.forEach { n -> n.structure?.let(inTree::add); walk(n.children) } }
        walk(taxonomy.selectableTree())
        val missing = taxonomy.structures.map { it.id }.filter { it !in inTree }
        assertEquals(emptyList<StructureId>(), missing)
    }

    @Test
    fun `structures d une region presentes sans hierarchie de cause`() {
        val inCalf = taxonomy.structuresIn(StructureId.region("lower_leg")).map { it.id.value }
        assertTrue(inCalf.containsAll(listOf("muscle:soleus", "muscle:gastrocnemius_medial", "muscle:tibialis_anterior", "tissue:tibia_border", "muscle:tibialis_posterior")))
        assertEquals(listOf("region:shin", "region:calf"), taxonomy.childRegions(StructureId.region("lower_leg")).map { it.id.value })
        // superficielles d'abord
        val depths = taxonomy.structuresIn(StructureId.region("lower_leg")).map { it.depth }
        assertEquals(depths.sorted(), depths)
    }

    @Test
    fun `aucun synonyme ne nomme une affection`() {
        val forbidden = listOf("tendinite", "entorse", "sciatique", "lumbago", "essuie", "periostite", "périostite", "hernie", "déchirure", "elongation", "élongation", "fracture", "bursite")
        taxonomy.structures.forEach { s ->
            s.synonymsFr.forEach { syn -> forbidden.forEach { f -> assertTrue("${s.id} : « $syn »", !syn.startsWith(f) && syn != f) } }
        }
    }

    @Test
    fun `les groupes couvrent les zones legacy de leurs parties`() {
        assertEquals(setOf("dos", "nuque"), taxonomy.legacyZones(StructureId.muscle("trapezius")))
        assertEquals(setOf("cuisse"), taxonomy.legacyZones(StructureId.muscle("quadriceps")))
    }
}
