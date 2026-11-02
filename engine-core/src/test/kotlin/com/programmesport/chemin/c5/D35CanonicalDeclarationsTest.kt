package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c4.reception.PathStructureCritic
import com.programmesport.chemin.c6.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class D35CanonicalDeclarationsTest {
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val phrase = "Préparer mon enchaînement HYROX personnel"
    private val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 180,
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))
    private val goal = Goal("declared-goal", "Enchaînement personnel confirmé", null, "free", null, "", 1.0,
        null, GoalStatus.ACTIVE, at - 1000, at - 1000)
    private fun <T> entry(kind: String, id: String, value: T, encode: (T) -> String) =
        Entry("revision-$id", id, kind, at - 1000, at - 1000, "UTC", encode(value))
    private fun baseEntries(): List<Entry> = listOf(entry("settings", "settings", settings) { Codec.json.encodeToString(it) }) +
        pack.equipment.map { e -> entry("equipment", e.id, e.copy(confirmed = true)) { Codec.json.encodeToString(it) } }
    private fun baseInput() = AmbitionAdoption.facts(pack, baseEntries(), at).journal.input.copy(goals = listOf(goal))
    private fun raw(scope: String, id: String = "r-$scope"): PathRequirement {
        val d = D35CanonicalDeclarations.definitions.single { it.scopeId == scope }
        return PathRequirement(id, 0, CapacitySelection(d.capacityId), null, RequirementImportance.DETERMINING, "Déclaration explicite")
    }
    private fun selected(scope: String, fields: Map<String, String>, req: PathRequirement = raw(scope), goalId: String = goal.id): Pair<PathRequirement, PathFacts> {
        val source = goal.copy(id = goalId, ambitionConfiguration = AmbitionConfiguration(phrase, pack.version,
            AmbitionProtocols.packFingerprint(pack), listOf(AmbitionProtocolChoice(req.id, conditions = fields + ("scope_id" to scope)))))
        val e = entry("goal", source.id, source) { Codec.json.encodeToString(it) }
        val facts = AmbitionAdoption.facts(pack, baseEntries() + e, at)
        val options = D35CanonicalDeclarations.options(req, facts).filter { it.selection.scopeId == scope }
        assertEquals(1, options.size)
        return req.copy(selection = options.single().selection) to facts
    }
    private fun offer(r: PathRequirement, f: PathFacts) = PathMethods.evaluate(listOf(r), f).single()
    private fun chainFields(): Map<String, String> {
        val direct = HyroxPrograms.build(pack, baseInput(), at, goal.id)
        assertNotNull(direct.blockers.toString(), direct.plan)
        return mapOf("sequence" to HyroxChain.of(direct.plan!!).phases.mapNotNull { it.exerciseId }.joinToString("→"))
    }

    @Test fun personalChainUsesHyroxPrograms() {
        val (r, f) = selected(D35CanonicalDeclarations.HYROX, chainFields())
        val o = offer(r, f)
        val direct = HyroxPrograms.build(pack, f.journal.input, at, goal.id)
        assertEquals(o.blockersFr.toString(), listOf(direct.plan), o.plans)
        assertEquals(1, o.plans.size); assertTrue(o.blockersFr.isEmpty())
        assertNull(o.goal!!.quality); assertEquals(goal.id, o.goal!!.id)
        assertEquals(MethodBasis.CANONICAL_DECLARATION, o.method!!.basis)
        assertEquals(CanonicalDeclarationKind.AMBITION_CONFIGURATION, o.method!!.declarationKind)
        assertTrue(o.method!!.protocolIds.isEmpty()); assertTrue(f.journal.tests.isEmpty())
        assertTrue(o.sources.any { it.kind == "goal" && it.id == goal.id && it.revision == "revision-${goal.id}" })
        assertTrue(PathMethods.inputsAdmitted(o.method!!, f)); assertTrue(o.declarationCriteriaFr.isNotEmpty())
        val wrong = r.selection.conditions + ("sequence" to "run→burpee→run")
        val bad = r.copy(selection = r.selection.copy(conditions = wrong))
        assertTrue(offer(bad, f).plans.isEmpty())
    }

    @Test fun personalBrickPreservesDeclaredSequence() {
        for (sequence in listOf("bike→run", "swim→bike", "run→bike")) {
            val (r, f) = selected(D35CanonicalDeclarations.BRICK, mapOf("sequence" to sequence))
            val o = offer(r, f)
            val direct = BrickPrograms.build(pack, f.journal.input, at, goal.id, BrickPrograms.Kind.CUSTOM, sequence.split('→'))
            assertEquals(o.blockersFr.toString(), listOf(direct.plan), o.plans)
            assertEquals(1, o.plans.size); assertTrue(o.blockersFr.isEmpty())
            assertEquals(sequence.split('→'), direct.session!!.phases.map { it.discipline })
            assertTrue(o.sources.none { it.kind == "test" })
        }
    }

    @Test fun burpeeStationPreservesExactRepetitions() {
        val plan = HyroxPrograms.build(pack, baseInput(), at, goal.id).plan!!
        val reps = plan.steps.filter { it.block == Block.MAIN && it.exercise == "burpee" }.sumOf { it.reps!! * it.sets }
        val (r, f) = selected(D35CanonicalDeclarations.BURPEE, mapOf("repetitions" to reps.toString()))
        val o = offer(r, f)
        assertEquals(listOf(plan), o.plans); assertTrue(o.blockersFr.isEmpty())
        val (wrong, changed) = selected(D35CanonicalDeclarations.BURPEE, mapOf("repetitions" to (reps + 1).toString()))
        assertTrue(offer(wrong, changed).plans.isEmpty()) // The adapter never edits the solver dose to satisfy a declaration.
        for (station in listOf("sled_push", "sled_pull", "wall_ball", "rower", "farmer", "walking_lunge", "skierg")) {
            val missing = r.copy(selection = r.selection.copy(scopeId = "muscle.strength_endurance:hybrid_station_$station"))
            val absent = offer(missing, f)
            assertEquals(PathSeal.OUT_OF_SCOPE, absent.seal); assertTrue(absent.plans.isEmpty())
        }
    }

    @Test fun swimSchoolSupervisedScope() {
        val fields = mapOf("autonomous" to "true", "supervised" to "true", "pool_length_m" to "25", "swim_focus" to "BREATHING")
        val (r, f) = selected(D35CanonicalDeclarations.SCHOOL, fields)
        val o = offer(r, f)
        val base = MultisportOnDemand.build(pack, f.journal.input, at, SessionKind.SWIM, 180).plan!!
        val direct = SwimSchool.prepare(base, WorkoutGuidedPart("canonical-declaration", WorkoutGuidedSport.SWIM, 180,
            swimFocus = "BREATHING", poolLengthM = 25.0), pack, true)
        assertEquals(o.blockersFr.toString(), listOf(direct), o.plans)
        assertEquals(PathSeal.ACCOMPANIED, o.seal)
        assertTrue(o.measurementsFr.contains(AquaticLearning.SAFETY))
        val lesson = AquaticLesson("real-lesson", AquaticSkill.FLOATING, at - 1000, "Travailler le retour debout", teacherPlanned = true)
        assertTrue(AquaticLearning.valid(lesson))
        val e = entry(AquaticLearning.KIND, lesson.id, lesson) { Codec.json.encodeToString(it) }
        val facts = AmbitionAdoption.facts(pack, baseEntries() + e, at)
        val req = raw(D35CanonicalDeclarations.LEARNING)
        val option = D35CanonicalDeclarations.options(req, facts).single()
        val guide = offer(req.copy(selection = option.selection), facts)
        assertEquals(PathSeal.ACCOMPANIED, guide.seal); assertTrue(guide.plans.isEmpty())
        assertTrue(guide.blockersFr.isEmpty()); assertTrue(guide.measurementsFr.contains(AquaticLearning.guides.getValue(lesson.skill).instruction))
        assertEquals(AquaticLearning.KIND, guide.sources.single().kind)
        val unsupervised = facts.copy(journal = facts.journal.copy(entries = facts.journal.entries.map { head ->
            if (head.kind == AquaticLearning.KIND) head.copy(payload = Codec.json.encodeToString(lesson.copy(teacherPlanned = false))) else head }))
        assertTrue(D35CanonicalDeclarations.options(req, unsupervised).isEmpty())
        assertTrue(offer(req.copy(selection = option.selection), unsupervised).plans.isEmpty())
    }

    @Test fun revisionsVersionsPackAndDuplicateHeadsFailClosedWithoutChoosingAnotherSource() {
        val (r, f) = selected(D35CanonicalDeclarations.HYROX, chainFields())
        val source = f.journal.entries.single { it.kind == "goal" }
        val g = Codec.json.decodeFromString<Goal>(source.payload)
        val badSources = listOf(source.copy(deleted = true, payload = ""), source.copy(id = "new-revision"),
            source.copy(payload = Codec.json.encodeToString(g.copy(status = GoalStatus.PAUSED))),
            source.copy(payload = Codec.json.encodeToString(g.copy(ambitionConfiguration = g.ambitionConfiguration!!.copy(packFingerprint = "0".repeat(64))))),
            source.copy(payload = Codec.json.encodeToString(g.copy(ambitionConfiguration = g.ambitionConfiguration!!.copy(version = 2)))))
        for (bad in badSources) {
            val changed = f.copy(journal = f.journal.copy(entries = f.journal.entries.filter { it.kind != "goal" } + bad))
            assertTrue(offer(r, changed).plans.isEmpty())
            assertFalse(PathMethods.inputsAdmitted(offer(r, f).method!!, changed))
        }
        assertTrue(offer(r, f.copy(journal = f.journal.copy(entries = f.journal.entries + source))).plans.isEmpty())
        for (conditions in listOf(r.selection.conditions - "declaration_revision", r.selection.conditions + ("declaration_version" to "2")))
            assertEquals(PathSeal.OUT_OF_SCOPE, offer(r.copy(selection = r.selection.copy(conditions = conditions)), f).seal)
        val m = offer(r, f).method!!
        assertFalse(PathMethods.admits(m.copy(basis = MethodBasis.TEST)))
        assertFalse(PathMethods.admits(m.copy(protocolIds = setOf("hang_max"))))
        assertFalse(PathMethods.admits(m.copy(declarationKind = CanonicalDeclarationKind.AQUATIC_LESSON)))
    }

    @Test fun explicitSelectionIsRequiredEvenWithOneOrSeveralActualDeclarations() {
        val fields = chainFields(); val req = raw(D35CanonicalDeclarations.HYROX)
        val (chosen, first) = selected(D35CanonicalDeclarations.HYROX, fields, req)
        val (_, second) = selected(D35CanonicalDeclarations.HYROX, fields, req, "another-goal")
        val both = first.copy(journal = first.journal.copy(entries = first.journal.entries + second.journal.entries.single { it.kind == "goal" }))
        val options = D35CanonicalDeclarations.options(req, both)
        assertEquals(2, options.size); assertEquals(setOf(goal.id, "another-goal"), options.map { it.source.id }.toSet())
        assertEquals(setOf(req.id), options.map { it.sourceRequirementId }.toSet())
        assertEquals(1, D35CanonicalDeclarations.options(req, both, setOf(goal.id)).size)
        assertTrue(offer(req, both).plans.isEmpty()); assertTrue(offer(req, first).plans.isEmpty())
        assertTrue(offer(chosen, both).plans.isNotEmpty())
        val anotherRequirement = req.copy(id = "a1/same-capacity")
        val relink = D35CanonicalDeclarations.options(anotherRequirement, first).single()
        assertEquals(req.id, relink.sourceRequirementId)
        assertTrue(offer(anotherRequirement.copy(selection = relink.selection), first).plans.isNotEmpty())
        val stale = chosen.copy(selection = chosen.selection.copy(conditions = chosen.selection.conditions + ("declaration_id" to "absent")))
        assertTrue(offer(stale, both).plans.isEmpty())
    }

    @Test fun measuredMethodsCannotBypassTestsAndRestrictionsStillApplyToDeclarations() {
        val (r, f) = selected(D35CanonicalDeclarations.HYROX, chainFields())
        val run = pack.tests.single { it.id == "run_5k" }
        val measured = PathRequirement("run", 0, CapacitySelection("energy.aerobic_base", mapOf("modality" to "run"),
            PathMethods.RUN_SCOPE, run.metric, mapOf("protocol" to run.id, "protocol_version" to run.version, "terrain" to "road")),
            null, RequirementImportance.DETERMINING, "Course")
        val method = offer(measured, f).method!!
        assertEquals(MethodBasis.TEST, method.basis); assertFalse(PathMethods.admits(method.copy(basis = MethodBasis.CANONICAL_DECLARATION)))
        assertTrue(offer(measured, f).plans.isEmpty())
        val pain = Pain("p", "genou", "gauche", 2, at - 1000, "effort", setOf("no_run"))
        assertTrue(offer(r, f.copy(journal = f.journal.copy(input = f.journal.input.copy(pain = listOf(pain))))).plans.isEmpty())
        assertTrue(offer(r, f.copy(understandingConfirmed = false)).plans.isEmpty())
        assertTrue(offer(r, f.copy(journal = f.journal.copy(input = f.journal.input.copy(settings = settings.copy(coachMaxMinutes = 1))))).plans.isEmpty())
        val registry = PathEvidenceRegistry.read()
        for (d in D35CanonicalDeclarations.definitions) {
            assertTrue(registry.scopes.getValue(d.scopeId).protocolIds.isEmpty())
            assertTrue(registry.tests.values.flatMap { it.links }.none { it.scopeId == d.scopeId })
        }
    }

    @Test fun actualC4DeclarationReplaysAndHeldPathRoundTripsWithoutMethodWireMigration() {
        val ambition = AmbitionUnderstanding.understand(phrase)
        val req = CheminProjector.requirements(listOf(ambition), pack).single { it.selection.capacityId == "skill.hybrid_transitions" }
        val (r, f) = selected(D35CanonicalDeclarations.HYROX, chainFields(), req)
        val project = CheminProjector.project(ambition, f, mapOf(r.id to r.selection))
        assertTrue(project.reasonsFr.toString(), project.sessions.isNotEmpty())
        assertTrue(PathPrescriptionCritic.violations(project, f).isEmpty())
        assertTrue(PathStructureCritic.check(project, f).isEmpty())
        val decision = HeldPathDecision("decision", "proposal", PathDecision.ADOPT, at, "baseline",
            AmbitionProtocols.packFingerprint(pack), "Choix explicite de la déclaration")
        val held = HeldPathCodec.capture(project, f.journal, pack, at, decision)
        val decoded = Codec.json.decodeFromString<HeldAmbitionPath>(Codec.json.encodeToString(held))
        assertEquals(project, HeldPathCodec.readProject(decoded))
        val restored = HeldPathCodec.readBefore(decoded, f.journal.entries)
        assertEquals(f.journal, restored)
        assertTrue(restored.tests.isEmpty())
        assertTrue(PathPrescriptionCritic.violations(project, f.copy(journal = restored)).isEmpty())
        val candidate = project.sessions.first()
        val forged = project.copy(sessions = project.sessions.map { if (it.id == candidate.id) it.copy(plan = candidate.plan.copy(name = "Forgé")) else it })
        assertTrue(PathPrescriptionCritic.violations(forged, f).isNotEmpty())
        val revised = AmbitionAdoption.facts(pack, f.journal.entries.map { e -> if (e.kind == "goal") e.copy(id = "revised-source") else e }, at)
        val conservative = CheminProjector.project(ambition, revised, mapOf(r.id to r.selection))
        assertTrue(conservative.sessions.isEmpty())
        assertEquals(PathSeal.OUT_OF_SCOPE, conservative.coverage.single { it.requirement.id == r.id }.seal)
        assertTrue(PathStructureCritic.check(conservative, revised).toString(), PathStructureCritic.check(conservative, revised).isEmpty())
        assertTrue(PathPrescriptionCritic.violations(conservative, revised).isEmpty())
    }
}
