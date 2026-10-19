package com.programmesport.experience.pedagogy

import com.programmesport.ContentPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CV-GUIDES-7 : le crawl en piscine, prescrit par `MultisportOnDemand` (pack 1.7.0 de Work), a sa fiche essentielle. But,
 * installation en piscine surveillée et couloir libre, geste, respiration sur le côté, erreurs avec leur correction (tête
 * levée, jambes qui coulent, genoux pliés), « Quand s'arrêter », plus facile (planche, pull-buoy) et plus difficile.
 * Aucune dose, rien sur l'eau libre.
 */
class CrawlSheetTest {
    private val crawl = requireNotNull(EssentialGuides.of("swim_freestyle")) { "fiche du crawl absente" }

    private fun texts(g: EssentialGuide) = listOf(g.purposeFr, g.breathingFr, g.feelFr, g.stopFr, g.easierFr, g.harderFr) + listOfNotNull(g.tempoFr) +
        g.setup + g.execution + g.keyPoints + g.errors.flatMap { listOf(it.errorFr, it.fixFr) }

    @Test fun theCrawlSheetSaysWhatTheDecisionAsks() {
        assertTrue("swim_freestyle" in EssentialGuides.IDS)
        assertEquals("swim_freestyle", crawl.exerciseId)
        assertEquals(EssentialGuides.PROVENANCE, crawl.provenance)
        assertTrue(crawl.purposeFr.isNotBlank())
        val setup = crawl.setup.joinToString(" ")
        assertTrue(setup, "piscine surveillée" in setup && "couloir libre" in setup)
        assertTrue(crawl.execution.size in 2..5)
        assertTrue(crawl.breathingFr, "sur le côté" in crawl.breathingFr)
        val errors = crawl.errors.map { it.errorFr.lowercase() }
        listOf("tête", "jambes", "genoux").forEach { part -> assertTrue("erreur « $part » : $errors", errors.any { part in it }) }
        crawl.errors.forEach { assertTrue(it.errorFr, it.fixFr.isNotBlank() && it.fixFr != it.errorFr) }
        assertTrue(crawl.stopFr.isNotBlank())
        assertTrue(crawl.easierFr, "planche" in crawl.easierFr && "pull-buoy" in crawl.easierFr)
        assertTrue(crawl.harderFr.isNotBlank())
        assertFalse("un geste de nage, pas un geste accompagné", crawl.coached)
        assertNull("aucun rythme de répétition pour une nage", crawl.tempoFr)
    }

    @Test fun theCrawlSheetNeverDosesNorTalksAboutOpenWater() {
        val number = Regex("\\d")
        texts(crawl).forEach { t ->
            assertFalse("dose chiffrée : « $t »", number.containsMatchIn(t))
            assertFalse("eau libre : « $t »", Regex("(?i)eau libre|\\b(mer|lac|rivière|océan)\\b").containsMatchIn(t))
            assertTrue("« $t »", t.length <= 260 && t.trim() == t)
        }
        // Respiration propre au geste, pas la phrase du catalogue de Work (miroir de `base-fr.json#swim_freestyle`, pack 1.7.0).
        val catalogueBreathing = "Respirer sur le côté, de façon régulière ; expirer dans l'eau entre deux respirations. Aucun rythme imposé : " +
            "rester à une intensité où la respiration reste contrôlée."
        assertTrue(crawl.breathingFr != catalogueBreathing)
    }

    @Test fun theSheetOfTheCrawlIsEssentialNotTheCatalogueOne() {
        // Le pack de cette branche n'a pas encore le crawl : on en prend la forme (exercice d'endurance) sous son identifiant.
        val shape = ContentPack.load().exercises.first { it.id == "rower" }.copy(id = "swim_freestyle", fr = "Crawl en piscine")
        val sheet = ExerciseSheets.of(shape, EssentialGuides.of(shape.id), hasFullGuide = false)
        assertEquals(PedagogyTier.ESSENTIAL, sheet.tier)
        assertEquals(crawl.provenance, sheet.provenanceFr)
        assertFalse(sheet.provenanceFr.startsWith("Fiche du catalogue"))
        assertEquals(crawl.execution, sheet.execution)
        assertTrue(sheet.errors.all { it.fixFr != null })
        assertNotNull(sheet.harderFr)
    }
}
