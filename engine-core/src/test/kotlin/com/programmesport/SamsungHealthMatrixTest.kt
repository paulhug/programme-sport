package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SamsungHealthMatrixTest {

    @Test fun `every line is distinct and named`() {
        val lines = SamsungHealthMatrix.lines
        assertEquals(lines.size, lines.map { it.id }.distinct().size)
        assertTrue(lines.all { it.label.isNotBlank() })
    }

    @Test fun `a line that names a category names one that exists`() {
        SamsungHealthMatrix.lines.filter { it.categoryName != null }.forEach {
            assertNotNull("catégorie inconnue : ${it.categoryName}", it.category)
        }
    }

    @Test fun `every category the application reads appears in the matrix`() {
        // Sinon la matrice dirait qu'une donnée n'est pas lue alors qu'elle l'est, et la
        // décision « faut-il Samsung ? » reposerait sur un inventaire faux.
        val covered = SamsungHealthMatrix.alreadyRead().mapNotNull { it.category }.toSet()
        assertEquals(HealthCategory.entries.toSet(), covered)
    }

    @Test fun `only lines Health Connect does not carry justify a direct integration`() {
        val only = SamsungHealthMatrix.samsungOnly()
        assertTrue(only.isNotEmpty())
        assertTrue(only.none { it.categoryName != null })
        assertTrue("stress" in only.map { it.id })
        assertTrue("vo2max" in only.map { it.id })
    }

    @Test fun `nothing is claimed as verified on a device yet`() {
        // La règle de provenance du projet appliquée à une recherche documentaire : aucune de
        // ces lignes n'a été constatée sur un Galaxy, et le dire est le minimum.
        assertEquals(SamsungHealthMatrix.lines.size, SamsungHealthMatrix.unverified().size)
    }

    @Test fun `the verdict counts what the lines actually say`() {
        val verdict = SamsungHealthMatrix.verdict()
        assertTrue(verdict.contains("${SamsungHealthMatrix.alreadyRead().size} sont déjà lues"))
        assertTrue(verdict.contains("${SamsungHealthMatrix.samsungOnly().size} n'existent que"))
    }

    @Test fun `the Samsung package is the one the priority rules already use`() {
        assertEquals(HealthSourcePriority.SAMSUNG, SamsungHealthMatrix.PACKAGE)
    }
}
