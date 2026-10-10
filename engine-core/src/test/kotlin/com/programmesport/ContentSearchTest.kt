package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ContentSearchTest {
    private val bench = listOf("Développé couché", "Bench press", "développé pectoraux")
    @Test fun accentsPluralAliasesAndCommonTypoFindActualContent() {
        assertTrue(ContentSearch.matches("developpe couche", bench))
        assertTrue(ContentSearch.matches("développé coucher", bench))
        assertTrue(ContentSearch.matches("bench", bench))
        assertTrue(ContentSearch.matches("traction", listOf("Tractions", "Pull-up")))
        assertTrue(ContentSearch.matches("pull up", listOf("Pull-up")))
    }
    @Test fun unrelatedTermsAndShortAmbiguousTyposRemainUnmatched() {
        assertFalse(ContentSearch.matches("fraction", listOf("Traction")))
        assertFalse(ContentSearch.matches("vélo", listOf("Développé couché")))
        assertFalse(ContentSearch.matches("clu", listOf("Cou")))
        assertFalse(ContentSearch.matches("traction", emptyList()))
    }
}
