package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c4.composition.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Synthetic canonical facts, actual C2/C3/C4 solvers and P4 replay. No provider or Health read. */
class D37PracticeProjectionTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
    private val running = AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes.")
    private val night = AmbitionUnderstanding.understand("Je veux courir un trail de nuit.")
    private fun entry(kind: String, id: String, payload: String, revision: String = "head-$id") =
        Entry(revision, id, kind, now, now, "UTC", payload)
    private fun heads(): List<Entry> {
        val p = pack.tests.single { it.id == "run_10k" }
        val test = TestResult("SYNTHETIC-reference", p.id, 3600.0, now - 172800000, true, true,
            context = "standardized", version = p.version, attempt = "SYNTHETIC-reference",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
        val easy = Activity("SYNTHETIC-easy", "run", now - 345600000, "UTC", duration = 2700,
            distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "synthetic", at = now - 345600000)))
        return listOf(entry("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390,
            timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59")))),
            entry("test", test.id, Codec.json.encodeToString(test)), entry("activity", easy.id, Codec.json.encodeToString(easy)))
    }
    private data class Fixture(val facts: PathFacts, val base: PathProject, val project: PathProject,
        val selected: PathSessionCandidate, val choice: AmbitionProtocolChoice, val goal: Goal)
    private fun fixture(goalModifiedAt: Long = now): Fixture {
        val initial = AmbitionAdoption.facts(pack, heads(), now)
        val plain = CheminProjector.project(running, initial)
        assertEquals(5, plain.sessions.size)
        val chosen = plain.sessions.firstOrNull { it.plan.id.startsWith("custom-running-easy-") }
            ?: error("Actual solver plans: ${plain.sessions.map { it.plan.id }}")
        val day = LocalDate.parse(chosen.envelope!!.civilDay)
        val sourceRequirement = CheminProjector.requirements(listOf(night), pack).singleOrNull { it.selection.capacityId == "terrain.night" }
            ?: error("Actual C2 requirements: ${night.capacities}")
        val request = NightRehearsal.Request(day.atTime(20, 17).toInstant(ZoneOffset.UTC).toEpochMilli(), "UTC",
            "SYNTHETIC-known-route", day, true, NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN)
        val choice = D37PracticeDeclaration.nightChoice(sourceRequirement.id, chosen, request, now)
        val goal = AmbitionAdoption.goal(CheminProjector.project(night, initial), 0, now).copy(modified = goalModifiedAt,
            ambitionConfiguration = AmbitionConfiguration(night.phrase, pack.version, AmbitionProtocols.packFingerprint(pack), listOf(choice)))
        val goalHead = entry("goal", goal.id, Codec.json.encodeToString(goal)).copy(recorded = goalModifiedAt)
        val facts = AmbitionAdoption.facts(pack, heads() + goalHead, goalModifiedAt).copy(practiceRuntime =
            D37PracticeRuntime("SYNTHETIC-live-privacy", goalModifiedAt, D37PracticeRuntime.Mode.NOT_READ))
        val selection = D37PracticeDeclaration.selection(goalHead, goal, choice)!!
        val selected = mapOf("a1/terrain.night" to selection)
        val requirements = CheminProjector.requirements(listOf(running, night), pack, selected)
        val projected = CheminProjector.project(listOf(running, night), facts, selected)
        val capacities = projected.capacities
        val base = PathComposer.compose(listOf(running, night), requirements, facts, capacities,
            PathMethods.evaluate(requirements, facts), applyDeclaredPractices = false)
        return Fixture(facts, base, projected, chosen, choice, goal)
    }

    @Test fun postpassChangesOneOfFiveExistingCandidatesAndCriticRejectsFiveCopies() {
        val f = fixture()
        assertEquals(5, f.base.sessions.size)
        assertEquals(1, f.project.sessions.zip(f.base.sessions).count { it.first != it.second })
        val applied = f.project.sessions.single { it.plan.steps.any { s -> s.id.startsWith(D37PracticeHistory.NIGHT) } }
        val original = f.base.sessions.single { it.id == applied.id }
        assertEquals(original.envelope, applied.envelope)
        assertEquals(original.plan.steps.map { it.seconds }, applied.plan.steps.map { it.seconds })
        assertEquals(Coach.estimateMinutes(original.plan), Coach.estimateMinutes(applied.plan))
        assertTrue(PathPrescriptionCritic.violations(f.project, f.facts).toString(), PathPrescriptionCritic.violations(f.project, f.facts).isEmpty())
        val forged = f.project.copy(sessions = f.project.sessions.map { it.copy(plan = applied.plan) })
        assertTrue(PathPrescriptionCritic.violations(forged, f.facts).isNotEmpty())
        assertFalse(f.project.writes)
    }

    @Test fun missingExpiredAndRemovedCanonicalDeclarationCannotReplayThePractice() {
        val f = fixture()
        val altered = listOf(f.facts.copy(journal = f.facts.journal.copy(entries = f.facts.journal.entries.filterNot { it.kind == "goal" })),
            f.facts.copy(at = f.choice.conditions.getValue("start_at")!!.toLong() + 1,
                practiceRuntime = f.facts.practiceRuntime!!.copy(checkedAt = f.choice.conditions.getValue("start_at")!!.toLong() + 1)),
            f.facts.copy(journal = f.facts.journal.copy(entries = f.facts.journal.entries.map { if (it.kind == "goal") it.copy(deleted = true) else it })))
        altered.forEach { facts ->
            assertTrue(D37PracticeProjection.placementBlockers(f.project.sessions.first(), facts,
                f.choice.conditions.getValue("start_at")!!.toLong()).isNotEmpty())
            assertTrue(D37PracticeProjection.project(f.base, facts).sessions.none { c -> c.plan.steps.any { it.id.startsWith(D37PracticeHistory.NIGHT) } })
        }
    }

    @Test fun unreadSleepStaysUnknownAndRevocationOrClockChangeBlocksP4() {
        val f = fixture()
        val applied = f.project.sessions.single { it.plan.steps.any { s -> s.id.startsWith(D37PracticeHistory.NIGHT) } }
        val start = f.choice.conditions.getValue("start_at")!!.toLong()
        assertTrue(D37PracticeProjection.placementBlockers(applied, f.facts, start).isEmpty())
        assertTrue(f.project.limitsFr.any { "inconnu" in it })
        val changed = f.facts.copy(practiceRuntime = f.facts.practiceRuntime!!.copy(livePrivacyRevision = "SYNTHETIC-revoked"))
        assertTrue(D37PracticeProjection.placementBlockers(applied, changed, start).isNotEmpty())
        assertTrue(D37PracticeProjection.placementBlockers(applied, f.facts.copy(practiceRuntime = null), start).isNotEmpty())
        assertTrue(D37PracticeProjection.placementBlockers(applied, f.facts, start + 60000).isNotEmpty())
        val choice = PathPlacement.Choice(LocalDate.parse(applied.envelope!!.civilDay), LocalTime.of(20, 17), "UTC", now)
        val ready = PathPlacement.prepare(f.project, f.facts, applied.id, choice, f.facts.journal.entries.map { it.id })
        assertTrue(ready.toString(), ready is PathPlacement.Result.Ready)
        assertEquals(applied.plan.steps, (ready as PathPlacement.Result.Ready).review.adoption.activities.single().targets)
        assertEquals(ActivityState.PLANNED, ready.review.adoption.activities.single().state)
        val refused = PathPlacement.prepare(f.project, changed, applied.id, choice, changed.journal.entries.map { it.id })
        assertTrue(refused is PathPlacement.Result.Rejected)
    }

    @Test fun classifiedSleepRequiresAnExistingAuthorizedOriginBeforeAnyValueIsAdmitted() {
        val f = fixture()
        val signal = D37ShortSleepSignal(now - 1000, LocalDate.of(2026, 11, 2), true, true)
        val classified = D37PracticeRuntime("SYNTHETIC-private-revision", now,
            D37PracticeRuntime.Mode.AUTHORIZED_CLASSIFICATION, "SYNTHETIC-existing-classifier",
            SourceRef("SYNTHETIC-already-read", "SYNTHETIC-source", "SYNTHETIC-r1", signal.at), signal)
        assertNotNull(classified.refusal(f.facts))
        assertNull(classified.source(f.facts))
        val authorized = f.facts.copy(journal = f.facts.journal.copy(health = HealthReadGrant.window(0, now + 1)))
        assertNull(classified.refusal(authorized))
        assertNotNull(classified.source(authorized))
        assertNotNull(classified.copy(origin = null).refusal(authorized))
        assertNotNull(classified.copy(classifierId = null).refusal(authorized))
        assertNotNull(classified.copy(sleep = signal.copy(alreadyRead = false)).refusal(authorized))
        assertNotNull(classified.copy(mode = D37PracticeRuntime.Mode.NOT_READ).refusal(authorized))
        assertNotNull(classified.copy(checkedAt = now - AmbitionAdoption.REVIEW_MILLIS - 1).refusal(authorized))
        val metadata = classified.source(authorized).toString()
        assertFalse(metadata.contains("SYNTHETIC-private-revision"))
        assertFalse(metadata.contains("SYNTHETIC-existing-classifier"))
        assertFalse(metadata.contains("SYNTHETIC-source"))
    }

    @Test fun heldPathRoundTripKeepsPracticeTargetsButDoesNotPersistTheRuntimeContext() {
        val f = fixture()
        val decision = HeldPathDecision("SYNTHETIC-decision", "SYNTHETIC-proposal", PathDecision.ADOPT, now,
            "SYNTHETIC-facts", AmbitionProtocols.packFingerprint(pack), "Fixture d’adoption volontaire.")
        val held = HeldPathCodec.capture(f.project, f.facts.journal, pack, now, decision)
        assertEquals(f.project, HeldPathCodec.readProject(held))
        assertEquals(f.facts.journal, HeldPathCodec.readBefore(held, f.facts.journal.entries))
        val encoded = Codec.json.encodeToString(held)
        assertFalse(encoded.contains("SYNTHETIC-live-privacy"))
        assertFalse(encoded.contains("livePrivacyRevision"))
        assertFalse(encoded.contains("NOT_READ"))
    }

    @Test fun realPreparationClockAndSubsequentMetadataHeadDoNotInvalidateUnchangedConfirmedConditions() {
        val f = fixture(goalModifiedAt = now + 17)
        assertEquals(1, f.project.sessions.count { c -> c.plan.steps.any { it.id.startsWith(D37PracticeHistory.NIGHT) } })
        val newHead = f.facts.journal.entries.single { it.kind == "goal" }.copy(id = "SYNTHETIC-real-metadata-head", recorded = now + 30)
        val refreshed = AmbitionAdoption.facts(pack, f.facts.journal.entries.map { if (it.kind == "goal") newHead else it }, now + 30)
            .copy(practiceRuntime = f.facts.practiceRuntime!!.copy(checkedAt = now + 30))
        val selection = D37PracticeDeclaration.selection(newHead, f.goal, f.choice)!!
        val current = CheminProjector.project(listOf(running, night), refreshed, mapOf("a1/terrain.night" to selection))
        val applied = current.sessions.single { c -> c.plan.steps.any { it.id.startsWith(D37PracticeHistory.NIGHT) } }
        assertTrue(applied.sources.any { it.kind == "goal" && it.revision == newHead.id })
        assertEquals(newHead.recorded, applied.sources.single { it.kind == "goal" }.at)
        assertEquals(now.toString(), f.choice.conditions["confirmed_at"])
        assertFalse(applied.sources.any { it.kind == "goal" && it.revision != newHead.id })
        // An ephemeral P4 review window is not the validity policy of the persisted voluntary conditions.
        val laterAt = now + AmbitionAdoption.REVIEW_MILLIS + 1
        val later = AmbitionAdoption.facts(pack, refreshed.journal.entries, laterAt).copy(practiceRuntime =
            refreshed.practiceRuntime!!.copy(checkedAt = laterAt))
        val stillChosen = CheminProjector.project(listOf(running, night), later, mapOf("a1/terrain.night" to selection))
        assertEquals(1, stillChosen.sessions.count { c -> c.plan.steps.any { it.id.startsWith(D37PracticeHistory.NIGHT) } })
    }

    @Test fun oneCanonicalCompositeGoalKeepsItsExistingEasyCandidateThroughActualP4Replay() {
        val spec = AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes et réussir un trail de nuit.")
        val initial = AmbitionAdoption.facts(pack, heads(), now)
        val base = CheminProjector.project(spec, initial)
        val candidate = base.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val raw = CheminProjector.requirements(listOf(spec), pack).single { it.selection.capacityId == "terrain.night" }
        val day = LocalDate.parse(candidate.envelope!!.civilDay)
        val request = NightRehearsal.Request(day.atTime(20, 17).toInstant(ZoneOffset.UTC).toEpochMilli(), "UTC",
            "SYNTHETIC-known-loop", day, true, NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN)
        val choice = D37PracticeDeclaration.nightChoice(raw.id, candidate, request, now)
        val goal = AmbitionAdoption.goal(base, 0, now).copy(ambitionConfiguration =
            AmbitionConfiguration(spec.phrase, pack.version, AmbitionProtocols.packFingerprint(pack), listOf(choice)))
        val head = entry("goal", goal.id, Codec.json.encodeToString(goal))
        val facts = AmbitionAdoption.facts(pack, heads() + head, now).copy(practiceRuntime =
            D37PracticeRuntime("SYNTHETIC-live-privacy", now, D37PracticeRuntime.Mode.NOT_READ))
        val project = CheminProjector.project(spec, facts, mapOf(raw.id to D37PracticeDeclaration.selection(head, goal, choice)!!))
        assertEquals(1, project.ambitions.size)
        val applied = project.sessions.single { it.plan.steps.any { s -> s.id.startsWith(D37PracticeHistory.NIGHT) } }
        assertEquals(candidate.id, applied.id)
        assertEquals(candidate.envelope, applied.envelope)
        val ready = PathPlacement.prepare(project, facts, applied.id,
            PathPlacement.Choice(day, LocalTime.of(20, 17), "UTC", now), facts.journal.entries.map { it.id })
        assertTrue(ready.toString(), ready is PathPlacement.Result.Ready)
        assertEquals(applied.plan.steps, (ready as PathPlacement.Result.Ready).review.adoption.activities.single().targets)
        val words = D37PracticeDeclaration.describeChoice(choice)!!
        assertTrue(words.contains("Fatigue déclarée : inconnue"))
        listOf("scope_id", "candidate_id", "base_hash", "confirmed_at").forEach { assertFalse(words.contains(it)) }
        val bridge = { _: Goal, fresh: PathFacts ->
            val currentHead = fresh.journal.entries.single { it.kind == "goal" && it.entity == goal.id }
            mapOf(raw.id to D37PracticeDeclaration.selection(currentHead, goal, choice)!!)
        }
        assertTrue(D37PracticeProjection.replayPlacement(ready.review, facts, facts.journal.entries.map { it.id }, bridge).isEmpty())
        val revoked = facts.copy(practiceRuntime = facts.practiceRuntime!!.copy(livePrivacyRevision = "SYNTHETIC-revoked-after-preview"))
        assertTrue(D37PracticeProjection.replayPlacement(ready.review, revoked, revoked.journal.entries.map { it.id }, bridge).isNotEmpty())
        assertTrue(D37PracticeProjection.replayPlacement(ready.review, facts.copy(practiceRuntime = null), facts.journal.entries.map { it.id }, bridge).isNotEmpty())
    }

    @Test fun aDraftCannotBorrowTheExistingGoalHeadToLookLikeACanonicalDeclaration() {
        val f = fixture()
        val head = f.facts.journal.entries.single { it.kind == "goal" && it.entity == f.goal.id }
        assertNotNull(D37PracticeDeclaration.selection(head, f.goal, f.choice))
        val pending = f.choice.copy(conditions = f.choice.conditions + ("route_id" to "SYNTHETIC-draft-only"))
        assertNull(D37PracticeDeclaration.selection(head, f.goal, pending))
        val goalAfter = f.goal.copy(ambitionConfiguration = f.goal.ambitionConfiguration!!.copy(choices = listOf(pending)))
        assertNull(D37PracticeDeclaration.selection(head, goalAfter, pending))
        val before = f.goal.copy(ambitionConfiguration = null)
        val beforeHead = head.copy(payload = Codec.json.encodeToString(before))
        assertNull(D37PracticeDeclaration.selection(beforeHead, f.goal, f.choice))
    }

    @Test fun preP4BindingRejectsAnotherCapacityOrRequirementAndNeverDropsFacets() {
        val f = fixture()
        val raw = CheminProjector.requirements(listOf(night), pack).single { it.id == f.choice.requirementId }
        assertTrue(D37PracticeDeclaration.validChoice(raw, f.choice))
        assertFalse(D37PracticeDeclaration.validChoice(raw.copy(id = "SYNTHETIC-other-requirement"), f.choice))
        assertFalse(D37PracticeDeclaration.validChoice(raw.copy(selection = CapacitySelection("muscle.pull_strength")), f.choice))
        assertFalse(D37PracticeDeclaration.validChoice(raw.copy(selection = raw.selection.copy(facets = mapOf("modality" to "trail"))), f.choice))
        // Only validation: the new draft still cannot borrow a prior real Goal head.
        val pending = f.choice.copy(conditions = f.choice.conditions + ("route_id" to "SYNTHETIC-pending-route"))
        assertTrue(D37PracticeDeclaration.validChoice(raw, pending))
        val head = f.facts.journal.entries.single { it.kind == "goal" }
        assertNull(D37PracticeDeclaration.selection(head, f.goal, pending))
    }
}
