package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class LocalToolBenchTest {
    @Test fun twentyCasesAndAFairGrade() {
        assertEquals(20, LocalToolBench.CASES.size)
        val c = LocalToolBench.CASES.first()
        assertEquals(Triple(true, true, true), LocalToolBench.grade(c, """{"outil":"calculer_itineraire","arguments":{"depart":"Lille","distance_km":10}}"""))
        assertEquals(Triple(true, true, false), LocalToolBench.grade(c, """{"outil":"calculer_itineraire","arguments":{"depart":"Lille","distance_km":8}}"""))
        assertEquals(Triple(true, false, false), LocalToolBench.grade(c, """{"outil":"meteo","arguments":{"lieu":"Lille"}}"""))
        assertEquals(Triple(false, false, false), LocalToolBench.grade(c, "Je n'ai pas accès à la carte."))
        assertTrue(LocalToolBench.systemPrompt().contains("calculer_itineraire"))
    }
}
