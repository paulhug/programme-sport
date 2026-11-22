package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Serialization boundary only; admission/comparability remain owned by their existing tests. */
class B6ManualWireCompatibilityTest {
    @Test fun legacyCanonicalManualAndNestedConditionsKeepTheirExactBytesAndUnknowns() {
        assertTrue(Codec.json.configuration.encodeDefaults)
        val manual = Codec.json.decodeFromString<ManualProtocolConditions>(B6LegacyWireFixtures.MANUAL)
        assertNull(manual.variant)
        assertNull(manual.amplitude)
        assertNull(manual.margin)
        assertArrayEquals(B6LegacyWireFixtures.MANUAL.toByteArray(Charsets.UTF_8),
            Codec.json.encodeToString(manual).toByteArray(Charsets.UTF_8))
        val conditions = Codec.json.decodeFromString<BenchmarkConditions>(B6LegacyWireFixtures.CONDITIONS)
        assertEquals(manual, conditions.manual)
        assertArrayEquals(B6LegacyWireFixtures.CONDITIONS.toByteArray(Charsets.UTF_8),
            Codec.json.encodeToString(conditions).toByteArray(Charsets.UTF_8))
    }

    @Test fun historicalPushupResultNeverAcquiresNewConditionsOrAnotherProtocolVersion() {
        val result = Codec.json.decodeFromString<TestResult>(B6LegacyWireFixtures.RESULT)
        assertEquals("pushup_submax", result.protocol)
        assertEquals("1.0.0", result.version)
        assertNotEquals("1.0.1", result.version)
        assertNotEquals("ps-pushup-submax-v1", result.version)
        val manual = requireNotNull(result.conditions?.manual)
        assertNull(manual.variant)
        assertNull(manual.amplitude)
        assertNull(manual.margin)
        assertArrayEquals(B6LegacyWireFixtures.RESULT.toByteArray(Charsets.UTF_8),
            Codec.json.encodeToString(result).toByteArray(Charsets.UTF_8))
    }
}
