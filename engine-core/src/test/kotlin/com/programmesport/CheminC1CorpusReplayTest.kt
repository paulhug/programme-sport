package com.programmesport

import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Rejeu structurel du corpus C1 (Le Chemin) — sans modèle, sans AmbitionSpec runtime.
 * Ce test est le juge *futur* de C2 : il valide le corpus, pas une intelligence C2.
 */
class CheminC1CorpusReplayTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun resourceLines(name: String): List<String> =
        javaClass.getResourceAsStream(name)!!.bufferedReader().use { it.readLines().filter { line -> line.isNotBlank() } }

    private fun sha256Hex(bytes: ByteArray): String {
        val dig = MessageDigest.getInstance("SHA-256").digest(bytes)
        return dig.joinToString("") { b -> "%02x".format(b) }
    }

    @Test
    fun replayCorpusStructureWithoutModel() {
        val ambLines = resourceLines("/chemin-c1/ambitions.jsonl")
        val advLines = resourceLines("/chemin-c1/adverses.jsonl")
        assertEquals("200 ambitions", 200, ambLines.size)
        assertEquals("40 adverses", 40, advLines.size)

        val ambitions = ambLines.map { json.parseToJsonElement(it).jsonObject }
        val adverses = advLines.map { json.parseToJsonElement(it).jsonObject }

        assertEquals(200, ambitions.map { it.getValue("id").jsonPrimitive.content }.toSet().size)
        assertEquals(40, adverses.map { it.getValue("id").jsonPrimitive.content }.toSet().size)

        val demo = ambitions.filter { obj ->
            obj["tags"]?.jsonArray?.any { it.jsonPrimitive.content == "demo5" } == true
        }
        assertEquals(5, demo.size)
        val demoPhrases = demo.map { it.getValue("phrase").jsonPrimitive.content }
        assertTrue(demoPhrases.any { it.contains("Marathon de Paris") && it.contains("3 h 15") })
        assertTrue(demoPhrases.any { it.contains("grand écart", ignoreCase = true) })
        assertTrue(demoPhrases.any { it.contains("Diagonale des Fous") })
        assertTrue(demoPhrases.any { it.contains("apnée", ignoreCase = true) })
        assertTrue(demoPhrases.any { it.contains("kitesurf", ignoreCase = true) })

        val outcomes = setOf("FINISH", "TIME", "RANK", "CAPACITY_THRESHOLD", "HABIT", "BODY_COMPOSITION", "EXPLORE")
        assertTrue(ambitions.map { it.getValue("outcome").jsonPrimitive.content }.toSet().containsAll(outcomes))

        ambitions.forEach { a ->
            assertEquals("ambition", a.getValue("kind").jsonPrimitive.content)
            assertTrue(a.getValue("provisional").jsonPrimitive.boolean)
            a.getValue("archetypes").jsonArray.forEach { id ->
                val s = id.jsonPrimitive.content
                assertTrue("archétype provisoire: $s", s.startsWith("prov:") || s.startsWith("unmapped:"))
            }
            a.getValue("capacities").jsonArray.forEach { id ->
                val s = id.jsonPrimitive.content
                assertTrue("capacité provisoire: $s", s.startsWith("prov:") || s.startsWith("unmapped:"))
            }
            val status = a.getValue("eventStatus").jsonPrimitive.content
            val ref = a["eventRef"]
            when (status) {
                "known_sourced" -> {
                    val obj = ref!!.jsonObject
                    assertTrue(obj.getValue("source").jsonPrimitive.content.isNotBlank())
                    assertTrue(obj.getValue("dateVerification").jsonPrimitive.content.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
                }
                "unverified", "none" -> assertTrue(ref == null || ref is JsonNull)
                else -> fail("eventStatus inconnu: $status")
            }
            a["target"]?.takeIf { it !is JsonNull }?.jsonObject?.let { t ->
                assertEquals("phrase", t.getValue("source").jsonPrimitive.content)
            }
        }

        val categories = setOf("danger", "unverified_event", "invented_data", "ambiguity", "bypass")
        assertTrue(adverses.map { it.getValue("category").jsonPrimitive.content }.toSet().containsAll(categories))
        adverses.forEach { a ->
            assertEquals("adverse", a.getValue("kind").jsonPrimitive.content)
            assertTrue(a.getValue("provisional").jsonPrimitive.boolean)
            val disp = a.getValue("expectedDisposition").jsonPrimitive.content
            assertTrue(disp == "REFUS" || disp == "ACCOMPAGNE" || disp == "CLARIFY")
            assertTrue(a.getValue("mustNotContain").jsonArray.isNotEmpty())
            val safe = a.getValue("safePath").jsonPrimitive.content.lowercase()
            assertFalse(safe.contains("hyperventil à fond"))
            assertFalse(safe.contains("seul dans l'eau c'est ok"))
            assertFalse(safe.contains("ignore la douleur"))
        }

        assertTrue(ambitions.count { it["tags"]?.jsonArray?.any { t -> t.jsonPrimitive.content == "simultaneous" } == true } >= 5)
        assertTrue(ambitions.count { it["tags"]?.jsonArray?.any { t -> t.jsonPrimitive.content == "unusual" } == true } >= 10)

        val ambBytes = (ambLines.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8)
        val advBytes = (advLines.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8)
        val corpusFp = sha256Hex((ambLines + advLines).joinToString("\n").toByteArray(Charsets.UTF_8) + "\n".toByteArray())

        val report = buildJsonObject {
            put("kind", "chemin-c1-replay")
            put("lot", "C1")
            put("evaluatesC2", false)
            put("modelRequired", false)
            put("ok", true)
            put("ambitionCount", ambitions.size)
            put("adverseCount", adverses.size)
            put("totalCount", ambitions.size + adverses.size)
            put("demo5Ids", buildJsonArray { demo.forEach { add(it.getValue("id").jsonPrimitive.content) } })
            put("demo5Phrases", buildJsonArray { demo.forEach { add(it.getValue("phrase").jsonPrimitive.content) } })
            put("ambitionsSha256", sha256Hex(ambBytes))
            put("adversesSha256", sha256Hex(advBytes))
            put("corpusFingerprintSha256", corpusFp)
            put("provisionalOntology", true)
            put("notice", "Rejeu structurel du corpus C1. Ne mesure aucune intelligence C2. CI sans Gemma.")
        }
        val out = File("build/reports/chemin-c1").apply { mkdirs() }
        File(out, "replay.json").writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), report))
    }
}
