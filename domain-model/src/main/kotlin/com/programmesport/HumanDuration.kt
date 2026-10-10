package com.programmesport

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Display only. Never parse this text back into storage, analytics or prescriptions. */
object HumanDuration {
    enum class Precision { GENERAL, SECONDS, EXACT, SPORT_REST }
    fun seconds(value: Long, precision: Precision = Precision.GENERAL, locale: Locale = Locale.FRANCE): String =
        seconds(BigDecimal.valueOf(value), precision, locale)
    fun seconds(value: Double?, precision: Precision = Precision.GENERAL, locale: Locale = Locale.FRANCE): String {
        if (value == null) return if (locale.language == "fr") "Durée inconnue" else "Duration unknown"
        require(value.isFinite()) { "A duration must be finite" }
        return seconds(BigDecimal.valueOf(value), precision, locale)
    }
    fun minutes(value: Long, precision: Precision = Precision.GENERAL, locale: Locale = Locale.FRANCE): String =
        seconds(BigDecimal.valueOf(value).multiply(BigDecimal("60")), precision, locale)
    fun seconds(value: BigDecimal, precision: Precision = Precision.GENERAL, locale: Locale = Locale.FRANCE): String {
        require(value.signum() >= 0 && value.precision() <= 100 && value.scale() in -100..100)
        fun number(n: BigDecimal): String = n.stripTrailingZeros().toPlainString()
            .replace('.', java.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator)
        val rounded = if (precision == Precision.EXACT) value else value.setScale(0, RoundingMode.HALF_UP)
        if (precision == Precision.SPORT_REST && rounded < BigDecimal("120")) return "${number(rounded)} s"
        var rest = rounded
        val parts = ArrayList<String>(4)
        fun take(unitSeconds: String, label: String, pad: Boolean = false) {
            val unit = BigDecimal(unitSeconds)
            val count = rest.divideToIntegralValue(unit)
            rest = rest.remainder(unit)
            if (count.signum() > 0) parts.add("${number(count).let { if (pad) it.padStart(2, '0') else it }} $label")
        }
        if (precision != Precision.EXACT) take("86400", if (locale.language == "fr") "j" else "d")
        take("3600", "h")
        take("60", "min", pad = parts.any { it.endsWith(" h") })
        val showSeconds = precision != Precision.GENERAL || rounded < BigDecimal("3600")
        if (showSeconds && rest.signum() > 0 || parts.isEmpty()) parts.add("${number(rest)} s")
        return parts.joinToString(" ")
    }
}
