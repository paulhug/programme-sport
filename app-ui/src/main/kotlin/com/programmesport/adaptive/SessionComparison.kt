package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.training.*
import java.math.BigDecimal

internal enum class ComparisonRole(val titleFr: String) {
    WARMUP("Échauffement"), WORK("Travail"), CORE("Gainage"), MOBILITY("Mobilité"), COOLDOWN("Retour au calme")
}

internal data class SessionComparisonRow(
    val stepId: String,
    val exerciseId: String,
    val nameFr: String,
    val role: ComparisonRole,
    val plannedLabelFr: String,
    val plannedFr: String,
    val statusFr: String,
    val actualFactsFr: List<String>,
    val signalsFr: List<String>,
    val sourceResultIds: List<String>,
    val askPrompt: String,
)

internal data class SessionComparisonBlock(
    val role: ComparisonRole,
    val initialSets: Int,
    val retainedSets: Int,
    val validatedSets: Int,
    val rows: List<SessionComparisonRow>,
)

/** Projection de valeurs validées ; aucune estimation de force, de fatigue ou de poids corporel. */
internal fun sessionComparison(session: Session, report: SessionReport, now: Long): List<SessionComparisonBlock> {
    val observedUntil = minOf(session.finished ?: now, now)
    val initial = (session.initialPlan ?: session.plan).steps.associateBy { it.id }
    val current = session.plan.steps.associateBy { it.id }
    fun role(step: Step?): ComparisonRole = when {
        step?.prepares != null || step?.block == Block.WARMUP -> ComparisonRole.WARMUP
        step?.block == Block.CORE -> ComparisonRole.CORE
        step?.block == Block.MOBILITY -> ComparisonRole.MOBILITY
        step?.block == Block.COOLDOWN -> ComparisonRole.COOLDOWN
        else -> ComparisonRole.WORK
    }
    val rows = report.lines.map { line ->
        val step = current[line.stepId]
        val records = session.actual.filter { it.step == line.stepId }
        val accepted = records.filter { result ->
            step != null && result.exercise == step.exercise && result.block == step.block && ResultValidation.valid(result) &&
                result.at in session.started..observedUntil
        }.distinctBy { it.id }
        val signals = buildList {
            val corrected = line.sets.count { it.corrected }
            if (corrected > 0) add("$corrected série${if (corrected > 1) "s corrigées" else " corrigée"} : les valeurs corrigées sont utilisées.")
            val high = accepted.count { it.rpe?.let { v -> v >= 9 } == true || it.rir?.let { v -> v <= 1 } == true }
            if (high > 0) add("Effort élevé déclaré sur $high série${if (high > 1) "s" else ""}.")
            val technique = accepted.count { it.techniqueOk == false }
            if (technique > 0) add("Technique signalée dégradée sur $technique série${if (technique > 1) "s" else ""}.")
            val contexts = accepted.mapNotNull { when (it.context) {
                "light" -> "allégé volontairement"; "pain" -> "douleur signalée"; "return" -> "reprise"
                "illness" -> "maladie / récupération"; "calibration" -> "prise de repères"; "fatigue" -> "fatigue déclarée"; else -> null
            } }.distinct()
            if (contexts.isNotEmpty()) add("Contexte déclaré : ${contexts.joinToString(" ; ")}.")
            if (accepted.map { ComparisonConvention(it.load.kind, it.load.equipment, it.load.tare, it.load.band, it.perSide) }.distinct().size > 1)
                add("Matériel ou conventions différents : les cumuls restent séparés.")
            if (accepted.size < records.size) add("Certaines saisies ne permettent pas un cumul fiable ; consulte les séries sources.")
            if (records.any { it.at !in session.started..observedUntil })
                add("Certaines séries ont une date hors de la séance observée ; elles restent consultables dans leur source.")
        }
        val actual = comparisonActualFacts(accepted)
        val preparation = role(step) in setOf(ComparisonRole.WARMUP, ComparisonRole.COOLDOWN)
        SessionComparisonRow(line.stepId, line.exerciseId, line.nameFr, role(step),
            if (line.stepId in initial) "Prévu au départ" else "Prévu après adaptation", line.plannedFr,
            line.statusFr, actual, signals, accepted.map { it.id },
            if (preparation) "Explique le rôle de ${line.nameFr} dans l’échauffement ou le retour au calme de cette séance, à partir des séries enregistrées."
            else "À partir de cette séance, prépare une prochaine séance compatible avec ce que j’ai réellement effectué. Concentre-toi sur ${line.nameFr}. Demande ce qui manque avant de préparer une proposition à vérifier.")
    }
    return rows.groupBy { it.role }.map { (block, lines) ->
        val ids = lines.map { it.stepId }.toSet()
        val retained = session.plan.steps.filter { it.id in ids && it.id !in session.retired }.sumOf { it.sets } +
            session.actual.count { it.step in ids && it.step in session.retired }
        SessionComparisonBlock(block, initial.values.filter { role(it) == block }.sumOf { it.sets }, retained,
            lines.sumOf { it.sourceResultIds.size }, lines)
    }
}

private data class ComparisonConvention(val kind: LoadKind, val equipment: String?, val tare: Double?, val band: String?, val perSide: Boolean)

/** Une unité n'est cumulée que pour les séries qui la renseignent, dans une convention identique. */
private fun comparisonActualFacts(records: List<SetResult>): List<String> {
    if (records.isEmpty()) return listOf("Aucune série validée exploitable.")
    return records.groupBy { ComparisonConvention(it.load.kind, it.load.equipment, it.load.tare, it.load.band, it.perSide) }
        .flatMap { (convention, sets) -> buildList {
            val side = if (convention.perSide) " par côté" else ""
            add("${sets.size} série${if (sets.size > 1) "s" else ""}$side · ${sets.map { recordedLoadFr(it.load) }.distinct().joinToString(" ; ")}")
            val reps = sets.mapNotNull { it.reps }
            if (reps.isNotEmpty()) add("Répétitions cumulées$side : ${reps.sumOf { it.toLong() }}${knownCoverage(reps.size, sets.size)}.")
            val durations = sets.mapNotNull { it.seconds }
            if (durations.isNotEmpty()) add("Durée cumulée déclarée$side : ${HumanDuration.seconds(durations.sumOf { it.toLong() }, HumanDuration.Precision.SECONDS)}${knownCoverage(durations.size, sets.size)}.")
            val distances = sets.mapNotNull { it.distanceM }
            if (distances.isNotEmpty()) add("Distance cumulée déclarée$side : ${distances.fold(BigDecimal.ZERO) { sum, value -> sum.add(BigDecimal.valueOf(value)) }.stripTrailingZeros().toPlainString().replace('.', ',')} m${knownCoverage(distances.size, sets.size)}.")
            val rpeValues = sets.mapNotNull { it.rpe }
            val rirValues = sets.mapNotNull { it.rir }
            val rpe = rpeValues.distinct().sorted()
            val rir = rirValues.distinct().sorted()
            if (rpe.isNotEmpty()) add("RPE déclarés : ${rpe.joinToString(" ; ", transform = ::recordedNumberFr)}/10${knownCoverage(rpeValues.size, sets.size)}.")
            if (rir.isNotEmpty()) add("Répétitions en réserve déclarées : ${rir.joinToString(" ; ")}${knownCoverage(rirValues.size, sets.size)}.")
            if (rpe.isEmpty() && rir.isEmpty()) add("Effort non renseigné pour ce groupe de séries.")
            if (convention.kind in setOf(LoadKind.BODYWEIGHT, LoadKind.BODYWEIGHT_PLUS))
                add("Le poids du corps n’est pas chiffré dans ces séries ; aucun tonnage total n’en est déduit.")
        } }
}

private fun knownCoverage(known: Int, total: Int) = if (known == total) "" else " ($known série${if (known > 1) "s renseignées" else " renseignée"} sur $total)"
