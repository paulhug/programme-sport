package com.programmesport.experience.outdoor

import com.programmesport.RouteMath
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Le relief lu comme on le lit sur une carte (recette Galaxy 0.46, OUTDOOR-2027 §7) : les montées
 * et descentes qui comptent, la pente la plus raide, et la résolution du profil — jamais un relief
 * inventé. Tout se lit sur les suites reçues de [RouteProfileScene] : une montée ne traverse pas une
 * lacune, une pente ne se calcule pas entre deux tronçons, et un profil clairsemé le dit.
 */
data class Climb(
    val index: Int,
    val fromM: Double,
    val toM: Double,
    /** Dénivelé de la montée (ou de la descente), positif. */
    val gainM: Double,
    val meanGradePct: Double,
    /** Pente la plus forte sur au moins [OutdoorRelief.WINDOW_M] dans cette montée, si le profil le permet. */
    val steepestPct: Double?,
    val descending: Boolean,
    val labelFr: String,
)

data class Steep(val fromM: Double, val toM: Double, val gradePct: Double, val up: Boolean, val labelFr: String) {
    val atM: Double get() = (fromM + toM) / 2
}

data class ReliefScene(
    val ascentM: Int,
    val descentM: Int,
    /** Vrai si une partie du parcours n'a pas de relief : les totaux sont des minimums. */
    val partial: Boolean,
    val climbs: List<Climb>,
    val descents: List<Climb>,
    val steepestUp: Steep?,
    val steepestDown: Steep?,
    /** Écart typique entre deux points du profil, dit quand il peut cacher une pente. */
    val resolutionFr: String?,
    val summaryFr: String,
)

object OutdoorRelief {
    /** Une montée compte à partir de ce dénivelé… */
    const val MIN_GAIN_M = 25.0
    /** …et de cette pente moyenne. */
    const val MIN_GRADE_PCT = 3.0
    /** Un replat ou une contre-pente plus faible que ceci ne coupe pas la montée. */
    const val TOLERANCE_M = 10.0
    /** Fenêtre minimale d'une pente, comme le moteur de confiance par segment. */
    const val WINDOW_M = 100.0
    private const val MAX_LISTED = 6

    fun scene(p: RouteProfileScene): ReliefScene {
        val runs = p.runs.map { run -> smooth(run.samples.map { it.distanceM to it.elevationM }) }.filter { it.size > 1 }
        // Mêmes totaux que la fiche du parcours (OutdoorScenes) : RouteMath sur les points reçus, suite par suite.
        val up = p.runs.sumOf { run -> RouteMath.ascent(run.samples.map { it.point }) ?: 0.0 }
        val down = p.runs.sumOf { run -> RouteMath.ascent(run.samples.map { it.point }.asReversed()) ?: 0.0 }
        val climbs = rank(runs.flatMap { sections(it, up = true) })
        val descents = rank(runs.flatMap { sections(it, up = false) })
        val windows = runs.flatMap(::windows)
        val steepUp = windows.filter { it.third > 0 }.maxByOrNull { it.third }?.let { (a, b, g) -> Steep(a, b, g, true, "${pct(g)} en montée vers ${at((a + b) / 2)}") }
        val steepDown = windows.filter { it.third < 0 }.minByOrNull { it.third }?.let { (a, b, g) -> Steep(a, b, abs(g), false, "${pct(abs(g))} en descente vers ${at((a + b) / 2)}") }
        val spacing = runs.flatMap { r -> r.zipWithNext { a, b -> b.first - a.first } }.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }
        val resolution = spacing?.takeIf { it > 150 }?.let { "Profil échantillonné tous les ${OutdoorScenes.km(it)} environ : une portion plus raide peut se cacher entre deux points." }
        val partial = p.gaps.isNotEmpty() || p.coverageFraction < 0.98
        val summary = buildList {
            val most = if (partial) "au moins " else ""
            add("$most+${up.roundToInt()} m et −${down.roundToInt()} m" + if (partial) " (relief connu sur ${(p.coverageFraction * 100).roundToInt()} % du parcours)" else "")
            when (climbs.size) {
                0 -> add("aucune montée de plus de ${MIN_GAIN_M.roundToInt()} m")
                1 -> add("une montée de +${climbs[0].gainM.roundToInt()} m")
                else -> add("${climbs.size} montées, la plus forte +${climbs.maxOf { it.gainM }.roundToInt()} m")
            }
            // La descente compte autant que la montée à pied ou en trail : dite quand elle est la plus raide.
            when {
                steepUp != null && steepDown != null && steepDown.gradePct >= steepUp.gradePct -> add("pentes les plus raides ${steepUp.labelFr} et ${steepDown.labelFr}")
                steepUp != null -> add("pente la plus raide ${steepUp.labelFr}")
                steepDown != null -> add("pente la plus raide ${steepDown.labelFr}")
            }
        }.joinToString(" · ").replaceFirstChar { it.uppercase() } + "."
        return ReliefScene(up.roundToInt(), down.roundToInt(), partial, climbs, descents, steepUp, steepDown, resolution, summary)
    }

    /** Médiane glissante sur 3 points : un pic isolé du modèle de relief ne fabrique ni montée ni pente. */
    private fun smooth(s: List<Pair<Double, Double>>): List<Pair<Double, Double>> =
        s.indices.map { i -> if (i == 0 || i == s.lastIndex) s[i] else s[i].first to listOf(s[i - 1].second, s[i].second, s[i + 1].second).sorted()[1] }

    /**
     * Montées (ou descentes) par hystérésis : on suit le point bas puis le point haut ; la montée se
     * ferme quand on redescend de plus de [TOLERANCE_M] sous le point haut. Retenue si elle gagne
     * [MIN_GAIN_M] à [MIN_GRADE_PCT] de moyenne au moins.
     */
    internal fun sections(s: List<Pair<Double, Double>>, up: Boolean): List<Climb> {
        val e = s.map { if (up) it.second else -it.second }
        val out = mutableListOf<Climb>()
        var lo = 0; var hi = 0
        fun close() {
            val gain = e[hi] - e[lo]; val length = s[hi].first - s[lo].first
            if (hi > lo && gain >= MIN_GAIN_M && length > 0 && gain / length * 100 >= MIN_GRADE_PCT) {
                val steep = windows(s.subList(lo, hi + 1)).map { it.third * (if (up) 1 else -1) }.maxOrNull()?.takeIf { it > 0 }
                out += Climb(0, s[lo].first, s[hi].first, gain, gain / length * 100, steep, !up, "")
            }
        }
        for (i in 1 until e.size) {
            if (hi == lo && e[i] < e[lo]) { lo = i; hi = i; continue }
            if (e[i] > e[hi]) hi = i
            if (hi > lo && e[hi] - e[i] > TOLERANCE_M) { close(); lo = i; hi = i }
        }
        close()
        return out
    }

    /** Les plus fortes, rangées dans l'ordre du parcours, numérotées. */
    private fun rank(all: List<Climb>): List<Climb> =
        all.sortedByDescending { it.gainM }.take(MAX_LISTED).sortedBy { it.fromM }.mapIndexed { i, c ->
            val sign = if (c.descending) "−" else "+"
            c.copy(index = i, labelFr = "${span(c.fromM, c.toM)} · $sign${c.gainM.roundToInt()} m · ${pct(c.meanGradePct)} en moyenne" +
                (c.steepestPct?.takeIf { it >= c.meanGradePct + 2 }?.let { ", jusqu’à ${pct(it)}" } ?: ""))
        }

    /** Pentes sur des fenêtres d'au moins [WINDOW_M] : (début, fin, pente signée en %). */
    private fun windows(s: List<Pair<Double, Double>>): List<Triple<Double, Double, Double>> {
        val out = ArrayList<Triple<Double, Double, Double>>()
        var j = 0
        for (i in s.indices) {
            if (j <= i) j = i + 1
            while (j < s.size && s[j].first - s[i].first < WINDOW_M) j++
            if (j >= s.size) break
            val d = s[j].first - s[i].first
            out += Triple(s[i].first, s[j].first, (s[j].second - s[i].second) / d * 100)
        }
        return out
    }

    private fun pct(g: Double) = "${g.roundToInt()} %"
    /** « km 2,1 » : un repère le long du parcours, au dixième. */
    internal fun at(m: Double) = "km " + tenth(m)
    /** « km 2,1 → 3,4 » : un intervalle le long du parcours. */
    internal fun span(a: Double, b: Double) = "km ${tenth(a)} → ${tenth(b)}"
    private fun tenth(m: Double) = String.format(Locale.FRANCE, "%.1f", m / 1000).removeSuffix(",0")
}
