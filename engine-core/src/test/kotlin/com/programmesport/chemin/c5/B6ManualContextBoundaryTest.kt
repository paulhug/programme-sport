package com.programmesport.chemin.c5

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/** Cross-protocol counterproof for the optional B6 fields; no prescription or new rule. */
class B6ManualContextBoundaryTest {
    private val at = 1_800_000_000_000L
    private val pack = ContentPack.load()
    private val contexts = listOf(
        ManualProtocolConditions("split_longitudinal_gap", axis = "flexion", side = "left", surface = "SYNTHETIC floor"),
        ManualProtocolConditions("split_straddle_gap", axis = "abduction", surface = "SYNTHETIC floor"),
        ManualProtocolConditions("side_plank_hold", side = "left"),
        ManualProtocolConditions("squat_bodyweight_max"),
        ManualProtocolConditions("run_continuous_minutes", terrain = "SYNTHETIC road"),
        ManualProtocolConditions("ascent_rate_segment", modality = "walk", segmentId = "SYNTHETIC section", ascentM = 250.0, weather = "dry"),
        ManualProtocolConditions("ascent_rate_segment", modality = "run", segmentId = "SYNTHETIC section", ascentM = 250.0, weather = "dry"),
        ManualProtocolConditions(D37PersonalDescent.ID, segmentId = "SYNTHETIC section", weather = "dry", segmentDirection = "forward", poles = false),
        ManualProtocolConditions(D38PersonalLoadedWalk.ID, segmentId = "SYNTHETIC itinerary", carriedKg = 2.375)
    )
    private fun contaminated(c: ManualProtocolConditions) = listOf(
        c.copy(variant = D35PushupSubmax.COACH_VARIANT),
        c.copy(amplitude = D35PushupSubmax.COACH_AMPLITUDE),
        c.copy(margin = "SYNTHETIC preserved margin"),
        c.copy(variant = D35PushupSubmax.COACH_VARIANT, amplitude = D35PushupSubmax.COACH_AMPLITUDE,
            margin = "SYNTHETIC preserved margin")
    )
    private fun result(c: ManualProtocolConditions): TestResult {
        val p = pack.tests.single { it.id == c.protocol }
        val value = if (c.protocol in setOf(D37PersonalDescent.ID, D38PersonalLoadedWalk.ID)) 300.0 else 10.0
        return TestResult("SYNTHETIC-${c.protocol}-${c.modality}", c.protocol, value, at - 1_000, true, true,
            context = "standardized", version = p.version, conditions = ManualBenchmarkProtocols.benchmarkConditions(c),
            seconds = if (c.protocol in setOf(D37PersonalDescent.ID, D38PersonalLoadedWalk.ID)) value else null,
            rpe = if (c.protocol == D38PersonalLoadedWalk.ID) 4.0 else null)
    }
    private fun refuses(block: () -> Unit) {
        try { block(); fail("A contaminated context must be refused") }
        catch (_: IllegalArgumentException) { }
    }

    @Test fun allThreeOptionalFieldsAreRejectedOnEveryOtherAdmittedManualContext() {
        assertEquals(9, contexts.size)
        for (clean in contexts) {
            val valid = result(clean)
            assertTrue(clean.toString(), ManualBenchmarkProtocols.valid(clean))
            assertEquals(clean.toString(), clean, ManualBenchmarkProtocols.qualified(pack, valid, at))
            for (dirty in contaminated(clean)) {
                assertFalse(dirty.toString(), ManualBenchmarkProtocols.valid(dirty))
                refuses { ManualBenchmarkProtocols.benchmarkConditions(dirty) }
                val imported = valid.copy(conditions = valid.conditions!!.copy(manual = dirty))
                assertNull(dirty.toString(), ManualBenchmarkProtocols.qualified(pack, imported, at))
                if (clean.protocol in D35ManualProtocols.ids) {
                    assertTrue(D35ManualProtocols.valid(clean))
                    assertFalse(dirty.toString(), D35ManualProtocols.valid(dirty))
                    assertNull(dirty.toString(), D35ManualProtocols.qualified(pack, imported))
                    refuses { D35ManualProtocols.selection(dirty) }
                } else if (clean.protocol == D37PersonalDescent.ID) {
                    assertTrue(D37PersonalDescent.comparable(pack, valid, valid.copy(id = "SYNTHETIC-second"), at))
                    assertFalse(D37PersonalDescent.comparable(pack, valid, imported.copy(id = "SYNTHETIC-second"), at))
                } else {
                    assertTrue(D38PersonalLoadedWalk.comparable(pack, valid, valid.copy(id = "SYNTHETIC-second"), at))
                    assertFalse(D38PersonalLoadedWalk.comparable(pack, valid, imported.copy(id = "SYNTHETIC-second"), at))
                }
            }
        }
    }

    @Test fun legacyComparisonSelectionsCannotSilentlyDropPushupConditions() {
        for (clean in contexts.filter { it.protocol in D35ManualProtocols.ids }) {
            val p = pack.tests.single { it.id == clean.protocol }
            val selection = D35ManualProtocols.selection(clean)
            val required = D35ManualProtocols.comparabilityKeys(p)
            val fields = selection.conditions.filterKeys { it in required }
            assertNotNull(clean.toString(), D35ManualProtocols.comparisonSelection(p, fields))
            for ((key, value) in mapOf("variant" to "pushup", "amplitude" to "catalogue", "margin" to "SYNTHETIC margin")) {
                assertNull("${clean.protocol}: $key", D35ManualProtocols.comparisonSelection(p, fields + (key to value)))
            }
        }
    }
}
