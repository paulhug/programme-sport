package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class D38ManualConditionsTest {
    @Test fun oldConditionsKeepExactBytesAndNewMassRoundTripsWithoutADefault() {
        val legacy = ManualProtocolConditions("descent_segment_personal_v1", segmentId = "SYNTHETIC section", weather = "dry", segmentDirection = "forward", poles = false)
        val encoded = Codec.json.encodeToString(legacy)
        assertFalse(encoded.contains("carriedKg"))
        assertEquals(legacy, Codec.json.decodeFromString<ManualProtocolConditions>(encoded))
        val old = encoded.removeSuffix("}") + ",\"carriedKg\":5.5}"
        val restored = Codec.json.decodeFromString<ManualProtocolConditions>(old)
        assertEquals(5.5, restored.carriedKg!!, 0.0)
        assertEquals(old, Codec.json.encodeToString(restored))
    }
}
