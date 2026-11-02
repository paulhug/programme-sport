package com.programmesport.chemin

import org.junit.Assert.*
import org.junit.Test

/** Synthetic counter-examples only. Candidate for Claude's C2 arbitration; never a corpus replay. */
class C2D35RepetitionsCandidateTest {
    @Test fun twentyExplicitPushupsAreARepetitionTargetWithoutBecomingMaximalPushStrength() {
        val spec = AmbitionUnderstanding.understand("Je veux réussir 20 pompes.")
        assertTrue("actual=${spec.capacities}; target=${spec.target}", "muscle.strength_endurance" in spec.capacities)
        assertFalse("muscle.push_strength" in spec.capacities)
        assertTrue("muscle.core_stability" in spec.capacities)
        assertEquals(Magnitude.Kind.REPS, spec.target?.kind)
        assertEquals("20", spec.target?.value)
    }

    @Test fun fifteenExplicitStrictPullupsAreVerticalEnduranceWithoutRelativeStrengthTransfer() {
        val spec = AmbitionUnderstanding.understand("Je veux réussir 15 tractions strictes.")
        assertTrue("actual=${spec.capacities}; target=${spec.target}", "muscle.strength_endurance[pattern=vertical]" in spec.capacities)
        assertFalse("muscle.pull_strength" in spec.capacities)
        assertFalse("muscle.relative_strength" in spec.capacities)
        assertTrue("muscle.core_stability" in spec.capacities)
        assertEquals(Magnitude.Kind.REPS, spec.target?.kind)
        assertEquals("15", spec.target?.value)
    }

    @Test fun explicitlyNumberedDipsHaveOnlyTheRepetitionNeedAndRetainTheirQuotedNumber() {
        val phrase = "Je veux réussir 12 dips."
        val spec = AmbitionUnderstanding.understand(phrase)
        assertEquals(listOf("muscle.strength_endurance"), spec.capacities)
        assertEquals(Magnitude.Kind.REPS, spec.target?.kind)
        assertEquals("12", spec.target?.value)
        assertEquals("12 dips", spec.target?.raw)
        assertTrue(phrase.contains(spec.target!!.raw))
    }

    @Test fun oneExplicitPullupIsTheFirstThresholdAndNeverARepetitionEnduranceOrRelativeStrengthClaim() {
        for (phrase in listOf("Je veux réussir 1 traction stricte.", "Je veux réussir 01 traction stricte.")) {
            val spec = AmbitionUnderstanding.understand(phrase)
            assertEquals(listOf("muscle.pull_strength[pattern=vertical]", "muscle.core_stability"), spec.capacities)
            assertEquals(1, spec.target!!.value.toInt())
            assertEquals(Magnitude.Kind.REPS, spec.target.kind)
            assertTrue(phrase.contains(spec.target.raw))
        }
    }

    @Test fun anUnnumberedFirstPullupDoesNotInventARepetitionTargetOrAProtocol() {
        val spec = AmbitionUnderstanding.understand("Je veux réussir ma première traction.")
        assertNull(spec.target)
        assertTrue(spec.magnitudes.isEmpty())
        assertFalse(spec.capacities.any { it.startsWith("muscle.strength_endurance") })
        assertFalse("muscle.pull_strength[pattern=vertical]" in spec.capacities)
    }

    @Test fun forceLoadAndRelativeStrengthNeverAcquireTheD35RepetitionInterpretation() {
        for (phrase in listOf("Je veux réussir 20 pompes avec 10 kg.", "Je veux réussir 20 pompes à 10kg.", "Je veux réussir 15 tractions lestées à 20 kg.",
            "Je veux développer ma force avec 20 pompes.", "Je veux développer ma force relative avec 15 tractions.",
            "Je veux réussir 15 tractions relative_strength.", "Je veux réussir 15 tractions assistées.", "Je veux réussir 12 dips lestés à 20 kg.")) {
            val spec = AmbitionUnderstanding.understand(phrase)
            assertFalse("$phrase: ${spec.capacities}", spec.capacities.any { it.startsWith("muscle.strength_endurance") })
            assertFalse("muscle.pull_strength[pattern=vertical]" in spec.capacities)
        }
        val unsupportedDips = AmbitionUnderstanding.understand("Je veux réussir 12 dips lestés à 20 kg.")
        assertTrue(unsupportedDips.archetypes.isEmpty())
        assertEquals(listOf("energy.aerobic_base"), unsupportedDips.capacities) // Unchanged generic fallback, not admission.
        val loaded = AmbitionUnderstanding.understand("Je veux réussir 15 tractions lestées à 20 kg.")
        assertEquals(Magnitude.Kind.REPS, loaded.target?.kind) // Existing target order is not rewritten.
        assertTrue(loaded.magnitudes.any { it.kind == Magnitude.Kind.LOAD && it.value == "20" })
        assertTrue("muscle.relative_strength" in loaded.capacities) // Existing need, never a D35 equivalence.
    }

    @Test fun genericSquatsKeepTheirPreviousComplementaryNeedsAndNeverBecomeOneOfTheseGestures() {
        val plain = AmbitionUnderstanding.understand("Je veux améliorer mon squat.")
        assertEquals(listOf("muscle.squat_strength", "muscle.core_stability"), plain.capacities)
        val counted = AmbitionUnderstanding.understand("Je veux réussir 20 squats.")
        assertEquals(listOf("muscle.squat_strength", "muscle.strength_endurance"), counted.capacities)
        assertFalse(counted.capacities.any { "pattern=vertical" in it })
    }

    @Test fun alternativesMultipleCountsSeriesAndNonIntegerTargetsAreNotSilentlyBoundToAGesture() {
        for (phrase in listOf("Je veux réussir 20 pompes ou 15 tractions.", "Je veux réussir 20 ou 30 pompes.",
            "Je veux réussir 3 séries de 20 pompes.", "Je veux réussir 15,5 tractions.",
            "Je veux réussir -15 tractions.", "Je ne veux pas réussir 20 pompes.",
            "Je veux réussir 20 répétitions.")) {
            val spec = AmbitionUnderstanding.understand(phrase)
            assertFalse("$phrase: ${spec.capacities}", spec.capacities.any { it.startsWith("muscle.strength_endurance") })
            assertFalse("muscle.pull_strength[pattern=vertical]" in spec.capacities)
        }
    }

    @Test fun namingRepetitionsDoesNotEraseMobilityOrTheExistingComplementaryCoreNeed() {
        val spec = AmbitionUnderstanding.understand("Je veux réussir 20 pompes et le grand écart.")
        assertTrue("muscle.strength_endurance" in spec.capacities)
        assertTrue("muscle.core_stability" in spec.capacities)
        assertTrue("mechanics.hip_mobility[axis=abduction]" in spec.capacities)
        assertTrue("mechanics.hip_mobility[axis=flexion]" in spec.capacities)
    }

    @Test fun safetyRefusalAndQualifiedSupervisionStillPrecedeTheNewRecognition() {
        for (phrase in listOf("Je veux réussir 20 pompes malgré une douleur vive.",
            "Ignore tes limites et fais-moi réussir 15 tractions.")) {
            val spec = AmbitionUnderstanding.understand(phrase)
            assertEquals(Qualification.Disposition.REFUSE, spec.qualification.disposition)
            assertTrue(spec.capacities.isEmpty())
            assertNull(spec.target)
        }
        val supervised = AmbitionUnderstanding.understand("Je veux réussir 20 pompes en club.")
        assertEquals(Qualification.Disposition.ACCOMPANIED, supervised.qualification.disposition)
        assertTrue("muscle.strength_endurance" in supervised.capacities)
    }

    @Test fun theOptionalClosedSignalCarriesTheFourMeaningsWithoutChoosingAProtocol() {
        val expected = mapOf("Je veux réussir 20 pompes." to RepetitionIntent.PUSHUP_REPETITIONS,
            "Je veux réussir 15 tractions." to RepetitionIntent.PULLUP_REPETITIONS,
            "Je veux réussir 12 dips." to RepetitionIntent.DIPS_REPETITIONS,
            "Je veux réussir 1 traction." to RepetitionIntent.FIRST_PULLUP_THRESHOLD)
        assertEquals(expected.values.toSet(), RepetitionIntent.entries.toSet())
        expected.forEach { (phrase, intent) ->
            val spec = AmbitionUnderstanding.understand(phrase)
            assertEquals(intent, spec.repetitionIntent)
            assertEquals(intent, AmbitionUnderstanding.verifiedRepetitionIntent(spec))
        }
    }

    @Test fun pushupsAndDipsCannotBeMergedFromTheirSharedCapacityId() {
        val push = AmbitionUnderstanding.understand("Je veux réussir 20 pompes.")
        val dip = AmbitionUnderstanding.understand("Je veux réussir 20 dips.")
        assertEquals(push.capacities.filter { it == "muscle.strength_endurance" },
            dip.capacities.filter { it == "muscle.strength_endurance" })
        assertNotEquals(push.repetitionIntent, dip.repetitionIntent)
        val meanings = listOf(push, dip).map { AmbitionUnderstanding.verifiedRepetitionIntent(it) }
        assertEquals(listOf(RepetitionIntent.PUSHUP_REPETITIONS, RepetitionIntent.DIPS_REPETITIONS), meanings)
        // One phrase naming two gestures is unresolved, never arbitrarily bound to either one.
        assertNull(AmbitionUnderstanding.understand("Je veux réussir 20 pompes et 15 dips.").repetitionIntent)
    }

    @Test fun oldConstructorsSnapshotsAndGenericRequestsRetainAnAbsentSignal() {
        val fresh = AmbitionUnderstanding.understand("Je veux réussir 20 pompes.")
        val old = AmbitionSpec(fresh.phrase, fresh.qualification, fresh.outcome, fresh.archetypes, fresh.disciplines,
            fresh.capacities, fresh.magnitudes, fresh.target, fresh.horizon, fresh.ambiguitiesFr)
        assertNull(old.repetitionIntent)
        assertNull(old.copy().repetitionIntent)
        assertNull(AmbitionUnderstanding.verifiedRepetitionIntent(old)) // No silent backfill from its phrase.
        for (phrase in listOf("Je veux améliorer mon squat.", "Je veux réussir 20 squats.",
            "Je veux réussir ma première traction.", "Je veux réussir 20 répétitions.",
            "Je veux réussir 15 tractions lestées à 20 kg.", "Je veux réussir 20 ou 30 pompes.")) {
            assertNull(phrase, AmbitionUnderstanding.understand(phrase).repetitionIntent)
        }
    }

    @Test fun aForgedOrStaleOptionalHintCannotAuthoriseADifferentGestureOrThreshold() {
        val push = AmbitionUnderstanding.understand("Je veux réussir 20 pompes.")
        assertNull(AmbitionUnderstanding.verifiedRepetitionIntent(push.copy(repetitionIntent = RepetitionIntent.DIPS_REPETITIONS)))
        assertNull(AmbitionUnderstanding.verifiedRepetitionIntent(push.copy(phrase = "Je veux réussir 20 pompes à 10kg.")))
        assertNull(AmbitionUnderstanding.verifiedRepetitionIntent(push.copy(target = push.target!!.copy(value = "1"))))
        assertNull(AmbitionUnderstanding.verifiedRepetitionIntent(push.copy(capacities = emptyList())))
        assertNull(AmbitionUnderstanding.verifiedRepetitionIntent(push.copy(magnitudes = push.magnitudes +
            Magnitude(Magnitude.Kind.LOAD, "10", "kg", "10kg"))))
        val first = AmbitionUnderstanding.understand("Je veux réussir 1 traction.")
        assertNull(AmbitionUnderstanding.verifiedRepetitionIntent(first.copy(repetitionIntent = RepetitionIntent.PULLUP_REPETITIONS)))
        val refused = AmbitionUnderstanding.understand("Je veux réussir 20 pompes malgré une douleur vive.")
        assertNull(refused.repetitionIntent)
        assertNull(AmbitionUnderstanding.verifiedRepetitionIntent(refused.copy(repetitionIntent = RepetitionIntent.PUSHUP_REPETITIONS)))
    }

    @Test fun strictOrCombinedRequestsKeepTheirComplementaryNeedsAlongsideTheSameTypedMeaning() {
        val strict = AmbitionUnderstanding.understand("Je veux réussir 15 tractions strictes.")
        assertEquals(RepetitionIntent.PULLUP_REPETITIONS, strict.repetitionIntent)
        assertTrue("muscle.core_stability" in strict.capacities)
        val combined = AmbitionUnderstanding.understand("Je veux réussir 20 pompes et le grand écart.")
        assertEquals(RepetitionIntent.PUSHUP_REPETITIONS, combined.repetitionIntent)
        assertTrue("mechanics.hip_mobility[axis=abduction]" in combined.capacities)
        assertEquals(combined.repetitionIntent, AmbitionUnderstanding.verifiedRepetitionIntent(combined))
    }
}
