package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class GoalListMetadataRepositoryTest {
    private val old = Instant.parse("2001-01-01T12:00:00Z").toEpochMilli()
    private val near = Instant.parse("2027-01-01T12:00:00Z").toEpochMilli()
    private val far = Instant.parse("2030-01-01T12:00:00Z").toEpochMilli()
    private val parent = GoalProgram("parent", "SYNTHETIC programme", defaultPriority = 1.5, defaultDeadline = far, created = 10, modified = 20)
    private val inherited = Goal("z-inherited", "Axe hérité", null, "weight", 70.0, "kg", 0.5, old,
        GoalStatus.ACTIVE, 10, 20, programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true)
    private val own = Goal("a-own", "Repère propre", null, "weight", 75.0, "kg", 1.0, near, GoalStatus.ACTIVE, 10, 20)
    private fun test(block: suspend (Repository, LocalDatabase) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db), db) } finally { db.close() }
    }
    private suspend fun seed(repo: Repository) {
        repo.put("goal_program", parent.id, Codec.json.encodeToString(parent), parent.created)
        repo.put("goal", inherited.id, Codec.json.encodeToString(inherited), inherited.created,
            source = "import", sourceId = "SYNTHETIC-original-goal")
        repo.put("goal", own.id, Codec.json.encodeToString(own), own.created)
    }
    @Test fun inheritedHighPriorityOutranksOwnMediumWithoutChangingTheRawSourceOrAnyJournalHead() = test { repo, _ ->
        seed(repo)
        val before = repo.current()
        val state = Snapshot(before, true)
        val raw = state.goals
        val rows = GoalListMetadata.read(raw, state.goalPrograms)
        val sorted = GoalListMetadata.sorted(rows, "priority")
        assertEquals(listOf(inherited.id, own.id), sorted.map { it.source.id })
        assertEquals(1.5, sorted.first().effective!!.priority, 0.0)
        assertEquals(0.5, sorted.first().source.priority, 0.0)
        assertSame(raw.single { it.id == inherited.id }, sorted.first().source)
        assertEquals(before, repo.current())
        assertEquals(inherited, Snapshot(repo.current(), true).goals.single { it.id == inherited.id })
    }
    @Test fun canonicalDeadlineAndExplicitParentClearNeverResurrectTheOldRawDateAndAReopenReadsTheNewParent() = test { repo, db ->
        seed(repo)
        val first = Snapshot(repo.current(), true)
        val rows = GoalListMetadata.read(first.goals, first.goalPrograms)
        assertEquals(listOf(own.id, inherited.id), GoalListMetadata.sorted(rows, "deadline").map { it.source.id })
        assertEquals(far, rows.single { it.source.id == inherited.id }.effective!!.deadline)
        val cleared = parent.copy(defaultDeadline = null, modified = 30)
        repo.editGoalProgram(parent, cleared, listOf(inherited), emptyList())
        val before = repo.current()
        val reopened = Snapshot(Repository(db).current(), true)
        val fresh = GoalListMetadata.read(reopened.goals, reopened.goalPrograms)
        val inheritedReading = fresh.single { it.source.id == inherited.id }
        assertNull(inheritedReading.effective!!.deadline)
        assertEquals(old, inheritedReading.source.deadline)
        assertTrue(inheritedReading.resolved!!.deadlineInherited)
        assertEquals(cleared, inheritedReading.parent)
        assertEquals(listOf(own.id, inherited.id), GoalListMetadata.sorted(fresh, "deadline").map { it.source.id })
        assertEquals(inherited, reopened.goals.single { it.id == inherited.id })
        assertEquals("SYNTHETIC-original-goal", before.single { it.kind == "goal" && it.entity == inherited.id }.sourceId)
        assertEquals(before, repo.current())
    }
    @Test fun aMissingParentKeepsTheSourceVisibleButCannotSupplyItsRawPriorityOrRawDeadlineAsEffective() = test { repo, _ ->
        repo.put("goal", inherited.id, Codec.json.encodeToString(inherited), inherited.created)
        repo.put("goal", own.id, Codec.json.encodeToString(own), own.created)
        val before = repo.current(); val state = Snapshot(before, true)
        val rows = GoalListMetadata.read(state.goals, state.goalPrograms)
        val unknown = rows.single { it.source.id == inherited.id }
        assertNull(unknown.effective); assertEquals(inherited, unknown.source)
        assertEquals(listOf(own.id, inherited.id), GoalListMetadata.sorted(rows, "deadline").map { it.source.id })
        assertEquals(listOf(own.id, inherited.id), GoalListMetadata.sorted(rows, "priority").map { it.source.id })
        val card = GoalListMetadata.unavailableCards(rows, near).single()
        assertNull(card.deadlineFr); assertEquals("Rattachement à relire", card.statusFr)
        assertEquals(parent.id, card.destinationId); assertEquals("goal-projects", card.destination)
        assertEquals(before, repo.current())
    }
    @Test fun metadataTiesUseLabelsAndStableSourceOrderWhileHistoricalPriorityIsNeverNormalized() {
        val first = own.copy(id = "z-id", name = "A premier libellé")
        val second = own.copy(id = "a-id", name = "Z second libellé")
        val rows = GoalListMetadata.read(listOf(second, first), emptyList())
        assertEquals(listOf(first, second), GoalListMetadata.sorted(rows, "priority").map { it.source })
        assertSame(first, coachAnalysisGoal(null, GoalListMetadata.sorted(rows, "priority").map { it.source }))
        val sameLabel = second.copy(name = first.name)
        val tied = GoalListMetadata.read(listOf(first, sameLabel), emptyList())
        assertEquals(listOf(first, sameLabel), GoalListMetadata.sorted(tied, "deadline").map { it.source })
        val historical = own.copy(priority = 2.0)
        val reading = GoalListMetadata.read(listOf(historical), emptyList()).single()
        assertSame(historical, reading.source); assertEquals(2.0, reading.effective!!.priority, 0.0)
        assertTrue(reading.legacyPriority)
    }

    @Test fun aMissingParentDoesNotEraseAnExplicitOwnExceptionInTheOtherField() {
        val ownPriority = inherited.copy(priority = 1.5, inheritProgramPriority = false)
        val rows = GoalListMetadata.read(listOf(own, ownPriority), emptyList())
        val reading = rows.single { it.source.id == inherited.id }
        assertEquals(1.5, reading.priority!!, 0.0); assertFalse(reading.deadlineKnown)
        assertNull(reading.deadline); assertEquals(old, reading.source.deadline)
        assertEquals(listOf(inherited.id, own.id), GoalListMetadata.sorted(rows, "priority").map { it.source.id })
        assertEquals(listOf(own.id, inherited.id), GoalListMetadata.sorted(rows, "deadline").map { it.source.id })
        val bothOwn = ownPriority.copy(inheritProgramDeadline = false)
        val explicit = GoalListMetadata.read(listOf(bothOwn), emptyList()).single()
        assertTrue(explicit.deadlineKnown); assertEquals(old, explicit.deadline)
        assertEquals(bothOwn, explicit.source); assertTrue(explicit.missingParent)
    }

}
