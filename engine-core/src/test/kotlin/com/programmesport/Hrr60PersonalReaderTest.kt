package com.programmesport

import com.programmesport.healtharchive.MeasurementComparability
import com.programmesport.healtharchive.Provenance
import com.programmesport.healtharchive.RecordKey
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class Hrr60PersonalReaderTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val version = "SYNTHETIC-adapter-v1"
    private fun context(excluded: Set<String> = emptySet()) = CapacityReadContext(
        Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC), ZoneOffset.UTC,
        CapacityReadWindow(0, now + 1), "SYNTHETIC-canonical", excluded)
    private fun point(id: String, at: Long, value: Double = 20.0, sensor: String = "SYNTHETIC-sensor-A",
        provider: String = "SYNTHETIC-provider") = CapacityEvidence(id,
        Hrr60PersonalReader.CAPACITY, mapOf("modality" to "run"), Hrr60PersonalReader.SCOPE,
        listOf(CapacityDatum(Hrr60PersonalReader.METRIC, value, "bpm")), CapacityNature.MEASUREMENT,
        listOf(SourceRef("test", id, "revision-$id", at)), mapOf(
            "protocol" to Hrr60PersonalReader.PROTOCOL, "protocol_version" to version,
            "effort_duration_seconds" to "180", "effort_rpe" to "7", "recovery_seconds" to "60",
            "recovery_posture" to "standing_still", "after_prescribed_easy_session" to "true",
            "illness_declared" to "false", "beta_blocker_declared" to "false", "chest_pain_declared" to "false",
            "source_provider" to provider, "sensor_id" to sensor,
            "measurement_key" to MeasurementComparability.key(RecordKey(provider, "hrr60", id),
                Provenance("SYNTHETIC-app", deviceId = sensor, sdkVersion = "SYNTHETIC-sdk"), "SYNTHETIC-adapter", version)),
        true, emptyList(), "SYNTHETIC future adapter, not registered")
    private fun read(current: CapacityEvidence, reference: CapacityEvidence?, context: CapacityReadContext = context()) =
        Hrr60PersonalReader.read(current, reference, context, version, false, false, false)

    @Test fun hrr60ComparableOnlyWithSameSensorAndProtocol() {
        val before = point("SYNTHETIC-before", now - 7 * day)
        val current = point("SYNTHETIC-current", now, 25.0)
        val result = read(current, before)
        assertEquals(CapacityComparison.EXACT, result.comparison)
        assertEquals(5.0, result.change!!, 0.0)
        assertEquals(now, result.currentAt); assertEquals(now - 7 * day, result.referenceAt)
        assertEquals(setOf(before.sources.single(), current.sources.single()), result.sources.toSet())
        assertNull(read(current.copy(conditions = current.conditions + ("recovery_seconds" to "300")), before).change)
        assertNull(read(current.copy(conditions = current.conditions + ("illness_declared" to "true")), before).current)
        assertEquals(CapacityComparison.DIFFERENT, read(point("SYNTHETIC-other", now, sensor = "SYNTHETIC-sensor-B"), before).comparison)
        assertEquals(CapacityComparison.DIFFERENT, read(point("SYNTHETIC-other", now, provider = "SYNTHETIC-other-provider"), before).comparison)
        assertNotEquals(CapacityComparison.EXACT, read(current.copy(conditions = current.conditions + ("protocol_version" to "SYNTHETIC-other-version")), before).comparison)
        assertNotEquals(CapacityComparison.EXACT, read(current.copy(conditions = current.conditions + ("protocol" to "SYNTHETIC-other-protocol")), before).comparison)
        assertFalse(result.writes || result.runtimeEnabled || Hrr60PersonalReader.runtimeEnabled)
    }

    @Test fun missingSensorOrMethodCannotBecomeComparableThroughEqualUnknownKeys() {
        val before = point("SYNTHETIC-before", now - day)
        val current = point("SYNTHETIC-current", now)
        for (key in listOf("sensor_id", "measurement_key", "source_provider", "effort_duration_seconds", "effort_rpe",
            "recovery_seconds", "recovery_posture", "after_prescribed_easy_session", "illness_declared", "beta_blocker_declared", "chest_pain_declared")) {
            val a = before.copy(conditions = before.conditions - key)
            val b = current.copy(conditions = current.conditions - key)
            val r = read(b, a)
            assertEquals(CapacityComparison.UNRESOLVED, r.comparison)
            assertNull(r.current); assertNull(r.change)
            assertEquals(CapacityMeasureStatus.PREREQUISITES_UNMET, r.proposalStatus)
        }
    }

    @Test fun declaredMedicalGuardsAndUnknownsNeverOfferTheProtocol() {
        listOf(Triple(true, false, false), Triple(false, true, false), Triple(false, false, true),
            Triple(null, false, false), Triple(false, null, false), Triple(false, false, null)).forEach { (ill, beta, chest) ->
            assertEquals(CapacityMeasureStatus.PREREQUISITES_UNMET, Hrr60PersonalReader.proposalStatus(ill, beta, chest))
        }
        assertEquals(CapacityMeasureStatus.CANDIDATE_ONLY, Hrr60PersonalReader.proposalStatus(false, false, false))
        val r = Hrr60PersonalReader.read(point("SYNTHETIC-a", now), null, context(), version, true, false, false)
        assertEquals(CapacityMeasureStatus.PREREQUISITES_UNMET, r.proposalStatus)
        assertTrue(r.limits.contains("DECLARED_MEDICAL_GUARD_MEDICAL_REVIEW_REQUIRED"))
        assertFalse(r.runtimeEnabled || r.writes)
    }

    @Test fun hrvRestingHeartRateDeclarationsAndAmbiguousValuesAreNotHrr60() {
        val current = point("SYNTHETIC-current", now)
        val invalid = listOf(
            current.copy(data = listOf(CapacityDatum("hrv", 50.0, "ms"))),
            current.copy(data = listOf(CapacityDatum("rhr", 50.0, "bpm"))),
            current.copy(nature = CapacityNature.DECLARATION), current.copy(direct = false),
            current.copy(data = current.data + current.data),
            current.copy(data = listOf(CapacityDatum(Hrr60PersonalReader.METRIC, Double.NaN, "bpm"))),
            current.copy(data = listOf(CapacityDatum(Hrr60PersonalReader.METRIC, 20.0, "ms"))))
        invalid.forEach { assertNull(read(it, null).current) }
    }

    @Test fun negativeAndZeroDropsRemainPersonalValuesWithoutNorms() {
        val before = point("SYNTHETIC-before", now - day, 0.0)
        val current = point("SYNTHETIC-current", now, -2.0)
        val r = read(current, before)
        assertEquals(-2.0, r.current!!.value, 0.0); assertEquals(-2.0, r.change!!, 0.0)
        assertTrue(r.limits.containsAll(listOf("NO_NORMS", "NOT_A_DIAGNOSIS", "NO_PRESCRIPTION")))
        assertEquals(current, point("SYNTHETIC-current", now, -2.0))
    }

    @Test fun futureExcludedAndCorrectedSameRecordCannotCreateANewComparison() {
        val before = point("SYNTHETIC-before", now - day)
        val current = point("SYNTHETIC-current", now)
        assertNull(read(point("SYNTHETIC-future", now + 1), before).current)
        val excluded = read(current, before, context(setOf(current.id)))
        assertNull(excluded.current); assertTrue(excluded.sources.none { it.id == current.id })
        val correction = current.copy(sources = listOf(current.sources.single().copy(id = before.sources.single().id)))
        assertEquals(CapacityComparison.UNRESOLVED, read(correction, before).comparison)
        assertNull(read(current, null).change)
    }

    @Test fun existingC3ReadBudgetFailsClosedInsteadOfTruncatingSources() {
        val current = point("SYNTHETIC-current", now)
        val small = context().copy(window = CapacityReadWindow(0, now + 1, maxRecords = 1))
        val r = read(current, null, small)
        assertNull(r.current); assertTrue(r.sources.isEmpty()); assertTrue(r.limits.contains("RECORD_BOUND_EXCEEDED"))
    }
}
