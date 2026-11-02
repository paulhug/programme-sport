package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c7.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Synthetic facts; actual C4, held codec and fresh-placement comparator. No writer or permit is mocked. */
class D37HeldMetadataBoundaryTest {
    private val pack = ContentPack.load()
    private val at = Instant.parse("2026-11-02T00:00:00Z").toEpochMilli()
    private fun row(kind: String, id: String, payload: String) = Entry("SYNTHETIC-$id-head", id, kind, at, at, "UTC", payload)

    @Test fun writingOnlyTheHeldDocumentMustNotMakeTheUnchangedD37PrescriptionImmediatelyUnplaceable() {
        val protocol = pack.tests.single { it.id == "run_10k" }
        val result = TestResult("SYNTHETIC-reference", protocol.id, 3600.0, at - 172800000, true, true,
            context = "standardized", version = protocol.version, attempt = "SYNTHETIC-reference",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
        val easy = Activity("SYNTHETIC-easy", "run", at - 345600000, "UTC", duration = 2700,
            distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = at - 345600000)))
        val heads = listOf(row("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
            weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59")))),
            row("test", result.id, Codec.json.encodeToString(result)), row("activity", easy.id, Codec.json.encodeToString(easy)))
        val spec = AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes et réussir un trail de nuit.")
        val initial = AmbitionAdoption.facts(pack, heads, at)
        val base = CheminProjector.project(spec, initial)
        val candidate = base.sessions.first { it.plan.id.startsWith("custom-running-easy-") }
        val raw = CheminProjector.requirements(listOf(spec), pack)
        val road = raw.single { it.selection.scopeId == PathMethods.RUN_SCOPE }
        val night = raw.single { it.selection.capacityId == "terrain.night" }
        val day = LocalDate.parse(candidate.envelope!!.civilDay)
        val declared = D37PracticeDeclaration.nightChoice(night.id, candidate, NightRehearsal.Request(
            day.atTime(20, 17).toInstant(ZoneOffset.UTC).toEpochMilli(), "UTC", "SYNTHETIC-known-loop", day, true,
            NightRehearsal.Checklist(true, true, true, true), NightRehearsal.Fatigue.UNKNOWN), at)
        val baseChoice = AmbitionProtocolChoice(road.id, road.selection.conditions.getValue("protocol"),
            road.selection.conditions.getValue("protocol_version"), road.selection.conditions - setOf("protocol", "protocol_version"))
        val goal = AmbitionAdoption.goal(base, 0, at).copy(ambitionConfiguration = AmbitionConfiguration(spec.phrase,
            pack.version, AmbitionProtocols.packFingerprint(pack), listOf(baseChoice, declared)))
        val head = row("goal", goal.id, Codec.json.encodeToString(goal))
        fun facts(currentHeads: List<Entry>, now: Long) = AmbitionAdoption.facts(pack, currentHeads, now).copy(
            practiceRuntime = D37PracticeRuntime("SYNTHETIC-unchanged-health-protections", now, D37PracticeRuntime.Mode.NOT_READ))
        val before = facts(heads + head, at)
        val project = CheminProjector.project(spec, before, mapOf(road.id to road.selection,
            night.id to D37PracticeDeclaration.selection(head, goal, declared)!!))
        assertEquals(1, project.sessions.count { c -> c.plan.steps.any { it.id.startsWith("d37-night-v1/") } })
        val decision = HeldPathDecision("SYNTHETIC-decision", "SYNTHETIC-proposal", PathDecision.ADOPT, at,
            JournalFingerprint.of(before.journal), AmbitionProtocols.packFingerprint(pack), "Adoption volontaire synthétique.")
        val held = HeldPathCodec.capture(project, before.journal, pack, at, decision)
        val afterGoal = goal.copy(heldPath = held)
        val metadataHead = head.copy(id = "SYNTHETIC-adoption-metadata-head", recorded = at + 10,
            payload = Codec.json.encodeToString(afterGoal))
        val after = facts(heads + metadataHead, at + 10)
        val current = CheminProjector.project(spec, after, mapOf(road.id to road.selection,
            night.id to D37PracticeDeclaration.selection(metadataHead, afterGoal, declared)!!))
        val historical = HeldPathCodec.readBefore(held, heads + head)
        assertEquals(JournalFingerprint.of(historical), JournalFingerprint.of(after.journal))
        assertEquals(project.sessions.map { it.plan }, current.sessions.map { it.plan })
        val oldSource = project.sessions.flatMap { it.sources }.single { it.kind == "goal" }
        val freshSource = current.sessions.flatMap { it.sources }.single { it.kind == "goal" }
        assertEquals(head.id, oldSource.revision)
        assertEquals(head.recorded, oldSource.at)
        assertEquals(metadataHead.id, freshSource.revision)
        assertEquals(metadataHead.recorded, freshSource.at)
        assertEquals(project, HeldPathCodec.readProject(held))
        assertTrue(HeldPathPlacement.review(HeldPathCodec.readProject(held), historical, current, after,
            AmbitionProtocols.packFingerprint(pack)).candidates.isEmpty())
        val review = HeldPathPlacement.review(HeldPathCodec.readProject(held), historical, current, after,
            AmbitionProtocols.packFingerprint(pack), held, heads + head)
        assertTrue(review.reasonsFr.toString(), review.candidates.any { c -> c.plan.steps.any { it.id.startsWith("d37-night-v1/") } })
        assertEquals(project, HeldPathCodec.readProject(held)) // Comparison did not rewrite historical sources.
        assertTrue(HeldPathPlacement.review(HeldPathCodec.readProject(held), historical, current, after,
            AmbitionProtocols.packFingerprint(pack), held, emptyList()).candidates.isEmpty())
        val changedGoal = afterGoal.copy(modified = afterGoal.modified + 1)
        val changedFacts = facts(heads + metadataHead.copy(payload = Codec.json.encodeToString(changedGoal)), at + 10)
        val changedProject = CheminProjector.project(spec, changedFacts, mapOf(road.id to road.selection,
            night.id to D37PracticeDeclaration.selection(changedFacts.journal.entries.single { it.kind == "goal" }, changedGoal, declared)!!))
        assertTrue(HeldPathPlacement.review(HeldPathCodec.readProject(held), historical, changedProject, changedFacts,
            AmbitionProtocols.packFingerprint(pack), held, heads + head).candidates.isEmpty())
        val differentHeld = afterGoal.copy(heldPath = held.copy(lastDecision = held.lastDecision.copy(whyFr = "Autre décision")))
        val differentHeldFacts = facts(heads + metadataHead.copy(payload = Codec.json.encodeToString(differentHeld)), at + 10)
        assertTrue(HeldPathPlacement.review(HeldPathCodec.readProject(held), historical, current, differentHeldFacts,
            AmbitionProtocols.packFingerprint(pack), held, heads + head).candidates.isEmpty())
        val wrongHistoricalHead = head.copy(recorded = head.recorded + 1)
        assertTrue(HeldPathPlacement.review(HeldPathCodec.readProject(held), historical, current, after,
            AmbitionProtocols.packFingerprint(pack), held, heads + wrongHistoricalHead).candidates.isEmpty())
    }
}
