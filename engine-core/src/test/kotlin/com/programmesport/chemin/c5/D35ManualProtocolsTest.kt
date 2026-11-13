package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.PathEvidenceRegistry
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class D35ManualProtocolsTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-04T10:00:00Z").toEpochMilli()
    private val contexts = listOf(
        ManualProtocolConditions("split_longitudinal_gap", axis = "flexion", side = "left", surface = "parquet"),
        ManualProtocolConditions("split_straddle_gap", axis = "abduction", surface = "parquet"),
        ManualProtocolConditions("side_plank_hold", side = "left"), ManualProtocolConditions("squat_bodyweight_max"),
        ManualProtocolConditions("run_continuous_minutes", terrain = "road"),
        ManualProtocolConditions("ascent_rate_segment", modality = "run", segmentId = "segment-IGN-1", ascentM = 200.0, weather = "sec"))
    private fun test(c: ManualProtocolConditions, value: Double = 20.0) = TestResult("test-${c.protocol}", c.protocol, value, now - 1000,
        true, true, context = "standardized", version = D35ManualProtocols.VERSION,
        conditions = D35ManualProtocols.benchmarkConditions(c))
    private fun state(c: ManualProtocolConditions, t: TestResult?, observations: List<Observation> = emptyList()) =
        SelfModel.readCandidateCapacities(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment,
            Settings(timeZoneId = "UTC")), tests = listOfNotNull(t), observations = observations), PathEvidenceRegistry.read(),
            listOf(D35ManualProtocols.selection(c)), CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(now), ZoneId.of("UTC")),
                ZoneId.of("UTC"), CapacityReadWindow(0, now + 1), "r")).states.single()

    @Test fun sixRealManualProtocolsYieldExactDatedMeasurementsWithoutInferringReadinessOrValidity() {
        for (c in contexts) {
            val t = test(c)
            assertTrue(D35ManualProtocols.valid(c))
            assertTrue(D35ManualProtocols.supports(pack.tests.single { it.id == c.protocol }))
            assertTrue(D35ManualProtocols.offersFor(pack.tests.single { it.id == c.protocol }, D35ManualProtocols.selection(c)))
            assertEquals(c, D35ManualProtocols.qualified(pack, t))
            assertNull(t.attempt); assertEquals(0, t.conditions!!.warmupDose)
            val read = state(c, t)
            assertEquals(read.explanationFr, CapacityNature.MEASUREMENT, read.nature)
            assertEquals(CapacityComparison.EXACT, read.comparison)
            assertEquals(20.0, read.value!!.value, 0.0)
            assertEquals(t.at, read.observedAt)
            assertEquals(CapacityFreshness.POLICY_UNDECIDED, read.freshness)
            assertNull(read.validUntilExclusive)
            assertEquals(t.id, read.sources.single().id)
        }
    }

    @Test fun proseDeclarationsWrongVersionsAndOtherSidesNeverBecomeComparableScores() {
        val c = contexts.first(); val t = test(c)
        for (bad in listOf(t.copy(version = "future"), t.copy(respected = false),
            t.copy(conditions = t.conditions!!.copy(manual = null)),
            t.copy(conditions = D35ManualProtocols.benchmarkConditions(c.copy(side = "right")))) ) {
            assertNull(state(c, bad).value)
        }
        val declaration = Observation("declaration", c.protocol, 20.0, "cm", now - 1000, "UTC", Source(Origin.MANUAL, "déclaré", at = now - 1000))
        assertNull(state(c, null, listOf(declaration)).value)
        assertEquals(CapacityNature.UNKNOWN, state(c, null, listOf(declaration)).nature)
    }

    @Test fun boundsAndClosedConditionsRejectUnsupportedComparisonsAndCatalogVariants() {
        val bounded = listOf(contexts[2] to 91.0, contexts[3] to 101.0, contexts[3] to 1.5, contexts[4] to 61.0)
        bounded.forEach { (c, value) -> assertNull(D35ManualProtocols.qualified(pack, test(c, value))); assertNull(state(c, test(c, value)).value) }
        assertFalse(D35ManualProtocols.valid(contexts.last().copy(ascentM = 199.0)))
        assertFalse(D35ManualProtocols.valid(contexts.first().copy(terrain = "road")))
        val p = pack.tests.single { it.id == contexts.first().protocol }
        assertFalse(D35ManualProtocols.supports(p.copy(version = "future")))
        assertFalse(D35ManualProtocols.supports(p.copy(unit = "°")))
        assertFalse(D35ManualProtocols.supports(p.copy(metric = "other")))
        assertFalse(D35ManualProtocols.supports(pack.tests.single { it.id == "hang_max" }))
        val continuous = pack.tests.single { it.id == "run_continuous_minutes" }
        assertFalse(D35ManualProtocols.offersFor(continuous, CapacitySelection("energy.aerobic_base", mapOf("modality" to "run"))))
        assertFalse(D35ManualProtocols.offersFor(continuous, CapacitySelection("energy.aerobic_base", mapOf("modality" to "run"), metric = "run_42k_seconds")))
    }
}
