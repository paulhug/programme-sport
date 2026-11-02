package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class D37ManualProtocolCompatibilityTest {
    @Test fun legacyNineFieldManualJsonKeepsItsExactBytesAndUnknownNewFields() {
        val legacy = """{"protocol":"split_longitudinal_gap","axis":"flexion","side":"left","surface":"SYNTHETIC floor","terrain":null,"modality":null,"segmentId":null,"ascentM":null,"weather":null}"""
        val context = Codec.json.decodeFromString<ManualProtocolConditions>(legacy)
        assertNull(context.segmentDirection); assertNull(context.poles)
        assertEquals(legacy, Codec.json.encodeToString(context))
    }

    @Test fun personalDirectionAndBothExplicitPoleChoicesRoundTripWithoutChangingObservedTime() {
        for (poles in listOf(false, true)) {
            val context = ManualProtocolConditions("descent_segment_personal_v1", segmentId = "SYNTHETIC marked section",
                weather = "dry", segmentDirection = "forward", poles = poles)
            val result = TestResult("SYNTHETIC-personal-$poles", context.protocol, 180.5, 1_800_000_000_000L,
                true, true, context = "standardized", version = "d37-personal-descent-v1", seconds = 180.5,
                conditions = BenchmarkConditions("SYNTHETIC actual segment", warmupDose = 0, manual = context))
            val json = Codec.json.encodeToString(result)
            assertTrue(json.contains("\"poles\":$poles"))
            val restored = Codec.json.decodeFromString<TestResult>(json)
            assertEquals(result, restored)
            assertEquals(180.5, restored.value, 0.0)
            assertNull(restored.attempt)
        }
    }
}
