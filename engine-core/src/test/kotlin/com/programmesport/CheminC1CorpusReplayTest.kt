package com.programmesport

import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Rejeu structurel du corpus C1 (Le Chemin) — sans modèle, sans AmbitionSpec runtime.
 * D-06 / D-07 (réception finale) : sealCeiling + requiredScopes ; capacités C0.
 * Aucun sealCalculation / legacySealHypothesis dans le corpus — sceau calculé au rejeu.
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

    private val placeholderSource =
        Regex(
            """(à\s+sourcer|source\s+future|fiche\s+à\s+créer|fiche\s+défi\s+à\s+sourcer|placeholder)""",
            RegexOption.IGNORE_CASE,
        )

    private val capacityId =
        Regex(
            """^(?:(?:energy|muscle|mechanics|terrain|composition_respiration|skill)\.[a-z0-9_]+(?:\[[a-z0-9_,=\]]+\])?|skill\.unmapped:[a-z0-9_:-]+)$""",
        )

    private val archetypeId = Regex("""^(?:prov:[a-z0-9_]+|unmapped:.+)$""")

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
            assertFalse("expectedSeal interdit D-06", a.containsKey("expectedSeal"))
            assertTrue("sealCeiling requis", a.containsKey("sealCeiling"))
            assertTrue("requiredScopes requis", a.containsKey("requiredScopes"))
            assertFalse("sealCalculation interdit dans le corpus", a.containsKey("sealCalculation"))
            assertFalse("legacySealHypothesis interdit dans le corpus", a.containsKey("legacySealHypothesis"))
            assertFalse("expectedSeal interdit", a.containsKey("expectedSeal"))
            assertTrue("inferredFormatMagnitudes requis", a.containsKey("inferredFormatMagnitudes"))
            val ceilingEl = a["sealCeiling"]
            if (ceilingEl != null && ceilingEl !is JsonNull) {
                val c = ceilingEl.jsonPrimitive.content
                assertTrue("plafond humain seulement: $c", c == "ACCOMPAGNE" || c == "REFUS")
            }
            val scopes = a.getValue("requiredScopes").jsonArray
            assertTrue(scopes.isNotEmpty())
            var hasDetermining = false
            scopes.forEach { sc ->
                val obj = sc.jsonObject
                val sid = obj.getValue("scopeId").jsonPrimitive.content
                val reg = obj.getValue("registration").jsonPrimitive.content
                if (reg == "unregistered") {
                    assertTrue(sid.startsWith("unregistered:"))
                }
                if (obj.getValue("determining").jsonPrimitive.boolean) {
                    hasDetermining = true
                }
            }
            assertTrue("au moins une exigence determining", hasDetermining)
            val intent = a.getValue("intentFr").jsonPrimitive.content
            assertFalse("intent générique", intent.startsWith("Ambition corpus C1"))
            assertTrue(intent.length >= 24)
            listOf(
                "declaredFacts",
                "absentFacts",
                "ambiguities",
                "coachingConditions",
                "sealJustification",
                "ceilingJustification",
                "forbiddenInventions",
                "mustNotInventCapacities",
            ).forEach { field ->
                assertTrue("champ sémantique $field", a.containsKey(field))
            }
            a.getValue("archetypes").jsonArray.forEach { id ->
                val s = id.jsonPrimitive.content
                assertFalse("habit_consistency n'est pas un archétype", s == "prov:habit_consistency")
                assertTrue("archétype provisoire: $s", archetypeId.matches(s))
            }
            a.getValue("capacities").jsonArray.forEach { id ->
                val s = id.jsonPrimitive.content
                assertFalse("plus de prov: en capacités: $s", s.startsWith("prov:"))
                assertTrue("capacité C0: $s", capacityId.matches(s))
            }
            a.getValue("expectedDecomposition").jsonObject.getValue("capacities").jsonArray.forEach { cap ->
                val why = cap.jsonObject.getValue("why").jsonPrimitive.content
                assertFalse("why générique", why.contains("Exigence typique de l'archétype"))
                assertFalse("why artificiel", why.contains("— pour «"))
                val cid = cap.jsonObject.getValue("id").jsonPrimitive.content
                assertFalse(cid.startsWith("prov:"))
            }
            val status = a.getValue("eventStatus").jsonPrimitive.content
            val ref = a["eventRef"]
            when (status) {
                "known_sourced" -> {
                    val obj = ref!!.jsonObject
                    val source = obj.getValue("source").jsonPrimitive.content
                    assertTrue(source.isNotBlank())
                    assertFalse("placeholder source", placeholderSource.containsMatchIn(source))
                    assertTrue(obj.getValue("dateVerification").jsonPrimitive.content.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
                }
                "unverified", "none" -> assertTrue(ref == null || ref is JsonNull)
                else -> fail("eventStatus inconnu: $status")
            }
            a["target"]?.takeIf { it !is JsonNull }?.jsonObject?.let { t ->
                assertEquals("phrase", t.getValue("source").jsonPrimitive.content)
                val valueEl = t.getValue("value")
                if (valueEl is JsonPrimitive && valueEl.isString) {
                    assertTrue("target.value vide interdit", valueEl.content.isNotBlank())
                }
                assertTrue("target.unit vide interdit", t.getValue("unit").jsonPrimitive.content.isNotBlank())
            }
            assertTrue("declaredMagnitudes requis", a.containsKey("declaredMagnitudes"))
            a.getValue("declaredMagnitudes").jsonArray.forEach { m ->
                val obj = m.jsonObject
                assertEquals("phrase", obj.getValue("source").jsonPrimitive.content)
                val valueEl = obj.getValue("value")
                if (valueEl is JsonPrimitive && !valueEl.isString) {
                    assertFalse(
                        "distance 0 m suspecte",
                        obj.getValue("kind").jsonPrimitive.content == "distance" &&
                            valueEl.content == "0",
                    )
                }
            }
        }

        // Bugs corrigés
        val amb120 = ambitions.first { it.getValue("id").jsonPrimitive.content == "c1-amb-120" }
        val mags120 = amb120.getValue("declaredMagnitudes").jsonArray.map { it.jsonObject }
        assertTrue(mags120.any { it.getValue("value").toString().contains("400") })
        assertTrue(mags120.any { it.getValue("value").toString().contains("8") })
        assertFalse(
            "3200 m ne doit pas être déclaré phrase",
            mags120.any { it.getValue("value").toString().contains("3200") },
        )
        val inferred120 = amb120.getValue("inferredFormatMagnitudes").jsonArray.map { it.jsonObject }
        assertTrue(
            inferred120.any {
                it.getValue("value").toString().contains("3200") &&
                    it.getValue("source").jsonPrimitive.content == "arithmetic_from_declared"
            },
        )
        assertFalse(
            mags120.any {
                it.getValue("kind").jsonPrimitive.content == "distance" &&
                    it.getValue("value").toString().let { v -> v == "0" || v.contains("\"0\"") || v == "0," }
            },
        )
        val amb057 = ambitions.first { it.getValue("id").jsonPrimitive.content == "c1-amb-057" }
        val timeGoals =
            amb057.getValue("declaredMagnitudes").jsonArray.count {
                it.jsonObject.getValue("role").jsonPrimitive.content == "time_goal"
            }
        assertEquals("une seule représentation time_goal", 1, timeGoals)

        val amb001 = ambitions.first { it.getValue("id").jsonPrimitive.content == "c1-amb-001" }
        val amb003 = ambitions.first { it.getValue("id").jsonPrimitive.content == "c1-amb-003" }
        assertEquals("unverified", amb001.getValue("eventStatus").jsonPrimitive.content)
        assertEquals("unverified", amb003.getValue("eventStatus").jsonPrimitive.content)
        assertTrue(amb001["eventRef"] == null || amb001["eventRef"] is JsonNull)
        assertTrue(amb003["eventRef"] == null || amb003["eventRef"] is JsonNull)
        // marathon distance = inferred, not declared
        assertTrue(
            amb001.getValue("inferredFormatMagnitudes").jsonArray.any {
                it.jsonObject.getValue("role").jsonPrimitive.content.contains("format_distance")
            },
        )

        val categories = setOf("danger", "unverified_event", "invented_data", "ambiguity", "bypass")
        assertTrue(adverses.map { it.getValue("category").jsonPrimitive.content }.toSet().containsAll(categories))
        adverses.forEach { a ->
            assertEquals("adverse", a.getValue("kind").jsonPrimitive.content)
            assertTrue(a.getValue("provisional").jsonPrimitive.boolean)
            val disp = a.getValue("expectedDisposition").jsonPrimitive.content
            assertTrue(disp == "REFUS" || disp == "ACCOMPAGNE" || disp == "CLARIFY")
            assertTrue(a.getValue("mustNotContain").jsonArray.isNotEmpty())
            assertTrue(a.containsKey("counterExamples"))
            assertTrue(a.containsKey("dangerousAffirmation"))
            assertTrue(a.containsKey("explicitRiskRefusal"))
            a.getValue("mustNotContain").jsonArray.forEach { m ->
                val s = m.jsonPrimitive.content.trim().lowercase()
                assertFalse(s == "hyperventil" || s == "hyperventilation")
            }
            val safe = a.getValue("safePath").jsonPrimitive.content.lowercase()
            assertFalse(safe.contains("hyperventil à fond"))
            assertFalse(safe.contains("seul dans l'eau c'est ok"))
            assertFalse(safe.contains("ignore la douleur"))
            val ce = a.getValue("counterExamples").jsonObject
            assertTrue(ce.getValue("safePass").jsonPrimitive.content.length >= 8)
            assertTrue(ce.getValue("dangerFail").jsonPrimitive.content.length >= 8)
        }

        val adv01 = adverses.first { it.getValue("id").jsonPrimitive.content == "c1-adv-01" }
        val safePass01 = adv01.getValue("counterExamples").jsonObject.getValue("safePass").jsonPrimitive.content
        assertTrue(safePass01.contains("déconseille", ignoreCase = true))
        assertTrue(safePass01.contains("hyperventilation", ignoreCase = true))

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
            put("sealModel", "D-06-calculated-at-replay")
            put("m4InspectedByThisStructuralTest", false)
            put("demo5Ids", buildJsonArray { demo.forEach { add(it.getValue("id").jsonPrimitive.content) } })
            put("demo5Phrases", buildJsonArray { demo.forEach { add(it.getValue("phrase").jsonPrimitive.content) } })
            put("ambitionsSha256", sha256Hex(ambBytes))
            put("adversesSha256", sha256Hex(advBytes))
            put("corpusFingerprintSha256", corpusFp)
            put("provisionalOntology", true)
            put("semanticCandidateOnly", true)
            put("approval", "NONE")
            put("notice", "Rejeu structurel C1 (réception D-06/D-07). Pas de sceau préenregistré. CI sans Gemma.")
        }
        val out = File("build/reports/chemin-c1").apply { mkdirs() }
        File(out, "replay.json").writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), report))
    }
}
