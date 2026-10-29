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
    private data class UnitRule(val canonical: String, val factor: BigDecimal, val display: String, val evidenceRule: String)
    // Unit metadata never depends on a measurement. Construct it once, including the
    // exact evidence rule, instead of allocating it for every point in a long history.
    private val rules = buildMap<String,UnitRule> {
        fun add(unit: String, canonical: String = unit, factor: BigDecimal = BigDecimal.ONE, display: String = unit) {
            val displayRule = when {
                canonical == "s" -> "seconds-to-h-min-s-exact"
                unit == "m/s" -> "mps-to-kmph-x3.6-exact"
                unit == "m" || unit == "km" -> "meters-or-kilometers-threshold1000-exact"
                else -> "source-unit-french-decimal-exact"
            }
            put(unit,UnitRule(canonical,factor,display,"$VERSION/unit-$unit-factor-${factor.toPlainString()}/$displayRule"))
        }
        add("s")
        add("min","s",BigDecimal("60"),"s")
        add("h","s",BigDecimal("3600"),"s")
        add("ms") // HRV milliseconds never become seconds implicitly.
        add("m")
        add("km","m",BigDecimal("1000"),"m")
        add("cm","m",BigDecimal("0.01"),"cm")
        add("g","kg",BigDecimal("0.001"),"g")
        add("mg","kg",BigDecimal("0.000001"),"mg")
        add("ug","kg",BigDecimal("0.000000001"),"µg")
        add("kg")
        add("mL","L",BigDecimal("0.001"),"mL")
        add("L")
        add("m/s",display="km/h")
        // Preserve km/h as its own exact basis: dividing by 3.6 may be a repeating decimal.
        listOf("km/h","min/km","bpm","mmol/L","mg/dL","mmHg","W","kcal","%").forEach {add(it)}
        add("degC","degC",display="°C")
        add("°C","degC",display="°C")
        add("movement/min",display="mouv./min")
        add("rev/min",display="tr/min")
        add("count",display="")
        add("step",display="pas")
        add("steps/min",display="pas/min")
        add("breaths/min",display="resp./min")
        add("degC_delta",display="°C d’écart")
        add("floor",display="étages")
        add("deg WGS84",display="° WGS84")
        add("kcal/day",display="kcal/j")
        add("score Samsung",display="points Samsung")
        add("score Samsung 0..100",display="points Samsung")
        add("kg/m2 (derive Samsung)",display="kg/m² (calcul Samsung)")
    }
    private fun rule(unit: String): UnitRule? = rules[unit]
    private fun number(value: String): BigDecimal? = try {
        if (value.length > 100) null else BigDecimal(value).takeIf { it.precision() <= 40 && it.scale() in -40..40 }
    } catch (_: NumberFormatException) { null }
    fun decimal(value: BigDecimal): String = value.stripTrailingZeros().toPlainString().replace('.', ',')
    fun duration(seconds: BigDecimal): String = com.programmesport.HumanDuration.seconds(seconds, com.programmesport.HumanDuration.Precision.EXACT, Locale.FRANCE)
    /** Exact inverse for the supported linear normalizations. Original lexical form stays in raw. */
    fun originalNumber(normalized: BigDecimal, originalUnit: String): BigDecimal =
        normalized.divide(requireNotNull(rule(originalUnit)).factor)

    /** One reader per traversal. It retains scalar numbers/unit metadata only, never raw JSON. */
    class NumericQuantityReader {
        var value:BigDecimal?=null;private set
        var unit:String?=null;private set
        internal var original:BigDecimal?=null;private set
        internal var sourceUnit:String?=null;private set
        internal var evidenceRule:String?=null;private set
        fun read(raw:JsonObject):Boolean {
            value=null;unit=null;original=null;sourceUnit=null;evidenceRule=null
            val rawValue=raw["value"]
            if(rawValue==JsonNull && raw["sourceNonFinite"]==null)return false
            val suppliedUnit=(raw["unit"] as? JsonPrimitive)?.contentOrNull
            val supplied=(rawValue as? JsonPrimitive)?.contentOrNull
            val iso=if(suppliedUnit=="duration")(raw["iso8601"] as? JsonPrimitive)?.contentOrNull else null
            if(suppliedUnit=="duration" && iso!=null) {
                val d=try {Duration.parse(iso.take(120))} catch(_:RuntimeException) {return false}
                if(iso.length>120 || d.isNegative)return false
                val n=BigDecimal.valueOf(d.seconds).add(BigDecimal.valueOf(d.nano.toLong(),9))
                value=n;unit="s";original=n;sourceUnit=suppliedUnit;evidenceRule="$VERSION/iso8601-duration-to-seconds-exact"
                return true
            }
            val r=suppliedUnit?.let(::rule) ?: return false
            val n=supplied?.let(::number) ?: return false
            if(r.canonical=="s" && n.signum()<0)return false
            value=if(r.factor==BigDecimal.ONE)n else n.multiply(r.factor);unit=r.canonical;original=n;sourceUnit=suppliedUnit;evidenceRule=r.evidenceRule
            return true
        }
    }
    fun quantity(record: RawHealthRecord, path: String, raw: JsonObject, timestamp: String = record.time.start,
        renderText: Boolean = true): DisplayEvidence? {
        if (raw["value"] == JsonNull && raw["sourceNonFinite"] == null) return null
        fun result(n: BigDecimal?, u: String?, evidenceRule: String, text: String, ok: Boolean = true) = DisplayEvidence(
            raw, path, record.key, record.provenance, timestamp, record.time.startOffsetSeconds,
            record.mapperVersion, n, u, evidenceRule, ok, text)
        val q=NumericQuantityReader()
        if(!q.read(raw)) {
            val unit=(raw["unit"] as? JsonPrimitive)?.contentOrNull
            val value=(raw["value"] as? JsonPrimitive)?.contentOrNull
            val iso=(raw["iso8601"] as? JsonPrimitive)?.contentOrNull
            return result(null,null,"$VERSION/uninterpreted","Non interprétée — ${iso ?: value ?: raw["sourceNonFinite"] ?: "format inconnu"}${unit?.let { " [$it]" } ?: ""}",false)
        }
        val display=if(!renderText) "" else when {
            q.unit=="s" -> duration(q.value!!)
            q.sourceUnit=="m" || q.sourceUnit=="km" -> if(q.value!!.abs()>=BigDecimal("1000")) "${decimal(q.value!!.movePointLeft(3))} km" else "${decimal(q.value!!)} m"
            q.sourceUnit=="m/s" -> "${decimal(q.original!!.multiply(BigDecimal("3.6")))} km/h"
            else -> "${decimal(q.original!!)} ${rule(q.sourceUnit!!)!!.display}".trim()
        }
        return result(q.value,q.unit,q.evidenceRule!!,display)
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
