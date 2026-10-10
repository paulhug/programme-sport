package com.programmesport.editorial

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Citations sourcées vérifiées (EDITORIAL-2027, « Sources vérifiées ») : chaque entrée d'un fragment
 * `sourced-*.jsonl` a été retrouvée mot pour mot dans une révision précise de Wikisource, consignée dans
 * `tools/editorial/verified.jsonl`. Ce test, sans réseau, garde le lien entre corpus et manifeste ; la
 * relecture des révisions elle-même est rejouée par `tools/editorial/verify.py`.
 */
class SourcedEntriesTest {
    /** Racine du dépôt, depuis la racine (harnais) ou depuis le module (Gradle). */
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "tools/editorial/verified.jsonl").isFile }
        ?: error("tools/editorial/verified.jsonl introuvable depuis ${File("").absolutePath}")
    private val editorial = File(root, "editorial-2027/src/main/resources/editorial")
    private val records = File(root, "tools/editorial/verified.jsonl").readLines().filter { it.isNotBlank() }
        .map { Json.parseToJsonElement(it).jsonObject }

    @Test fun everySourcedEntryWasFoundWordForWordInAPinnedRevision() {
        val verified = records.groupBy { it["id"]!!.jsonPrimitive.content }
        val shards = File(editorial, "shards.txt").readLines().map { it.trim() }.filter { it.startsWith("sourced-") }
        assertTrue("au moins un fragment sourcé", shards.isNotEmpty())
        val entries = shards.flatMap { EditorialCorpus.parseLines(File(editorial, it).readText()) }
        assertTrue(entries.size >= 50)
        entries.forEach { e ->
            val r = verified[e.id]
            assertNotNull("${e.id} : aucune vérification consignée", r)
            assertEquals("${e.id} : une seule vérification par champ", r!!.size, r.map { it["field"]!!.jsonPrimitive.content }.toSet().size)
            assertTrue("${e.id} : le texte affiché est vérifié (ou l'original, pour une traduction)",
                r.any { it["field"]!!.jsonPrimitive.content == if (e.lang == "fr") "t" else "o" })
            assertEquals(e.id, Reliability.SOURCED, e.reliability)
            assertEquals(e.id, Usage.PUBLIC_DOMAIN, e.usage)
            assertNotNull("${e.id} : auteur", e.author)
            assertNotNull("${e.id} : référence précise", e.source)
            if (e.lang != "fr") assertNotNull("${e.id} : traducteur", e.translation)
        }
    }

    @Test fun theManifestOnlyPointsToRealEntriesAndPinnedRevisions() {
        val levels = setOf("exact", "mots", "mots, orthographe modernisée", "mots, graphie latine", "lettres, espaces de la source manquants")
        records.forEach { r ->
            val id = r["id"]!!.jsonPrimitive.content
            val e = EditorialCorpus.default[id]
            assertNotNull("$id : absent du corpus (un identifiant n'est jamais retiré sans sa vérification)", e)
            assertTrue("$id : niveau ${r["level"]}", r["level"]!!.jsonPrimitive.content in levels)
            assertTrue("$id : révision épinglée", r["revid"]!!.jsonPrimitive.long > 0)
            assertTrue("$id : wiki", r["wiki"]!!.jsonPrimitive.content.matches(Regex("[a-z]{2,3}")))
            val field = r["field"]!!.jsonPrimitive.content
            assertTrue("$id : champ $field", field == "t" || (field == "o" && e!!.original != null))
        }
    }
}
