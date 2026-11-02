package com.programmesport

import com.programmesport.healtharchive.MeasurementComparability
import com.programmesport.healtharchive.Provenance
import com.programmesport.healtharchive.RecordKey
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class BodyCompositionPersonalReaderTest {
    private val now = 1_800_000_000_000L
    private val span = BodyCompositionPersonalReader.FOUR_WEEKS_MS
    private val version = "SYNTHETIC-waist-v1"
    private fun context(excluded: Set<String> = emptySet()) = CapacityReadContext(
        Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC), ZoneOffset.UTC,
        CapacityReadWindow(0, now + 1), "SYNTHETIC-canonical", excluded)
    private fun point(id: String, at: Long, value: Double, metric: String = "weight", unit: String = "kg",
        sensor: String = "SYNTHETIC-scale-A", nature: CapacityNature = CapacityNature.MEASUREMENT): CapacityEvidence {
        val provider = "SYNTHETIC-provider"
        return CapacityEvidence(id, BodyCompositionPersonalReader.CAPACITY, emptyMap(), BodyCompositionPersonalReader.SCOPE,
            listOf(CapacityDatum(metric, value, unit)), nature, listOf(SourceRef("observation", id, "revision-$id", at)),
            mapOf("source_provider" to provider, "sensor_id" to sensor, "morning" to "true",
                "measurement_key" to MeasurementComparability.key(RecordKey(provider, metric, id),
                    Provenance("SYNTHETIC-app", deviceId = sensor, sdkVersion = "SYNTHETIC-sdk"), "SYNTHETIC-adapter", metric)),
            true, emptyList(), "SYNTHETIC future adapter, not registered")
    }
    private fun read(current: CapacityEvidence, reference: CapacityEvidence?, metric: String = "weight",
        context: CapacityReadContext = context()) = BodyCompositionPersonalReader.read(metric, current, reference, context, version)

    @Test fun personalTrendRequiresAtLeastFourWeeksWithTheSameSource() {
        val before = point("SYNTHETIC-before", now - span, 80.0)
        val current = point("SYNTHETIC-current", now, 79.0)
        val r = read(current, before)
        assertEquals(CapacityComparison.EXACT, r.comparison); assertEquals(-1.0, r.change!!, 0.0)
        assertEquals(span, r.spanMillis); assertEquals("kg", r.changeUnit)
        assertEquals(before.sources.single().at, r.referenceAt)
        assertEquals(setOf(current.sources.single(), before.sources.single()), r.sources.toSet())
        assertFalse(r.runtimeEnabled || r.writes || BodyCompositionPersonalReader.runtimeEnabled)
    }

    @Test fun aDailyChangeAndEvenOneMillisecondShortOfFourWeeksIsNotATrend() {
        val current = point("SYNTHETIC-current", now, 80.6)
        for (elapsed in listOf(86_400_000L, span - 1)) {
            val before = point("SYNTHETIC-before", now - elapsed, 80.0)
            val r = read(current, before)
            assertNull(r.change); assertNull(r.reference); assertNull(r.referenceAt)
            assertEquals(CapacityComparison.UNRESOLVED, r.comparison)
            assertTrue(r.limits.contains("FOUR_WEEKS_REQUIRED_NO_DAILY_CONCLUSION"))
        }
    }

    @Test fun aChangedOrUnknownDeviceAndChangedConditionsStayNonComparable() {
        val before = point("SYNTHETIC-before", now - span, 80.0)
        val current = point("SYNTHETIC-current", now, 79.0)
        assertEquals(CapacityComparison.DIFFERENT, read(point("SYNTHETIC-other", now, 79.0, sensor = "SYNTHETIC-scale-B"), before).comparison)
        for (key in listOf("sensor_id", "source_provider", "measurement_key", "morning")) {
            assertNull(read(current.copy(conditions = current.conditions - key), before.copy(conditions = before.conditions - key)).change)
        }
        assertNull(read(current.copy(conditions = current.conditions + ("morning" to "false")), before).current)
    }

    private fun waist(e: CapacityEvidence) = e.copy(conditions = e.conditions + mapOf(
        "protocol" to BodyCompositionPersonalReader.WAIST_PROTOCOL, "protocol_version" to version,
        "fasted" to "true", "navel" to "true", "standing_relaxed" to "true", "two_readings_averaged" to "true"))

    @Test fun waistRetainsDeclaredNatureAndRequiresTheActualProtocolConditions() {
        val before = waist(point("SYNTHETIC-before", now - span, 90.0, "waist", "cm", nature = CapacityNature.DECLARATION))
        val current = waist(point("SYNTHETIC-current", now, 88.0, "waist", "cm", nature = CapacityNature.DECLARATION))
        val r = read(current, before, "waist")
        assertEquals(CapacityNature.DECLARATION, r.nature); assertEquals(-2.0, r.change!!, 0.0)
        for (key in listOf("fasted", "navel", "standing_relaxed", "two_readings_averaged", "protocol_version")) {
            val incomplete = current.copy(conditions = current.conditions - key + ("description" to "SYNTHETIC two readings averaged, fasted morning"))
            assertNull(read(incomplete, before, "waist").current)
        }
        assertNull(read(current.copy(conditions = current.conditions + ("protocol_version" to "SYNTHETIC-stale")), before, "waist").change)
    }

    @Test fun fatNeedsADeclaredDeviceAndDoesNotTurnADeclarationIntoAMeasurement() {
        val before = point("SYNTHETIC-before", now - span, 30.0, "fat_pct", "%", nature = CapacityNature.DECLARATION)
        val current = point("SYNTHETIC-current", now, 32.0, "fat_pct", "%", nature = CapacityNature.DECLARATION)
        assertNull(read(current, before, "fat_pct").current)
        val a = before.copy(conditions = before.conditions + ("device_declared" to "true"))
        val b = current.copy(conditions = current.conditions + ("device_declared" to "true"))
        val r = read(b, a, "fat_pct")
        assertEquals(2.0, r.change!!, 0.0); assertEquals("points", r.changeUnit)
        assertEquals(CapacityNature.DECLARATION, r.nature)
        val estimated = read(b.copy(nature = CapacityNature.ESTIMATION), a.copy(nature = CapacityNature.ESTIMATION), "fat_pct")
        assertEquals(CapacityNature.ESTIMATION, estimated.nature)
        assertEquals(CapacityComparison.EXACT, estimated.comparison)
        assertNull(read(b.copy(nature = CapacityNature.ESTIMATION), a, "fat_pct").change)
        assertNull(read(current.copy(nature = CapacityNature.ESTIMATION), before, "fat_pct").current)
    }

    @Test fun unitsAndMetricsAreNeverConvertedOrUsedToInventComposition() {
        val current = point("SYNTHETIC-current", now, 80.0)
        assertNull(read(current.copy(data = listOf(CapacityDatum("weight", 80.0, "lb"))), null).current)
        assertNull(read(current, null, "fat_pct").current)
        assertNull(read(current, null, "bmi").current)
        assertNull(read(current.copy(data = current.data + current.data), null).current)
    }

    @Test fun futureTombstonedAndSameRecordCorrectionsCannotBecomeATrend() {
        val before = point("SYNTHETIC-before", now - span, 80.0)
        val current = point("SYNTHETIC-current", now, 79.0)
        assertNull(read(point("SYNTHETIC-future", now + 1, 79.0), before).current)
        val hidden = read(current, before, context = context(setOf(current.id)))
        assertNull(hidden.current); assertTrue(hidden.sources.none { it.id == current.id })
        val correction = current.copy(sources = listOf(current.sources.single().copy(id = before.sources.single().id)))
        assertNull(read(correction, before).change)
        assertEquals(current, point("SYNTHETIC-current", now, 79.0))
    }

    @Test fun technicalBudgetAndNoTargetNoDietContractRemainFailClosed() {
        val current = point("SYNTHETIC-current", now, 79.0)
        val small = context().copy(window = CapacityReadWindow(0, now + 1, maxRecords = 1))
        val r = read(current, null, context = small)
        assertNull(r.current); assertTrue(r.sources.isEmpty())
        assertTrue(r.limits.contains("RECORD_BOUND_EXCEEDED"))
        assertTrue(r.limits.containsAll(listOf("NO_NORMS", "NO_WEIGHT_TARGET", "NO_DIET", "NOT_A_DIAGNOSIS")))
    }
}
