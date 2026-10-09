package com.programmesport.experience.health

import com.programmesport.HumanDuration
import com.programmesport.healtharchive.SleepOverview
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Une nuit telle que Work la connaît : épisode de sommeil (intervalle source, éventuellement
 * rapproché entre sources), phases reçues (`HealthEpisodes.sleep`), durée fournie par la source,
 * score Samsung s'il existe. Le moteur ne recalcule rien de ce que la source a fourni.
 */
data class SleepNightInput(
    val id: String,
    val start: Instant,
    val end: Instant,
    val overview: SleepOverview?,
    /** Durée de sommeil fournie par la source (distincte de la fenêtre coucher → réveil). */
    val providedSeconds: BigDecimal? = null,
    val providedSourceFr: String? = null,
    val scoreSamsung: BigDecimal? = null,
    val sourcesFr: List<String> = emptyList(),
    /** Nombre d'observations source rapprochées en une seule nuit (> 1 : vue par plusieurs sources, comptée une fois). */
    val observations: Int = 1,
    /** Enregistrement à ouvrir pour la preuve. */
    val evidenceRevision: String? = null,
    /**
     * Les phases ont-elles été lues ? Les vues de synthèse de Work ne transportent pas les phases
     * (projection compacte) : tant qu'elles ne sont pas lues, rien ne dit qu'elles manquent.
     */
    val phasesKnown: Boolean = true,
)

data class SleepLane(val stage: String, val labelFr: String)

data class SleepStageBand(val stage: String, val lane: Int, val x0: Float, val x1: Float, val start: Instant, val end: Instant,
    val revision: String, val path: String, val labelFr: String)

data class NightView(
    val id: String,
    val titleFr: String,
    val wakeDay: LocalDate,
    val windowFr: String,
    val windowDurationFr: String,
    val providedFr: String?,
    val asleepFr: String?,
    val awakeFr: String?,
    val awakeningsFr: String?,
    val stageTotalsFr: List<Pair<String, String>>,
    val lanes: List<SleepLane>,
    val bands: List<SleepStageBand>,
    val hourTicks: List<AxisTick>,
    val scoreFr: String?,
    val warnings: List<String>,
    val sourcesFr: String,
    val mergedFr: String?,
    /**
     * La même nuit reçue d'autres sources sans rapprochement par Work (intervalles qui se recouvrent
     * majoritairement) : dite ici, comptée une seule fois, jamais additionnée.
     */
    val alsoFr: String?,
    val alsoIds: List<String>,
    val hasPhases: Boolean,
    /** Phases non encore lues (synthèse) : ni dessinées ni déclarées absentes. */
    val phasesPending: Boolean,
    val partialPhases: Boolean,
    val evidenceRevision: String?,
    val descriptionFr: String,
)

/** Une nuit sur l'axe 18 h → 14 h : coucher et réveil reçus, sans phase inventée. */
/** [readoutFr] : la lecture exacte de l'emplacement, nuit reçue ou non (« aucune nuit reçue » n'est pas une nuit courte). */
data class RegularitySlot(val wakeDay: LocalDate, val bedX: Float?, val wakeX: Float?, val bedFr: String?, val wakeFr: String?, val nightId: String?,
    val readoutFr: String = "")

data class Regularity(val slots: List<RegularitySlot>, val ticks: List<AxisTick>, val bedSpreadFr: String?, val wakeSpreadFr: String?, val nights: Int)

data class NightTrendSlot(val wakeDay: LocalDate, val x0: Float, val x1: Float, val providedSeconds: BigDecimal?, val windowSeconds: BigDecimal?,
    val providedY: Float?, val windowY: Float?, val nightId: String?, val readoutFr: String = "")

data class NightTrend(val slots: List<NightTrendSlot>, val yTicks: List<AxisTick>, val captionFr: String, val unusual: Unusual.Statement?)

data class SleepScene(
    val nights: List<NightView>,
    val selected: Int,
    val regularity: Regularity?,
    val trend: NightTrend?,
    val emptyFr: String?,
    val limitsFr: List<String>,
    val descriptionFr: String,
)

/**
 * Le sous-univers Sommeil. Règles : la nuit est datée par son réveil ; une nuit vue par plusieurs
 * sources compte une fois ; la durée fournie et la fenêtre restent distinctes ; les phases sont
 * celles reçues (une seule chronologie, choisie par Work) ; aucune note, aucun score inventé.
 */
class SleepComposer(private val zone: ZoneId) {
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
    private val SHORT = DateTimeFormatter.ofPattern("EEE d", Locale.FRENCH)
    private val SHORT_MONTH = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)

    fun compose(nights: List<SleepNightInput>, from: LocalDate, through: LocalDate, now: Instant, selectedId: String? = null, limited: Boolean = false): SleepScene {
        val candidates = nights.filter { it.end > it.start }.distinctBy { it.id }
            .filter { wake(it) in from..through }.sortedByDescending { it.end }
        // Une même nuit vue par plusieurs sources que Work n'a pas rapprochées : un seul emplacement, jamais deux nuits.
        val groups = ArrayList<MutableList<SleepNightInput>>()
        candidates.forEach { n -> groups.firstOrNull { g -> g.any { overlapShare(it, n) >= .5 } }?.add(n) ?: groups.add(mutableListOf(n)) }
        val chosen = groups.map { g ->
            val main = g.firstOrNull { it.id == selectedId } ?: g.maxWith(compareBy<SleepNightInput> { it.phasesKnown && it.overview?.phases?.isNotEmpty() == true }
                .thenBy { it.providedSeconds != null }.thenBy { Duration.between(it.start, it.end) }.thenBy { it.id })
            main to g.filter { it !== main }
        }
        val sorted = chosen.map { it.first }
        val views = chosen.map { (main, others) -> night(main, others) }
        val selected = views.indexOfFirst { it.id == selectedId }.takeIf { it >= 0 } ?: 0
        val limits = buildList {
            add("La durée fournie est celle de la source ; la fenêtre coucher → réveil inclut les réveils. Ce ne sont pas les mêmes grandeurs.")
            if (views.any { !it.hasPhases && !it.phasesPending }) add("Certaines nuits n'ont pas de phases reçues : aucune phase n'est dessinée à leur place.")
            if (limited) add("Lecture limitée : des nuits peuvent manquer dans cette période.")
        }
        if (views.isEmpty()) return SleepScene(emptyList(), 0, null, null,
            "Aucune nuit reçue entre le ${SHORT_MONTH.format(from)} et le ${SHORT_MONTH.format(through)}.", limits,
            "Sommeil : aucune nuit reçue dans cette période.")
        val regularity = regularity(sorted, from, through, now)
        val trend = trend(sorted, from, through)
        val description = buildString {
            append("Sommeil : ${views.size} ${if (views.size == 1) "nuit reçue" else "nuits reçues"} du ${SHORT_MONTH.format(from)} au ${SHORT_MONTH.format(through)}. ")
            append(views[selected].descriptionFr)
            regularity.bedSpreadFr?.let { append(" $it") }
        }
        return SleepScene(views, selected, regularity, trend, null, limits, description)
    }

    private fun wake(n: SleepNightInput): LocalDate = n.end.atZone(zone).toLocalDate()
    private fun wakeFr(day: LocalDate) = "Réveil le ${SHORT_MONTH.format(day)}"

    private fun overlapShare(a: SleepNightInput, b: SleepNightInput): Double {
        val overlap = Duration.between(maxOf(a.start, b.start), minOf(a.end, b.end)).toMillis()
        val shorter = minOf(Duration.between(a.start, a.end).toMillis(), Duration.between(b.start, b.end).toMillis())
        return if (overlap <= 0 || shorter <= 0) 0.0 else overlap.toDouble() / shorter
    }

    private fun night(n: SleepNightInput, others: List<SleepNightInput> = emptyList()): NightView {
        val s = n.start.atZone(zone); val e = n.end.atZone(zone)
        // Un coucher après minuit reste la nuit de la veille au réveil ; « Sommeil du … » est réservé au sommeil de jour.
        val title = when {
            s.toLocalDate() != e.toLocalDate() -> "Nuit du ${SHORT.format(s)} au ${SHORT_MONTH.format(e)}"
            s.hour < 6 -> "Nuit du ${SHORT.format(e.minusDays(1))} au ${SHORT_MONTH.format(e)}"
            else -> "Sommeil du ${SHORT_MONTH.format(e)}"
        }
        val window = BigDecimal(Duration.between(n.start, n.end).seconds)
        val o = n.overview?.takeIf { n.phasesKnown }
        val phases = o?.phases.orEmpty().filter { it.end > it.start && it.start >= n.start && it.end <= n.end }
        val present = phases.map { it.stage }.distinct()
        val lanes = (ORDER.filter { it in present } + present.filterNot { it in ORDER }.sorted()).map { SleepLane(it, stageFr(it)) }
        val total = Duration.between(n.start, n.end).toMillis().toFloat()
        val bands = phases.map { p ->
            SleepStageBand(p.stage, lanes.indexOfFirst { it.stage == p.stage },
                Duration.between(n.start, p.start).toMillis() / total, Duration.between(n.start, p.end).toMillis() / total,
                p.start, p.end, p.revision, p.path,
                "${stageFr(p.stage)} · ${TIME.format(p.start.atZone(zone))} → ${TIME.format(p.end.atZone(zone))} (${HumanDuration.seconds(Duration.between(p.start, p.end).seconds)})")
        }
        val partial = o != null && phases.isNotEmpty() && (o.coveredSeconds == null || o.coveredSeconds!! < o.windowSeconds)
        val totals = o?.secondsByStage.orEmpty().entries.sortedBy { ORDER.indexOf(it.key).let { i -> if (i < 0) 99 else i } }
            .map { (stage, sec) -> stageFr(stage) to HumanDuration.seconds(sec) }
        val ticks = hourTicks(n.start, n.end)
        val provided = n.providedSeconds?.let { HumanDuration.seconds(it) }
        val asleep = o?.asleepSeconds?.let { "${HumanDuration.seconds(it)} dans les phases reçues (calcul)" }
        val description = buildString {
            append("$title : fenêtre ${TIME.format(s)} → ${TIME.format(e)}, ${HumanDuration.seconds(window)}")
            provided?.let { append(" ; durée fournie $it") }
            if (!n.phasesKnown) append(" ; phases lues à l'ouverture de la nuit") else if (bands.isEmpty()) append(" ; aucune phase reçue") else append(" ; ${bands.size} phases reçues")
            if (partial) append(", chronologie partielle")
            o?.awakenings?.let { append(" ; $it réveil${if (it > 1) "s" else ""}") }
            append(".")
        }
        return NightView(n.id, title, e.toLocalDate(), "${TIME.format(s)} → ${TIME.format(e)}", HumanDuration.seconds(window), provided, asleep,
            o?.awakeSeconds?.let { "${HumanDuration.seconds(it)} d'éveil dans les phases reçues (calcul)" },
            o?.awakenings?.let { if (it == 0) "Aucun réveil dans les phases reçues" else "$it réveil${if (it > 1) "s" else ""} dans les phases reçues" },
            totals, lanes, bands, ticks, n.scoreSamsung?.let { "Score de sommeil Samsung : ${it.stripTrailingZeros().toPlainString()} (calculé par Samsung)" },
            o?.warnings.orEmpty(), n.sourcesFr.distinct().joinToString(" · ").ifEmpty { "Source non précisée" },
            if (n.observations > 1) "Vue par ${n.observations} sources, comptée comme une seule nuit." else null,
            others.takeIf { it.isNotEmpty() }?.let { list ->
                "Aussi reçue de " + list.joinToString(" ; ") { o ->
                    o.sourcesFr.distinct().joinToString(" · ").ifEmpty { "une autre source" } +
                        " (${TIME.format(o.start.atZone(zone))} → ${TIME.format(o.end.atZone(zone))}" +
                        (o.providedSeconds?.let { ", durée fournie ${HumanDuration.seconds(it)}" } ?: "") + ")"
                } + " : très probablement la même nuit, non rapprochée par Work. Comptée une seule fois."
            },
            others.map { it.id },
            bands.isNotEmpty(), !n.phasesKnown, partial, n.evidenceRevision, description)
    }

    private fun hourTicks(start: Instant, end: Instant): List<AxisTick> {
        val total = Duration.between(start, end).toMillis().toFloat()
        var t = start.atZone(zone).truncatedTo(ChronoUnit.HOURS).plusHours(1)
        val out = ArrayList<AxisTick>()
        val step = if (Duration.between(start, end).toHours() > 6) 2L else 1L
        while (t.toInstant() < end && out.size < 14) {
            if (t.hour % step.toInt() == 0) out += AxisTick(Duration.between(start, t.toInstant()).toMillis() / total, "${t.hour} h")
            t = t.plusHours(1)
        }
        return out
    }

    /** Axe 18 h → 14 h (20 h) : chaque nuit datée par son réveil. Une nuit hors axe reste listée sans position. */
    private fun regularity(nights: List<SleepNightInput>, from: LocalDate, through: LocalDate, now: Instant): Regularity {
        val today = now.atZone(zone).toLocalDate()
        val last = minOf(through, today)
        val first = maxOf(from, last.minusDays(29))
        val byWake = nights.groupBy(::wake)
        val span = 20 * 60f
        fun minutes(at: Instant, wakeDay: LocalDate): Float? {
            val axisStart = wakeDay.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
            val m = Duration.between(axisStart, at).toMinutes().toFloat()
            return m.takeIf { it in 0f..span }
        }
        val slots = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.map { day ->
            // Plusieurs épisodes le même jour (sieste) : la nuit retenue est la plus longue, les autres restent dans la liste des nuits.
            val night = byWake[day]?.maxByOrNull { Duration.between(it.start, it.end) }
            if (night == null) RegularitySlot(day, null, null, null, null, null, "${wakeFr(day)} : aucune nuit reçue.")
            else {
                val bed = TIME.format(night.start.atZone(zone)); val up = TIME.format(night.end.atZone(zone))
                RegularitySlot(day, minutes(night.start, day)?.div(span), minutes(night.end, day)?.div(span), bed, up, night.id,
                    "${wakeFr(day)} · coucher $bed · réveil $up")
            }
        }.toList()
        val ticks = listOf(18, 21, 0, 3, 6, 9, 12).map { h ->
            val m = ((h - 18 + 24) % 24) * 60f
            AxisTick(m / span, "$h h")
        }
        val beds = slots.mapNotNull { it.bedX }.sorted(); val wakes = slots.mapNotNull { it.wakeX }.sorted()
        fun clock(x: Float): String = LocalTime.of(18, 0).plusMinutes((x * span).toLong()).let { "${it.hour} h ${"%02d".format(it.minute)}" }
        fun spread(xs: List<Float>, word: String): String? {
            if (xs.size < 7) return null
            val q1 = xs[(xs.size - 1) / 4]; val q3 = xs[(3 * (xs.size - 1)) / 4]
            return "$word entre ${clock(q1)} et ${clock(q3)} pour la moitié centrale de ${xs.size} nuits (calcul)."
        }
        return Regularity(slots, ticks, spread(beds, "Coucher"), spread(wakes, "Réveil"), slots.count { it.nightId != null })
    }

    private fun trend(nights: List<SleepNightInput>, from: LocalDate, through: LocalDate): NightTrend {
        val days = ChronoUnit.DAYS.between(from, through).toInt() + 1
        val byWake = nights.groupBy(::wake).mapValues { (_, list) -> list.maxBy { Duration.between(it.start, it.end) } }
        val values = byWake.values.flatMap { listOfNotNull(it.providedSeconds, BigDecimal(Duration.between(it.start, it.end).seconds)) }
        val spec = HealthCatalog.spec("sleep_duration")
        val axis = HealthAxes.valueAxis(BigDecimal.ZERO, values.maxOrNull() ?: BigDecimal(28800), "s", spec)
        fun y(v: BigDecimal) = 1f - (v.toFloat() - axis.low.toFloat()) / (axis.high.toFloat() - axis.low.toFloat())
        val slots = (0 until days).map { i ->
            val day = from.plusDays(i.toLong()); val n = byWake[day]
            val window = n?.let { BigDecimal(Duration.between(it.start, it.end).seconds) }
            val readout = if (n == null) "${wakeFr(day)} : aucune nuit reçue." else buildString {
                append(wakeFr(day))
                n.providedSeconds?.let { append(" · ${HumanDuration.seconds(it)} fournies${n.providedSourceFr?.let { s -> " par $s" } ?: ""}") }
                append(" · fenêtre ${TIME.format(n.start.atZone(zone))} → ${TIME.format(n.end.atZone(zone))} (${HumanDuration.seconds(window!!)})")
                if (n.providedSeconds == null) append(" · aucune durée fournie")
            }
            NightTrendSlot(day, i.toFloat() / days, (i + 1f) / days, n?.providedSeconds, window, n?.providedSeconds?.let(::y), window?.let(::y), n?.id, readout)
        }
        val provided = slots.mapNotNull { s -> s.providedSeconds?.let { s.wakeDay to it } }
        val unusual = provided.lastOrNull()?.let { (day, v) -> Unusual.of(v, provided.filter { it.first < day }.map { it.second }, spec, "nuits") }
        return NightTrend(slots, axis.ticks,
            "Barre : durée fournie par la source. Trait : fenêtre coucher → réveil (réveils inclus). Une nuit vide n'a rien reçu.", unusual)
    }

    companion object {
        val ORDER = listOf("AWAKE", "OUT_OF_BED", "REM", "LIGHT", "SLEEPING", "DEEP")
        fun stageFr(stage: String): String = when (stage) {
            "AWAKE" -> "Éveil"; "OUT_OF_BED" -> "Hors du lit"; "REM" -> "Paradoxal"; "LIGHT" -> "Léger"
            "DEEP" -> "Profond"; "SLEEPING" -> "Sommeil (non détaillé)"
            else -> "Phase non interprétée"
        }
    }
}
