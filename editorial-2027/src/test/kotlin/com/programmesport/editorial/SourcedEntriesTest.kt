package com.programmesport.editorial

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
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
    /** Registre `tools/editorial/sources.json` : domaine → la source est-elle secondaire ? */
    private val registry: Map<String, Boolean> = Json.parseToJsonElement(File(root, "tools/editorial/sources.json").readText())
        .jsonObject["sources"]!!.jsonArray.flatMap { source ->
            val secondary = source.jsonObject["kind"]!!.jsonPrimitive.content.startsWith("secondaire")
            source.jsonObject["domains"]!!.jsonArray.map { it.jsonPrimitive.content to secondary }
        }.toMap()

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
            fun s(key: String) = r[key]?.jsonPrimitive?.content
            val e = EditorialCorpus.default[id]
            assertNotNull("$id : absent du corpus (un identifiant n'est jamais retiré sans sa vérification)", e)
            assertTrue("$id : niveau ${s("level")}", s("level") in levels)
            val src = s("src") ?: "wikisource"
            assertTrue("$id : source $src", src in setOf("wikisource", "wikiquote", "web"))
            if (src != "web") {
                assertTrue("$id : révision épinglée", r["revid"]!!.jsonPrimitive.long > 0)
                assertTrue("$id : wiki", s("wiki")!!.matches(Regex("[a-z]{2,3}")))
            }
            val secondary = when (src) {
                "wikiquote" -> true
                "web" -> {
                    val host = java.net.URI(s("url")!!).host
                    assertTrue("$id : domaine $host hors registre des sources", host in registry)
                    registry.getValue(host)
                }
                else -> false
            }
            assertEquals("$id : une source secondaire (Wikiquote, ou registre) est marquée comme telle", secondary, s("secondary") == "true")
            assertTrue("$id : adresse de la source", s("url")?.startsWith("https://") == true)
            assertTrue("$id : empreinte de la source", s("sha256")?.matches(Regex("[0-9a-f]{64}")) == true)
            assertTrue("$id : extrait vérifié consigné", s("excerpt") != null || s("level") == "lettres, espaces de la source manquants")
            assertNotNull("$id : date de vérification", s("checked"))
            val field = s("field")
            assertTrue("$id : champ $field", field == "t" || (field == "o" && e!!.original != null))
            // Une attribution incertaine peut garder la preuve que sa formule figure dans l'enquête qui la discute
            // (source secondaire) ; jamais une preuve primaire, qui laisserait croire l'auteur établi.
            assertTrue("$id : une preuve n'accompagne qu'une citation réelle ou une réplique",
                e!!.reliability in setOf(Reliability.SOURCED, Reliability.ATTRIBUTED) ||
                    (e.reliability == Reliability.UNCERTAIN && s("secondary") == "true"))
        }
    }
}
