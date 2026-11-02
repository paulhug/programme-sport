package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlinx.serialization.json.*

class CandidateCapacityReaderTest {
    private val f = C3Fixtures
    private val selection = f.selection()

    @Test fun emptyJournalKeepsEveryOntologyCapacityUnknown() {
        val registry = f.registry()
        val report = f.read(selections = registry.capacities.keys.map { CapacitySelection(it) })
        assertEquals(42, report.states.size)
        assertTrue(report.states.all { it.value == null && it.nature == CapacityNature.UNKNOWN && it.sources.isEmpty() })
        assertTrue(report.questions.isEmpty())
    }

    @Test fun firstStandardizedTestRetainsExactMeasuredObservableAndDate() {
        val test = f.test()
        val state = f.read(f.journal(tests = listOf(test))).states.single()
        assertEquals(1620.0, state.value!!.value, 0.0)
        assertEquals("secondes", state.value.unit)
        assertEquals(CapacityNature.MEASUREMENT, state.nature)
        assertEquals(test.at, state.observedAt)
        assertEquals(listOf("t1"), state.sources.map { it.id })
        assertNull(state.validUntilExclusive)
        assertEquals(CapacityFreshness.POLICY_UNDECIDED, state.freshness)
    }

    @Test fun firstManualSessionRemainsDeclaredPerformanceNotPhysiology() {
        val state = f.read(f.journal(activities = listOf(f.activity()))).states.single()
        assertNull(state.value)
        assertEquals(CapacityNature.DECLARATION, state.evidence.single().evidence.nature)
        assertEquals(5000.0, state.evidence.single().evidence.data.first { it.metric == "distance_m" }.value, 0.0)
    }

    @Test fun activityElapsedDurationRetainsCanonicalSecondsWithoutInferringActiveEffort() {
        val activity = f.activity().copy(duration = 1620, activeDuration = 1200,
            effortContinuity = EffortContinuity.PAUSES_DECLARED)
        val state = f.read(f.journal(activities = listOf(activity))).states.single()
        assertEquals(1620L, ActiveDuration.verdict(activity).elapsedSeconds)
        assertEquals(CapacityDatum("duration_s", 1620.0, "s"),
            state.evidence.single().evidence.data.single { it.metric == "duration_s" })
        assertNull(state.value)
        assertFalse(state.evidence.single().evidence.direct)
    }

    @Test fun fiveKmNeverMeasuresVo2OrLactateThreshold() {
        val report = f.read(f.journal(tests = listOf(f.test()), activities = listOf(f.activity())), listOf(
            CapacitySelection("energy.max_aerobic_power", mapOf("modality" to "run"), metric = "vo2max"),
            CapacitySelection("energy.threshold", mapOf("modality" to "run"), metric = "lactate_threshold")))
        assertTrue(report.states.all { it.value == null && it.nature == CapacityNature.UNKNOWN })
    }

    @Test fun cooperIsRecordedDistanceAndNeverDerivedVo2Measurement() {
        val test = f.test(protocolId = "cooper_720", value = 2680.0)
        val state = f.read(f.journal(tests = listOf(test)), listOf(CapacitySelection("energy.max_aerobic_power", mapOf("modality" to "run"), metric = "cooper_distance_m"))).states.single()
        assertNull(state.value)
        assertEquals(2680.0, state.evidence.single().evidence.data.single().value, 0.0)
        assertFalse(state.evidence.single().evidence.direct)
    }

    @Test fun repeatedCoherentMeasuresSelectLatestWithoutInventingTrend() {
        val report = f.read(f.journal(tests = listOf(f.test("a", 1700.0, f.now - 2 * f.day), f.test("b", 1620.0))))
        assertEquals(1620.0, report.states.single().value!!.value, 0.0)
        assertEquals(2, report.states.single().evidence.size)
    }

    @Test fun conflictingSameTimeMeasurementsRefuseConclusionAndAskCorrection() {
        val state = f.read(f.journal(tests = listOf(f.test("a"), f.test("b", 1700.0))))
        assertNull(state.states.single().value)
        assertTrue("CONTRADICTORY_EVIDENCE" in state.states.single().absentReasons)
        assertEquals(CapacityQuestionRule.RESOLVE_CONFLICT, state.questions.single().rule)
    }

    @Test fun sameIdDifferentPayloadIsRefusedIndependentlyOfImportOrder() {
        val tests = listOf(f.test(), f.test(value = 1700.0))
        val a = f.read(f.journal(tests = tests))
        val b = f.read(f.journal(tests = tests.reversed()))
        assertEquals(a, b)
        assertTrue("AMBIGUOUS_SOURCE_ID" in a.limits)
        assertNull(a.states.single().value)
    }

    @Test fun duplicateTestDoesNotMultiplyProofs() {
        val test = f.test()
        assertEquals(f.read(f.journal(tests = listOf(test))), f.read(f.journal(tests = listOf(test, test))))
    }

    @Test fun importedDuplicateRetainsP8WinnerAndProvenance() {
        val a = f.activity(source = Source(Origin.IMPORTED, "synthetic", "same", f.now - f.day, SourceDataDomain.USER_FILE))
        val b = a.copy(id = "b")
        val report = f.read(f.journal(activities = listOf(a, b)))
        assertEquals(1, report.duplicates.size)
        assertEquals(1, report.states.single().evidence.size)
        assertEquals(report, f.read(f.journal(activities = listOf(b, a))))
    }

    @Test fun correctionImmediatelyReplacesValueAndDeletionRemovesIt() {
        val journal = f.journal(tests = listOf(f.test()))
        val before = f.read(journal)
        val after = f.read(journal.copy(tests = listOf(f.test(value = 1700.0))))
        assertNotEquals(before, after)
        assertEquals(1700.0, after.states.single().value!!.value, 0.0)
        assertNull(f.read(journal.copy(tests = emptyList())).states.single().value)
    }

    @Test fun tombstoneAndVoluntaryExclusionDoNotLeaveCachedValue() {
        val journal = f.journal(tests = listOf(f.test()))
        assertNotNull(f.read(journal).states.single().value)
        val entry = Entry("delete-t1", "t1", "test", f.now, f.now, "Europe/Paris", "{}", deleted = true)
        assertNull(f.read(journal.copy(entries = listOf(entry))).states.single().value)
        assertNull(f.read(journal, context = f.context().copy(excludedSourceIds = setOf("test:t1"))).states.single().value)
    }

    @Test fun healthAbsentGrantedThenRevokedRecomputesFromAdmittedFacts() {
        val a = f.activity(source = Source(Origin.IMPORTED, "synthetic-health", "h1", f.now - f.day, SourceDataDomain.HEALTH))
        val absent = f.journal(activities = listOf(a), access = true)
        assertTrue(f.read(absent).states.single().evidence.isEmpty())
        val granted = absent.copy(health = HealthReadGrant.window(f.now - 2 * f.day, f.now))
        assertEquals(1, f.read(granted).states.single().evidence.size)
        val revoked = f.read(granted.copy(health = HealthReadGrant.revoked()))
        assertTrue(revoked.states.single().evidence.isEmpty())
        assertTrue("HEALTH_NOT_READ" in revoked.limits)
        assertEquals(f.read(absent), revoked)
    }

    @Test fun healthPreferenceCannotBeReplacedByGrantAlone() {
        val a = f.activity(source = Source(Origin.MEASURED, "health", "h", f.now - f.day, SourceDataDomain.HEALTH))
        assertTrue(f.read(f.journal(activities = listOf(a), health = HealthReadGrant.window(0, f.now))).states.single().evidence.isEmpty())
    }

    @Test fun hrvIsNotHrrOrCardiacRecovery() {
        val o = Observation("hrv", "hrv", 45.0, "ms", f.now - f.day, "Europe/Paris", Source(Origin.MEASURED, "health", "hrv", f.now, SourceDataDomain.HEALTH))
        val state = f.read(f.journal(observations = listOf(o), access = true, health = HealthReadGrant.window(0, f.now)),
            listOf(CapacitySelection("energy.cardiac_recovery", mapOf("modality" to "run"), metric = "hrr"))).states.single()
        assertNull(state.value)
        assertTrue(state.evidence.isEmpty())
    }

    @Test fun noDefaultFreshnessThresholdIsInvented() {
        val a = f.read(f.journal(tests = listOf(f.test())))
        assertNull(a.states.single().validUntilExclusive)
        assertTrue(a.questions.isEmpty())
        assertEquals(CapacityQuestionStatus.DEFERRED, a.deferredQuestions.single().status)
    }

    @Test fun explicitFixturePolicyDistinguishesRecentAndHistorical() {
        val context = f.context(listOf(selection), fresh = true)
        val recent = f.read(f.journal(tests = listOf(f.test())), context = context).states.single()
        val old = f.read(f.journal(tests = listOf(f.test(at = f.now - 8 * f.day))), context = context).states.single()
        assertEquals(CapacityFreshness.CURRENT_BY_RULE, recent.freshness)
        assertEquals(CapacityFreshness.HISTORICAL_BY_RULE, old.freshness)
        assertEquals(recent.value, old.value)
    }

    @Test fun freshExactMeasurementAsksZeroQuestions() {
        val report = f.read(f.journal(tests = listOf(f.test())), context = f.context(listOf(selection), fresh = true))
        assertTrue(report.questions.isEmpty())
        assertTrue(report.deferredQuestions.isEmpty())
    }

    @Test fun differentTerrainDoesNotBecomeComparable() {
        val s = selection.copy(conditions = mapOf("terrain" to "mountain"))
        val report = f.read(f.journal(tests = listOf(f.test())), listOf(s))
        assertNull(report.states.single().value)
        assertEquals(CapacityComparison.DIFFERENT, report.states.single().comparison)
        assertTrue(report.questions.isEmpty())
    }

    @Test fun roadBikeSwimmingRowingAndMountainsAreNotInterchangeable() {
        for (modality in listOf("bike", "swim", "row", "mountain")) {
            val state = f.read(f.journal(tests = listOf(f.test())), listOf(selection.copy(facets = mapOf("modality" to modality)))).states.single()
            assertNull(modality, state.value)
        }
    }

    @Test fun deadHangMeasuresHoldNotMaximalGripForce() {
        val report = f.read(f.journal(tests = listOf(f.test(protocolId = "hang_max", value = 40.0))), listOf(
            CapacitySelection("muscle.grip_endurance", metric = "hang_max"),
            CapacitySelection("muscle.grip_strength", metric = "hang_max")))
        assertNotNull(report.states.first { it.selection.capacityId == "muscle.grip_endurance" }.value)
        assertNull(report.states.first { it.selection.capacityId == "muscle.grip_strength" }.value)
    }

    @Test fun canonicalHangIdentityIsComparableOnlyWithTheSameDeclaredGrip() {
        val directory = File(f.root, "proposals/le-chemin/c0-v1")
        val scopeId = "muscle.grip_endurance:bodyweight_dead_hang"
        val scopes = Json.parseToJsonElement(File(directory, "scopes.proposal.json").readText()).jsonObject
        // In-memory scope approval fixture only; historical proposals remain untouched.
        val registry = CandidateCapacityRegistry.fromProposals(
            File(directory, "ontology.proposal.json").readText(),
            File(directory, "bindings.proposal.json").readText(),
            JsonObject(scopes + ("scopes" to JsonArray(scopes.getValue("scopes").jsonArray.map { row ->
                if (row.jsonObject.getValue("id").jsonPrimitive.content == scopeId)
                    JsonObject(row.jsonObject + ("status" to JsonPrimitive("APPROVED_BY_CLAUDE"))) else row
            }))).toString())
        val base = f.test(protocolId = "hang_max", value = 40.0)
        val grip = "barre 28 mm, pronation, sans magnésie"
        val test = base.copy(conditions = base.conditions!!.copy(description = grip))
        val selection = CapacitySelection("muscle.grip_endurance", scopeId = scopeId, metric = "hang_max",
            conditions = mapOf("protocol" to "hang_max", "protocol_version" to test.version,
                "grip" to grip, "load" to "bodyweight"))
        val journal = f.journal(tests = listOf(test))
        val exact = f.read(journal, listOf(selection), registry = registry).states.single()
        assertEquals(CapacityDatum("hang_max", 40.0, "secondes"), exact.value)
        assertEquals(CapacityComparison.EXACT, exact.comparison)
        val conditions = exact.evidence.single().evidence.conditions
        assertEquals(test.version, conditions["protocolVersion"])
        assertEquals(test.version, conditions["protocol_version"])
        assertEquals(grip, conditions["description"])
        assertEquals(grip, conditions["grip"])
        val different = f.read(journal, listOf(selection.copy(conditions = selection.conditions +
            ("grip" to "barre 28 mm, supination, sans magnésie"))), registry = registry).states.single()
        assertNull(different.value)
        assertEquals(CapacityComparison.DIFFERENT, different.comparison)
        assertTrue("DIFFERENT_CONDITION:grip" in different.evidence.single().reasons)
    }

    @Test fun bodyweightConditionRequiresCanonicalHangProtocolVersion() {
        val test = f.test(protocolId = "hang_max", value = 40.0).copy(version = "unknown")
        val state = f.read(f.journal(tests = listOf(test)),
            listOf(CapacitySelection("muscle.grip_endurance", metric = "hang_max"))).states.single()
        assertNull(state.value)
        assertFalse("load" in state.evidence.single().evidence.conditions)
        val other = f.read(f.journal(tests = listOf(f.test()))).states.single().evidence.single().evidence.conditions
        assertFalse("load" in other)
        assertFalse("grip" in other)
    }

    @Test fun missingAndUnknownFacetsStayExplicit() {
        val report = f.read(selections = listOf(CapacitySelection("mechanics.hip_mobility"),
            CapacitySelection("mechanics.hip_mobility", mapOf("axis" to "adduction"))))
        assertTrue(report.states.any { "FACET_UNSPECIFIED:axis" in it.absentReasons })
        assertTrue(report.states.any { "FACET_UNREGISTERED:axis=adduction" in it.absentReasons })
        assertTrue(report.states.all { it.nature == CapacityNature.UNKNOWN })
    }

    @Test fun unknownCapacityNeverGetsFabricated() {
        val state = f.read(selections = listOf(CapacitySelection("skill.unmapped:kitesurf"))).states.single()
        assertTrue("CAPACITY_UNREGISTERED" in state.absentReasons)
        assertNull(state.value)
    }

    @Test fun proposedScopePreventsConclusionDespiteMeasuredTest() {
        val registry = f.registry()
        val scope = registry.tests.getValue("run_5k").links.first().scopeId!!
        val state = f.read(f.journal(tests = listOf(f.test())), listOf(selection.copy(scopeId = scope))).states.single()
        assertNull(state.value)
        assertTrue("SCOPE_NOT_APPROVED" in state.absentReasons)
        assertTrue(state.evidence.isNotEmpty())
        assertTrue(registry.scopes.values.all { it.status == "PROPOSED" })
    }

    @Test fun proxiesDoNotQualifyMeasurementProposals() {
        val report = f.read(selections = listOf(CapacitySelection("energy.max_aerobic_power", mapOf("modality" to "run"))))
        assertTrue(report.measurements.isNotEmpty())
        assertTrue(report.measurements.all { it.status == CapacityMeasureStatus.UNQUALIFIED })
        assertTrue(report.questions.isEmpty())
    }

    @Test fun qualifiedProtocolStillHasClosedProposedScope() {
        val report = f.read()
        assertTrue(report.measurements.any { it.protocolId == "run_5k" && it.status == CapacityMeasureStatus.CLOSED_SCOPE })
    }

    @Test fun noReliableProtocolMeansNoMeasurementAlternative() {
        val report = f.read(selections = listOf(CapacitySelection("mechanics.hip_mobility", mapOf("axis" to "abduction"))))
        assertTrue(report.measurements.isEmpty())
        assertTrue((report.questions + report.deferredQuestions).all { CapacityAnswer.MEASURE_INSTEAD !in it.answers })
    }

    @Test fun oneTwoThreeUsefulQuestionsAndStrictDeterministicLimit() {
        for (count in 1..5) {
            val selections = (1..count).map { selection.copy(conditions = mapOf("equipment" to "fixture-$it")) }
            val report = f.read(f.journal(tests = listOf(f.test())), selections)
            assertEquals(minOf(3, count), report.questions.size)
            assertEquals(maxOf(0, count - 3), report.deferredQuestions.size)
            assertTrue(report.questions.all { it.rule == CapacityQuestionRule.CLARIFY_COMPARISON && it.examinedEvidenceIds.isNotEmpty() && it.priorityReasonFr.isNotBlank() })
            assertEquals(report, f.read(f.journal(tests = listOf(f.test())), selections.reversed()))
        }
    }

    @Test fun dontKnowIsAlwaysAllowedAndDoesNotCreateAnAnswerOrCapacity() {
        val report = f.read(f.journal(tests = listOf(f.test())), listOf(selection.copy(conditions = mapOf("equipment" to "unknown"))))
        assertTrue(CapacityAnswer.I_DO_NOT_KNOW in report.questions.single().answers)
        assertEquals("UNKNOWN_RETAINED", CandidateCapacityReader.readAnswer(report.questions.single(), CapacityAnswer.I_DO_NOT_KNOW).outcome)
        assertEquals(CapacityQuestionStatus.DEFERRED, CandidateCapacityReader.readAnswer(report.questions.single(), CapacityAnswer.I_DO_NOT_KNOW).pathEffect)
        assertNull(report.states.single().value)
        assertEquals(report, f.read(f.journal(tests = listOf(f.test())), listOf(selection.copy(conditions = mapOf("equipment" to "unknown")))))
    }

    @Test fun boundedReadNeverConcludesFromTruncatedRecordsOrEvidence() {
        val journal = f.journal(tests = listOf(f.test("a"), f.test("b")))
        assertNull(f.read(journal, context = f.context().copy(window = f.context().window.copy(maxRecords = 1))).states.single().value)
        val report = f.read(journal, context = f.context().copy(maxEvidencePerCapacity = 1))
        assertNull(report.states.single().value)
        assertTrue("EVIDENCE_BOUND_EXCEEDED" in report.states.single().absentReasons)
    }

    @Test fun dstAndInjectedZonesUseInstantAgesAndCivilDateWithoutLosingProof() {
        for (stamp in listOf("2026-03-29T00:30:00Z", "2026-03-29T01:30:00Z", "2026-10-25T00:30:00Z", "2026-10-25T01:30:00Z")) {
            val at = Instant.parse(stamp).toEpochMilli()
            val context = f.context().copy(clock = Clock.fixed(Instant.ofEpochMilli(at + 3600000), ZoneId.of("Europe/Paris")))
            val report = f.read(f.journal(tests = listOf(f.test(at = at))), context = context)
            assertEquals(3600000L, report.states.single().evidence.single().ageMs)
            assertEquals(at, report.states.single().observedAt)
            assertEquals("Europe/Paris", report.zoneId)
        }
    }

    @Test fun futureAndOutsideWindowRecordsAreNotUsed() {
        val tests = listOf(f.test("future", at = f.now + 1), f.test("old", at = f.now - 6 * 366 * f.day))
        assertTrue(f.read(f.journal(tests = tests)).states.single().evidence.isEmpty())
    }

    @Test fun invalidVersionUnrespectedProtocolAndUnmeasuredCourseStayIndicators() {
        val base = f.test()
        for (test in listOf(base.copy(version = "unknown"), base.copy(respected = false), base.copy(attempt = null),
            base.copy(conditions = base.conditions!!.copy(course = base.conditions!!.course!!.copy(measured = false))))) {
            val state = f.read(f.journal(tests = listOf(test))).states.single()
            assertNull(state.value)
            assertFalse(state.evidence.single().evidence.direct)
        }
    }

    @Test fun stablePermutationPropertiesAndCanonicalInputUnchanged() {
        val activities = (1..20).map { f.activity("a$it", at = f.now - it * f.day) }
        val tests = (1..20).map { f.test("t$it", at = f.now - it * f.day) }
        val journal = f.journal(activities, tests)
        val original = journal.toString()
        val expected = f.read(journal)
        for (seed in 0..29) {
            assertEquals(expected, f.read(journal.copy(input = journal.input.copy(activities = activities.shuffled(Random(seed))), tests = tests.shuffled(Random(seed)))))
        }
        assertEquals(original, journal.toString())
        assertFalse(expected.writes); assertFalse(expected.runtimeEnabled); assertFalse(expected.dispatchEnabled)
    }

    @Test fun fiveC1SelectionsProduceHonestReportsWithoutParsingOrProgramming() {
        val demos = f.demos()
        assertEquals(5, demos.size)
        for ((_, selections) in demos) {
            val report = f.read(f.journal(activities = listOf(f.activity()), tests = listOf(f.test())), selections)
            assertTrue(report.states.all { it.nature == CapacityNature.UNKNOWN && it.value == null })
            assertTrue(report.questions.size <= 3)
            assertFalse(report.writes)
            assertTrue(report.limits.contains("READ_ONLY_CAPACITY_PROJECTION"))
            assertFalse(report.limits.any { it in setOf("C2_CLOSED", "C4_DEFERRED", "CANDIDATE_NOT_INTEGRATED") })
        }
    }

    @Test fun equipmentLoadAndFarmerCarryDetailsArePreservedWithoutEquivalence() {
        fun set(id: String, exercise: String, load: Load) = SetResult(id, "step", exercise, Block.MAIN, 1,
            f.now - f.day, load, reps = 8, seconds = 40, distanceM = 25.0)
        val farmer = f.pack.exercises.first { it.id.contains("farmer") }.id
        val sets = listOf(set("body", "pullup", Load(LoadKind.BODYWEIGHT)),
            set("weighted", "pullup", Load(LoadKind.BODYWEIGHT_PLUS, 10.0)),
            set("press", "leg_press", Load(LoadKind.MACHINE, 100.0, equipment = "press-A")),
            set("squat", "back_squat", Load(LoadKind.BAR_TOTAL, 100.0, tare = 20.0)),
            set("carry", farmer, Load(LoadKind.PAIR, 24.0, equipment = "kettlebells")))
        val selections = listOf("muscle.pull_strength", "muscle.squat_strength", "muscle.carry_strength", "terrain.loaded_carry_endurance")
            .map { CapacitySelection(it) }
        val report = f.read(f.journal(activities = listOf(f.activity(sport = "strength", sets = sets))), selections)
        val evidence = report.states.flatMap { it.evidence }.map { it.evidence }
        val loadKinds = evidence.mapNotNull { it.conditions["loadKind"] }.toSet()
        assertTrue(loadKinds.containsAll(listOf("BODYWEIGHT", "BODYWEIGHT_PLUS", "MACHINE", "BAR_TOTAL", "PAIR")))
        val carry = evidence.first { it.conditions["exercise"] == farmer }
        assertEquals("kettlebells", carry.conditions["equipment"])
        assertTrue(carry.data.contains(CapacityDatum("load_per_hand_kg", 24.0, "kg")))
        assertTrue(carry.data.contains(CapacityDatum("hold_s", 40.0, "s")))
        assertTrue(carry.data.contains(CapacityDatum("distance_m", 25.0, "m")))
        assertTrue(report.states.all { it.value == null })
    }

    @Test fun painRemainsP8DeclarationAndGoalIsNeverEvidenceOfCapacity() {
        val pain = Pain("p1", "hanche", "gauche", 3, f.now - f.day, "declared", setOf("avoid_jump"))
        val report = f.read(f.journal(pain = listOf(pain)))
        val restriction = report.restrictions.single()
        assertEquals(EpistemicNature.DECLARATION, restriction.nature)
        assertTrue("NOT_A_DIAGNOSIS" in restriction.limits)
        val goals = listOf(Goal("goal", "synthetic ambition", "run", "time", 1000.0, "s", 1.0,
            f.now + f.day, GoalStatus.ACTIVE, f.now, f.now))
        val journal = f.journal()
        assertEquals(f.read(journal), f.read(journal.copy(input = journal.input.copy(goals = goals))))
    }

    @Test fun estimatedSourceAndImportRemainDistinctFromMeasuredSource() {
        for ((origin, nature) in listOf(Origin.ESTIMATED to CapacityNature.ESTIMATION,
            Origin.MEASURED to CapacityNature.MEASUREMENT, Origin.IMPORTED to CapacityNature.UNKNOWN)) {
            val a = f.activity(source = Source(origin, "synthetic-existing-engine", "r", f.now - f.day, SourceDataDomain.USER_FILE))
            val state = f.read(f.journal(activities = listOf(a))).states.single()
            assertEquals(nature, state.evidence.single().evidence.nature)
            assertNull(state.value)
        }
    }

    @Test fun recordBudgetIncludesNestedSeriesAndSourceRecords() {
        val set = SetResult("s", "step", "pullup", Block.MAIN, 1, f.now - f.day, Load(LoadKind.BODYWEIGHT), reps = 8)
        val journal = f.journal(activities = listOf(f.activity(sets = listOf(set, set.copy(id = "s2")))))
        val report = f.read(journal, context = f.context().copy(window = f.context().window.copy(maxRecords = 2)))
        assertTrue("RECORD_BOUND_EXCEEDED" in report.limits)
        assertTrue(report.states.single().evidence.isEmpty())
    }

    @Test fun injectedZoneAlsoAppliesToReusedP8Restrictions() {
        val pain = Pain("p", "hanche", "gauche", 3, f.now - f.day, "declared", emptySet())
        val report = f.read(f.journal(pain = listOf(pain)), context = f.context().copy(zone = ZoneId.of("Pacific/Auckland")))
        assertEquals("Pacific/Auckland", report.zoneId)
        assertEquals("Pacific/Auckland", report.restrictions.single().zoneId)
    }
    @Test fun approvedAnswerWordingDoesNotChangeDiagnosticOutcomesOrPathEffects() {
        val question = f.read(f.journal(tests = listOf(f.test())),
            listOf(selection.copy(conditions = mapOf("equipment" to "fixture")))).questions.single()
            .copy(answers = CapacityAnswer.entries)
        val expected = mapOf(
            CapacityAnswer.I_DO_NOT_KNOW to ("UNKNOWN_RETAINED" to "D'accord, on laisse ça inconnu. Rien n'est deviné."),
            CapacityAnswer.ANSWERED to ("CANONICAL_UPDATE_AND_REREAD_REQUIRED" to "Noté comme déclaré. Une mesure le confirmera."),
            CapacityAnswer.MEASURE_INSTEAD to ("QUALIFICATION_AND_PREREQUISITES_REQUIRED" to "Le test existe ; on vérifie qu'il te convient avant de le proposer."))
        expected.forEach { (answer, wording) ->
            val reading = CandidateCapacityReader.readAnswer(question, answer)
            assertEquals(wording.first, reading.outcome)
            assertEquals(wording.second, reading.explanationFr)
            assertEquals(CapacityQuestionStatus.DEFERRED, reading.pathEffect)
            assertEquals(question.id, reading.questionId)
        }
    }

    @Test fun insufficientMeasuresUseApprovedWordsAndKeepEveryDiagnosticReason() {
        val report = f.read()
        val state = report.states.single()
        assertEquals("Pas assez de mesures comparables pour le dire.", state.explanationFr)
        assertTrue("INSUFFICIENT_COMPARABLE_EVIDENCE" in state.absentReasons)
        assertTrue("VALIDITY_POLICY_UNDECIDED" in state.absentReasons)
        assertEquals(selection, state.selection)
        assertNull(state.value)
        assertFalse(report.writes)
    }

}
