package com.programmesport.adaptive

import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale

/*
 * Formats Santé partagés (Aujourd'hui, épisodes, sources). Les anciennes vues de détail de métrique
 * ont été remplacées par l'univers Santé 2027 (Health2027.kt) ; leurs garanties sont dans
 * Health2027JourneyTest et dans les tests du moteur experience-2027.
 */

internal fun healthMetricValue(value: BigDecimal, unit: String): String =
    if (unit == "s") (if (value.signum() < 0) "−" else "") + TrustedHealthDisplay.duration(value.abs()) else TrustedHealthDisplay.decimal(value)
/** Presentation of a calculated mean only. Original observations keep all their source precision. */
internal fun healthCalculatedMetricValue(value: BigDecimal, unit: String): String {
    val rounded = value.setScale(2, RoundingMode.HALF_UP)
    return (if (rounded.compareTo(value) != 0) "≈ " else "") + healthMetricValue(rounded, unit)
}

internal val healthExactDate: DateTimeFormatter = DateTimeFormatterBuilder().appendPattern("d MMM yyyy · HH:mm:ss")
    .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true).appendPattern(" XXX").toFormatter(Locale.FRENCH)
