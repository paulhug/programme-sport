package com.programmesport.physiology

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verrou des trois comparaisons de FUTURS.md : les phrases ci-dessous sont la
 * sortie exacte de l'atelier, mot pour mot.
 */
class FuturesLockTest {

    @Test
    fun comparisonOneIsWordForWord() {
        val projection = FuturesDemo.comparisonOne()
        assertEquals(ConfidenceLevel.MEDIUM, projection.confidence.level)
        val lines = projection.planLines(129.0)
        assertEquals(
            "Avec « 3 séances par semaine », ta charge habituelle passerait de 129 UA à environ 123 UA en 8 semaines (-5 %) si tu réalises toutes les séances prévues.",
            lines[0],
        )
        assertEquals(
            "Avec « 4 séances par semaine », ta charge habituelle passerait de 129 UA à environ 161 UA en 8 semaines (+25 %) si tu réalises toutes les séances prévues.",
            lines[3],
        )
        assertTrue(lines.none { it.contains("meilleur") || it.contains("conseille") || it.contains("devrais") })
        assertEquals(
            "« 3 séances par semaine » mène à une charge habituelle d'environ 123 UA ; « 4 séances par semaine », à environ 161 UA.",
            projection.comparisonLines().first(),
        )
    }

    @Test
    fun comparisonTwoIsWordForWord() {
        val projection = FuturesDemo.comparisonTwo()
        assertEquals(ConfidenceLevel.LOW, projection.confidence.level)
        val lines = projection.planLines(129.0)
        assertEquals(
            "Avec « bloc dur sans allègement », ta charge habituelle passerait de 129 UA à environ 283 UA en 12 semaines (+119 %) si tu réalises toutes les séances prévues.",
            lines[0],
        )
        assertEquals(
            "Avec « bloc dur avec une semaine allégée sur quatre », ta charge habituelle passerait de 129 UA à environ 191 UA en 12 semaines (+48 %) si tu réalises toutes les séances prévues.",
            lines[3],
        )
        // L'arbitrage, montré sans être tranché : même nombre de semaines de montée
        // rapide des deux côtés (rebond après chaque semaine allégée).
        assertTrue(lines[2].contains("3 semaines sur 12"))
        assertTrue(lines[5].contains("3 semaines sur 12"))
    }

    @Test
    fun comparisonThreeIsWordForWord() {
        val projection = FuturesDemo.comparisonThree()
        assertEquals(ConfidenceLevel.MEDIUM, projection.confidence.level)
        val lines = projection.planLines(129.0)
        assertEquals(
            "Avec « arrêt de deux semaines puis reprise », ta charge habituelle passerait de 129 UA à environ 115 UA en 8 semaines (-11 %) si tu réalises toutes les séances prévues.",
            lines[0],
        )
        assertTrue(lines[2].contains("2 semaines sur 8"))
        assertTrue(lines[5].contains("aucune de ces semaines"))
        assertEquals(
            "Avec « arrêt de deux semaines puis reprise », ta charge récente dépasserait de plus de la moitié ta charge habituelle 2 semaines ; avec « 3 séances par semaine sans arrêt », 0 semaine.",
            projection.comparisonLines()[1],
        )
    }
}
