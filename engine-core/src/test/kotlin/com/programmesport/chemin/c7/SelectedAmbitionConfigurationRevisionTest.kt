package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SelectedAmbitionConfigurationRevisionTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val spec = AmbitionUnderstanding.understand("Préparer mon enchaînement HYROX personnel")
    private val settings = Settings(timeZoneId = "UTC", easyPace = 390, coachMaxMinutes = 180,
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))
    private val baseRows get() = listOf(Entry("SYNTHETIC-settings", "preferences", "settings", now - 1000, now - 1000, "UTC",
        Codec.json.encodeToString(settings))) + pack.equipment.map { e -> Entry("SYNTHETIC-${e.id}", e.id, "equipment", now - 1000,
            now - 1000, "UTC", Codec.json.encodeToString(e.copy(confirmed = true))) }
    private data class Fixture(val source: Entry, val goal: Goal, val goalHead: Entry, val before: PathFacts,
        val held: PathProject, val selections: Map<String, CapacitySelection>)
    private fun fixture(): Fixture {
        val f = AmbitionAdoption.facts(pack, baseRows, now)
        val solverGoal = Goal("SYNTHETIC-seed", "SYNTHETIC · chaîne personnelle", null, "free", null, "", 1.0,
            null, GoalStatus.ACTIVE, now - 1000, now - 1000)
        val direct = HyroxPrograms.build(pack, f.journal.input.copy(goals = listOf(solverGoal)), now, solverGoal.id)
        assertNotNull(direct.blockers.toString(), direct.plan)
        val sequence = HyroxChain.of(direct.plan!!).phases.mapNotNull { it.exerciseId }.joinToString("→")
        val profile = AmbitionDeclarationDrafts.configure("SYNTHETIC · chaîne choisie", D35CanonicalDeclarations.HYROX,
            mapOf("sequence" to sequence), pack, "source-choice")
        val source = Entry("SYNTHETIC-source-r1", "SYNTHETIC-source", D35CanonicalDeclarations.CONFIGURATION_KIND,
            now - 1000, now - 1000, "UTC", Codec.json.encodeToString(profile))
        val raw = AmbitionAdoption.facts(pack, baseRows + source, now)
        val req = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == "skill.hybrid_transitions" }
        val option = D35CanonicalDeclarations.options(req, raw).single()
        val selections = mapOf(req.id to option.selection)
        val provisional = CheminProjector.project(spec, raw, selections)
        val reference = AmbitionDeclarationReference("AMBITION_CONFIGURATION", source.entity, source.id, 1, "source-choice")
        val config = AmbitionProtocols.configure(spec.phrase, pack, listOf(AmbitionProtocolChoice(req.id, declarationRef = reference)))
        val goal = AmbitionAdoption.goal(provisional, 0, now).copy(ambitionConfiguration = config)
        val goalHead = Entry("SYNTHETIC-owning-goal", goal.id, "goal", now, now, "UTC", Codec.json.encodeToString(goal))
        val before = AmbitionAdoption.facts(pack, baseRows + source + goalHead, now)
        val held = CheminProjector.project(spec, before, selections)
        assertTrue(held.reasonsFr.toString(), held.sessions.isNotEmpty())
        assertTrue(held.sessions.all { c -> c.sources.any { it.kind == source.kind && it.revision == source.id } })
        return Fixture(source, goal, goalHead, before, held, selections)
    }
    private fun changed(f: Fixture, source: Entry, goalHead: Entry = f.goalHead) =
        AmbitionAdoption.facts(pack, baseRows + source + goalHead, now + 1000)

    @Test fun amendedOrDeletedSelectedSourceIsUnavailableWithTheOldGoalReferenceUnchanged() {
        val f = fixture()
        val config = Codec.json.decodeFromString<AmbitionConfiguration>(f.source.payload)
        val variants = listOf(f.source.copy(id = "SYNTHETIC-source-r2", supersedes = f.source.id, recorded = now + 1000,
            payload = Codec.json.encodeToString(config.copy(phrase = "SYNTHETIC · nom amendé"))),
            f.source.copy(id = "SYNTHETIC-source-deleted", supersedes = f.source.id, recorded = now + 1000, deleted = true, payload = ""))
        variants.forEach { head ->
            val after = changed(f, head)
            assertEquals(f.goal, after.journal.input.goals.single())
            // Fail closed for every offer bound to the selected source; a source-independent measurement
            // preparation (grip, 575186f9c) may stay available but never cites the changed source.
            assertTrue(PathMethods.evaluate(f.held.requirements, after).all { offer ->
                offer.method == null && offer.plans.isEmpty() || offer.sources.none { it.kind == f.source.kind } })
            val assessment = PathRevisionEngine.assess(f.held, f.before.journal, after, f.selections)
            assertEquals("Une référence choisie invalide ne peut pas rester STABLE.", PathRevisionKind.UNAVAILABLE, assessment.kind)
            assertNull(assessment.proposal)
            assertNotEquals(JournalFingerprint.of(f.before.journal), JournalFingerprint.of(after.journal))
            val cause = RevisionFactsReader.read(pack, f.before.journal, after.journal, listOf(spec), listOf(spec), after.at)
                .changes.single { it.kind == RevisionChangeKind.SOURCE_BECAME_UNKNOWN }
            assertEquals(head.id, cause.references.single().revision)
            assertEquals(head.entity, cause.references.single().id)
            assertEquals(head.recorded, cause.at)
        }
    }

    @Test fun anUnselectedMatchingProfileStaysNeutralEvenWhenAnotherProfileIsSelected() {
        val f = fixture()
        val unused = f.source.copy(id = "SYNTHETIC-unselected-head", entity = "SYNTHETIC-unselected-profile")
        val after = AmbitionAdoption.facts(pack, baseRows + f.source + unused + f.goalHead, now)
        assertEquals(JournalFingerprint.of(f.before.journal), JournalFingerprint.of(after.journal))
        assertEquals(f.held.sessions, CheminProjector.project(spec, after, f.selections).sessions)
        assertEquals(PathRevisionKind.STABLE, PathRevisionEngine.assess(f.held, f.before.journal, after, f.selections).kind)
    }

    @Test fun aNewExactReferenceRequiresAnExplicitGoalConfigurationChange() {
        val f = fixture()
        val next = f.source.copy(id = "SYNTHETIC-source-r2", supersedes = f.source.id, recorded = now + 1000)
        val old = f.goal.ambitionConfiguration!!
        val choice = old.choices.single()
        val updated = f.goal.copy(ambitionConfiguration = old.copy(choices = listOf(choice.copy(
            declarationRef = choice.declarationRef!!.copy(revision = next.id)))))
        val newGoalHead = f.goalHead.copy(id = "SYNTHETIC-goal-explicit-choice", supersedes = f.goalHead.id,
            recorded = now + 1000, payload = Codec.json.encodeToString(updated))
        val after = changed(f, next, newGoalHead)
        val selections = AmbitionProtocols.selections(updated, after)
        val assessment = PathRevisionEngine.assess(f.held, f.before.journal, after, selections)
        assertEquals(PathRevisionKind.RECOMPOSE, assessment.kind)
        val fresh = requireNotNull(assessment.proposal?.recomposed)
        assertTrue(fresh.sessions.isNotEmpty())
        assertTrue(fresh.sessions.all { c -> c.sources.any { it.kind == next.kind && it.revision == next.id } })
        assertEquals(next.id, updated.ambitionConfiguration!!.choices.single().declarationRef!!.revision)
        assertEquals(f.source.id, f.goal.ambitionConfiguration!!.choices.single().declarationRef!!.revision)
    }
}
