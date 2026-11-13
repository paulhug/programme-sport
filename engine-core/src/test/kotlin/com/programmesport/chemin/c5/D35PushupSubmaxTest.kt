package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*
import java.time.ZoneId
import java.time.Clock
import java.time.Instant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class D35PushupSubmaxTest {
    private val at = 1_800_000_000_000L
    private val oldPack = ContentPack.load().let { loaded -> loaded.copy(tests = loaded.tests.map {
        if (it.id == D35PushupSubmax.ID) it.copy(version = "1.0.0") else it }) }
    // Exact proposed version-only catalogue hunk, not a fabricated new protocol or guided mode.
    private val pack = oldPack.copy(tests = oldPack.tests.map { if (it.id == D35PushupSubmax.ID) it.copy(version = D35PushupSubmax.VERSION) else it })
    private val context = ManualProtocolConditions(D35PushupSubmax.ID, variant = D35PushupSubmax.COACH_VARIANT,
        amplitude = D35PushupSubmax.COACH_AMPLITUDE, margin = "SYNTHETIC : arrêt avec une marge conservée, sans quantification")
    private val protocol get() = pack.tests.single { it.id == D35PushupSubmax.ID }
    private fun result(value: Double = 1.0) = TestResult("SYNTHETIC-submax", protocol.id, value, at - 86_400_000L, true, true,
        context = "standardized", version = protocol.version, conditions = D35PushupSubmax.benchmarkConditions(context))
    private fun requirement() = PathRequirement("SYNTHETIC-request", 0, requireNotNull(D35PushupSubmax.comparisonSelection(protocol,
        mapOf("variant" to context.variant!!, "amplitude" to context.amplitude!!, "margin" to context.margin!!))),
        null, RequirementImportance.DETERMINING, "Pompes selon le repère sous-maximal explicitement choisi")
    private fun facts(reference: TestResult = result()): PathFacts {
        val work = Step("SYNTHETIC-work", "pushup", Block.MAIN, 2, reps = 3, rest = 90, rir = 3,
            instruction = "Prescription réellement enregistrée", purpose = "Travail enregistré")
        val foundation = pack.templates.first { it.id == "foundation" }
        val plan = foundation.copy(id = "SYNTHETIC-recorded", sport = "strength",
            steps = foundation.steps.filter { it.block != Block.MAIN } + work)
        val started = at - 4 * 86_400_000L
        val sets = (1..2).map { n -> SetResult("SYNTHETIC-set-$n", work.id, "pushup", Block.MAIN, n,
            started + n * 1000, work.load, reps = 3, rir = 3, rpe = 4.0, techniqueOk = true) }
        val activity = Activity("SYNTHETIC-recorded", "strength", started, "UTC", duration = 1200,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC : effectué", at = started)), targets = plan.steps, sets = sets)
        val session = Session(activity.id, plan, started, null, stage = Stage.COMPLETE, actual = sets,
            done = plan.steps.map { it.id }.toSet(), finished = started + 1_200_000L)
        val input = Input(listOf(activity), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 60), sessions = listOf(session))
        return PathFacts(pack, SelfJournal(input, tests = listOf(reference)), at, "SYNTHETIC-facts", true)
    }

    @Test fun manualAdmissionRequiresActualVersionAndAllThreeDeclaredConditionsWithoutInventingAGuidedMaximum() {
        val valid = result()
        assertTrue(D35PushupSubmax.supports(protocol))
        assertTrue(ManualBenchmarkProtocols.supports(protocol))
        assertTrue(ManualBenchmarkProtocols.valid(context))
        assertNull(protocol.guided)
        assertEquals(context, D35PushupSubmax.qualified(pack, valid, at))
        assertEquals(context, ManualBenchmarkProtocols.qualified(pack, valid, at))
        assertTrue(BenchmarkReducer.validResult(valid))
        for (changed in listOf(valid.copy(version = "1.0.0"), valid.copy(attempt = valid.id), valid.copy(warmupDone = false),
            valid.copy(respected = false), valid.copy(context = "free"), valid.copy(value = 1.5), valid.copy(value = -1.0),
            valid.copy(value = Double.NaN), valid.copy(at = at + 1), valid.copy(seconds = 120.0), valid.copy(reps60 = 1),
            valid.copy(rpe = 7.0), valid.copy(deviations = listOf("SYNTHETIC")), valid.copy(protocol = "pushup_max"),
            valid.copy(conditions = valid.conditions!!.copy(description = "Une ancienne prose ne fournit pas les trois conditions"))))
            {
                assertNull(changed.toString(), D35PushupSubmax.qualified(pack, changed, at))
                assertNull(changed.toString(), ManualBenchmarkProtocols.qualified(pack, changed, at))
            }
        for (missing in listOf(context.copy(variant = null), context.copy(amplitude = null), context.copy(margin = null),
            context.copy(margin = ""), context.copy(side = "left"))) assertFalse(D35PushupSubmax.valid(missing))
        assertFalse(D35PushupSubmax.supports(protocol.copy(guided = pack.tests.single { it.id == "pushup_max" }.guided)))
        assertFalse(D35PushupSubmax.supports(oldPack.tests.single { it.id == protocol.id }))
        val otherVariant = context.copy(variant = "SYNTHETIC : autre variante réellement utilisée")
        val otherResult = valid.copy(conditions = D35PushupSubmax.benchmarkConditions(otherVariant))
        assertEquals(otherVariant, ManualBenchmarkProtocols.qualified(pack, otherResult, at)) // A real manual count remains recordable.
        assertNull(D35PushupSubmax.descriptor(requirement().selection.copy(conditions = requirement().selection.conditions +
            ("variant" to otherVariant.variant!!)))) // It cannot silently prescribe the floor-pushup variant.
    }

    @Test fun pushupGoalProducesCoachSessions() {
        val f = facts()
        val r = requirement()
        val before = Codec.json.encodeToString(f.journal.tests)
        val offered = D35PushupSubmax.evaluate(r, f)
        assertEquals(offered, PathMethods.evaluate(listOf(r), f).single())
        assertTrue(PathMethods.admits(requireNotNull(offered.method)))
        assertEquals(offered.blockersFr.toString(), PathSeal.BUILT, offered.seal)
        assertTrue(offered.blockersFr.toString(), offered.plans.isNotEmpty())
        val goal = requireNotNull(offered.goal)
        assertNull(goal.quality)
        assertEquals(D35PushupSubmax.METRIC, goal.metric)
        assertEquals(setOf(D35PushupSubmax.ID), requireNotNull(offered.method).protocolIds)
        val scoped = f.journal.input.copy(goals = listOf(goal), settings = f.journal.input.settings.copy(coachGoalIds = setOf(goal.id)))
        val direct = Coach.build(pack, scoped, f.journal.tests, at, zone = ZoneId.of("UTC"))
            .candidates.filter { Coach.serves(pack, it, goal) }
        assertEquals(direct, offered.plans)
        assertEquals(Codec.json.encodeToString(direct), Codec.json.encodeToString(offered.plans))
        // The recorded session has three reps per set, above the manual score of one. No new score-derived ceiling is invented.
        assertTrue(offered.plans.any { plan -> plan.steps.any { it.exercise == "pushup" && (it.reps ?: 0) > result().value } })
        assertEquals(before, Codec.json.encodeToString(f.journal.tests))
        assertTrue(f.journal.tests.none { it.protocol == "pushup_max" || it.protocol == "pushup_120" || it.attempt != null })
        assertTrue(offered.sources.any { it.kind == "test" && it.id == result().id })
        assertTrue(offered.sources.any { it.kind == "set" && it.id == "SYNTHETIC-set-1" })
        val changed = D35PushupSubmax.evaluate(r, facts(result(100.0)))
        assertEquals(offered.plans, changed.plans) // The unconnected manual count cannot become a disguised dose/maximum.
    }

    @Test fun missingChangedOrAmbiguousManualSourcesCannotBorrowAMaximumReference() {
        val f = facts()
        val r = requirement()
        val missing = D35PushupSubmax.evaluate(r, f.copy(journal = f.journal.copy(tests = emptyList())))
        assertTrue(missing.plans.isEmpty())
        assertEquals(setOf(D35PushupSubmax.ID), missing.measurementProtocolIds)
        val maximum = result().copy(protocol = "pushup_max", version = pack.tests.single { it.id == "pushup_max" }.version)
        assertTrue(D35PushupSubmax.evaluate(r, f.copy(journal = f.journal.copy(tests = listOf(maximum)))).plans.isEmpty())
        val conflict = f.copy(journal = f.journal.copy(tests = f.journal.tests + result(2.0)))
        assertTrue(D35PushupSubmax.evaluate(r, conflict).plans.isEmpty())
        val altered = r.copy(selection = r.selection.copy(conditions = r.selection.conditions + ("variant" to "Autre variante")))
        assertTrue(D35PushupSubmax.evaluate(altered, f).plans.isEmpty())
        val pain = Pain("SYNTHETIC-pain", "épaule", "left", 4, at - 1000, "SYNTHETIC", emptySet(), redFlag = true)
        for (input in listOf(f.journal.input.copy(live = true), f.journal.input.copy(declined = true), f.journal.input.copy(pain = listOf(pain))))
            assertTrue(D35PushupSubmax.evaluate(r, f.copy(journal = f.journal.copy(input = input))).plans.isEmpty())
    }

    @Test fun oldManualPayloadStaysReadableWithUnknownConditionsAndNeverBecomesQualifiedOrMaximal() {
        val old = TestResult("SYNTHETIC-old", D35PushupSubmax.ID, 10.0, at - 1000, false, false)
        val wire = Codec.json.encodeToString(old)
        assertEquals(old, Codec.json.decodeFromString<TestResult>(wire))
        assertEquals("1.0.0", old.version)
        assertTrue(BenchmarkReducer.validResult(old))
        assertNull(D35PushupSubmax.qualified(pack, old, at))
        val context = Codec.json.decodeFromString<ManualProtocolConditions>("{\"protocol\":\"pushup_submax\"}")
        assertNull(context.variant); assertNull(context.amplitude); assertNull(context.margin)
        assertFalse(D35PushupSubmax.valid(context))
        val roundTrip = Codec.json.encodeToString(context)
        assertFalse(roundTrip.contains("variant")); assertFalse(roundTrip.contains("amplitude")); assertFalse(roundTrip.contains("margin"))
    }

    @Test fun exactManualEvidenceIsTheObservedCountAndNeverAMaximumOrAnotherProtocol() {
        val text = requireNotNull(javaClass.getResourceAsStream("/chemin/c4/evidence-registry.json")).bufferedReader().use { it.readText() }
        val root = Codec.json.parseToJsonElement(text).jsonObject
        val original = root.getValue("bindings").jsonObject
        val rows = original.getValue("tests").jsonArray.map { row ->
            val item = row.jsonObject
            if (item.getValue("test_id").jsonPrimitive.content != protocol.id) row else JsonObject(item +
                ("source_version" to JsonPrimitive(protocol.version)) + ("capacity_links" to JsonArray(item.getValue("capacity_links").jsonArray.map { link ->
                    JsonObject(link.jsonObject + ("assessment_kind" to JsonPrimitive("QUALIFIED_PROTOCOL"))) })))
        }
        val registry = CandidateCapacityRegistry.fromProposals(root.getValue("ontology").toString(),
            JsonObject(original + ("tests" to JsonArray(rows))).toString(), root.getValue("scopes").toString())
        val f = facts()
        val prepared = SelfCompute.prepare(pack, f.journal, at, coach = false)
        val evidence = D35PushupSubmax.evidence(prepared, registry).single()
        assertEquals(listOf(CapacityDatum(D35PushupSubmax.METRIC, 1.0, protocol.unit)), evidence.data)
        assertEquals(CapacityNature.MEASUREMENT, evidence.nature)
        assertEquals(D35PushupSubmax.ID, evidence.conditions["protocol"])
        assertEquals(context.margin, evidence.conditions["margin"])
        val read = SelfModel.readCandidateCapacities(pack, f.journal, registry, listOf(requirement().selection),
            CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(at), ZoneId.of("UTC")), ZoneId.of("UTC"),
                CapacityReadWindow(0, at + 1), "SYNTHETIC-read"))
        assertEquals(CapacityNature.MEASUREMENT, read.states.single().nature)
        assertEquals(CapacityComparison.EXACT, read.states.single().comparison)
        assertEquals(1.0, requireNotNull(read.states.single().value).value, 0.0)
        assertEquals(CapacityFreshness.POLICY_UNDECIDED, read.states.single().freshness)
        assertTrue(read.measurements.any { it.protocolId == protocol.id && it.status == CapacityMeasureStatus.CANDIDATE_ONLY })
        val old = result().copy(version = "1.0.0")
        assertTrue(D35PushupSubmax.evidence(SelfCompute.prepare(pack, facts(old).journal, at, coach = false), registry).isEmpty())
        assertTrue(D35PushupSubmax.evidence(prepared, CandidateCapacityRegistry.fromProposals(root.getValue("ontology").toString(),
            original.toString(), root.getValue("scopes").toString())).isEmpty()) // No silent PROXY_ONLY promotion.
    }
}
