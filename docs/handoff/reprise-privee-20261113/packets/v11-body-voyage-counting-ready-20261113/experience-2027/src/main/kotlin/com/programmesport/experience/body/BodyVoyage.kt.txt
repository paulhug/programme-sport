package com.programmesport.experience.body

import com.programmesport.ActivityFacts
import com.programmesport.experience.copilot.SelfWorld
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class VoyageUnit(val labelFr: String) { MONTH("Mois par mois"), YEAR("Année par année") }

/**
 * Une période calendaire du voyage. [window] est la fenêtre exacte passée à [DigitalBody.scene] : le voyage ne calcule
 * aucune charge, il choisit seulement des fenêtres. [sets] = séries enregistrées dans des séances closes ; une période
 * à zéro reste affichée et dite « sans séance enregistrée ».
 */
data class VoyagePeriod(val key: String, val labelFr: String, val shortFr: String, val window: BodyWindow, val sets: Int, val activities: Int) {
    val empty: Boolean get() = sets == 0
    val descriptionFr: String
        get() = if (empty) "$labelFr : sans séance enregistrée" + (if (activities > 0) ", $activities activité${if (activities > 1) "s" else ""} sans série" else "")
        else "$labelFr : $sets série${if (sets > 1) "s" else ""} enregistrée${if (sets > 1) "s" else ""}" +
            (if (activities > 0) " et $activities activité${if (activities > 1) "s" else ""}" else "")
}

/**
 * P7 — le Corps numérique qui traverse les années. Du premier fait du journal à aujourd'hui, par mois ou par année
 * civile, sans trou ni période inventée. La période en cours est coupée à aujourd'hui inclus.
 */
object BodyVoyage {
    private val FR = Locale.FRENCH
    private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", FR)
    private val SHORT_MONTH = DateTimeFormatter.ofPattern("MMM yy", FR)
    /** Borne d'affichage : au-delà, les plus anciennes périodes restent atteignables par l'unité « année ». */
    const val MAX_MONTHS = 120

    private fun bucket(day: LocalDate, unit: VoyageUnit): Long = when (unit) {
        VoyageUnit.MONTH -> day.year.toLong() * 12 + day.monthValue - 1
        VoyageUnit.YEAR -> day.year.toLong()
    }

    /** A source is consumed once, without retaining dates. Only displayed civil buckets
     * are retained; the current bucket stops at today's exclusive bound. */
    internal fun countDays(days: Sequence<LocalDate>, unit: VoyageUnit,
        from: LocalDate, until: LocalDate): Map<Long, Int> {
        val counts = mutableMapOf<Long, Int>()
        days.forEach { day ->
            if (!day.isBefore(from) && day.isBefore(until)) {
                val key = bucket(day, unit)
                counts[key] = Math.addExact(counts[key] ?: 0, 1)
            }
        }
        return counts
    }

    fun periods(w: SelfWorld, unit: VoyageUnit): List<VoyagePeriod> {
        val first = DigitalBody.firstDay(w) ?: return emptyList()
        val today = w.today
        val lastMonth = YearMonth.from(today)
        val firstMonth = maxOf(YearMonth.from(first), lastMonth.minusMonths((MAX_MONTHS - 1).toLong()))
        val countFrom = if (unit == VoyageUnit.MONTH) firstMonth.atDay(1) else Year.of(first.year).atDay(1)
        val countUntil = today.plusDays(1)
        val setCounts = countDays(w.sessions.asSequence().filter { it.finished != null }
            .flatMap { it.actual.asSequence() }.map { w.day(it.at) }, unit, countFrom, countUntil)
        val factCounts = countDays(w.activities.asSequence().filter(ActivityFacts::isObserved).map { w.day(it.at) },
            unit, countFrom, countUntil)
        fun period(key: String, label: String, short: String, from: LocalDate, until: LocalDate): VoyagePeriod {
            val end = minOf(until, today.plusDays(1))
            val span = if (unit == VoyageUnit.MONTH) BodySpan.MONTH else BodySpan.YEAR
            return VoyagePeriod(key, label, short, BodyWindow(span, end, from),
                setCounts[bucket(from, unit)] ?: 0, factCounts[bucket(from, unit)] ?: 0)
        }
        return when (unit) {
            VoyageUnit.MONTH -> {
                val last = lastMonth
                var m = firstMonth
                buildList {
                    while (!m.isAfter(last)) {
                        add(period("M:$m", MONTH.format(m).replaceFirstChar { it.uppercase() }, SHORT_MONTH.format(m).trimEnd('.'),
                            m.atDay(1), m.plusMonths(1).atDay(1)))
                        m = m.plusMonths(1)
                    }
                }
            }
            VoyageUnit.YEAR -> (first.year..today.year).map { y ->
                period("Y:$y", "$y", "$y", Year.of(y).atDay(1), Year.of(y + 1).atDay(1))
            }
        }
    }

    /**
     * Le texte d'une image de période : la sollicitation **estimée** seulement (jamais douleurs, santé, charges ni notes),
     * le nombre de séries et au plus trois régions. Rien pour une période vide ou une autre couche.
     */
    fun shareFr(p: VoyagePeriod, scene: BodyLayerScene): String? {
        if (p.empty || scene.layer != BodyLayer.LOAD || scene.window != p.window || scene.readings.isEmpty()) return null
        return buildString {
            append("Corps numérique · ").append(p.labelFr).append('\n')
            append("${p.sets} série${if (p.sets > 1) "s" else ""} enregistrée${if (p.sets > 1) "s" else ""}").append('\n')
            append("Le plus sollicité : ").append(scene.readings.take(3).joinToString(", ") { it.nameFr }).append('\n')
            append("Sollicitation estimée d'après mes séries : pas une mesure, pas une fatigue.").append('\n')
            append("Composé par Programme Sport depuis mon journal.")
        }
    }
}
