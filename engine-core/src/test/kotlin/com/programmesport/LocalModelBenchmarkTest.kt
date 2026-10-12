package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The comparison is what replaces "arguing from one screenshot", so its arithmetic is pinned:
 * stability is a count of deaths, speed is a median over *successful* runs only, and a table
 * with nothing to average says so rather than producing a number.
 */
class LocalModelBenchmarkTest {

    private fun run(
        modelId: String = "gemma4-e4b",
        modelTitle: String = "Gemma 4 E4B",
        budgetId: String = InferenceBudgets.BALANCED.id,
        terminationReason: String = "COMPLETED",
        totalDurationMs: Long = 6_000,
        loadDurationMs: Long = 4_000,
        tokensPerSecond: Double? = 8.0,
        processDied: Boolean = false,
        rssPeakKb: Long = 2_000_000,
        thermalEnd: String = "LIGHT",
        response: String? = "Bonjour ! Je vais bien, merci.",
    ) = LocalModelBenchmarkRun(
        modelId = modelId,
        budgetId = budgetId,
        prompt = RawInferencePrompts.GREETING,
        metrics = RawInferenceMetrics(
            prompt = RawInferencePrompts.GREETING,
            modelId = modelId,
            modelTitle = modelTitle,
            engineWasAlreadyWarm = false,
            loadDurationMs = loadDurationMs,
            generationDurationMs = totalDurationMs - loadDurationMs,
            totalDurationMs = totalDurationMs,
            timeoutBudgetMs = 90_000,
            timedOut = false,
            terminationReason = terminationReason,
            rawResponse = response,
            responseCharacters = response?.length ?: 0,
            estimatedTokensPerSecond = tokensPerSecond,
            processDied = processDied,
            processRssPeakKb = rssPeakKb,
            thermalStatusAtEnd = thermalEnd,
        ),
    )

    @Test fun `medians ignore failed runs instead of averaging them in`() {
        val rows = LocalModelBenchmark.summarise(
            listOf(
                run(totalDurationMs = 5_000),
                run(totalDurationMs = 9_000),
                run(terminationReason = "TIMEOUT", totalDurationMs = 90_000, tokensPerSecond = null, response = null),
            )
        )
        assertEquals(1, rows.size)
        assertEquals(3, rows.first().runs)
        assertEquals(2, rows.first().successes)
        assertEquals(7_000L, rows.first().medianTotalMs)
    }

    @Test fun `a table with no successful run reports no median rather than zero`() {
        val rows = LocalModelBenchmark.summarise(
            listOf(run(terminationReason = "ERROR", processDied = true, tokensPerSecond = null, response = null))
        )
        assertNull(rows.first().medianTotalMs)
        assertEquals(1, rows.first().processDeaths)
    }

    @Test fun `runs are grouped by model and by memory profile, never merged`() {
        val rows = LocalModelBenchmark.summarise(
            listOf(
                run(budgetId = InferenceBudgets.BALANCED.id),
                run(budgetId = InferenceBudgets.PRUDENT.id),
            )
        )
        assertEquals(2, rows.size)
        assertEquals(setOf("Équilibré", "Prudent"), rows.map { it.budgetTitle }.toSet())
    }

    @Test fun `the worst thermal status observed is the one reported`() {
        val rows = LocalModelBenchmark.summarise(
            listOf(run(thermalEnd = "LIGHT"), run(thermalEnd = "SEVERE"), run(thermalEnd = "MODERATE"))
        )
        assertEquals("SEVERE", rows.first().worstThermalStatus)
    }

    @Test fun `rows are ordered by how often the model actually answered`() {
        val rows = LocalModelBenchmark.summarise(
            listOf(
                run(modelId = "fragile", modelTitle = "Fragile", terminationReason = "ERROR", response = null),
                run(modelId = "solide", modelTitle = "Solide"),
                run(modelId = "solide", modelTitle = "Solide"),
            )
        )
        assertEquals("solide", rows.first().modelId)
    }

    @Test fun `the report names candidates that cannot be installed and why`() {
        val profiles = listOf(
            LocalModelProfile(
                id = "gemma4-e4b", title = "Gemma 4 E4B", storageBytes = 3_659_530_240,
                licence = "Gemma Terms of Use", androidIntegration = "LiteRT-LM",
                provenance = "Installé.", verified = true,
            ),
            LocalModelProfile(
                id = "candidat-leger", title = "Candidat plus léger", storageBytes = 0,
                licence = "à vérifier", androidIntegration = "LiteRT-LM",
                provenance = "Empreinte SHA-256 non vérifiable depuis l'environnement de développement.",
                verified = false,
            ),
        )
        val text = LocalModelBenchmark.format(LocalModelBenchmark.summarise(listOf(run())), profiles)
        assertTrue(text.contains("Candidats non installables en l'état"))
        assertTrue(text.contains("Empreinte SHA-256 non vérifiable"))
        assertTrue(text.contains("Gemma Terms of Use"))
    }

    @Test fun `an empty comparison asks for a measurement instead of inventing one`() {
        val text = LocalModelBenchmark.format(emptyList(), emptyList())
        assertTrue(text.contains("Aucune mesure"))
    }

    @Test fun `conversational excerpts are normalised and capped, never the whole answer`() {
        val long = "Bonjour !\n\n" + "a".repeat(400)
        val rows = LocalModelBenchmark.summarise(listOf(run(response = long)))
        val sample = rows.first().conversationalSamples.single()
        assertEquals(160, sample.length)
        assertTrue(sample.startsWith("Bonjour ! a"))
    }
}
