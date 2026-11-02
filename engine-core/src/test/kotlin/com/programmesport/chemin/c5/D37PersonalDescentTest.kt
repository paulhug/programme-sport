package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class D37PersonalDescentTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val context = ManualProtocolConditions(D37PersonalDescent.ID, segmentId = "SYNTHETIC marked personal section",
        weather = "dry", segmentDirection = "forward", poles = false)
    private fun result(id: String, c: ManualProtocolConditions = context, seconds: Double = 180.0) = TestResult(id,
        D37PersonalDescent.ID, seconds, now - 1000, true, true, context = "standardized", version = D37PersonalDescent.VERSION,
        seconds = seconds, conditions = D37PersonalDescent.benchmarkConditions(c))

    @Test fun sameExactPersonalTupleComparesOnlyObservedTimesWithoutCreatingTrainingFacts() {
        val left = result("first"); val right = result("second", seconds = 190.0)
        assertTrue(D37PersonalDescent.qualified(pack, left, now))
        assertTrue(ManualBenchmarkProtocols.supports(pack.tests.single { it.id == D37PersonalDescent.ID }))
        assertEquals(context, ManualBenchmarkProtocols.qualified(pack, left, now))
        assertEquals(left.conditions, ManualBenchmarkProtocols.benchmarkConditions(context))
        assertTrue(D37PersonalDescent.comparable(pack, left, right, now))
        assertTrue(D37PersonalDescent.comparable(pack, left, left, now))
        assertEquals(180.0, left.value, 0.0); assertEquals(190.0, right.value, 0.0)
        assertNull(left.attempt); assertEquals(0, left.conditions!!.warmupDose)
    }

    @Test fun differentSegmentDirectionWeatherOrPolesAndEveryUnknownAreNotComparable() {
        val left = result("first")
        val alternatives = listOf(context.copy(segmentId = "another-section"), context.copy(segmentDirection = "reverse"),
            context.copy(weather = "wet"), context.copy(poles = true), context.copy(segmentId = null),
            context.copy(segmentDirection = null), context.copy(weather = null), context.copy(poles = null))
        for (changed in alternatives) {
            val right = left.copy(id = "second", conditions = left.conditions!!.copy(manual = changed))
            assertFalse(changed.toString(), D37PersonalDescent.comparable(pack, left, right, now))
        }
        val incomplete = left.copy(conditions = left.conditions!!.copy(manual = context.copy(poles = null)))
        assertFalse(D37PersonalDescent.comparable(pack, incomplete, incomplete, now))
    }

    @Test fun onlyExactVersionMetricUnitAndHonestFiniteStandardizedTimesQualify() {
        val valid = result("first")
        val protocol = pack.tests.single { it.id == D37PersonalDescent.ID }
        for (bad in listOf(protocol.copy(version = "future"), protocol.copy(metric = "running_speed"),
            protocol.copy(unit = "km/h"), protocol.copy(audioRequired = true),
            protocol.copy(guided = pack.tests.single { it.id == "run_5k" }.guided)))
            assertFalse(D37PersonalDescent.qualified(pack.copy(tests = pack.tests.filter { it.id != protocol.id } + bad), valid, now))
        for (bad in listOf(valid.copy(version = "future"), valid.copy(protocol = "run_5k"), valid.copy(at = now + 1),
            valid.copy(value = Double.NaN), valid.copy(value = Double.POSITIVE_INFINITY), valid.copy(value = 0.0, seconds = 0.0),
            valid.copy(seconds = 181.0), valid.copy(context = "free"), valid.copy(warmupDone = false),
            valid.copy(respected = false), valid.copy(deviations = listOf("wet surface")), valid.copy(attempt = valid.id)))
            assertFalse(bad.toString(), D37PersonalDescent.qualified(pack, bad, now))
        assertFalse(D37PersonalDescent.qualified(pack.copy(tests = pack.tests + protocol), valid, now))
    }

    @Test fun proseNeverSuppliesTheMissingTypedConditionsAndOtherManualFieldsAreRejected() {
        val left = result("first")
        val prose = left.conditions!!.copy(description = "Même segment SYNTHETIC · sens aller · sec · sans bâtons", manual = null)
        assertFalse(D37PersonalDescent.comparable(pack, left, left.copy(id = "second", conditions = prose), now))
        for (bad in listOf(context.copy(segmentDirection = "downhill"), context.copy(segmentId = ""),
            context.copy(segmentId = "section\nother"), context.copy(axis = "flexion"), context.copy(modality = "run"), context.copy(ascentM = 200.0)))
            assertFalse(bad.toString(), D37PersonalDescent.valid(bad))
        assertTrue(D37PersonalDescent.comparable(pack, left,
            left.copy(id = "second", conditions = left.conditions!!.copy(description = "Une autre note humaine")), now))
    }

    @Test fun personalTimingNeverBecomesACapacityLevelOrAnActivatedPracticeMethod() {
        val measured = result("personal")
        val journal = SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(timeZoneId = "UTC")), tests = listOf(measured))
        val registry = PathEvidenceRegistry.read()
        assertFalse(registry.tests.containsKey(D37PersonalDescent.ID))
        val selection = CapacitySelection("terrain.technical_descent", scopeId = "terrain.technical_descent:declared_practice")
        val state = SelfModel.readCandidateCapacities(pack, journal, registry, listOf(selection), CapacityReadContext(
            Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC), ZoneOffset.UTC, CapacityReadWindow(0, now + 1), "source-revision")).states.single()
        assertNull(state.value)
        val requirement = PathRequirement("descent", 0, selection.copy(metric = D37PersonalDescent.METRIC,
            conditions = mapOf("protocol" to D37PersonalDescent.ID, "protocol_version" to D37PersonalDescent.VERSION)),
            null, RequirementImportance.DETERMINING, "Pratique à qualifier séparément")
        val offer = PathMethods.evaluate(listOf(requirement), PathFacts(pack, journal, now, "source-revision", true)).single()
        assertNull(offer.method); assertTrue(offer.plans.isEmpty())
        assertTrue(journal.input.activities.isEmpty()); assertTrue(journal.input.goals.isEmpty())
    }

    @Test fun oldD35TypedMeasurementsRemainAdmissibleWithoutNewPersonalFields() {
        val c = ManualProtocolConditions("side_plank_hold", side = "left")
        val old = TestResult("old-real-manual", c.protocol, 45.0, now - 1000, true, true,
            context = "standardized", version = D35ManualProtocols.VERSION, seconds = 45.0,
            conditions = D35ManualProtocols.benchmarkConditions(c))
        assertEquals(c, D35ManualProtocols.qualified(pack, old))
        assertEquals(c, ManualBenchmarkProtocols.qualified(pack, old, now))
        assertNull(c.segmentDirection); assertNull(c.poles)
        assertFalse(D37PersonalDescent.qualified(pack, old, now))
    }

    @Test fun contradictoryVersionsOfTheSameResultAreNotComparedAsIndependentMeasurements() {
        val original = result("same-id")
        val conflict = original.copy(value = 175.0, seconds = 175.0)
        assertTrue(D37PersonalDescent.qualified(pack, conflict, now))
        assertFalse(D37PersonalDescent.comparable(pack, original, conflict, now))
    }
}
