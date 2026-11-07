package com.programmesport.adaptive

import com.programmesport.ContentPack
import com.programmesport.experience.pedagogy.*
import org.junit.Assert.*
import org.junit.Test

/** Real packaged JVM resources, never a source-file fallback. Android packaging is tested separately. */
class PedagogyResources2027Test {
    @Test fun theCatalogueIsCoveredExactlyOnceAndAllResourcesParseAsUtf8() {
        val ids = ContentPack.load().exercises.map { it.id }.toSet()
        val full = com.programmesport.visual.guide.Guides.IDS.toSet()
        val essentials = EssentialGuides.IDS
        assertEquals(190, essentials.size)
        assertTrue(essentials.containsAll(setOf("hamstring_stretch", "adductor_straddle_stretch", "couch_stretch", "downhill_walk")))
        assertEquals(16, full.size)
        assertEquals(essentials.size, essentials.toSet().size)
        assertTrue(full.intersect(essentials.toSet()).isEmpty())
        val catalogueOnly = setOf("swim_freestyle")
        assertTrue(catalogueOnly.intersect(full + essentials).isEmpty())
        assertEquals(ids, full + essentials + catalogueOnly)
        catalogueOnly.forEach { id ->
            val exercise = ContentPack.load().exercises.single { it.id == id }
            assertNull(EssentialGuides.of(id))
            val sheet = ExerciseSheets.of(exercise, null, false)
            assertEquals(PedagogyTier.CATALOGUE, sheet.tier)
            assertTrue(sheet.setup.isNotEmpty() && sheet.execution.isNotEmpty() && sheet.stopFr.isNotBlank())
        }
        essentials.forEach { id ->
            val guide = requireNotNull(EssentialGuides.of(id))
            assertEquals(id, guide.exerciseId)
            assertFalse(id, guide.purposeFr.contains('\uFFFD'))
        }
        full.forEach { assertNotNull(com.programmesport.visual.guide.Guides.of(it)) }
        assertNull(EssentialGuides.of("unknown-fixture-id"))
    }

    @Test fun absentCoachedIsBackwardCompatibleAndFalseNeverAddsASafetyClaim() {
        val raw = javaClass.getResourceAsStream("/pedagogy/kb_swing.json")!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val original = EssentialGuide.parse(raw)
        // Remove the optional property structurally, without changing any text.
        val json = kotlinx.serialization.json.Json.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject
        val legacy = EssentialGuide.parse(kotlinx.serialization.json.JsonObject(json.filterKeys { it != "coached" }).toString())
        assertTrue(original.coached)
        assertFalse(legacy.coached)
        assertEquals(original.copy(coached = false), legacy)
        val walk = ContentPack.load().exercises.first { it.id == "walk" }
        val scene = ExerciseSheets.of(walk, EssentialGuides.of("walk"), false)
        assertNull(scene.coachedFr)
        assertTrue(scene.provenanceFr.contains("non relue par un professionnel"))
        assertTrue(scene.stopFr.isNotBlank())
    }
}
