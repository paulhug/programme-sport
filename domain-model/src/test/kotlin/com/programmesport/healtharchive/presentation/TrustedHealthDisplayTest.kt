package com.programmesport.healtharchive.presentation

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Explicitly synthetic. Values are examples, never downloaded health measurements. */
class TrustedHealthDisplayTest {
    private val record = RawHealthRecord(RecordKey("samsung_direct", "ExerciseType", "TEST-ONLY"),
        MeasureTime("2025-09-27T10:43:59.268Z", startOffsetSeconds = 7200),
        Provenance("TEST-APP", sdkVersion = "TEST-SDK"), "2025-10-01T00:00:00Z", buildJsonObject {})
    private fun q(value: String, unit: String) = buildJsonObject { put("value", JsonPrimitive(BigDecimal(value))); put("unit", unit) }
    private fun read(raw: JsonObject) = requireNotNull(TrustedHealthDisplay.quantity(record, "fields.TEST", raw))
    @Test fun isoDurationPreservesEveryFractionAndExactSource() {
        val raw = Json.parseToJsonElement("""{"iso8601":"PT10M11.64S","unit":"duration"}""").jsonObject
        val e = read(raw)
        assertEquals("10 min 11,64 s", e.text)
        assertEquals(0, BigDecimal("611.64").compareTo(e.normalizedValue))
        assertEquals(raw, e.raw)
        assertEquals(Duration.parse("PT10M11.64S"), Duration.ofSeconds(e.normalizedValue!!.toLong(), e.normalizedValue.remainder(BigDecimal.ONE).movePointRight(9).toLong()))
        assertEquals("2025-09-27T10:43:59.268Z", e.timestamp)
        assertEquals(record.provenance, e.provenance)
        assertTrue(e.rule.startsWith("${TrustedHealthDisplay.VERSION}/"))
    }
    @Test fun aggregationCanSkipTextWithoutChangingExactEvidenceOrItsInterpretation() {
        val quantities=listOf(q("105.123456789","bpm"),q("0.100000001","m/s"),q("-2.125","degC"),
            q("0","%"),q("-1","s"),q("22","unknown"),
            Json.parseToJsonElement("""{"iso8601":"PT10M11.123456789S","unit":"duration"}""").jsonObject)
        for(raw in quantities) {
            val shown=read(raw)
            val folded=TrustedHealthDisplay.quantity(record,"fields.TEST",raw,renderText=false)!!
            assertEquals(shown.copy(text=folded.text),folded)
            if(shown.interpreted)assertEquals("",folded.text)
        }
    }
    @Test fun sampleEvidenceKeepsItsOwnInstantRatherThanTheRecordStart() {
        val pointTime="2025-09-27T10:50:00.123456789Z"
        val e=TrustedHealthDisplay.quantity(record,"fields.SESSIONS[0].log[42].heartRate",q("105","bpm"),pointTime)!!
        assertEquals(pointTime,e.timestamp);assertNotEquals(record.time.start,e.timestamp)
        assertEquals(record.key,e.source);assertEquals("fields.SESSIONS[0].log[42].heartRate",e.path)
    }
    @Test fun minutesNeverBecomeSecondsAndMillilitersNeverBecomeLiters() {
        assertEquals("40 min", read(q("40", "min")).text)
        assertEquals("40 s", read(q("40", "s")).text)
        assertEquals(0, BigDecimal("2400").compareTo(read(q("40", "min")).normalizedValue))
        assertEquals("40 mL", read(q("40", "mL")).text)
        assertEquals(0, BigDecimal("0.040").compareTo(read(q("40", "mL")).normalizedValue))
        assertEquals("40 L", read(q("40", "L")).text)
    }
    @Test fun everyRecognizedLinearUnitRoundTripsWithoutFloatingPoint() {
        val units = listOf("s", "min", "h", "ms", "m", "km", "cm", "g", "mg", "ug", "kg", "mL", "L", "m/s", "km/h", "min/km", "bpm", "mmol/L", "mg/dL", "mmHg", "W", "kcal", "%", "degC", "°C", "movement/min", "rev/min", "deg WGS84", "step", "steps/min", "breaths/min", "degC_delta",
            "count", "floor", "kcal/day", "score Samsung", "score Samsung 0..100", "kg/m2 (derive Samsung)")
        val conversions = mapOf("min" to ("s" to "60"), "h" to ("s" to "3600"), "km" to ("m" to "1000"),
            "cm" to ("m" to "0.01"), "g" to ("kg" to "0.001"), "mg" to ("kg" to "0.000001"),
            "ug" to ("kg" to "0.000000001"), "mL" to ("L" to "0.001"), "°C" to ("degC" to "1"))
        units.forEach { unit -> listOf("0", "0.001", "40", "611.640000001", "123456789.0123").forEach { source ->
            val raw = q(source, unit)
            val e = read(raw); assertTrue(unit, e.interpreted)
            val (canonical, factor) = conversions[unit] ?: (unit to "1")
            val displayRule = when (unit) {
                "s", "min", "h" -> "seconds-to-h-min-s-exact"
                "m/s" -> "mps-to-kmph-x3.6-exact"
                "m", "km" -> "meters-or-kilometers-threshold1000-exact"
                else -> "source-unit-french-decimal-exact"
            }
            assertEquals(unit, canonical, e.normalizedUnit)
            assertEquals(unit, BigDecimal(source).multiply(BigDecimal(factor)), e.normalizedValue) // includes decimal scale
            assertEquals(unit, "${TrustedHealthDisplay.VERSION}/unit-$unit-factor-$factor/$displayRule", e.rule)
            assertEquals(unit, 0, BigDecimal(source).compareTo(TrustedHealthDisplay.originalNumber(e.normalizedValue!!, unit)))
            val folded = TrustedHealthDisplay.quantity(record,"fields.TEST",raw,renderText=false)!!
            assertEquals(unit, e.copy(text=""), folded)
        } }
    }
    @Test fun displayHasIndependentSemanticChecks() {
        assertEquals("1,23456 km", read(q("1234.56", "m")).text)
        assertEquals("3,6 km/h", read(q("1", "m/s")).text)
        assertEquals("12,6 km/h", read(q("3.5", "m/s")).text)
        assertEquals("≈ 4 min 45,71 s / km (calcul depuis la vitesse ; arrondi à 0,01 s)", TrustedHealthDisplay.pace(q("3.5", "m/s")))
        assertNull(TrustedHealthDisplay.pace(q("0", "m/s")))
        assertNull(TrustedHealthDisplay.pace(q("3.5", "unknown")))
        assertEquals("1 h 01 min 1,000000001 s", TrustedHealthDisplay.duration(BigDecimal("3661.000000001")))
        assertEquals("0 s", TrustedHealthDisplay.duration(BigDecimal.ZERO))
        assertEquals("40 ms", read(q("40", "ms")).text)
        assertEquals("98 %", read(q("98", "%")).text)
        assertEquals("36,5 °C", read(q("36.5", "degC")).text)
    }
    @Test fun medicalValuesStayInTheirSuppliedUnitWithoutAnalyteAssumptions() {
        assertEquals("5,2 mmol/L", read(q("5.2", "mmol/L")).text)
        assertEquals("95 mg/dL", read(q("95", "mg/dL")).text)
        assertFalse(read(q("5.2", "mol/dL")).interpreted)
        assertFalse(read(q("4", "UNVERIFIED_SOURCE_UNIT")).interpreted)
        assertFalse(read(q("4", "ML")).interpreted)
    }
    @Test fun nullMalformedAndExcessiveValuesAreNeverZeroOrGuessed() {
        assertNull(TrustedHealthDisplay.quantity(record, "x", buildJsonObject { put("value", JsonNull); put("unit", "kg") }))
        listOf("NaN", "Infinity", "1e999999", "40,1", "not a number").forEach { bad ->
            val e = read(buildJsonObject { put("value", bad); put("unit", "kg") })
            assertFalse(e.interpreted); assertNull(e.normalizedValue)
        }
        listOf("40", "PT-40S", "P1M", "garbage").forEach { bad ->
            assertFalse(read(buildJsonObject { put("iso8601", bad); put("unit", "duration") }).interpreted)
        }
        assertEquals("0 kg", read(q("0", "kg")).text)
        assertEquals("-3 °C", read(q("-3", "degC")).text)
    }
    @Test fun localTimeKeepsFractionsAndDistinguishesDstRepeatedHour() {
        val z = ZoneId.of("Europe/Paris")
        assertEquals("27/09/2025 12:43:59.268 · Europe/Paris (UTC+02:00)", TrustedHealthDisplay.localTime(record.time.start, z))
        val a = TrustedHealthDisplay.localTime("2026-10-25T00:30:00Z", z)
        val b = TrustedHealthDisplay.localTime("2026-10-25T01:30:00Z", z)
        assertTrue(a.contains("02:30:00")); assertTrue(a.contains("+02:00"))
        assertTrue(b.contains("02:30:00")); assertTrue(b.contains("+01:00")); assertNotEquals(a, b)
        assertTrue(TrustedHealthDisplay.localTime("2026-03-29T01:30:00.123456789Z", z).contains("03:30:00.123456789"))
        assertTrue(TrustedHealthDisplay.localTime("unknown", z).startsWith("Non interprétée"))
        listOf("2026-03-29T01:30:00.123456789Z", "2026-10-25T01:30:00Z").forEach { raw ->
            assertEquals(Instant.parse(raw), Instant.parse(raw).atZone(z).toInstant())
        }
    }
    @Test fun presentationIsNonMutatingAndUnknownFieldsSurviveTheTechnicalEnvelope() {
        val fields = Json.parseToJsonElement("""{"EXERCISE_TYPE":"BIKING","SESSIONS":[{"duration":{"iso8601":"PT10M11.64S","unit":"duration"},"distance":null,"meanHeartRate":{"value":100,"unit":"bpm"},"futureMetric":{"value":42,"unit":"unknown"}}]}""").jsonObject
        val r = record.copy(fields = fields)
        val before = SamsungPresentation.technicalJson(r)
        assertEquals("Vélo", SamsungPresentation.title(r))
        assertEquals(2, SamsungPresentation.summary(r).size)
        assertFalse(SamsungPresentation.visible(JsonNull))
        assertTrue(SamsungPresentation.sport("FUTURE_SPORT").contains("non interprété"))
        assertEquals(before, SamsungPresentation.technicalJson(r))
        assertEquals(r, Json.decodeFromString(RawHealthRecord.serializer(), before))
        assertTrue(before.contains("futureMetric")); assertTrue(before.contains("\"distance\":null"))
        assertFalse(r.toString().contains("TEST-ONLY"))
        assertFalse(SamsungPresentation.summary(r).first().second.toString().contains("611"))
    }
}
