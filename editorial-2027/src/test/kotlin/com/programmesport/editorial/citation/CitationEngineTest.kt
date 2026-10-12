package com.programmesport.editorial.citation

import java.nio.file.Files
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contreparties JVM des 14 tests Python de `citation-engine/tests/test_engine.py`
 * au HEAD `5f205d2`, sauf le tirage sur `citations.jsonl` : le catalogue reste dans
 * `programme-sport-editorial-collecte` et n'est pas recopié. Les graines Kotlin
 * ne sont pas celles de Python ; les assertions portent sur le contrat, pas sur
 * une suite d'identifiants identique.
 */
class CitationEngineTest {
    private fun card(identifier: String, extra: Map<String, String?> = emptyMap()): Map<String, String?> {
        val base = linkedMapOf<String, String?>(
            "id" to identifier,
            "text_witness" to "Texte $identifier",
            "cluster_id" to "cluster-$identifier",
            "author" to "Auteur $identifier",
            "work_title" to "Œuvre $identifier",
            "medium" to "Médium $identifier",
            "franchise" to "Franchise $identifier",
            "documentary_grade" to "A",
            "personal_use_status" to "PRIVATE_USE_REVIEWED",
        )
        extra.forEach { (key, value) -> base[key] = value }
        return base
    }

    @Test
    fun drawAcceptsNoSportContext() {
        val draw = CitationEngine::class.java.methods.filter { it.name == "draw" && it.parameterCount == 0 }
        assertEquals(1, draw.size)
    }

    @Test
    fun cycleHasNoRepeat() {
        val records = (0 until 6).map { card("c$it") }
        val engine = CitationEngine(records, random = Random(1))
        val drawn = (0 until 6).map { engine.draw().citation.id }
        assertEquals(drawn.size, drawn.toSet().size)
        val again = engine.draw()
        assertTrue(again.newCycle)
        assertTrue(again.citation.id in records.map { it.getValue("id") })
    }

    @Test
    fun sameSeedRepeatsAndOtherSeedDoesNot() {
        val records = (0 until 8).map {
            card(
                "c$it",
                mapOf("author" to null, "work_title" to null, "medium" to null, "franchise" to null, "theme" to null),
            )
        }
        val first = CitationEngine(records, random = Random(1)).draw().citation.id
        val again = CitationEngine(records, random = Random(1)).draw().citation.id
        assertEquals(first, again)
        val sequences = listOf(1, 2).map { seed ->
            val engine = CitationEngine(records, random = Random(seed))
            (0 until 5).map { engine.draw().citation.id }
        }
        assertNotEquals(sequences[0], sequences[1])
        assertNotEquals(sequences[0], records.map { it.getValue("id") })
    }

    @Test
    fun authorWorkAndThemeAreNotRepeatedWhileOthersExist() {
        val records = (0 until 5).map { card("c$it") }
        val engine = CitationEngine(records, random = Random(3))
        val drawn = (0 until 4).map { engine.draw() }
        assertEquals(4, drawn.map { it.citation.author }.toSet().size)
        assertEquals(4, drawn.map { it.citation.work }.toSet().size)
        assertEquals(4, drawn.map { it.citation.themeKey }.toSet().size)
        assertTrue(drawn.all { it.relaxation == 0 })
    }

    @Test
    fun variantWaitsUntilTheRestOfTheCycle() {
        val records = listOf(
            card("v1", mapOf("cluster_id" to "same", "author" to "Un", "work_title" to "Une")),
            card("v2", mapOf("cluster_id" to "same", "author" to "Un", "work_title" to "Une")),
            card("other", mapOf("cluster_id" to "other", "author" to "Deux", "work_title" to "Deux")),
        )
        val engine = CitationEngine(records, random = Random(4))
        val drawn = (0 until 3).map { engine.draw().citation.id }
        assertTrue(drawn.last() in setOf("v1", "v2"))
        assertTrue("other" in drawn.dropLast(1))
        assertNotEquals(setOf("v1", "v2"), drawn.take(2).toSet())
    }

    @Test
    fun variantRelaxesWhenItIsTheOnlyChoice() {
        val records = listOf(card("v1", mapOf("cluster_id" to "same")), card("v2", mapOf("cluster_id" to "same")))
        val engine = CitationEngine(records, random = Random(5))
        val first = engine.draw()
        val second = engine.draw()
        assertNotEquals(first.citation.id, second.citation.id)
        assertTrue(second.relaxation >= 5)
    }

    @Test
    fun missingMetadataDoesNotBlock() {
        val records = listOf(
            card("a", mapOf("author" to null, "work_title" to null, "medium" to null, "franchise" to null)),
            card("b", mapOf("author" to null, "work_title" to null, "medium" to null, "franchise" to null)),
        )
        val engine = CitationEngine(records, random = Random(6))
        val drawn = (0 until 2).map { engine.draw() }
        assertEquals(setOf("a", "b"), drawn.map { it.citation.id }.toSet())
        assertTrue(drawn.all { it.relaxation == 0 })
    }

    @Test
    fun blockedAndUncertainAreExcluded() {
        val records = listOf(
            card("ok"),
            card("blocked", mapOf("personal_use_status" to "SOURCE_OR_RIGHTS_BLOCKED")),
            card("unsure", mapOf("personal_use_status" to "RIGHTS_UNCERTAIN")),
            card("bad-grade", mapOf("documentary_grade" to "E", "personal_use_status" to "PRIVATE_USE_REVIEWED")),
            card("empty", mapOf("text_witness" to "  ")),
        )
        val engine = CitationEngine(records, random = Random(7))
        assertEquals(listOf("ok"), engine.eligibleIds)
        assertFalse(isEligible(Citation.fromRecord(records[1])))
        assertEquals("ok", engine.draw().citation.id)
    }

    @Test
    fun emptyCatalogRaises() {
        val engine = CitationEngine(listOf(card("blocked", mapOf("personal_use_status" to "SOURCE_OR_RIGHTS_BLOCKED"))))
        try {
            engine.draw()
            throw AssertionError("une citation bloquée ne doit pas être tirée")
        } catch (error: NoEligibleCitation) {
            assertTrue(error.message!!.contains("aucune citation"))
        }
    }

    @Test
    fun singleCitationStartsANewCycle() {
        val engine = CitationEngine(listOf(card("only")), random = Random(8))
        val first = engine.draw()
        val second = engine.draw()
        assertEquals("only", first.citation.id)
        assertFalse(first.newCycle)
        assertTrue(second.newCycle)
        assertEquals("only", second.citation.id)
    }

    @Test
    fun historySurvivesRestart() {
        val records = (0 until 4).map { card("c$it") }
        val directory = Files.createTempDirectory("citation-history")
        try {
            val path = directory.resolve("history.json")
            val shown = CitationEngine(records, store = JsonFileCitationHistory(path), random = Random(9)).draw().citation.id
            val restarted = CitationEngine(records, store = JsonFileCitationHistory(path), random = Random(9))
            assertTrue(shown in restarted.cycleShown)
            assertNotEquals(shown, restarted.draw().citation.id)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun newCitationJoinsTheOpenCycle() {
        val engine = CitationEngine(listOf(card("old")), random = Random(10))
        engine.draw()
        engine.replaceCatalog(listOf(card("old"), card("new")))
        assertEquals("new", engine.draw().citation.id)
    }

    @Test
    fun blockingRemovesACitationFromFutureDraws() {
        val engine = CitationEngine(listOf(card("keep"), card("drop")), random = Random(11))
        engine.replaceCatalog(
            listOf(card("keep"), card("drop", mapOf("personal_use_status" to "SOURCE_OR_RIGHTS_BLOCKED"))),
        )
        val drawn = (0 until 3).map { engine.draw().citation.id }
        assertTrue(drawn.all { it == "keep" })
    }
}
