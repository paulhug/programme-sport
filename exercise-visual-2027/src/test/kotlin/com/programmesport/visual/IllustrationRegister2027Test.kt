package com.programmesport.visual

import com.programmesport.ContentPack
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Registre de revue des illustrations (L-CL-22). Prouvé : chaque exercice du catalogue a une entrée et une raison ;
 * chaque posture rédigée admise se construit sans écart bloquant ; aucune posture rédigée n'est embarquée sans avoir
 * été admise ; le registre se dit revue visuelle, pas validation professionnelle. Ces tests ne valident pas les
 * images : la revue visuelle de chaque étape l'a fait (planche de contrôle).
 */
class IllustrationRegister2027Test {
    private val register = IllustrationReview2027.register
    private val verdicts = setOf("CORRECT", "MINOR", "MISLEADING", "INCORRECT", "UNVERIFIABLE")

    @Test fun everyExerciseOfTheCatalogueHasAnEntryAndAReason() {
        val pack = ContentPack.load()
        pack.exercises.forEach { e -> assertTrue("${e.id} absent du registre", e.id in register.entries) }
        register.entries.forEach { (id, e) ->
            assertTrue("$id : raison", e.reasonFr.isNotBlank())
            if (e.shipped047 == "not-shipped") {
                assertEquals("Un nouvel exercice sans image n’est pas une admission", IllustrationShow.NONE, e.show)
                assertEquals("Aucun verdict de bêta fabriqué", "MISSING", e.verdict047)
                return@forEach
            }
            assertTrue("$id : verdict 0.47 « ${e.verdict047} »", e.verdict047 in verdicts)
            assertTrue("$id : livré 0.47 « ${e.shipped047} »", e.shipped047 in setOf("legacy", "rig", "guide"))
        }
        assertTrue(register.methodFr.contains("pas une validation biomécanique professionnelle"))
    }

    @Test fun everyAdmittedAuthoredFigureBuildsAndNoUnreviewedSpecIsShipped() {
        val dir = File("src/main/resources/poses2027").takeIf { it.isDirectory } ?: File("exercise-visual-2027/src/main/resources/poses2027")
        val specs = dir.listFiles { f -> f.extension == "json" }.orEmpty().map { it.nameWithoutExtension }.toSet()
        val admitted = register.entries.filterValues { it.show == IllustrationShow.AUTHORED }.keys
        admitted.forEach { id -> assertTrue("$id : posture admise absente ou bloquée", IllustrationReview2027.authored(id) != null) }
        assertEquals("postures embarquées = postures admises", admitted, specs)
    }
}
