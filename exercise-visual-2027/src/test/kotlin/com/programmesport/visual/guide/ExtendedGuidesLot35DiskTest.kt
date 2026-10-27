package com.programmesport.visual.guide

import com.programmesport.Pack
import com.programmesport.anatomy.AnatomyV2
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lot L-CL-35 (Grokbot) : 10 guides JSON livrés avant branchement de [Guides.IDS].
 * Valide parse + complétude + anatomie + catalogue, sans exiger [ExerciseMotions]
 * (absents pour ces ids tant que Code n'a pas étendu le moteur).
 */
class ExtendedGuidesLot35DiskTest {
    companion object {
        val IDS = listOf(
            "reverse_lunge", "bar_row", "strict_press", "hip_thrust", "bar_rdl",
            "front_plank", "dips", "leg_press", "lat_pulldown", "goblet_squat",
        )
    }

    private val pack: Pack = Json { ignoreUnknownKeys = true }.decodeFromString(
        Pack.serializer(),
        requireNotNull(javaClass.getResourceAsStream("/base-fr.json")).use { it.readBytes().toString(Charsets.UTF_8) },
    )
    private val catalog = pack.exercises.associateBy { it.id }

    private fun load(id: String): ExerciseGuide2027 {
        val text = requireNotNull(javaClass.getResourceAsStream("/guides/$id.json")) { "Guide absent : $id" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        return ExerciseGuide2027.parse(text)
    }

    @Test
    fun tenGuidesParseAndCoverEveryTopic() {
        assertEquals(10, IDS.size)
        IDS.forEach { id ->
            val g = load(id)
            assertEquals(id, g.exerciseId)
            assertEquals("$id : sujets manquants ${g.missingTopics()}", emptySet<GuideTopic>(), g.missingTopics())
            g.notApplicable.forEach { (t, why) -> assertTrue("$id : $t sans raison", why.length > 10) }
            assertEquals(ProvenanceKind.SYNTHESIS_UNREVIEWED, g.provenance.kind)
            assertTrue("$id : note non professionnelle", "non relue" in g.provenance.noteFr.lowercase() || "professionnel" in g.provenance.noteFr.lowercase())
        }
    }

    @Test
    fun anatomyAndCatalogReferencesResolve() = IDS.forEach { id ->
        val g = load(id)
        assertNotNull("$id absent du catalogue", catalog[id])
        val ids = (g.setup + g.cues).map { it.id } + g.errors.map { it.id } + g.phases.map { it.id }
        assertEquals("$id : identifiants en double", ids.size, ids.toSet().size)
        g.variants.mapNotNull { it.catalogId }.forEach {
            assertNotNull("$id : variante $it absente du catalogue", catalog[it])
        }
        assertTrue(
            "$id : variante hors catalogue doit le dire",
            g.variants.filter { it.catalogId == null }.all { "catalogue" in it.whyFr.lowercase() },
        )
        val ea = requireNotNull(AnatomyV2.default.exercises[id])
        assertEquals("$id : muscles", ea.muscles.keys.map { it.value }.toSet(), g.muscleRolesFr.keys)
        val joints = ea.joints.map { it.key }.toSet()
        g.joints.forEach { assertTrue("$id : articulation ${it.code} hors moteur ($joints)", it.code in joints) }
    }

    @Test
    fun stopSignalsAndSafetyAreExplicit() = IDS.forEach { id ->
        val g = load(id)
        val motionsReady = id in listOf(
            "reverse_lunge", "bar_row", "strict_press", "hip_thrust", "bar_rdl",
            "front_plank", "dips", "goblet_squat", "leg_press", "lat_pulldown",
        )
        g.errors.forEach { e ->
            assertTrue("${e.id} : correction", e.fixFr.length > 20)
            assertTrue("${e.id} : ce qu'on voit", e.seeFr.length > 15)
            assertTrue("${e.id} : pourquoi", e.riskFr.length > 15)
            // L-CL-41 : fautes dessinables autorisées aussi sur les machines (au moins une par guide).
        }
        if (id in listOf("leg_press", "lat_pulldown")) {
            assertTrue("$id : au moins une faute dessinable", g.errors.any { it.fault != null })
        }
        assertTrue("$id : au moins un signal d'arrêt", g.errors.any { it.severity == Severity.STOP })
        assertTrue("$id : la douleur arrête la série", g.errors.any { it.severity == Severity.STOP && "ouleur" in it.titleFr })
        assertTrue(g.sensations.mustNotHurtFr.isNotEmpty())
        assertTrue("$id : que faire en cas d'échec", g.safety.failureFr.isNotEmpty())
        assertTrue("$id : au moins une variante plus simple", g.variants.any { it.kind == VariantKind.EASIER })
    }
}
