package com.programmesport.safety

import com.programmesport.RunningRoute
import com.programmesport.map.RouteIndex
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Évaluation d'un itinéraire, segment par segment. Pur (aucune horloge, aucun réseau, aucun
 * journal) ; `nowMillis` n'est utilisé que pour dater l'ancienneté des signalements.
 */
class SegmentConfidence(
    private val feedbackMatchM: Double = 20.0,
    private val feedbackStaleDays: Int = 365,
) {
    companion object {
        /** Fenêtre minimale d'une pente (m). */
        const val WINDOW_M = 100.0
        /** Une borne de portion raide plus proche que ceci d'une frontière de données s'y rattache. */
        const val STEEP_SNAP_M = 60.0
    }

    data class Input(
        val route: RunningRoute,
        val mode: SafetyMode,
        /** Données placées (une liste par source). */
        val sources: List<EvidenceSources.Placed> = emptyList(),
        val feedback: List<SegmentFeedback> = emptyList(),
        val nowMillis: Long? = null,
    )

    fun assess(input: Input): RouteAssessment {
        val route = input.route
        val index = RouteIndex(route)
        val length = index.lengthM
        val gaps = index.legs.zipWithNext { a, b -> RouteIndex.haversine(a.points.last(), b.points.first()) }
        val geometry = when {
            !route.points.all { it.valid() } || length <= 0 -> GeometryStatus.INVALID
            gaps.any { it > 0.01 } -> GeometryStatus.UNPROVEN_JUNCTION
            else -> GeometryStatus.VALID
        }
        // Données placées (et seulement elles) ; une source non placée ne sert qu'au résumé.
        val placed = input.sources.filter { it.positional }.flatMap { it.evidence }
        val unplaced = input.sources.filterNot { it.positional }.flatMap { it.evidence }
        val feedback = input.feedback.mapNotNull { f -> locate(index, f)?.let { (a, b) -> Triple(a, b, f) } }
        val elevations = (input.sources.flatMap { it.elevations } + EvidenceSources.routeElevations(route)).sortedBy { it.first }

        // Découpage aux frontières de toutes les données.
        val dataCuts = (listOf(0.0, length) + placed.flatMap { listOf(it.fromM, it.toM) } + feedback.flatMap { listOf(it.first, it.second) } +
            index.legs.drop(1).map { it.startM }).map { it.coerceIn(0.0, length) }
        // Et aux bornes des portions très raides : 100 m raides ne rendent pas « difficile » tout un tronçon de plusieurs
        // kilomètres. Une borne à moins de STEEP_SNAP_M d'une autre s'y rattache (pas de fragment sans pente mesurable).
        val steepCuts = steepIntervals(elevations, SegmentRules.hardGradePct(input.mode)).flatMap { listOf(it.first, it.second) }
            .map { it.coerceIn(0.0, length) }.filter { c -> dataCuts.none { kotlin.math.abs(it - c) < STEEP_SNAP_M } }
        val cuts = (dataCuts + steepCuts).sorted().fold(mutableListOf<Double>()) { acc, d -> if (acc.isEmpty() || d - acc.last() > 0.5) acc += d; acc }
        val raw = cuts.zipWithNext().map { (a, b) ->
            val mid = (a + b) / 2
            val here = placed.filter { mid >= it.fromM && mid <= it.toM }
            val reasons = here.flatMap { SegmentRules.evaluate(it.tags, it.source, input.mode) }.toMutableList()
            // Ponts et tunnels : le modèle de relief donne le fond de vallée ou le dessus de la colline, pas la voie.
            val structure = here.any { e -> e.tags["bridge"].let { it != null && it != "no" } || e.tags["tunnel"].let { it != null && it != "no" } ||
                e.tags.containsKey("position_par_rapport_au_sol") }
            val slope = if (structure) null else slopeStats(elevations, a, b)
            slope?.let { reasons += SegmentRules.slope(it, input.mode) }
            // Un sentier IGN n'a pas d'échelle de difficulté : sans relief connu non plus, rien ne permet de le dire adapté.
            if (slope == null && reasons.any { it.code == "ign_trail" }) {
                reasons += Reason("ign_trail_no_relief", "Sentier : difficulté et relief inconnus — données insuffisantes pour garantir ce segment",
                    EvidenceSource.IGN, SegmentVerdict.INSUFFICIENT_DATA)
            }
            feedback.filter { mid >= it.first && mid <= it.second }.forEach { (_, _, f) -> reasons += feedbackReason(f, input) }
            val verdict = verdictOf(reasons)
            SegmentAssessment(a, b, verdict, reasons.distinctBy { it.code + it.source }, slope, here.map { it.source }.toSet())
        }
        val segments = merge(raw)
        val byVerdict = SegmentVerdict.entries.associateWith { v -> segments.filter { it.verdict == v }.sumOf { it.lengthM } }
        val covered = segments.filter { it.sources.isNotEmpty() }.sumOf { it.lengthM }
        val coverage = if (length > 0) covered / length else 0.0
        val positional = input.sources.isEmpty() || input.sources.all { it.positional }
        return RouteAssessment(input.mode, geometry, gaps.filter { it > 0.01 }, segments, coverage, positional, byVerdict,
            summary(input, geometry, gaps, segments, byVerdict, coverage, unplaced, length))
    }

    /** Verdict = la raison la plus sévère ; sans raison « positive », un segment reste incertain. */
    fun verdictOf(reasons: List<Reason>): SegmentVerdict {
        val worst = reasons.mapNotNull { it.impact }.maxByOrNull { it.severity }
        val positive = reasons.any { it.positive }
        return when {
            worst != null && worst.severity >= SegmentVerdict.ATYPICAL_OR_DIFFICULT.severity -> worst
            worst == SegmentVerdict.INSUFFICIENT_DATA -> SegmentVerdict.INSUFFICIENT_DATA
            positive -> SegmentVerdict.LIKELY_SUITABLE
            else -> SegmentVerdict.INSUFFICIENT_DATA
        }
    }

    private fun feedbackReason(f: SegmentFeedback, input: Input): Reason {
        val stale = input.nowMillis?.let { (it - f.observedAtMillis) > feedbackStaleDays * 86_400_000L } == true
        val when_ = if (stale) " (signalement ancien, la situation a pu changer)" else ""
        val modeNote = if (f.travel != null && f.travel != input.mode.travel) " — observé dans un autre mode" else ""
        val note = f.noteFr?.let { " : « $it »" } ?: ""
        return when (f.kind) {
            FeedbackKind.PASSED_OK -> Reason("user_ok", "Vous l'avez parcouru sans difficulté$when_$modeNote", EvidenceSource.USER, null, positive = !stale && f.travel == input.mode.travel)
            FeedbackKind.EASIER_THAN_SHOWN -> Reason("user_easier", "Plus facile qu'indiqué selon vous$when_$note — les restrictions de la source restent affichées", EvidenceSource.USER, null)
            else -> Reason("user_${f.kind.name.lowercase()}", "${f.kind.labelFr} selon votre signalement$when_$modeNote$note", EvidenceSource.USER, f.kind.impact)
        }
    }

    /** Intervalle de l'itinéraire couvert par un signalement : ≥ 80 % de ses points à moins de `feedbackMatchM`. */
    fun locate(index: RouteIndex, f: SegmentFeedback): Pair<Double, Double>? {
        var near: Double? = null
        val hits = f.geometry.mapNotNull { p -> index.locate(p, feedbackMatchM, near)?.also { near = it.distanceM }?.distanceM }
        if (hits.size < f.geometry.size * 0.8 || hits.size < 2) return null
        val a = hits.min(); val b = hits.max()
        return if (b - a < 1.0) null else a to b
    }

    /** Intervalles où une fenêtre d'au moins [WINDOW_M] dépasse [hard] %, sur les altitudes lissées comme pour [slopeStats]. */
    internal fun steepIntervals(ele: List<Pair<Double, Double>>, hard: Double): List<Pair<Double, Double>> {
        if (ele.size < 3) return emptyList()
        val pts = ele.indices.map { i -> ele[i].first to listOf(ele.getOrNull(i - 1), ele[i], ele.getOrNull(i + 1)).filterNotNull().map { it.second }.sorted().let { it[it.size / 2] } }
        val out = mutableListOf<Pair<Double, Double>>()
        var j = 0
        for (i in pts.indices) {
            if (j <= i) j = i + 1
            while (j < pts.size && pts[j].first - pts[i].first < WINDOW_M) j++
            if (j >= pts.size) break
            if (abs(pts[j].second - pts[i].second) / (pts[j].first - pts[i].first) * 100 < hard) continue
            val last = out.lastOrNull()
            if (last != null && pts[i].first <= last.second) out[out.lastIndex] = last.first to maxOf(last.second, pts[j].first)
            else out += pts[i].first to pts[j].first
        }
        return out
    }

    private fun slopeStats(ele: List<Pair<Double, Double>>, a: Double, b: Double): SlopeStats? {
        val raw = ele.filter { it.first >= a - 60 && it.first <= b + 60 }
        if (raw.size < 3 || b - a < 100) return null
        // Médiane glissante sur 3 points : un pic isolé du modèle de relief ne fabrique pas une pente.
        val pts = raw.indices.map { i -> raw[i].first to listOf(raw.getOrNull(i - 1), raw[i], raw.getOrNull(i + 1)).filterNotNull().map { it.second }.sorted().let { it[it.size / 2] } }
        var max = 0.0; var sum = 0.0; var n = 0
        var j = 0
        for (i in pts.indices) {
            if (pts[i].first < a - 1 || pts[i].first > b + 1) continue
            while (j < pts.size && pts[j].first - pts[i].first < WINDOW_M) j++
            if (j >= pts.size) break
            val g = abs(pts[j].second - pts[i].second) / (pts[j].first - pts[i].first) * 100
            max = maxOf(max, g); sum += g; n++
        }
        if (n == 0) return null
        val spacing = (pts.last().first - pts.first().first) / (pts.size - 1)
        return SlopeStats(max, sum / n, spacing)
    }

    private fun merge(raw: List<SegmentAssessment>): List<SegmentAssessment> {
        val out = mutableListOf<SegmentAssessment>()
        raw.forEach { s ->
            val last = out.lastOrNull()
            if (last != null && last.verdict == s.verdict && last.reasons.map { it.code }.toSet() == s.reasons.map { it.code }.toSet() && last.sources == s.sources)
                out[out.lastIndex] = last.copy(toM = s.toM, slope = listOfNotNull(last.slope, s.slope).maxByOrNull { it.maxGradePct })
            else out += s
        }
        return out
    }

    private fun summary(
        input: Input, geometry: GeometryStatus, gaps: List<Double>, segments: List<SegmentAssessment>,
        by: Map<SegmentVerdict, Double>, coverage: Double, unplaced: List<SegmentEvidence>, length: Double,
    ): List<String> {
        fun km(m: Double) = when {
            m < 10 -> "ponctuel"
            m < 1000 -> "${(m / 10).roundToInt() * 10} m"
            else -> String.format(Locale.FRANCE, "%.1f km", m / 1000)
        }
        fun at(m: Double) = String.format(Locale.FRANCE, "km %.1f", m / 1000)
        fun pct(m: Double) = if (length > 0) "${(100 * m / length).roundToInt()} %" else "—"
        val out = mutableListOf<String>()
        out += when (geometry) {
            GeometryStatus.VALID -> "Géométrie : valide et continue (${km(length)})."
            GeometryStatus.UNPROVEN_JUNCTION -> "Géométrie : valide, mais ${gaps.count { it > 0.01 }} raccord(s) non prouvé(s) entre tronçons (" +
                gaps.filter { it > 0.01 }.joinToString(", ") { String.format(Locale.FRANCE, "%.2f m", it) } + ") ; rien n'est tracé entre eux."
            GeometryStatus.INVALID -> "Géométrie invalide : aucun jugement de praticabilité possible."
        }
        out += input.mode.forFr.replaceFirstChar { it.uppercase() } + " : " + SegmentVerdict.entries.filter { (by[it] ?: 0.0) > 0.5 }
            .joinToString(" ; ") { "${it.labelFr.lowercase()} ${km(by.getValue(it))} (${pct(by.getValue(it))})" } + "."
        // Causes de l'incertitude, par longueur : ce qu'il faudrait savoir pour conclure.
        segments.filter { it.verdict == SegmentVerdict.INSUFFICIENT_DATA }
            .flatMap { s -> (s.reasons.filter { it.impact == SegmentVerdict.INSUFFICIENT_DATA }.ifEmpty { listOf(Reason("no_data", "aucune donnée de voie", EvidenceSource.GEOMETRY, null)) }).map { it.textFr to s.lengthM } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.entries.sortedByDescending { it.value }.take(3)
            .takeIf { it.isNotEmpty() }?.let { causes -> out += "Incertain surtout à cause de : " + causes.joinToString(" ; ") { "${it.key.replaceFirstChar { c -> c.lowercase() }} (${km(it.value)})" } + "." }
        if (coverage < 0.999) out += "Données de voie présentes sur ${(coverage * 100).roundToInt()} % du parcours ; ailleurs : données insuffisantes pour garantir le segment."
        if (unplaced.isNotEmpty()) out += "Une partie des données n'a pas pu être placée le long du tracé (somme incohérente) : elle ne sert qu'à ce résumé."
        segments.filter { it.verdict.severity >= SegmentVerdict.ATYPICAL_OR_DIFFICULT.severity }
            .sortedWith(compareByDescending<SegmentAssessment> { it.verdict.severity }.thenByDescending { it.lengthM }).take(4).forEach { s ->
                val why = s.reasons.filter { it.impact == s.verdict }.joinToString(", ") { it.textFr }
                out += "${s.verdict.labelFr} : ${at(s.fromM)} → ${at(s.toM)} (${km(s.lengthM)}) — $why."
            }
        out += RouteAssessment.DISCLAIMER_FR
        return out
    }
}
