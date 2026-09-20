package com.programmesport

import kotlinx.serialization.Serializable

/**
 * Result of a smoke test that talks to the local model directly: raw prompt in, raw model
 * output out, nothing else. No deterministic parser, no goal extraction, no journal write, no
 * business action — see [RawInferenceReport]. Exists to answer one factual question the Galaxy
 * recette could not answer through the Assistant alone: is the model itself unusable, or is our
 * own Assistant/service/lifecycle pipeline what prevents it from responding?
 *
 * `terminationReason` is one of "COMPLETED", "TIMEOUT", "ERROR", "MODEL_NOT_INSTALLED" or
 * "MODEL_FILE_ALTERED" — a plain string rather than [AssistantFallbackReason] on purpose: that
 * enum names *product-level* fallback decisions, several of which (memory/thermal refusal) this
 * smoke test deliberately does not apply, so reusing it here would misrepresent what happened.
 */
@Serializable
data class RawInferenceMetrics(
    val prompt: String,
    val modelId: String,
    val modelTitle: String,
    val engineWasAlreadyWarm: Boolean,
    val loadDurationMs: Long,
    val generationDurationMs: Long,
    val totalDurationMs: Long,
    val timeoutBudgetMs: Long,
    val timedOut: Boolean,
    val terminationReason: String,
    val errorClass: String? = null,
    val errorMessage: String? = null,
    val rawResponse: String? = null,
    val responseCharacters: Int = 0,
    val estimatedTokens: Int = 0,
    val estimatedTokensPerSecond: Double? = null,
    val nativeBenchmarkReport: String? = null,
    val thermalStatusAtStart: String = "inconnu",
    val systemAvailableRamBeforeBytes: Long = 0,
    val systemAvailableRamAfterBytes: Long = 0,
    val processPssBeforeKb: Long = 0,
    val processPssAfterKb: Long = 0,
    val processPssPeakKb: Long = 0,
)

/**
 * Pure formatting, unit-tested without Android: the on-device report is exactly this text, so
 * what the recette reads back is provably what was measured, not a hand-written paraphrase.
 */
object RawInferenceReport {
    private fun bytesToMb(bytes: Long): String = "%.0f Mo".format(bytes / 1_000_000.0)
    private fun kbToMb(kb: Long): String = "%.0f Mo".format(kb / 1000.0)

    fun estimateTokens(characters: Int): Int = if (characters <= 0) 0 else maxOf(1, (characters + 3) / 4)

    fun estimateTokensPerSecond(estimatedTokens: Int, generationDurationMs: Long): Double? =
        if (generationDurationMs <= 0 || estimatedTokens <= 0) null
        else estimatedTokens * 1000.0 / generationDurationMs

    fun format(m: RawInferenceMetrics): String = buildString {
        appendLine("Test brut du modèle local — isolé du moteur sportif")
        appendLine("Invite : ${m.prompt}")
        appendLine("Modèle : ${m.modelTitle} (${m.modelId})")
        appendLine("Moteur déjà chaud : ${if (m.engineWasAlreadyWarm) "oui" else "non"}")
        appendLine("Chargement du modèle : ${if (m.engineWasAlreadyWarm) "0 ms (déjà chargé)" else "${m.loadDurationMs} ms"}")
        appendLine("Génération : ${m.generationDurationMs} ms")
        appendLine("Durée totale : ${m.totalDurationMs} ms (budget ${m.timeoutBudgetMs} ms)")
        appendLine("Délai dépassé : ${if (m.timedOut) "oui" else "non"}")
        appendLine("Motif exact de terminaison : ${m.terminationReason}")
        m.errorClass?.let { appendLine("Classe d'erreur : $it") }
        m.errorMessage?.let { appendLine("Message d'erreur : $it") }
        appendLine("Caractères reçus : ${m.responseCharacters}")
        appendLine("Jetons estimés (≈4 caractères/jeton, approximation) : ${m.estimatedTokens}")
        appendLine(
            "Jetons/seconde estimés : " +
                (m.estimatedTokensPerSecond?.let { "%.1f".format(it) } ?: "non calculable")
        )
        appendLine(
            "Benchmark natif de la librairie : " +
                (m.nativeBenchmarkReport ?: "indisponible (non exposé ou non activé dans cette version)")
        )
        appendLine("État thermique au démarrage : ${m.thermalStatusAtStart}")
        appendLine(
            "RAM système disponible avant/après : ${bytesToMb(m.systemAvailableRamBeforeBytes)} / " +
                bytesToMb(m.systemAvailableRamAfterBytes)
        )
        appendLine(
            "RAM du processus d'inférence (PSS) avant/après/pic : ${kbToMb(m.processPssBeforeKb)} / " +
                "${kbToMb(m.processPssAfterKb)} / ${kbToMb(m.processPssPeakKb)}"
        )
        appendLine()
        appendLine("Réponse brute du modèle (aucune analyse, aucun filtrage) :")
        append(m.rawResponse ?: "(aucune réponse)")
    }
}

/** The three prompts the Galaxy recette named explicitly: a greeting, a plain general question,
 *  and a small conversational sporting-reasoning question — nothing else runs through the
 *  deterministic engine or the assistant's own prompt construction for this smoke test. */
object RawInferencePrompts {
    const val GREETING = "Bonjour, comment vas-tu ?"
    const val GENERAL = "Quelle est la capitale de la France ?"
    const val SPORT_REASONING = "Si je cours 5 kilomètres en 30 minutes, quelle est mon allure moyenne en minutes par kilomètre ?"
    val all = listOf(GREETING, GENERAL, SPORT_REASONING)
}
