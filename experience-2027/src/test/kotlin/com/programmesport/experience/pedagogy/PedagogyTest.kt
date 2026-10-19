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
    /** Guides complets (`exercise-visual-2027`, `Guides.IDS`) — module non dépendant, liste recopiée et vérifiée par son propre test. */
    private val full = setOf("bench", "deadlift", "pullup", "pushup", "back_squat")
    private val guides = EssentialGuides.IDS.map { requireNotNull(EssentialGuides.of(it)) { it } }
    /**
     * Fiches rédigées pour un exercice que le moteur prescrit (pack 1.7.0 de Work) mais que le pack de cette branche ne
     * contient pas encore : le crawl en piscine (CV-GUIDES-7). Tolérées seulement tant qu'elles sont absentes du pack ;
     * présentes, elles passent par toutes les gardes ci-dessous.
     */
    private val aheadOfThePack = setOf("swim_freestyle")

    private fun texts(g: EssentialGuide) = listOf(g.purposeFr, g.breathingFr, g.feelFr, g.stopFr, g.easierFr, g.harderFr) + listOfNotNull(g.tempoFr) +
        g.setup + g.execution + g.keyPoints + g.errors.flatMap { listOf(it.errorFr, it.fixFr) }

    @Test fun everyEssentialGuideIsCompleteAndNamesARealExercise() {
        assertTrue("au moins les exercices prescrits", guides.size >= 30)
        assertEquals("pas de doublon", EssentialGuides.IDS.size, EssentialGuides.IDS.toSet().size)
        guides.forEach { g ->
            val id = g.exerciseId
            assertTrue("$id dans le catalogue", id in catalogue || id in aheadOfThePack)
            assertFalse("$id a déjà un guide complet", id in full)
            assertEquals(1, g.schema)
            assertEquals(EssentialGuides.PROVENANCE, g.provenance)
            assertTrue("$id installation", g.setup.size in 2..4)
            assertTrue("$id geste", g.execution.size in 2..5)
            assertTrue("$id repères", g.keyPoints.size in 2..4)
            assertTrue("$id erreurs", g.errors.size in 2..4)
            texts(g).forEach { t -> assertTrue("$id : « $t »", t.isNotBlank() && t.length <= 260 && t.trim() == t) }
            g.errors.forEach { assertTrue("$id : une correction n'est pas l'erreur répétée", it.errorFr != it.fixFr) }
            catalogue[id]?.let { assertTrue("$id : respiration propre au geste, pas la phrase générique du catalogue", g.breathingFr != it.technique.breathing) }
        }
        // L'index dit exactement les fichiers présents (quand les sources sont lisibles depuis le banc).
        File("experience-2027/src/main/resources/pedagogy").takeIf { it.isDirectory }?.let { dir ->
            assertEquals(dir.listFiles()!!.filter { it.extension == "json" }.map { it.nameWithoutExtension }.toSet(), EssentialGuides.IDS.toSet())
        }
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
        // Une entrée par exercice du pack chargé (201 ici, 202 avec le crawl du pack 1.7.0), jamais moins que le catalogue d'origine.
        assertEquals(pack.exercises.map { it.id }.toSet(), coverage.entries.map { it.exercise.id }.toSet())
        assertEquals(pack.exercises.size, coverage.entries.size)
        assertTrue("catalogue : ${coverage.entries.size}", coverage.entries.size >= 201)
        assertEquals(5, coverage.count(PedagogyTier.FULL))
        val inPack = EssentialGuides.IDS.count { it in catalogue }
        assertEquals(inPack, coverage.count(PedagogyTier.ESSENTIAL))
        // Ordre de la méthode : un exercice prescrit passe avant un exercice complexe et chargé non prescrit.
        val firstUnprescribed = coverage.entries.indexOfFirst { !it.prescribed }
        assertTrue(coverage.entries.take(firstUnprescribed).all { it.prescribed })
        // Le prochain lot (vide tant que tout le catalogue est couvert) suit l'ordre de la méthode.
        val next = coverage.next(10)
        assertTrue(next.all { it.tier == PedagogyTier.CATALOGUE })
        assertEquals(next.sortedByDescending { it.priority }.map { it.exercise.id }, next.map { it.exercise.id })
        // Couverture atteinte au lot 8 : chaque exercice du catalogue a au moins une fiche essentielle ; elle ne recule pas.
        assertTrue("fiches essentielles : ${EssentialGuides.IDS.size}", EssentialGuides.IDS.size >= 196)
        assertTrue(coverage.summaryFr.startsWith("5 guides complets · $inPack fiches essentielles"))
    }

    @Test fun aSheetNeverDropsTheCatalogueCoachingCaution() {
        val asked = pack.exercises.filter { ExerciseSheets.catalogueAsksCoaching(it) }
        assertTrue("le catalogue demande un apprentissage accompagné pour des gestes techniques", asked.size >= 50)
        guides.filter { g -> catalogue[g.exerciseId]?.let { ExerciseSheets.catalogueAsksCoaching(it) } == true }.forEach {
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

    /** CV-GUIDES-6 : au niveau FULL, l'explorateur fait référence ; la fiche ne double ni les étapes ni les erreurs. */
    @Test fun aFullGuideSheetLeavesTheGestureAndItsErrorsToTheExplorer() {
        val note = "Synthèse de sources publiques, relue visuellement ; non relue par un professionnel."
        full.mapNotNull { catalogue[it] }.also { assertEquals(full.size, it.size) }.forEach { e ->
            val sheet = ExerciseSheets.of(e, EssentialGuides.of(e.id), hasFullGuide = true, guideNoteFr = note)
            assertEquals(e.id, PedagogyTier.FULL, sheet.tier)
            assertTrue("${e.id} : pas de « Le geste, pas à pas »", sheet.execution.isEmpty())
            assertTrue("${e.id} : pas d'« Erreurs fréquentes »", sheet.errors.isEmpty())
            assertTrue("${e.id} : repères et sensations restent à l'explorateur", sheet.keyPoints.isEmpty() && sheet.feelFr == null)
            assertEquals("${e.id} : provenance = note du guide", note, sheet.provenanceFr)
            // Ce que la fiche garde : Préparer, Respiration et rythme, Quand s'arrêter, Adapter.
            assertTrue(e.id, sheet.setup.isNotEmpty())
            assertTrue(e.id, sheet.breathingFr.isNotBlank() && sheet.stopFr.isNotBlank() && sheet.easierFr.isNotBlank())
        }
        // Sans note transmise, la provenance générique du guide complet, jamais celle du catalogue.
        val bare = ExerciseSheets.of(catalogue.getValue("bench"), null, hasFullGuide = true)
        assertTrue(bare.provenanceFr.startsWith("Guide complet 2027"))
        // Hors guide complet, rien ne change : les étapes et les erreurs restent dans la fiche.
        val essential = ExerciseSheets.of(catalogue.getValue("bench"), EssentialGuides.of("bench"), hasFullGuide = false)
        if (EssentialGuides.of("bench") != null) assertTrue(essential.execution.isNotEmpty() && essential.errors.isNotEmpty())
    }
}
