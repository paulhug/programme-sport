package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Pure C7 boundary: the source writer/strict Journal validation are qualified by their owner. */
class UnusedAmbitionConfigurationFingerprintTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val protocol = pack.tests.single { it.id == "hang_max" }
    private val ambition = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
    private val selection = mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",
        scopeId = PathMethods.HANG_SCOPE, metric = protocol.metric, conditions = mapOf("protocol" to protocol.id,
            "protocol_version" to protocol.version, "grip" to "pronation", "load" to "bodyweight")))
    private fun entry(kind: String, id: String, payload: String) = Entry("SYNTHETIC-head-$kind-$id", id, kind,
        now - 1000, now - 1000, "UTC", payload)
    private val base get() = AmbitionAdoption.facts(pack, listOf(
        entry("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))),
        entry("equipment", "pullbar", Codec.json.encodeToString(pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true))),
        entry("test", "SYNTHETIC-hang", Codec.json.encodeToString(TestResult("SYNTHETIC-hang", protocol.id, 40.0,
            now - 86_400_000L, true, true, context = "standardized", version = protocol.version, attempt = "SYNTHETIC-hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)))), now)
    private val configuration get() = AmbitionDeclarationDrafts.configure("SYNTHETIC · mon enchaînement",
        D35CanonicalDeclarations.BRICK, mapOf("sequence" to "bike→run"), pack)
    private fun project(facts: PathFacts) = CheminProjector.project(ambition, facts, selection)
    private fun source() = entry(AmbitionDeclarationDrafts.SOURCE_KIND, "SYNTHETIC-profile", Codec.json.encodeToString(configuration))
    private fun append(facts: PathFacts, head: Entry): PathFacts {
        val raw = facts.journal.entries + head
        return facts.copy(journal = facts.journal.copy(entries = raw), canonicalRevision = AmbitionAdoption.revision(raw))
    }

    @Test fun unusedProfileCreationAmendmentAndTombstoneKeepTheSportingPathButNotTheRawRevision() {
        val before = base
        val held = project(before)
        assertTrue("Vraie prescription admise attendue.", held.sessions.isNotEmpty())
        val profile = source()
        val variants = listOf(profile, profile.copy(id = "SYNTHETIC-amended", supersedes = profile.id,
            payload = Codec.json.encodeToString(configuration.copy(phrase = "SYNTHETIC · autre nom"))),
            profile.copy(id = "SYNTHETIC-tombstone", supersedes = profile.id, deleted = true))
        variants.forEach { head ->
            val after = append(before, head)
            assertEquals(JournalFingerprint.of(before.journal), JournalFingerprint.of(after.journal))
            assertNotEquals("Les guards P4 bruts doivent voir la nouvelle tête.", before.canonicalRevision, after.canonicalRevision)
            assertEquals(head, after.journal.entries.last())
            assertEquals(before.journal.input.goals, after.journal.input.goals)
            assertEquals(before.journal.input.activities, after.journal.input.activities)
            val fresh = project(after)
            assertEquals(held.requirements, fresh.requirements)
            assertEquals(held.coverage, fresh.coverage)
            assertEquals(held.sessions.map { it.plan }, fresh.sessions.map { it.plan })
            assertEquals(held.sessions.size, fresh.sessions.size)
            held.sessions.zip(fresh.sessions).forEach { (old, current) -> assertTrue(PathRevisionIdentity.samePrescription(old, current)) }
            val assessment = PathRevisionEngine.assess(held, before.journal, after, selection)
            assertEquals(PathRevisionKind.STABLE, assessment.kind)
            assertNull(assessment.proposal)
        }
    }

    @Test fun sportingFactsAndSelectedGoalConfigurationRemainDiscriminating() {
        val before = base
        val withProfile = append(before, source())
        val pain = Pain("SYNTHETIC-pain", "shoulder", "right", 4, now - 1000, "SYNTHETIC · déclaré", emptySet())
        val activity = Activity("SYNTHETIC-walk", "walk", now - 1000, "UTC", duration = 600,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · réalisé", at = now - 1000)))
        val goal = AmbitionAdoption.goal(project(before), 0, now)
        val changes = listOf(
            withProfile.copy(journal = withProfile.journal.copy(input = withProfile.journal.input.copy(pain = listOf(pain)),
                entries = withProfile.journal.entries + entry("pain", pain.id, Codec.json.encodeToString(pain)))),
            withProfile.copy(journal = withProfile.journal.copy(input = withProfile.journal.input.copy(activities = listOf(activity)),
                entries = withProfile.journal.entries + entry("activity", activity.id, Codec.json.encodeToString(activity)))),
            withProfile.copy(journal = withProfile.journal.copy(input = withProfile.journal.input.copy(goals = listOf(goal)),
                entries = withProfile.journal.entries + entry("goal", goal.id, Codec.json.encodeToString(goal)))))
        changes.forEach { assertNotEquals(JournalFingerprint.of(before.journal), JournalFingerprint.of(it.journal)) }
        val originalGoal = changes.last().journal
        val configured = goal.copy(ambitionConfiguration = configuration.copy(phrase = goal.name))
        val selected = originalGoal.copy(input = originalGoal.input.copy(goals = listOf(configured)),
            entries = originalGoal.entries.map { if (it.kind == "goal") it.copy(id = "SYNTHETIC-selected", payload = Codec.json.encodeToString(configured)) else it })
        assertNotEquals(JournalFingerprint.of(originalGoal), JournalFingerprint.of(selected))
    }

    @Test fun onlyTheExactMetadataKindIsExcluded() {
        val before = base
        val neighbour = source().copy(kind = AmbitionDeclarationDrafts.SOURCE_KIND + "_other")
        assertNotEquals(JournalFingerprint.of(before.journal), JournalFingerprint.of(append(before, neighbour).journal))
    }
}
