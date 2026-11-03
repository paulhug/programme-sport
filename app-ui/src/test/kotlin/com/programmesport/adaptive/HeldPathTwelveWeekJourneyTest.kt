package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.HeldPathCodec
import com.programmesport.chemin.c7.PathRevisionEngine
import com.programmesport.chemin.c7.PathRevisionKind
import com.programmesport.chemin.c7.PathRevisionProposal
import com.programmesport.chemin.c7.RevisionChangeKind
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** One canonical twelve-week history, not twelve solver campaigns or simulated completions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HeldPathTwelveWeekJourneyTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val pack by lazy { ContentPack.load() }
    private val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
    private val start = 1_800_000_000_000L
    private val day = 86_400_000L
    private var now = start
    private val clock = object : Clock() {
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
        override fun instant() = Instant.ofEpochMilli(now)
    }
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun open(name: String) = Room.databaseBuilder(context, LocalDatabase::class.java, name).build().also(restoreOwner::attach)

    @Test fun twelveWeeksKeepAdoptUndoAndRestorePreserveHistoricalDocumentsWithoutInventingCompletions() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        var db = open(name)
        val destinationName = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        var destination: LocalDatabase? = null
        try {
            val repo = Repository(db, clock)
            val protocol = pack.tests.single { it.id == "hang_max" }
            val understanding = AmbitionUnderstanding.understand(phrase)
            val requirement = CheminProjector.requirements(listOf(understanding), pack)
                .single { it.selection.capacityId == "muscle.grip_endurance" }
            val configuration = AmbitionProtocols.configure(phrase, pack, listOf(AmbitionProtocolChoice(
                requirement.id, protocol.id, protocol.version, mapOf("grip" to "pronation", "load" to "bodyweight"))))
            val baseSettings = Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 })
            repo.put("settings", "preferences", Codec.json.encodeToString(baseSettings), now)
            val bar = pack.equipment.single { it.id == "pullbar" }.copy(confirmed = true)
            repo.put("equipment", bar.id, Codec.json.encodeToString(bar), now)
            // Valid historical standardized measurement: no invented guided attempt or derived activity.
            val initialMeasure = TestResult("SYNTHETIC-initial-hang", protocol.id, 40.0, start - day,
                true, true, context = "standardized", version = protocol.version, attempt = null,
                conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
            repo.put("test", initialMeasure.id, Codec.json.encodeToString(initialMeasure), initialMeasure.at)
            val facts = repo.ambitionFacts(pack)
            val shown = CheminProjector.project(understanding, facts,
                AmbitionProtocols.selections(phrase, pack, configuration))
            assertTrue("The initial held path must contain actual qualified conditional prescriptions", shown.sessions.isNotEmpty())
            assertTrue(shown.sessions.all { it.startAt == null })
            val initialReview = repo.prepareAmbition(shown, 0, pack, configuration = configuration)
            val beforeAdoption = repo.backup().entries
            val initialGateway = AssistantGateway(clock)
            val initialReceipt = repo.confirmAmbition(initialReview, initialGateway,
                initialGateway.approveReviewed(initialReview.request, false), pack)
            val id = initialReceipt.entity
            assertEquals(beforeAdoption.size + 2, repo.backup().entries.size)
            val initialGoal = repo.readAmbitionPath(id, pack).goal
            val immutableEvents = LinkedHashMap<String, Entry>()
            val actualActivities = LinkedHashMap<String, Activity>()
            var pain: Pain? = null
            var adopted = 0
            var kept = 0
            var undone = 0

            suspend fun assertFactsAndFrozenHistory() {
                val entries = repo.backup().entries
                immutableEvents.forEach { (eventId, expected) -> assertEquals(expected, entries.single { it.id == eventId }) }
                entries.forEach { immutableEvents.putIfAbsent(it.id, it) }
                val actual = repo.currentKinds(setOf("activity")).map { Codec.json.decodeFromString<Activity>(it.payload) }.associateBy { it.id }
                assertEquals(actualActivities, actual)
                assertTrue(repo.currentKinds(setOf("session", "benchmark", "observation")).isEmpty())
                assertEquals(listOf(initialMeasure), repo.currentKinds(setOf("test")).map { Codec.json.decodeFromString<TestResult>(it.payload) })
                assertEquals(1, repo.currentKinds(setOf("goal")).size)
                val read = repo.readAmbitionPath(id, pack)
                assertEquals(initialGoal.copy(heldPath = null), read.goal.copy(heldPath = null))
                assertEquals(configuration, read.goal.ambitionConfiguration)
                // An unchanged 40s test must never become a new measured 60s capacity merely as weeks pass.
                requireNotNull(read.current).capacities.states.forEach { state ->
                    state.value?.let { value -> if (state.selection.capacityId == requirement.selection.capacityId)
                        assertEquals(40.0, value.value, 0.0) }
                }
                assertTrue(Journal.validate(entries).toString(), Journal.validate(entries).isEmpty())
                assertTrue(BenchmarkReducer.journalIssues(entries).toString(), BenchmarkReducer.journalIssues(entries).isEmpty())
            }
            suspend fun readAssessment(): Pair<HeldPathRead, PathRevisionEngine.Assessment> {
                val before = repo.backup().entries
                val read = repo.readAmbitionPath(id, pack)
                val result = PathRevisionEngine.assess(requireNotNull(read.current), requireNotNull(read.before), read.facts,
                    AmbitionProtocols.selections(read.goal, pack), read.refusedProposalIds,
                    afterAmbitions = listOf(AmbitionUnderstanding.understand(read.goal.name)))
                assertEquals(before, repo.backup().entries)
                assertFalse(result.writes)
                return read to result
            }
            suspend fun assertSourced(proposal: PathRevisionProposal, kind: RevisionChangeKind) {
                assertTrue(proposal.needsConfirmation); assertFalse(proposal.writes)
                assertEquals(repo.ambitionRevision(), proposal.proposedCanonicalRevision)
                assertEquals(proposal.proposedCanonicalRevision, requireNotNull(proposal.recomposed).canonicalRevision)
                assertTrue(proposal.criticFindings.toString(), proposal.criticFindings.isEmpty())
                val cause = proposal.causes.single { it.kind == kind }
                assertTrue(cause.natureFr.isNotBlank()); assertTrue(cause.references.isNotEmpty())
                val heads = repo.current()
                cause.references.forEach { ref ->
                    val event = heads.single { it.kind == ref.kind && it.entity == ref.id }
                    assertEquals(event.id, ref.revision)
                    assertEquals(event.recorded, cause.at)
                }
            }
            suspend fun decide(decision: PathDecision): ActionReceipt {
                val before = repo.backup().entries
                val read = repo.readAmbitionPath(id, pack)
                val oldProject = requireNotNull(read.goal.heldPath).project
                val oldReference = read.goal.heldPath!!.referenceEventIds
                val review = repo.preparePathDecision(id, decision, pack)
                assertEquals(before, repo.backup().entries)
                assertEquals(read.goal, review.goalBefore)
                assertTrue(review.before.isNotBlank()); assertTrue(review.after.isNotBlank())
                assertTrue(review.changes(ZoneOffset.UTC).isNotEmpty())
                assertTrue(review.decision.refs.isNotEmpty())
                val gateway = AssistantGateway(clock)
                val receipt = repo.confirmPathDecision(review, gateway, gateway.approveReviewed(review.request, false), pack)
                val saved = repo.readAmbitionPath(id, pack)
                assertEquals(review.goalAfter, saved.goal)
                assertEquals(review.decision, saved.lastDecision)
                if (decision == PathDecision.KEEP_CURRENT) {
                    kept++
                    assertEquals(oldProject, saved.goal.heldPath!!.project)
                    assertEquals(oldReference, saved.goal.heldPath!!.referenceEventIds)
                    assertTrue(saved.refusedProposalIds.contains(review.decision.proposalId))
                } else adopted++
                assertFactsAndFrozenHistory()
                return receipt
            }
            suspend fun mustRefuse(block: suspend () -> Unit) {
                val before = repo.backup().entries
                try { block(); fail("Expected a stale or already refused action to be rejected") }
                catch (_: IllegalArgumentException) { }
                assertEquals(before, repo.backup().entries)
            }
            assertFactsAndFrozenHistory()
            val initialProjectBytes = initialGoal.heldPath!!.project
            val initialDecoded = HeldPathCodec.readProject(initialGoal.heldPath!!)

            for (week in 1..12) {
                now = start + week * 7 * day
                when (week) {
                    1 -> {
                        val actual = Activity("SYNTHETIC-observed-week-1", "walk", now - 60_000, "UTC", duration = 600,
                            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC actual observed walk", at = now - 60_000)),
                            state = ActivityState.COMPLETED)
                        repo.put("activity", actual.id, Codec.json.encodeToString(actual), actual.at)
                        actualActivities[actual.id] = actual
                        val (read, assessment) = readAssessment()
                        assertEquals(assessment.reasonsFr.toString(), PathRevisionKind.STABLE, assessment.kind)
                        assertNull(assessment.proposal)
                        assertEquals(initialProjectBytes, read.goal.heldPath!!.project)
                        assertEquals(initialDecoded, read.current)
                        mustRefuse { repo.preparePathDecision(id, PathDecision.ADOPT, pack) }
                        // No progression, test score or planned activity is manufactured from this isolated walk.
                    }
                    2 -> {
                        pain = Pain("SYNTHETIC-shoulder", "shoulder", "right", 3, now - 60_000,
                            "SYNTHETIC declared restriction", setOf("no_heavy"))
                        repo.put("pain", pain!!.id, Codec.json.encodeToString(pain!!), pain!!.at)
                        val (read, assessment) = readAssessment()
                        assertEquals(PathRevisionKind.SAFETY_HOLD, assessment.kind)
                        val proposal = requireNotNull(assessment.proposal)
                        assertSourced(proposal, RevisionChangeKind.PAIN_ACTIVE)
                        assertTrue(proposal.safetyHeldSessionIds.isNotEmpty())
                        assertEquals(initialProjectBytes, read.goal.heldPath!!.project)
                        decide(PathDecision.KEEP_CURRENT)
                        val (_, repeated) = readAssessment()
                        assertNull(repeated.proposal)
                    }
                    3 -> {
                        val prior = requireNotNull(pain)
                        pain = prior.copy(intensity = 5) // Same onset/id, new canonical correction and reference.
                        repo.put("pain", prior.id, Codec.json.encodeToString(pain!!), prior.at)
                        val (_, assessment) = readAssessment()
                        assertEquals(PathRevisionKind.SAFETY_HOLD, assessment.kind)
                        assertSourced(requireNotNull(assessment.proposal), RevisionChangeKind.PAIN_ACTIVE)
                        val before = repo.readAmbitionPath(id, pack).goal
                        val receipt = decide(PathDecision.ADOPT)
                        assertEquals(8, repo.undoSecondsLeft(receipt.undo))
                        repo.undoJournalChange(receipt.undo); undone++
                        assertEquals(before, repo.readAmbitionPath(id, pack).goal)
                        val (_, afterUndo) = readAssessment()
                        assertEquals(PathRevisionKind.SAFETY_HOLD, afterUndo.kind)
                        assertTrue(requireNotNull(afterUndo.proposal).safetyHeldSessionIds.isNotEmpty())
                        decide(PathDecision.ADOPT)
                    }
                    4 -> {
                        pain = requireNotNull(pain).copy(status = "resolved")
                        repo.put("pain", pain!!.id, Codec.json.encodeToString(pain!!), pain!!.at)
                        val (_, assessment) = readAssessment()
                        assertSourced(requireNotNull(assessment.proposal), RevisionChangeKind.PAIN_RESOLVED)
                        decide(PathDecision.ADOPT)
                    }
                    else -> {
                        val budget = when (week) { 5 -> 150; 6 -> 120; 7 -> 160; 8 -> 140; 9 -> 130; 10 -> 110; 11 -> 100; else -> 90 }
                        repo.put("settings", "preferences", Codec.json.encodeToString(baseSettings.copy(
                            weeklyMinutes = (1..7).associateWith { budget })), now)
                        val (_, assessment) = readAssessment()
                        assertSourced(requireNotNull(assessment.proposal), RevisionChangeKind.AVAILABILITY_CHANGED)
                        val choice = if (week in setOf(5, 9)) PathDecision.KEEP_CURRENT else PathDecision.ADOPT
                        decide(choice)
                        if (choice == PathDecision.KEEP_CURRENT) {
                            now += 1000 // Clock alone does not turn a durable refusal into a new cause.
                            val (_, repeated) = readAssessment()
                            assertNull(repeated.proposal)
                            mustRefuse { repo.preparePathDecision(id, PathDecision.ADOPT, pack) }
                        }
                    }
                }
                assertFactsAndFrozenHistory()
                assertEquals(initialProjectBytes, initialGoal.heldPath!!.project)
                assertEquals(initialDecoded, HeldPathCodec.readProject(initialGoal.heldPath!!))
            }
            assertEquals(3, kept); assertEquals(1, undone); assertTrue(adopted >= 8)
            assertEquals(start + 12 * 7 * day, now)
            assertEquals(1, actualActivities.size)
            val saved = repo.backup()
            assertTrue(Journal.heldPathReferenceIssues(saved.entries).toString(), Journal.heldPathReferenceIssues(saved.entries).isEmpty())
            val finalRead = repo.readAmbitionPath(id, pack)
            db.close(); db = open(name)
            val reopened = Repository(db, clock)
            assertEquals(saved.entries, reopened.backup().entries)
            assertEquals(finalRead, reopened.readAmbitionPath(id, pack))
            // A later catalogue cannot silently rewrite historical project/facts or declared conditions.
            val laterPack = pack.copy(version = "SYNTHETIC-later-catalogue")
            val historical = reopened.readAmbitionPath(id, laterPack)
            assertEquals(finalRead.current, historical.current)
            assertEquals(finalRead.before, historical.before)
            assertEquals(configuration, historical.goal.ambitionConfiguration)
            assertThrows(IllegalArgumentException::class.java) { AmbitionProtocols.selections(historical.goal, laterPack) }
            destination = open(destinationName)
            val restored = Repository(destination!!, clock)
            val restoreReceipt=restored.restore(Journal.inspect(Codec.json.encodeToString(saved)))
            assertAuthenticatedRestore(restored,restoreReceipt,saved.entries,emptyList())
            val reread = restored.readAmbitionPath(id, pack)
            assertEquals(finalRead, reread)
            assertEquals(saved.entries, restored.backup().entries)
            assertEquals(actualActivities, restored.currentKinds(setOf("activity")).map {
                Codec.json.decodeFromString<Activity>(it.payload) }.associateBy { it.id })
            assertTrue(restored.currentKinds(setOf("session", "benchmark", "observation")).isEmpty())
        } finally { db.close(); destination?.close(); context.deleteDatabase(name); context.deleteDatabase(destinationName) }
    }
}
