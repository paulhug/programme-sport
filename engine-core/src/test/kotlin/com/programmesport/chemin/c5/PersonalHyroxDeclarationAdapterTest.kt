package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.PathRevisionEngine
import com.programmesport.chemin.c7.PathRevisionKind
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class PersonalHyroxDeclarationAdapterTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val spec = AmbitionUnderstanding.understand("Préparer mon enchaînement HYROX personnel")
    private val custom = listOf("run", "burpee", "run")
    private val label = "SYNTHETIC · chaîne personnelle choisie"
    private val raw get() = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == "skill.hybrid_transitions" }
    private fun baseRows(budget: Int = 180): List<Entry> {
        val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = budget,
            weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))
        return listOf(Entry("SYNTHETIC-settings-head", "preferences", "settings", at - 1000, at - 1000,
            "UTC", Codec.json.encodeToString(settings))) + pack.equipment.map { e ->
            val confirmed = when (e.id) {
                "dumbbells" -> e.copy(confirmed = true, values = listOf(12.0), minKg = null, maxKg = null)
                else -> e.copy(confirmed = true)
            }
            Entry("SYNTHETIC-equipment-${e.id}", e.id, "equipment", at - 1000, at - 1000, "UTC", Codec.json.encodeToString(confirmed))
        }
    }
    private data class Fixture(val source: Entry, val facts: PathFacts, val requirement: PathRequirement, val solverGoal: Goal)
    private fun fixture(sequence: List<String> = custom, budget: Int = 180, extra: List<Entry> = emptyList()): Fixture {
        val config = AmbitionDeclarationDrafts.configure(label, D35CanonicalDeclarations.HYROX,
            mapOf("sequence" to sequence.joinToString("→")), pack, "SYNTHETIC-choice")
        val source = Entry("SYNTHETIC-profile-r1", "SYNTHETIC-profile", D35CanonicalDeclarations.CONFIGURATION_KIND,
            at - 1000, at - 1000, "UTC", Codec.json.encodeToString(config))
        val rows = baseRows(budget) + source + extra
        assertTrue(Journal.validate(rows).toString(), Journal.validate(rows).isEmpty())
        val facts = AmbitionAdoption.facts(pack, rows, at)
        val option = D35CanonicalDeclarations.options(raw, facts).single()
        assertEquals(SourceRef(source.kind, source.entity, source.id, source.at), option.source)
        val neutral = Goal(source.entity, label, null, "free", null, "", 1.0, null, GoalStatus.ACTIVE, source.at, source.recorded)
        return Fixture(source, facts, raw.copy(selection = option.selection), neutral)
    }
    private fun offer(f: Fixture) = PathMethods.evaluate(listOf(f.requirement), f.facts).single()
    private fun direct(f: Fixture, sequence: List<String>) = HyroxPrograms.build(pack,
        f.facts.journal.input.copy(goals = listOf(f.solverGoal)), f.facts.at, f.solverGoal.id, sequence)
    private fun adopted(f: Fixture): Pair<PathProject, PathFacts> {
        val provisional = CheminProjector.project(spec, f.facts, mapOf(f.requirement.id to f.requirement.selection))
        val reference = AmbitionDeclarationReference("AMBITION_CONFIGURATION", f.source.entity, f.source.id, 1, "SYNTHETIC-choice")
        val configuration = AmbitionProtocols.configure(spec.phrase, pack,
            listOf(AmbitionProtocolChoice(f.requirement.id, declarationRef = reference)))
        val goal = AmbitionAdoption.goal(provisional, 0, at).copy(ambitionConfiguration = configuration)
        val goalHead = Entry("SYNTHETIC-adopted-goal", goal.id, "goal", at, at, "UTC", Codec.json.encodeToString(goal))
        val heads = f.facts.journal.entries + goalHead
        assertTrue(Journal.validate(heads).toString(), Journal.validate(heads).isEmpty())
        val current = AmbitionAdoption.facts(pack, heads, at)
        val selections = AmbitionProtocols.selections(goal, current)
        return CheminProjector.project(spec, current, selections) to current
    }
    private fun hold(project: PathProject, facts: PathFacts): HeldAmbitionPath = HeldPathCodec.capture(project, facts.journal, pack, at,
        HeldPathDecision("SYNTHETIC-adoption", "SYNTHETIC-proposal", PathDecision.ADOPT, at, "SYNTHETIC-facts",
            AmbitionProtocols.packFingerprint(pack), "Adoption volontaire de cette référence exacte"))

    @Test fun canonicalPersonalSequenceFlowsThroughTheActualOfferC4AndHeldWithExactSolverBytes() {
        val f = fixture()
        val before = Codec.json.encodeToString(f.facts.journal.entries)
        assertTrue(f.facts.journal.input.goals.isEmpty())
        assertNull(f.solverGoal.quality)
        val actual = requireNotNull(direct(f, custom).plan)
        assertEquals(custom, HyroxChain.of(actual).phases.mapNotNull { it.exerciseId })
        val offered = offer(f)
        assertEquals(offered.blockersFr.toString(), listOf(actual), offered.plans)
        assertEquals(Codec.json.encodeToString(actual), Codec.json.encodeToString(offered.plans.single()))
        assertEquals(f.solverGoal, offered.goal)
        assertEquals(D35CanonicalDeclarations.HYROX_VERSION, requireNotNull(offered.method).version)
        assertEquals("1", f.requirement.selection.conditions["declaration_version"])
        assertTrue(PathMethods.inputsAdmitted(requireNotNull(offered.method), f.facts))
        assertTrue(offered.sources.any { it == SourceRef(f.source.kind, f.source.entity, f.source.id, f.source.at) })
        val (project, current) = adopted(f)
        assertTrue(project.reasonsFr.toString(), project.sessions.isNotEmpty())
        assertTrue(project.sessions.all { it.plan == actual && it.methodVersion == offered.method!!.version && it.startAt == null })
        assertTrue(project.sessions.all { c -> c.sources.any { it.kind == f.source.kind && it.id == f.source.entity && it.revision == f.source.id } })
        assertTrue(PathPrescriptionCritic.violations(project, current).toString(), PathPrescriptionCritic.violations(project, current).isEmpty())
        assertTrue(PathStructureCritic.check(project, current).toString(), PathStructureCritic.check(project, current).isEmpty())
        val held = Codec.json.decodeFromString<HeldAmbitionPath>(Codec.json.encodeToString(hold(project, current)))
        assertEquals(project, HeldPathCodec.readProject(held))
        assertEquals(current.journal, HeldPathCodec.readBefore(held, current.journal.entries))
        assertEquals(before, Codec.json.encodeToString(f.facts.journal.entries))
        assertTrue(current.journal.tests.isEmpty())
        assertEquals(1, current.journal.input.goals.size) // The adopted ambition only; no source/profile Goal.
    }

    @Test fun sourceAmendmentAndTombstoneNeverSilentlySelectAnotherPersonalChain() {
        val f = fixture()
        val method = requireNotNull(offer(f).method)
        val (_, adoptedFacts) = adopted(f)
        val chosenGoal = adoptedFacts.journal.input.goals.single()
        val config = AmbitionDeclarationDrafts.configure(label + " relue", D35CanonicalDeclarations.HYROX,
            mapOf("sequence" to "run→pushup→run"), pack, "SYNTHETIC-choice")
        val newer = f.source.copy(id = "SYNTHETIC-profile-r2", recorded = at + 1000, supersedes = f.source.id,
            payload = Codec.json.encodeToString(config))
        val removed = newer.copy(id = "SYNTHETIC-profile-deleted", deleted = true, payload = "null")
        for (head in listOf(newer, removed)) {
            val unchanged = adoptedFacts.journal.entries.filterNot { it.kind == f.source.kind && it.entity == f.source.entity }
            assertTrue(Journal.validate(unchanged + f.source + head).isEmpty())
            val after = AmbitionAdoption.facts(pack, unchanged + head, at + 1000)
            assertEquals(chosenGoal, after.journal.input.goals.single())
            assertTrue(runCatching { AmbitionProtocols.selections(chosenGoal, after) }.isFailure)
            assertFalse(PathMethods.inputsAdmitted(method, after))
            val stale = PathMethods.evaluate(listOf(f.requirement), after).single()
            assertNull(stale.method); assertTrue(stale.plans.isEmpty())
            val project = CheminProjector.project(spec, after, mapOf(f.requirement.id to f.requirement.selection))
            assertTrue(project.sessions.isEmpty())
            assertEquals("SYNTHETIC-profile-r1", f.requirement.selection.conditions["declaration_revision"])
        }
    }

    @Test fun customOrderKeepsRecoveryPainAndTheWholeSolverBudgetAsRefusals() {
        val charged = fixture(listOf("run", "farmer", "run"))
        assertTrue(CoachRecovery.review(pack, charged.facts.journal.input.copy(goals = listOf(charged.solverGoal)), charged.solverGoal, at).blocksHardWork)
        assertNull(direct(charged, listOf("run", "farmer", "run")).plan)
        assertTrue(offer(charged).plans.isEmpty())
        assertTrue(offer(charged).blockersFr.any { it.contains("reprise") })
        val pain = Pain("SYNTHETIC-pain", "genou", "left", 4, at - 1000, "SYNTHETIC déclaré", setOf("no_run"))
        val painful = fixture(extra = listOf(Entry("SYNTHETIC-pain-head", pain.id, "pain", pain.at, pain.at, "UTC", Codec.json.encodeToString(pain))))
        assertNull(direct(painful, custom).plan)
        assertTrue(offer(painful).plans.isEmpty())
        val tooShort = fixture(budget = 5)
        val full = requireNotNull(direct(tooShort, custom).plan)
        assertTrue(Coach.estimateMinutes(full) > 5)
        val rejected = offer(tooShort)
        assertTrue(rejected.plans.isEmpty()); assertTrue(rejected.blockersFr.any { it.contains("plan entier") })
        assertEquals(full, direct(tooShort, custom).plan)
    }

    @Test fun unsupportedSkiErgIsARealRefusalRatherThanAnAllowedCustomSequence() {
        val f = fixture()
        val unsupported = listOf("run", "skierg", "run")
        assertTrue(runCatching { fixture(unsupported) }.isFailure)
        val result = direct(f, unsupported)
        assertNull(result.plan)
        assertTrue(result.blockers.any { it.contains("n’est pas prise en charge") })
        val bad = f.requirement.copy(selection = f.requirement.selection.copy(conditions = f.requirement.selection.conditions + ("sequence" to unsupported.joinToString("→"))))
        val refused = PathMethods.evaluate(listOf(bad), f.facts).single()
        assertNull(refused.method); assertTrue(refused.plans.isEmpty())
    }

    @Test fun aRealHeldV1RemainsReadableAndRequiresVoluntaryMethodV2Adoption() {
        val text = requireNotNull(javaClass.getResourceAsStream("/chemin/hyrox-held-v1.json"))
            .bufferedReader().use { it.readText() }
        val data = Codec.json.parseToJsonElement(text).jsonObject
        val held = Codec.json.decodeFromJsonElement(HeldAmbitionPath.serializer(), data.getValue("held"))
        val heads = data.getValue("heads").jsonArray.map { Codec.json.decodeFromJsonElement(Entry.serializer(), it) }
        val old = HeldPathCodec.readProject(held)
        assertTrue(old.sessions.isNotEmpty())
        assertTrue(old.sessions.all { it.methodVersion == "d35-c5-declarations-v1" })
        val frozen = Codec.json.encodeToString(held)
        val before = HeldPathCodec.readBefore(held, heads)
        val facts = AmbitionAdoption.facts(pack, heads, data.getValue("at").jsonPrimitive.long)
        assertEquals(before, facts.journal)
        val goal = facts.journal.input.goals.single()
        // The frozen v1 document keeps its old catalogue fingerprint. A current-pack
        // declaration must be explicitly reviewed; no historical source is silently relabelled.
        assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.selections(goal, facts) }
        assertEquals(old, HeldPathCodec.readProject(held))
        assertEquals(frozen, Codec.json.encodeToString(held))
        val oldSource = heads.single { it.kind == D35CanonicalDeclarations.CONFIGURATION_KIND }
        val oldDeclaration = Codec.json.decodeFromString<AmbitionConfiguration>(oldSource.payload)
        val oldChoice = oldDeclaration.choices.single()
        val reviewedDeclaration = AmbitionDeclarationDrafts.configure(oldDeclaration.phrase, D35CanonicalDeclarations.HYROX,
            oldChoice.conditions.filterKeys { it != "scope_id" }.mapValues { requireNotNull(it.value) }, pack,
            oldChoice.requirementId)
        val reviewedSource = oldSource.copy(id = "SYNTHETIC-profile-reviewed-current-pack", recorded = at + 1,
            supersedes = oldSource.id, payload = Codec.json.encodeToString(reviewedDeclaration))
        val reference = requireNotNull(goal.ambitionConfiguration).choices.single().declarationRef!!
        val reviewedConfiguration = AmbitionProtocols.configure(goal.name, pack, listOf(AmbitionProtocolChoice(
            "a0/skill.hybrid_transitions", declarationRef = reference.copy(revision = reviewedSource.id))))
        val reviewedGoal = goal.copy(ambitionConfiguration = reviewedConfiguration)
        val oldGoal = heads.single { it.kind == "goal" && it.entity == goal.id }
        val reviewedGoalHead = oldGoal.copy(id = "SYNTHETIC-goal-reviewed-current-pack", recorded = at + 2,
            supersedes = oldGoal.id, payload = Codec.json.encodeToString(reviewedGoal))
        val reviewedHeads = heads.filterNot { it.id == oldSource.id || it.id == oldGoal.id } + reviewedSource + reviewedGoalHead
        val current = AmbitionAdoption.facts(pack, reviewedHeads, at + 3)
        val selections = AmbitionProtocols.selections(reviewedGoal, current)
        val fresh = CheminProjector.project(old.ambitions, current, selections)
        assertTrue(fresh.reasonsFr.toString(), fresh.sessions.isNotEmpty())
        assertTrue(fresh.sessions.all { it.methodVersion == D35CanonicalDeclarations.HYROX_VERSION })
        assertNotEquals(old.sessions.first().plan, fresh.sessions.first().plan)
        assertTrue(PathPrescriptionCritic.violations(old, current).isNotEmpty())
        val assessment = PathRevisionEngine.assess(old, before, current, selections)
        assertEquals(assessment.reasonsFr.toString(), PathRevisionKind.RECOMPOSE, assessment.kind)
        val proposal = requireNotNull(assessment.proposal) { assessment.criticFindings.toString() }
        assertEquals(old, proposal.current)
        assertTrue(proposal.needsConfirmation)
        assertFalse(proposal.writes); assertFalse(assessment.writes)
        assertTrue(requireNotNull(proposal.recomposed).sessions.all { it.methodVersion == D35CanonicalDeclarations.HYROX_VERSION })
        assertEquals(old, HeldPathCodec.readProject(held))
        assertEquals(frozen, Codec.json.encodeToString(held))
        assertEquals("1", selections.values.single { it.scopeId == D35CanonicalDeclarations.HYROX }.conditions["declaration_version"])
    }
}
