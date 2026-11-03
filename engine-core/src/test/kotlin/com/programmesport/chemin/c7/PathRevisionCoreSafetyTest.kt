package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Canonical SYNTHETIC heads and actual C4 prescriptions; no persistence or new physiological rule. */
class PathRevisionCoreSafetyTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val protocol = pack.tests.single { it.id == "hang_max" }
    private val spec = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
    private val selection = mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
        scopeId = PathMethods.HANG_SCOPE, metric = protocol.metric, conditions = mapOf("protocol" to protocol.id,
            "protocol_version" to protocol.version, "load" to "bodyweight", "grip" to "pronation")))
    private val test = TestResult("synthetic-hang", protocol.id, 40.0, now - 86_400_000L, true, true,
        context = "standardized", version = protocol.version, attempt = "synthetic-hang",
        conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
    private fun entry(kind: String, entity: String, payload: String, at: Long = now - 1000) =
        Entry("head-$kind-$entity", entity, kind, at, at, "UTC", payload)
    private fun heads(pain: Pain? = null) = listOf(
        entry("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))),
        entry("equipment", "pullbar", Codec.json.encodeToString(pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true))),
        entry("test", test.id, Codec.json.encodeToString(test))) + listOfNotNull(pain?.let { entry("pain", it.id, Codec.json.encodeToString(it)) })
    private fun facts(heads: List<Entry> = heads(), at: Long = now) = AmbitionAdoption.facts(pack, heads, at)
    private fun held(f: PathFacts) = CheminProjector.project(spec, f, selection)

    @Test fun fullFingerprintsNoticeConditionsRedFlagsAndCollisionPronePayloads() {
        val f = facts()
        val changedTest = f.journal.copy(tests = listOf(test.copy(conditions = test.conditions!!.copy(description = "supination"))))
        assertNotEquals(JournalFingerprint.of(f.journal), JournalFingerprint.of(changedTest))
        val pain = Pain("p", "cheville", "droit", 1, now - 2000, "declared", emptySet())
        val left = f.journal.copy(input = f.journal.input.copy(pain = listOf(pain)))
        val right = left.copy(input = left.input.copy(pain = listOf(pain.copy(redFlag = true, intensity = 4))))
        assertNotEquals(JournalFingerprint.of(left), JournalFingerprint.of(right))
        assertEquals("Aa".hashCode(), "BB".hashCode())
        assertNotEquals(JournalFingerprint.of(f.journal.copy(entries = listOf(entry("synthetic", "x", "Aa")))),
            JournalFingerprint.of(f.journal.copy(entries = listOf(entry("synthetic", "x", "BB")))))
    }

    @Test fun metadataOnlyGoalHeadsDoNotTriggerButBusinessFieldsStillDo() {
        val f = facts()
        val goal = Goal("synthetic-goal", spec.phrase, null, "free", null, "", 1.0, null, GoalStatus.ACTIVE, now - 5000, now - 5000)
        val business = Codec.json.encodeToJsonElement(Goal.serializer(), goal).jsonObject
        val first = entry("goal", goal.id, JsonObject(business + ("heldPath" to JsonNull)).toString())
        val metadata = first.copy(id = "metadata-head-2", recorded = now, supersedes = first.id,
            payload = JsonObject(business + ("heldPath" to buildJsonObject { put("synthetic", true) })).toString())
        val before = f.journal.copy(entries = listOf(first), input = f.journal.input.copy(goals = listOf(goal)))
        val after = before.copy(entries = listOf(metadata))
        assertEquals(JournalFingerprint.of(before), JournalFingerprint.of(after))
        val edited = goal.copy(status = GoalStatus.PAUSED)
        assertNotEquals(JournalFingerprint.of(before), JournalFingerprint.of(after.copy(input = after.input.copy(goals = listOf(edited)))))
    }

    @Test fun amendedActivePainRecomputesWithTrueCanonicalRevisionAndDeterministicRefusalIdentity() {
        val pain = Pain("same", "cheville", "droit", 1, now - 2000, "declared", emptySet())
        val before = facts(heads(pain)); val current = held(before)
        assertTrue(current.sessions.isNotEmpty())
        val amended = pain.copy(rules = setOf("no_heavy"))
        val afterHeads = heads(pain).map { if (it.kind == "pain") it.copy(id = "amended-head", recorded = now + 1000,
            supersedes = it.id, payload = Codec.json.encodeToString(amended)) else it }
        val after = facts(afterHeads, now + 1000)
        val proposal = PathRevisionEngine.evaluate(current, before.journal, after, selection)!!
        assertEquals(PathRevisionKind.SAFETY_HOLD, proposal.decision)
        val cause = proposal.causes.single { it.kind == RevisionChangeKind.PAIN_ACTIVE }
        assertEquals(now + 1000, cause.at)
        assertEquals("amended-head", cause.references.single().revision)
        assertSame(current, proposal.current)
        assertEquals(current.canonicalRevision, proposal.currentFingerprint)
        assertEquals(after.canonicalRevision, proposal.recomposed!!.canonicalRevision)
        assertEquals(after.canonicalRevision, proposal.proposedCanonicalRevision)
        assertTrue(proposal.criticFindings.isEmpty())
        assertTrue(proposal.safetyHeldSessionIds.isNotEmpty())
        assertTrue(proposal.recomposed!!.sessions.none { it.methodId == "grip-dead-hang" })
        val later = PathRevisionEngine.evaluate(current, before.journal, after.copy(at = now + 2000), selection)!!
        assertEquals(proposal.id, later.id)
        assertNull(PathRevisionEngine.evaluate(current, before.journal, after.copy(at = now + 2000), selection, setOf(proposal.id)))
    }

    @Test fun timeAloneAndFutureIntentNeverBecomeProgressOrResolvedPain() {
        val pain = Pain("expiring", "cheville", "droit", 1, now - 2000, "declared", emptySet(), until = now + 500)
        val before = facts(heads(pain)); val current = held(before)
        assertNull(PathRevisionEngine.evaluate(current, before.journal, before.copy(at = now + 5000), selection))
        val planned = Activity("future", "run", now + 86_400_000L, "UTC", duration = 1800, sources = emptyList(), state = ActivityState.PLANNED)
        val changes = RevisionFactsReader.read(pack, before.journal,
            before.journal.copy(input = before.journal.input.copy(activities = listOf(planned))), listOf(spec), listOf(spec), now)
        assertTrue(changes.changes.none { it.kind == RevisionChangeKind.SESSION_COMPLETED || it.kind == RevisionChangeKind.PAIN_RESOLVED })
    }

    @Test fun sameMethodAndDayDoesNotHideAnAmendedDoseOrMilestoneCriterion() {
        val before = facts(); val actual = held(before)
        val candidate = actual.sessions.first()
        val changed = candidate.copy(plan = candidate.plan.copy(steps = candidate.plan.steps.map { it.copy(sets = it.sets + 1) }))
        assertFalse(PathRevisionIdentity.samePrescription(candidate, changed))
        assertNotEquals(PathRevisionIdentity.prescriptionFingerprint(candidate), PathRevisionIdentity.prescriptionFingerprint(changed))
        assertTrue(PathRevisionIdentity.samePrescription(candidate, candidate.copy(id = "renumbered")))
        val syntheticHeld = actual.copy(sessions = listOf(changed), milestones = actual.milestones.map { it.copy(criterionFr = "SYNTHETIC previous criterion") })
        val alteredHeads = heads().map { if (it.kind == "settings") it.copy(id = "settings-new", recorded = now + 1000,
            payload = Codec.json.encodeToString(before.journal.input.settings.copy(weeklyMinutes = (1..7).associateWith { 160 }))) else it }
        val proposal = PathRevisionEngine.evaluate(syntheticHeld, before.journal, facts(alteredHeads, now + 1000), selection)!!
        assertTrue(proposal.changedSessions.any { it.kind == DiffKind.CHANGED && it.methodId == candidate.methodId })
        assertFalse(changed.id in proposal.unchangedSessionIds)
        assertTrue(proposal.changedMilestones.any { it.startsWith("Critère") })
    }

    @Test fun aPreviouslyUnservedHonestDocumentCanBeReexaminedAfterARecordedConstraintChange() {
        val before = facts(); val empty = CheminProjector.project(spec, before)
        assertTrue(empty.sessions.isEmpty())
        val afterHeads = heads().map { if (it.kind == "settings") it.copy(id = "settings-new", recorded = now + 1000,
            payload = Codec.json.encodeToString(before.journal.input.settings.copy(weeklyMinutes = (1..7).associateWith { 170 }))) else it }
        val proposal = PathRevisionEngine.evaluate(empty, before.journal, facts(afterHeads, now + 1000), selection)!!
        assertEquals(PathRevisionKind.RECOMPOSE, proposal.decision)
        assertTrue(proposal.recomposed!!.sessions.isNotEmpty())
        assertSame(empty, proposal.current)
    }

    @Test fun anUnchangedHonestDocumentWithUnknownRequirementsIsStableWithoutQualifyingItsScope() {
        val f = facts()
        val unknown = CheminProjector.project(AmbitionUnderstanding.understand("Terminer la Diagonale des Fous dans deux ans"), f)
        assertEquals(PathSeal.OUT_OF_SCOPE, unknown.seal)
        assertTrue(unknown.sessions.isEmpty())
        assertTrue(com.programmesport.chemin.c4.reception.PathStructureCritic.check(unknown, f).isEmpty())
        val result = PathRevisionEngine.assess(unknown, f.journal, f)
        assertEquals(result.reasonsFr.toString(), PathRevisionKind.STABLE, result.kind)
        assertNull(result.proposal)
        assertTrue(result.causeKinds.isEmpty())
        assertEquals(PathSeal.OUT_OF_SCOPE, unknown.seal)
        val unchangedFacts = RevisionFactsReader.read(pack, f.journal, f.journal, unknown.ambitions, unknown.ambitions, now)
        assertEquals(PathRevisionKind.UNAVAILABLE, PathRevisionDecider.decide(pack, unchangedFacts, null, now).kind)
        assertEquals(PathRevisionKind.UNAVAILABLE, PathRevisionDecider.decide(pack, unchangedFacts,
            unknown.copy(seal = PathSeal.REFUSED), now).kind)
    }

    @Test fun aCurrentCanonicalAmbitionReplacesTheHeldUnderstandingOnlyInTheProposal() {
        val before = facts(); val current = held(before)
        val revised = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 90 secondes en pronation.")
        val proposal = PathRevisionEngine.evaluate(current, before.journal, before, selection,
            afterAmbitions = listOf(revised))!!
        assertEquals(PathRevisionKind.RECOMPOSE, proposal.decision)
        assertTrue(proposal.causes.any { it.kind == RevisionChangeKind.AMBITION_CHANGED })
        assertEquals(listOf(spec), proposal.current!!.ambitions)
        assertEquals(listOf(revised), proposal.recomposed!!.ambitions)
        assertNotEquals(PathRevisionEngine.evaluate(current, before.journal, before, selection)?.id, proposal.id)
    }

    @Test fun anExpiredReviewOrChangedSnapshotIsNeverAdmissibleForAdoption() {
        val before = facts(); val current = held(before)
        val afterHeads = heads().map { if (it.kind == "settings") it.copy(id = "settings-new", recorded = now + 1000,
            payload = Codec.json.encodeToString(before.journal.input.settings.copy(weeklyMinutes = (1..7).associateWith { 170 }))) else it }
        val after = facts(afterHeads, now + 1000)
        val proposal = PathRevisionEngine.evaluate(current, before.journal, after, selection)!!
        assertEquals(RevisionAdoption.Admissible, PathRevisionAdoption.review(proposal, after.journal, after.at + 1000))
        assertTrue(PathRevisionAdoption.review(proposal, after.journal, after.at + AmbitionAdoption.REVIEW_MILLIS + 1) is RevisionAdoption.Refused)
        assertTrue(PathRevisionAdoption.review(proposal, before.journal, after.at + 1000) is RevisionAdoption.Refused)
    }
}
