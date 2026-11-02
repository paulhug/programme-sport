package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ManualProtocolConditionsTest {
    @Test fun absentManualConditionsKeepTheLegacyJsonShapeAndRoundTrip() {
        val legacy = BenchmarkConditions("SYNTHETIC legacy", warmupDose = 2)
        val json = Codec.json.encodeToString(legacy)
        assertFalse(json.contains("\"manual\""))
        assertEquals(legacy, Codec.json.decodeFromString<BenchmarkConditions>(json))
        val result = TestResult("SYNTHETIC-old", "hang_max", 40.0, 1_800_000_000_000L, true, true, conditions = legacy)
        assertEquals(result, Codec.json.decodeFromString<TestResult>(Codec.json.encodeToString(result)))
    }

    @Test fun typedManualContextSurvivesTheCanonicalTestResultWithoutChangingItsObservedValue() {
        val manual = ManualProtocolConditions("split_longitudinal_gap", axis = "flexion", side = "left", surface = "SYNTHETIC same floor")
        val conditions = BenchmarkConditions("SYNTHETIC measured conditions", warmupDose = 0, manual = manual)
        val result = TestResult("SYNTHETIC-new", manual.protocol, 12.5, 1_800_000_000_000L, true, true,
            context = "standardized", version = "d35-c5-v1", conditions = conditions)
        val json = Codec.json.encodeToString(result)
        val restored = Codec.json.decodeFromString<TestResult>(json)
        assertEquals(result, restored)
        assertEquals(manual, restored.conditions!!.manual)
        assertEquals(0, restored.conditions!!.warmupDose)
        assertEquals(12.5, restored.value, 0.0)
        assertNull(restored.attempt)
    }
}
