package com.programmesport.experience.health

import com.programmesport.HumanDuration
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

/**
 * Une activité observée, déjà rapprochée par Work (`EventIdentityResolver`) : une sortie vue par la
 * montre et par Health Connect est **un** événement ; ses métriques canoniques ont été choisies sans
 * moyenne ; les conflits restent signalés.
 */
data class ActivityEventInput(
    val id: String,
    val titleFr: String,
    val start: Instant,
    val end: Instant,
    /** Durée déclarée par la source si elle existe (sinon l'intervalle source, dit comme tel). */
    val declaredSeconds: BigDecimal? = null,
    val distanceMeters: BigDecimal? = null,
    val calories: BigDecimal? = null,
    val sourcesFr: List<String> = emptyList(),
    val observations: Int = 1,
    /** Métriques dont les sources divergent (Work garde les alternatives). */
    val conflictsFr: List<String> = emptyList(),
    /** Décision personnelle de rapprochement appliquée. */
    val personal: Boolean = false,
    val evidenceRevision: String? = null,
)

data class SessionView(
    val id: String,
    val titleFr: String,
    val whenFr: String,
    val durationFr: String,
    val durationCaptionFr: String,
    val distanceFr: String?,
    val paceFr: String?,
    val caloriesFr: String?,
    val sourcesFr: String,
    val mergedFr: String?,
    val conflictsFr: String?,
    val evidenceRevision: String?,
    /** Jour de début (fuseau de l'utilisateur) et intervalle source : de quoi rouvrir la séance seule. */
    val day: LocalDate,
    val start: Instant,
    val end: Instant,
)

data class WeekSlot(val weekFr: String, val monday: LocalDate, val sessions: Int, val seconds: Long, val x0: Float, val x1: Float, val y: Float)

data class ActivityScene(val sessions: List<SessionView>, val weeks: List<WeekSlot>, val weekTicks: List<AxisTick>, val emptyFr: String?, val descriptionFr: String)

class ActivityComposer(private val zone: ZoneId) {
    private val WHEN = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.FRENCH)
    private val WEEK = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)

    fun compose(events: List<ActivityEventInput>, from: LocalDate, through: LocalDate): ActivityScene {
        val candidates = events.filter { it.end > it.start }.distinctBy { it.id }
            .filter { it.start.atZone(zone).toLocalDate() in from..through }.sortedByDescending { it.start }
        // Une même séance reçue de plusieurs sources que Work n'a pas rapprochées : une seule séance, jamais deux.
        val groups = ArrayList<MutableList<ActivityEventInput>>()
        candidates.forEach { e -> groups.firstOrNull { g -> g.any { overlapShare(it, e) >= .5 } }?.add(e) ?: groups.add(mutableListOf(e)) }
        val chosen = groups.map { g ->
            val main = g.maxWith(compareBy<ActivityEventInput> { it.distanceMeters != null }.thenBy { it.declaredSeconds != null }
                .thenBy { it.observations }.thenBy { it.id })
            main to g.filter { it !== main }
        }
        val own = chosen.map { it.first }
        val sessions = chosen.map { (main, others) -> session(main, others) }
        val firstMonday = from.with(java.time.DayOfWeek.MONDAY)
        val weeksCount = (java.time.temporal.ChronoUnit.WEEKS.between(firstMonday, through.with(java.time.DayOfWeek.MONDAY)) + 1).toInt()
        val byWeek = own.groupBy { it.start.atZone(zone).toLocalDate().with(java.time.DayOfWeek.MONDAY) }
        val maxSeconds = byWeek.values.maxOfOrNull { list -> list.sumOf { seconds(it) } }?.coerceAtLeast(1) ?: 1
        val weeks = (0 until weeksCount).map { i ->
            val monday = firstMonday.plusWeeks(i.toLong()); val list = byWeek[monday].orEmpty()
            val secs = list.sumOf { seconds(it) }
            // Une semaine sans activité reçue compte zéro séance : c'est un compte, pas une mesure absente.
            WeekSlot("Semaine du ${WEEK.format(monday)}", monday, list.size, secs, i.toFloat() / weeksCount, (i + 1f) / weeksCount,
                1f - secs.toFloat() / maxSeconds)
        }
        val ticks = weeks.filterIndexed { i, _ -> weeksCount <= 6 || i % (weeksCount / 5 + 1) == 0 }
            .map { AxisTick((it.x0 + it.x1) / 2, "S${it.monday.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}") }
        val total = own.sumOf { seconds(it) }
        return ActivityScene(sessions, weeks, ticks,
            if (own.isEmpty()) "Aucune activité reçue dans cette période." else null,
            if (own.isEmpty()) "Activité : aucune séance reçue." else
                "Activité : ${own.size} séance${if (own.size > 1) "s" else ""} reçue${if (own.size > 1) "s" else ""}, ${HumanDuration.seconds(total)} au total (somme des durées, calcul). " +
                    (own.count { it.observations > 1 }.takeIf { it > 0 }?.let { "$it vue${if (it > 1) "s" else ""} par plusieurs sources et comptée${if (it > 1) "s" else ""} une fois." } ?: ""))
    }

    private fun seconds(e: ActivityEventInput): Long = e.declaredSeconds?.toLong() ?: Duration.between(e.start, e.end).seconds

    private fun overlapShare(a: ActivityEventInput, b: ActivityEventInput): Double {
        val overlap = Duration.between(maxOf(a.start, b.start), minOf(a.end, b.end)).toMillis()
        val shorter = minOf(Duration.between(a.start, a.end).toMillis(), Duration.between(b.start, b.end).toMillis())
        return if (overlap <= 0 || shorter <= 0) 0.0 else overlap.toDouble() / shorter
    }

    private fun session(e: ActivityEventInput, others: List<ActivityEventInput> = emptyList()): SessionView {
        val secs = seconds(e)
        val pace = e.distanceMeters?.takeIf { it.signum() > 0 && secs > 0 }?.let { m ->
            val perKm = BigDecimal(secs).divide(m.divide(BigDecimal(1000)), 0, RoundingMode.HALF_UP).toLong()
            "${perKm / 60}:${"%02d".format(perKm % 60)} /km (calcul)"
        }
        return SessionView(e.id, e.titleFr, WHEN.format(e.start.atZone(zone)), HumanDuration.seconds(secs),
            if (e.declaredSeconds != null) "durée déclarée par la source" else "intervalle source (pauses incluses)",
            e.distanceMeters?.let { m -> if (m >= BigDecimal(1000)) "${m.divide(BigDecimal(1000)).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',')} km" else "${m.setScale(0, RoundingMode.HALF_UP)} m" },
            pace, e.calories?.let { "${it.setScale(0, RoundingMode.HALF_UP)} kcal" },
            e.sourcesFr.distinct().joinToString(" · ").ifEmpty { "Source non précisée" },
            when {
                e.personal -> "Rapprochement confirmé par vous : ${e.observations} observations, une seule séance."
                e.observations > 1 -> "Vue par ${e.observations} sources, comptée une fois."
                else -> null
            }.let { merged ->
                val also = others.takeIf { it.isNotEmpty() }?.let { list ->
                    "Aussi reçue de " + list.joinToString(" ; ") { o -> "${o.sourcesFr.distinct().joinToString(" · ").ifEmpty { "une autre source" }} (${o.titleFr})" } +
                        " : très probablement la même séance, non rapprochée par Work. Comptée une seule fois."
                }
                listOfNotNull(merged, also).joinToString(" ").ifEmpty { null }
            },
            e.conflictsFr.takeIf { it.isNotEmpty() }?.let { "Sources en désaccord sur : ${it.joinToString(", ")} (alternatives conservées)." },
            e.evidenceRevision, e.start.atZone(zone).toLocalDate(), e.start, e.end)
    }
}
