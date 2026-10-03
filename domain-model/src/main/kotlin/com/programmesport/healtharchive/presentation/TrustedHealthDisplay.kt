package com.programmesport.healtharchive.presentation

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale
import kotlinx.serialization.json.*

/** Ephemeral read model. Never write this view over a RawHealthRecord or feed display text to analytics. */
data class DisplayEvidence(
    val raw: JsonElement, val path: String, val source: RecordKey, val provenance: Provenance,
    val timestamp: String, val sourceOffsetSeconds: Int?, val mapperVersion: String,
    val normalizedValue: BigDecimal?, val normalizedUnit: String?, val rule: String,
    val interpreted: Boolean, val text: String,
) { override fun toString() = "DisplayEvidence(REDACTED)" }

/** Explicit units only, exact decimal arithmetic, no LLM and no missing-to-zero coercion.
 * v1 intentionally does not convert medical concentrations between analytes/units. */
object TrustedHealthDisplay {
    const val VERSION = "health-display-2"
    private data class UnitRule(val canonical: String, val factor: BigDecimal, val display: String)
    private fun rule(unit: String): UnitRule? = when (unit) {
        "s" -> UnitRule("s", BigDecimal.ONE, "s")
        "min" -> UnitRule("s", BigDecimal("60"), "s")
        "h" -> UnitRule("s", BigDecimal("3600"), "s")
        "ms" -> UnitRule("ms", BigDecimal.ONE, "ms") // HRV milliseconds never become seconds implicitly.
        "m" -> UnitRule("m", BigDecimal.ONE, "m")
        "km" -> UnitRule("m", BigDecimal("1000"), "m")
        "cm" -> UnitRule("m", BigDecimal("0.01"), "cm")
        "g" -> UnitRule("kg", BigDecimal("0.001"), "g")
        "mg" -> UnitRule("kg", BigDecimal("0.000001"), "mg")
        "ug" -> UnitRule("kg", BigDecimal("0.000000001"), "µg")
        "kg" -> UnitRule("kg", BigDecimal.ONE, "kg")
        "mL" -> UnitRule("L", BigDecimal("0.001"), "mL")
        "L" -> UnitRule("L", BigDecimal.ONE, "L")
        "m/s" -> UnitRule("m/s", BigDecimal.ONE, "km/h")
        // Preserve km/h as its own exact basis: dividing by 3.6 may be a repeating decimal.
        "km/h", "min/km", "bpm", "mmol/L", "mg/dL", "mmHg", "W", "kcal", "%" -> UnitRule(unit, BigDecimal.ONE, unit)
        "degC", "°C" -> UnitRule("degC", BigDecimal.ONE, "°C")
        "movement/min" -> UnitRule(unit, BigDecimal.ONE, "mouv./min")
        "rev/min" -> UnitRule(unit, BigDecimal.ONE, "tr/min")
        "count" -> UnitRule(unit, BigDecimal.ONE, "")
        "step" -> UnitRule(unit, BigDecimal.ONE, "pas")
        "steps/min" -> UnitRule(unit, BigDecimal.ONE, "pas/min")
        "breaths/min" -> UnitRule(unit, BigDecimal.ONE, "resp./min")
        "degC_delta" -> UnitRule(unit, BigDecimal.ONE, "°C d’écart")
        "floor" -> UnitRule(unit, BigDecimal.ONE, "étages")
        "deg WGS84" -> UnitRule(unit, BigDecimal.ONE, "° WGS84")
        "kcal/day" -> UnitRule(unit, BigDecimal.ONE, "kcal/j")
        "score Samsung", "score Samsung 0..100" -> UnitRule(unit, BigDecimal.ONE, "points Samsung")
        "kg/m2 (derive Samsung)" -> UnitRule(unit, BigDecimal.ONE, "kg/m² (calcul Samsung)")
        else -> null
    }
    private fun number(value: String): BigDecimal? = try {
        if (value.length > 100) null else BigDecimal(value).takeIf { it.precision() <= 40 && it.scale() in -40..40 }
    } catch (_: NumberFormatException) { null }
    fun decimal(value: BigDecimal): String = value.stripTrailingZeros().toPlainString().replace('.', ',')
    fun duration(seconds: BigDecimal): String {
        require(seconds.signum() >= 0)
        var rest = seconds
        val hours = rest.divideToIntegralValue(BigDecimal("3600")); rest = rest.remainder(BigDecimal("3600"))
        val minutes = rest.divideToIntegralValue(BigDecimal("60")); rest = rest.remainder(BigDecimal("60"))
        return buildList {
            if (hours.signum() > 0) add("${decimal(hours)} h")
            if (minutes.signum() > 0) add("${decimal(minutes)} min")
            if (rest.signum() > 0 || isEmpty()) add("${decimal(rest)} s")
        }.joinToString(" ")
    }
    /** Exact inverse for the supported linear normalizations. Original lexical form stays in raw. */
    fun originalNumber(normalized: BigDecimal, originalUnit: String): BigDecimal =
        normalized.divide(requireNotNull(rule(originalUnit)).factor)

    fun quantity(record: RawHealthRecord, path: String, raw: JsonObject, timestamp: String = record.time.start): DisplayEvidence? {
        if (raw["value"] == JsonNull && raw["sourceNonFinite"] == null) return null
        val unit = (raw["unit"] as? JsonPrimitive)?.contentOrNull
        val value = (raw["value"] as? JsonPrimitive)?.contentOrNull
        val iso = (raw["iso8601"] as? JsonPrimitive)?.contentOrNull
        fun result(n: BigDecimal?, u: String?, method: String, text: String, ok: Boolean = true) = DisplayEvidence(
            raw, path, record.key, record.provenance, timestamp, record.time.startOffsetSeconds,
            record.mapperVersion, n, u, "$VERSION/$method", ok, text)
        fun unknown() = result(null, null, "uninterpreted", "Non interprétée — ${iso ?: value ?: raw["sourceNonFinite"] ?: "format inconnu"}${unit?.let { " [$it]" } ?: ""}", false)
        if (unit == "duration" && iso != null) {
            val d = try { Duration.parse(iso.take(120)) } catch (_: RuntimeException) { return unknown() }
            if (iso.length > 120 || d.isNegative) return unknown()
            val n = BigDecimal.valueOf(d.seconds).add(BigDecimal.valueOf(d.nano.toLong(), 9))
            return result(n, "s", "iso8601-duration-to-seconds-exact", duration(n))
        }
        val r = unit?.let(::rule) ?: return unknown()
        val n = value?.let(::number) ?: return unknown()
        val normalized = n.multiply(r.factor)
        if (r.canonical == "s" && n.signum() < 0) return unknown()
        val display = when {
            r.canonical == "s" -> duration(normalized)
            unit == "m" || unit == "km" -> if (normalized.abs() >= BigDecimal("1000")) "${decimal(normalized.movePointLeft(3))} km" else "${decimal(normalized)} m"
            unit == "m/s" -> "${decimal(n.multiply(BigDecimal("3.6")))} km/h"
            else -> "${decimal(n)} ${r.display}".trim()
        }
        val displayRule = when {
            r.canonical == "s" -> "seconds-to-h-min-s-exact"
            unit == "m/s" -> "mps-to-kmph-x3.6-exact"
            unit == "m" || unit == "km" -> "meters-or-kilometers-threshold1000-exact"
            else -> "source-unit-french-decimal-exact"
        }
        return result(normalized, r.canonical, "unit-$unit-factor-${r.factor.toPlainString()}/$displayRule", display)
    }
    /** Reciprocal is a labelled derived estimate; never masquerades as a provider pace or exact inverse. */
    fun pace(raw: JsonObject): String? {
        if ((raw["unit"] as? JsonPrimitive)?.content != "m/s") return null
        val speed = (raw["value"] as? JsonPrimitive)?.contentOrNull?.let(::number) ?: return null
        if (speed.signum() <= 0) return null
        val seconds = BigDecimal("1000").divide(speed, 2, RoundingMode.HALF_UP)
        return "≈ ${duration(seconds)} / km (calcul depuis la vitesse ; arrondi à 0,01 s)"
    }
    private val localFormatter = DateTimeFormatterBuilder().appendPattern("dd/MM/uuuu HH:mm:ss")
        .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true).toFormatter(Locale.FRANCE)
    fun localTime(source: String, zone: ZoneId): String = try {
        val local = Instant.parse(source).atZone(zone)
        "${localFormatter.format(local)} · ${zone.id} (UTC${if (local.offset == ZoneOffset.UTC) "+00:00" else local.offset.id})"
    } catch (_: RuntimeException) { "Non interprétée — $source" }
}
