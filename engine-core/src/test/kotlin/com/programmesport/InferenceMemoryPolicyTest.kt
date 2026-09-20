package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Non-regression for the Galaxy report of 20 September 2026: "Gemma est installé mais mes
 * requêtes passent sur le fallback déterministe". The 0.33 guard required available memory to
 * exceed the *size of the weights file* + 512 MB (~4.17 GB), which a healthy phone essentially
 * never reports. These cases pin the recalibrated policy in both directions: a normal device
 * must be allowed, a genuinely starved one must still be refused.
 */
class InferenceMemoryPolicyTest {
    private val gb = 1024L * 1024 * 1024
    private val mb = 1024L * 1024

    private fun galaxy(availableMb: Long, lowMemory: Boolean = false) = SystemMemorySnapshot(
        availableBytes = availableMb * mb,
        totalBytes = 12 * gb,
        lowMemoryThresholdBytes = 350 * mb,
        systemLowMemory = lowMemory,
    )

    @Test fun `a healthy Galaxy with 2,5 GB available runs the local model`() {
        assertEquals(MemoryVerdict.Allow, InferenceMemoryPolicy.decide(galaxy(2560)))
    }

    @Test fun `the 0_33 threshold would have refused that same healthy device`() {
        // The old rule: availMem < modelBytes + 512 MB, with modelBytes = 3 659 530 240.
        val oldRequirement = 3_659_530_240L + 512 * mb
        assertEquals("the old guard needed 4002 MiB available", 4002L, oldRequirement / mb)
        assertTrue("2,5 GB available failed the old guard", galaxy(2560).availableBytes < oldRequirement)
        assertEquals(MemoryVerdict.Allow, InferenceMemoryPolicy.decide(galaxy(2560)))
    }

    @Test fun `a device below the working set plus threshold is still refused`() {
        val verdict = InferenceMemoryPolicy.decide(galaxy(700))
        assertTrue(verdict is MemoryVerdict.Refuse)
        assertEquals(AssistantFallbackReason.SYSTEM_MEMORY_LOW, (verdict as MemoryVerdict.Refuse).reason)
    }

    @Test fun `the refusal names the figures so a tester can check them on the device`() {
        val verdict = InferenceMemoryPolicy.decide(galaxy(700)) as MemoryVerdict.Refuse
        assertTrue(verdict.message.contains("700 Mo libres"))
        assertTrue(verdict.message.contains("Mo nécessaires"))
    }

    @Test fun `an explicit system low-memory signal is always honoured`() {
        val verdict = InferenceMemoryPolicy.decide(galaxy(6000, lowMemory = true))
        assertTrue(verdict is MemoryVerdict.Refuse)
        assertEquals(AssistantFallbackReason.SYSTEM_MEMORY_LOW, (verdict as MemoryVerdict.Refuse).reason)
    }

    @Test fun `the requirement never depends on the size of the weights file`() {
        // 1,37 GB = 350 MB threshold + 768 MB working set + 256 MB margin.
        assertEquals(1374L, InferenceMemoryPolicy.requiredAvailableBytes(galaxy(2560)) / mb)
    }

    @Test fun `an unusable platform threshold falls back to a share of total memory`() {
        val noThreshold = SystemMemorySnapshot(3 * gb, 8 * gb, 0, false)
        // 6 % of 8 GB = 491 MB, plus 768 MB + 256 MB.
        assertEquals(1515L, InferenceMemoryPolicy.requiredAvailableBytes(noThreshold) / mb)
        assertEquals(MemoryVerdict.Allow, InferenceMemoryPolicy.decide(noThreshold))
    }

    @Test fun `a small device with little free memory is refused rather than risked`() {
        val small = SystemMemorySnapshot(600 * mb, 4 * gb, 200 * mb, false)
        assertTrue(InferenceMemoryPolicy.decide(small) is MemoryVerdict.Refuse)
    }
}
