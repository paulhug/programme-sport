package com.programmesport.experience.pedagogy

import com.programmesport.ContentPack
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PedagogyTest {
    private val pack = ContentPack.load()
    private val catalogue = pack.exercises.associateBy { it.id }
    /** The admitted register is the only authority for complete guides. */
    private val full = com.programmesport.visual.guide.Guides.IDS.toSet()
    private val guides = EssentialGuides.IDS.map { requireNotNull(EssentialGuides.of(it)) { it } }

    private fun texts(g: EssentialGuide) = listOf(g.purposeFr, g.breathingFr, g.feelFr, g.stopFr, g.easierFr, g.harderFr) + listOfNotNull(g.tempoFr) +
        g.setup + g.execution + g.keyPoints + g.errors.flatMap { listOf(it.errorFr, it.fixFr) }

    @Test fun everyEssentialGuideIsCompleteAndNamesARealExercise() {
        assertTrue("au moins les exercices prescrits", guides.size >= 30)
        assertEquals("pas de doublon", EssentialGuides.IDS.size, EssentialGuides.IDS.toSet().size)
        guides.forEach { g ->
            val id = g.exerciseId
            assertTrue("$id dans le catalogue", id in catalogue)
            assertFalse("$id a déjà un guide complet", id in full)
            assertEquals(1, g.schema)
            assertEquals(EssentialGuides.PROVENANCE, g.provenance)
            assertTrue("$id installation", g.setup.size in 2..4)
            assertTrue("$id geste", g.execution.size in 2..5)
            assertTrue("$id repères", g.keyPoints.size in 2..4)
            assertTrue("$id erreurs", g.errors.size in 2..4)
            texts(g).forEach { t -> assertTrue("$id : « $t »", t.isNotBlank() && t.length <= 260 && t.trim() == t) }
            g.errors.forEach { assertTrue("$id : une correction n'est pas l'erreur répétée", it.errorFr != it.fixFr) }
            assertTrue("$id : respiration propre au geste, pas la phrase générique du catalogue", g.breathingFr != catalogue.getValue(id).technique.breathing)
        }
        // L'index dit exactement les fichiers présents (quand les sources sont lisibles depuis le banc).
        File("experience-2027/src/main/resources/pedagogy").takeIf { it.isDirectory }?.let { dir ->
            assertEquals(dir.listFiles()!!.filter { it.extension == "json" }.map { it.nameWithoutExtension }.toSet() - full, EssentialGuides.IDS.toSet())
        }
    }

    @Test fun downhillSheetRetainsSlopeAndDelayedSorenessLimits() {
        val guide = requireNotNull(EssentialGuides.of("downhill_walk"))
        assertTrue(guide.setup.any { it.contains("10 % maximum") })
        assertTrue(guide.stopFr.contains("J+2") && guide.stopFr.contains("courbatures"))
    }

    @Test fun aGuideNeverPrescribesNorPromisesNorAttributes() {
        val dose = Regex("(?i)\\b\\d+\\s*(séries?|répétitions?|rép\\.|reps?|kg|kilos?|km|kilomètres?|minutes?|min|semaines?|fois par)\\b")
        val promise = Regex("(?i)\\b(guéri\\w*|soign\\w*|trait(e|er|ement)\\b|élimin\\w*|brûl\\w*|détox\\w*|garanti\\w*|miracle\\w*|sans risque)")
        val attribution = Regex("(?i)\\b(selon|d’après|d'après|méthode)\\s+[A-ZÉ][a-zé]+")
        guides.forEach { g -> texts(g).forEach { t ->
            assertFalse("${g.exerciseId} prescrit : « $t »", dose.containsMatchIn(t))
            assertFalse("${g.exerciseId} promet : « $t »", promise.containsMatchIn(t))
            assertFalse("${g.exerciseId} attribue : « $t »", attribution.containsMatchIn(t))
        } }
    }

    @Test fun everyPrescribedExerciseHasMoreThanTheCatalogueSheet() {
        val coverage = PedagogyPlan.coverage(pack, full)
        assertEquals("prescrits sans fiche : ${coverage.prescribedOnCatalogue.map { it.exercise.id }}", emptyList<String>(), coverage.prescribedOnCatalogue.map { it.exercise.id })
        assertEquals(207, pack.exercises.size)
        assertTrue(pack.exercises.any { it.id == "swim_freestyle" })
        assertEquals(207, coverage.entries.size)
        assertEquals(16, coverage.count(PedagogyTier.FULL))
        assertEquals(EssentialGuides.IDS.size, coverage.count(PedagogyTier.ESSENTIAL))
        // Ordre de la méthode : un exercice prescrit passe avant un exercice complexe et chargé non prescrit.
        val firstUnprescribed = coverage.entries.indexOfFirst { !it.prescribed }
        assertTrue(coverage.entries.take(firstUnprescribed).all { it.prescribed })
        // Le prochain lot (vide tant que tout le catalogue est couvert) suit l'ordre de la méthode.
        val next = coverage.next(10)
        assertTrue(next.all { it.tier == PedagogyTier.CATALOGUE })
        assertEquals(next.sortedByDescending { it.priority }.map { it.exercise.id }, next.map { it.exercise.id })
        // Couverture atteinte au lot 8 : chaque exercice du catalogue a au moins une fiche essentielle ; elle ne recule pas.
        assertEquals(190, EssentialGuides.IDS.size)
        assertTrue(coverage.summaryFr.startsWith("16 guides complets · ${EssentialGuides.IDS.size} fiches essentielles"))
    }

    @Test fun aSheetNeverDropsTheCatalogueCoachingCaution() {
        val asked = pack.exercises.filter { ExerciseSheets.catalogueAsksCoaching(it) }
        assertTrue("le catalogue demande un apprentissage accompagné pour des gestes techniques", asked.size >= 50)
        guides.filter { ExerciseSheets.catalogueAsksCoaching(catalogue.getValue(it.exerciseId)) }.forEach {
            assertTrue("${it.exerciseId} : la fiche garde l'apprentissage accompagné du catalogue", it.coached)
        }
        // Au niveau du catalogue aussi, la prudence est dite en tête de fiche, jamais seulement dans « plus difficile ».
        asked.forEach { assertEquals(it.id, ExerciseSheets.COACHED_FR, ExerciseSheets.of(it, null, hasFullGuide = false).coachedFr) }
        assertEquals(ExerciseSheets.COACHED_FR, ExerciseSheets.of(catalogue.getValue("kb_swing"), EssentialGuides.of("kb_swing"), false).coachedFr)
        assertNull(ExerciseSheets.of(catalogue.getValue("walk"), EssentialGuides.of("walk"), false).coachedFr)
    }

    @Test fun theSheetUsesTheBestContentAndNeverInventsACorrection() {
        val dips = catalogue.getValue("dips")
        val essential = ExerciseSheets.of(dips, EssentialGuides.of("dips"), hasFullGuide = false)
        assertEquals(PedagogyTier.ESSENTIAL, essential.tier)
        assertTrue(essential.errors.all { it.fixFr != null })
        assertTrue(essential.provenanceFr.contains("non relue par un professionnel"))
        val airbike = catalogue.getValue("airbike")
        val plain = ExerciseSheets.of(airbike, null, hasFullGuide = false)
        assertEquals(PedagogyTier.CATALOGUE, plain.tier)
        assertTrue("le catalogue ne donne pas de correction : aucune n'est inventée", plain.errors.all { it.fixFr == null })
        assertNull(plain.purposeFr)
        assertTrue(plain.execution.isNotEmpty())
        val bench = ExerciseSheets.of(catalogue.getValue("bench"), null, hasFullGuide = true)
        assertEquals(PedagogyTier.FULL, bench.tier)
        assertTrue(bench.doseNoteFr.contains("séance"))
    }
}
