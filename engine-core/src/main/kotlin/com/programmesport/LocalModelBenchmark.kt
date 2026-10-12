package com.programmesport

import kotlinx.serialization.Serializable

/**
 * Comparison criteria the 0.36 recette listed, in its own order, for deciding whether to keep a
 * local model or replace it.
 *
 * Two of them cannot be measured by running the model and are therefore carried as catalogue
 * facts rather than inferred: [LocalModelProfile.licence] and
 * [LocalModelProfile.androidIntegration]. Every other criterion comes from a real run.
 */
@Serializable
data class LocalModelProfile(
    val id: String,
    val title: String,
    /** Weights on disk. The one figure known before anything is run. */
    val storageBytes: Long,
    val licence: String,
    val androidIntegration: String,
    /** How the weights reach the device, or why they cannot yet. Never invented. */
    val provenance: String,
    /** False while no verified digest exists for this entry: it is then a candidate, not an option. */
    val verified: Boolean,
)

/**
 * One measured run of one model under one memory profile. Several of these make a comparison.
 */
@Serializable
data class LocalModelBenchmarkRun(
    val modelId: String,
    val budgetId: String,
    val prompt: String,
    val metrics: RawInferenceMetrics,
)

@Serializable
data class LocalModelBenchmarkRow(
    val modelId: String,
    val modelTitle: String,
    val budgetTitle: String,
    val runs: Int,
    val successes: Int,
    /** Null when nothing succeeded: an average over failures would be a fabricated figure. */
    val medianTotalMs: Long?,
    val medianLoadMs: Long?,
    val bestTokensPerSecond: Double?,
    val peakProcessRssKb: Long,
    val worstThermalStatus: String,
    val processDeaths: Int,
    /** Verdicts observed across the runs, most frequent first. */
    val verdicts: List<String>,
    val conversationalSamples: List<String>,
)

/**
 * Aggregates repeated smoke-test runs into the comparison table the recette asked for.
 *
 * Pure and unit-tested: the decision "this model is not rational on this device" has to rest on
 * something reproducible, and three cycles of arguing from single screenshots is what made it
 * unresolvable. Stability is a count of deaths, not an impression; speed is a median, not the
 * one run someone remembers.
 */
object LocalModelBenchmark {

    private val THERMAL_ORDER = listOf(
        "NONE", "LIGHT", "MODERATE", "SEVERE", "CRITICAL", "EMERGENCY", "SHUTDOWN",
    )

    fun summarise(runs: List<LocalModelBenchmarkRun>): List<LocalModelBenchmarkRow> =
        runs.groupBy { it.modelId to it.budgetId }
            .map { (key, group) -> row(key.first, key.second, group) }
            .sortedWith(compareByDescending<LocalModelBenchmarkRow> { it.successes }.thenBy { it.modelTitle })

    private fun row(
        modelId: String,
        budgetId: String,
        group: List<LocalModelBenchmarkRun>,
    ): LocalModelBenchmarkRow {
        val completed = group.filter { it.metrics.terminationReason == "COMPLETED" }
        val verdicts = group.map { InferenceDiagnosis.classify(it.metrics).suspectLabel }
        return LocalModelBenchmarkRow(
            modelId = modelId,
            modelTitle = group.first().metrics.modelTitle,
            budgetTitle = InferenceBudgets.byId(budgetId).title,
            runs = group.size,
            successes = completed.size,
            medianTotalMs = median(completed.map { it.metrics.totalDurationMs }),
            medianLoadMs = median(completed.map { it.metrics.loadDurationMs }),
            bestTokensPerSecond = completed.mapNotNull { it.metrics.estimatedTokensPerSecond }.maxOrNull(),
            peakProcessRssKb = group.maxOfOrNull {
                maxOf(it.metrics.processRssPeakKb, it.metrics.processPssPeakKb)
            } ?: 0L,
            worstThermalStatus = group
                .flatMap { listOf(it.metrics.thermalStatusAtStart, it.metrics.thermalStatusAtEnd) }
                .maxByOrNull { THERMAL_ORDER.indexOf(it).takeIf { index -> index >= 0 } ?: -1 }
                ?: "inconnu",
            processDeaths = group.count { it.metrics.processDied },
            verdicts = verdicts.groupingBy { it }.eachCount().entries
                .sortedByDescending { it.value }
                .map { "${it.key} ×${it.value}" },
            // A short excerpt is enough to judge conversational quality, and keeps a report
            // readable; the full answers stay in each individual run's own report.
            conversationalSamples = completed.mapNotNull { it.metrics.rawResponse }
                .map { it.trim().replace(Regex("\\s+"), " ").take(160) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(3),
        )
    }

    private fun median(values: List<Long>): Long? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
    }

    private fun mb(bytes: Long): String = "%.0f Mo".format(bytes / 1_000_000.0)
    private fun kbToMb(kb: Long): String = "%.0f Mo".format(kb / 1000.0)

    fun format(rows: List<LocalModelBenchmarkRow>, profiles: List<LocalModelProfile>): String = buildString {
        appendLine("Comparatif des modèles locaux — mesures réelles sur cet appareil")
        if (rows.isEmpty()) {
            appendLine()
            append("Aucune mesure : lancer au moins un test brut avant de comparer.")
            return@buildString
        }
        rows.forEach { row ->
            val profile = profiles.firstOrNull { it.id == row.modelId }
            appendLine()
            appendLine("${row.modelTitle} · profil ${row.budgetTitle}")
            appendLine("  Réussites : ${row.successes}/${row.runs}")
            appendLine("  Morts du processus : ${row.processDeaths}")
            appendLine("  Durée totale médiane : ${row.medianTotalMs?.let { "$it ms" } ?: "aucune réussite"}")
            appendLine("  Chargement médian : ${row.medianLoadMs?.let { "$it ms" } ?: "aucune réussite"}")
            appendLine(
                "  Meilleur débit : " +
                    (row.bestTokensPerSecond?.let { "%.1f jetons/s".format(it) } ?: "non mesuré")
            )
            appendLine("  Empreinte mémoire maximale : ${kbToMb(row.peakProcessRssKb)}")
            appendLine("  État thermique le plus élevé : ${row.worstThermalStatus}")
            profile?.let {
                appendLine("  Stockage : ${mb(it.storageBytes)}")
                appendLine("  Licence : ${it.licence}")
                appendLine("  Intégration Android : ${it.androidIntegration}")
            }
            appendLine("  Verdicts : ${row.verdicts.joinToString(" · ")}")
            if (row.conversationalSamples.isEmpty()) {
                appendLine("  Qualité conversationnelle : aucune réponse à juger.")
            } else {
                appendLine("  Extraits de réponse :")
                row.conversationalSamples.forEach { appendLine("    « $it »") }
            }
        }
        val unverified = profiles.filterNot { it.verified }
        if (unverified.isNotEmpty()) {
            appendLine()
            appendLine("Candidats non installables en l'état :")
            unverified.forEach { appendLine("  · ${it.title} — ${it.provenance}") }
        }
    }
}
