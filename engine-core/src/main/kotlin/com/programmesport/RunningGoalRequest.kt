package com.programmesport

import java.text.Normalizer
import java.util.Locale

/**
 * A timed running target expressed in canonical units, independent of how the user phrased it.
 *
 * Before this existed the conversational layer had no way to carry "distance + target time":
 * the only running tools were `plan_activity` (a future outing) and `create_goal` (a free goal
 * with no metric), and every goal the assistant created was materialised with
 * `metric = "custom_progress"`. `RunningGoals.protocol` could therefore never resolve it, and
 * `AdaptiveRoadmapEngine` could never compute a pace — so no training plan was reachable from a
 * conversation. See docs/DIAGNOSTIC-RECETTE-0.33.md, defect C.
 */
data class RunningGoalRequest(val distanceM: Double, val targetSeconds: Double?, val deadline: Long? = null) {
    init {
        require(distanceM.isFinite() && distanceM in MIN_DISTANCE_M..MAX_DISTANCE_M) {
            "Distance attendue entre 0,1 et 200 km."
        }
        require(targetSeconds == null || targetSeconds.isFinite() && targetSeconds > 0 && targetSeconds <= 86400) {
            "Temps cible attendu entre 1 seconde et 24 heures."
        }
    }

    val secondsPerKm: Double? get() = targetSeconds?.let { it / (distanceM / 1000.0) }

    /**
     * True when the target implies a pace no human has ever held over a measured kilometre.
     * This is not an invented performance model: 2:00/km is comfortably faster than every
     * standing world record from 1 km upwards, so anything beyond it is a mis-typed or
     * mis-parsed time. It is reported for confirmation, never silently corrected or rejected.
     */
    val implausiblyFast: Boolean get() = secondsPerKm?.let { it < 120.0 } == true

    companion object {
        const val MIN_DISTANCE_M = 100.0
        const val MAX_DISTANCE_M = 200000.0
    }
}

/**
 * Parses free-form French running targets into [RunningGoalRequest].
 *
 * Deliberately generic rather than keyed on the phrasing of the recette report: any distance in
 * km or m, any named classic distance, and any of the usual ways of writing a duration all
 * resolve through the same rule (DECISIONS.md, 2026-09-18, règle normative d'interprétation des
 * exemples). "23 km en 1 h 45" is a test case, never the boundary of what is supported.
 */
object RunningGoalPhrases {
    /** Classic distances, in metres, recognised by name. Values match the catalogue protocols
     *  where one exists so a named request resolves to the standard test rather than a custom one. */
    private val namedDistances: List<Pair<Regex, Double>> = listOf(
        Regex("\\bsemi[- ]?marathon\\b|\\bsemi\\b|\\bhalf[- ]?marathon\\b") to 21000.0,
        Regex("\\bmarathon\\b") to 42000.0,
        Regex("\\bdix\\s*kilometres?\\b") to 10000.0,
        Regex("\\bcinq\\s*kilometres?\\b") to 5000.0,
    )

    private val distanceExpr = Regex("(\\d+(?:[.,]\\d+)?)\\s*(km|kilometres?|m|metres?)\\b")

    /** "1:45:00", "1 h 45", "1h45", "105 min", "48:30", "45 min 30 s".
     *  Alternatives are ordered from most to least specific: h:mm:ss must be tried before
     *  mm:ss, otherwise "3:30:00" matches the mm:ss branch and yields 3 min 30 s. */
    private val durationExpr = Regex(
        "(?:\\ben\\b|\\bsous\\b|\\bmoins de\\b)\\s*" +
            "(?:(\\d{1,2}):(\\d{2}):(\\d{2})" +
            "|(\\d{1,2})\\s*(?:h|heures?)\\s*(\\d{1,2})?(?:\\s*(?:min|minutes?))?" +
            "|(\\d{1,3})\\s*(?::|\\bmin\\b|\\bminutes?\\b)\\s*(\\d{1,2})?(?:\\s*(?:s|secondes?))?)"
    )

    private fun normalize(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

    /**
     * A distance only becomes a *running* target when no other sport is named. Listing the
     * sports to exclude rather than the words that mean "run" keeps the rule generic: "je vise
     * 1500 m en 5 min" is a running goal, "un programme de 23 km de vélo" is not, and neither
     * depends on the user having used the verb "courir".
     */
    private val otherSport = Regex(
        "\\bvelo\\b|\\bcyclisme\\b|\\bbike\\b|\\bcycl|\\bnatation\\b|\\bnager\\b|\\bpiscine\\b|\\bnage\\b|" +
            "\\brameur\\b|\\baviron\\b|\\bmarche\\b|\\bmarcher\\b|\\brandonnee\\b|\\bski\\b|\\brollers?\\b|" +
            "\\bnatation\\b|\\bkayak\\b|\\btrottinette\\b"
    )

    fun distanceMeters(text: String): Double? {
        val n = normalize(text)
        namedDistances.firstOrNull { (regex, _) -> regex.containsMatchIn(n) }?.let { return it.second }
        val m = distanceExpr.find(n) ?: return null
        val value = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val metres = if (m.groupValues[2].startsWith("k")) value * 1000.0 else value
        return metres.takeIf { it.isFinite() && it in RunningGoalRequest.MIN_DISTANCE_M..RunningGoalRequest.MAX_DISTANCE_M }
    }

    fun targetSeconds(text: String): Double? {
        val m = durationExpr.find(normalize(text)) ?: return null
        val g = m.groupValues
        val seconds = when {
            g[1].isNotEmpty() -> g[1].toDouble() * 3600 + g[2].toDouble() * 60 + g[3].toDouble()
            g[4].isNotEmpty() -> g[4].toDouble() * 3600 + (g[5].takeIf { it.isNotEmpty() }?.toDouble() ?: 0.0) * 60
            g[6].isNotEmpty() -> g[6].toDouble() * 60 + (g[7].takeIf { it.isNotEmpty() }?.toDouble() ?: 0.0)
            else -> return null
        }
        return seconds.takeIf { it.isFinite() && it > 0 && it <= 86400 }
    }

    /** A timed running goal, or null when the sentence is not asking for one. */
    fun parse(text: String, deadline: Long? = null): RunningGoalRequest? {
        val n = normalize(text)
        if (otherSport.containsMatchIn(n)) return null
        val distance = distanceMeters(text) ?: return null
        val seconds = targetSeconds(text)
        return runCatching { RunningGoalRequest(distance, seconds, deadline) }.getOrNull()
    }
}
