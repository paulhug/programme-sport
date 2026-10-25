package com.programmesport.visual

import com.programmesport.ContentPack
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Registre de revue des illustrations (L-CL-22). Prouvé : chaque exercice courant est revu historiquement ou explicitement déclaré sans image ;
 * chaque posture rédigée admise se construit sans écart bloquant ; aucune posture rédigée n'est embarquée sans avoir
 * été admise ; le registre se dit revue visuelle, pas validation professionnelle. Ces tests ne valident pas les
 * images : la revue visuelle de chaque étape l'a fait (planche de contrôle).
 *
 * Toute ressource livrée doit être admise effectivement ; aucune exception pending.
 */
class IllustrationRegister2027Test {
    private val register = IllustrationReview2027.register
    private val verdicts = setOf("CORRECT", "MINOR", "MISLEADING", "INCORRECT", "UNVERIFIABLE")

    @Test fun lcl24HasExactlyTheAdmittedDistribution() {
        assertEquals(mapOf(IllustrationShow.AUTHORED to 80, IllustrationShow.GUIDE to 5,
            IllustrationShow.LEGACY to 40, IllustrationShow.NONE to 76),
            register.entries.values.groupingBy { it.show }.eachCount())
    }

    @Test fun everyExerciseOfTheCatalogueHasAnEntryAndAReason() {
        val pack = ContentPack.load()
        val issues = IllustrationCoverage2027.issues(pack.exercises.map { it.id }.toSet())
        assertTrue(issues.joinToString(" ; "), issues.isEmpty())
        pack.exercises.forEach { e ->
            val coverage = IllustrationCoverage2027.resolve(e.id)
            assertTrue("${e.id} : couverture non déclarée", coverage.origin != IllustrationCoverageOrigin.UNDECLARED)
            assertTrue("${e.id} : raison", coverage.reasonFr.isNotBlank())
        }
        register.entries.forEach { (id, e) ->
            assertTrue("$id : raison", e.reasonFr.isNotBlank())
            assertTrue("$id : verdict 0.47 « ${e.verdict047} »", e.verdict047 in verdicts)
            assertTrue("$id : livré 0.47 « ${e.shipped047} »", e.shipped047 in setOf("legacy", "rig", "guide"))
        }
        assertTrue(register.methodFr.contains("pas une validation biomécanique professionnelle"))
    }

    @Test fun everyAdmittedAuthoredFigureBuildsAndNoUnreviewedSpecIsShipped() {
        val dir = File("src/main/resources/poses2027").takeIf { it.isDirectory } ?: File("exercise-visual-2027/src/main/resources/poses2027")
        val specs = dir.listFiles { f -> f.extension == "json" }.orEmpty().map { it.nameWithoutExtension }.toSet()
        val admitted = IllustrationReview2027.effectiveEntries.filterValues { it.show == IllustrationShow.AUTHORED }.keys
        admitted.forEach { id -> assertTrue("$id : posture admise absente ou bloquée", IllustrationReview2027.authored(id) != null) }
        assertEquals("postures embarquées = postures admises", admitted, specs)
    }

    @Test fun everyExerciseWithoutAnAuthoredFigureSaysWhyAndNoOtherDoes() {
        val without = IllustrationReview2027.effectiveEntries.filterValues { it.show in setOf(IllustrationShow.LEGACY, IllustrationShow.NONE) }
        assertEquals("une raison par exercice sans posture rédigée", without.keys, IllustrationReview2027.declarations.entries.keys)
        IllustrationReview2027.declarations.entries.forEach { (id, reason) ->
            assertTrue("$id : la raison commence par son statut", reason.startsWith(without.getValue(id).show.name + " — "))
        }
    }
}
