package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.ambition.*
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Controller/repository journey, not a claim of Android process death or a rendered UI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class AmbitionAtelierControllerTest {
    private val phrase = "Courir un marathon en 3 h 30 l'an prochain"

    private class DraftMemory : AmbitionDraftPersistence {
        @Volatile var saved: AmbitionDraft? = null
        @Volatile var clears = 0
        var onSave: (AmbitionDraft) -> Unit = {}
        override fun load(): AmbitionDraft? = saved
        override fun save(draft: AmbitionDraft) { saved = draft; onSave(draft) }
        override fun clear() { saved = null; clears++ }
    }

    private class Fixture(val repo: Repository, val db: LocalDatabase) {
        val drafts = DraftMemory()
        val errors = CopyOnWriteArrayList<String>()
        val receipts = CopyOnWriteArrayList<ActionReceipt>()
        val scopes = mutableListOf<CoroutineScope>()
        fun controller(onReceipt: (ActionReceipt) -> Unit = { receipts += it },
            onError: (String) -> Unit = { errors += it }): AmbitionAtelierController {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default).also { scopes += it }
            return AmbitionAtelierController(scope, repo, ContentPack.load(), drafts,
                onReceipt, onError)
        }
        suspend fun close() { scopes.forEach { it.cancel() }; scopes.forEach { it.coroutineContext[Job]?.join() }; db.close() }
    }

    private fun fixture(block: suspend Fixture.() -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val f = Fixture(Repository(db), db)
        try { f.block() } finally { f.close() }
    }

    private suspend fun await(label: String, condition: () -> Boolean) {
        try { withTimeout(10_000) { while (!condition()) delay(10) } }
        catch (e: TimeoutCancellationException) { throw AssertionError("Timed out: $label", e) }
    }

    @Test fun phraseAndFourStepsPrepareWithoutWritingThenExplicitConfirmationCreatesCanonicalFreeGoalAndUndo() = fixture {
        val before = repo.current()
        val controller = controller()
        controller.edit(phrase)
        assertNull(controller.action.value)
        assertEquals(before, repo.current())
        controller.confirmUnderstanding()
        await("current path composed") { !controller.busy.value }
        assertTrue(errors.toString(), errors.isEmpty())

        assertEquals("The atelier has four reading times", 4, AtelierStep.entries.size)
        val scenes = AtelierStep.entries.map { step ->
            controller.showStep(step)
            assertEquals(step, controller.presentation.value.currentStep)
            assertEquals("Reading $step must not write the journal", before, repo.current())
            controller.presentation.value
        }
        assertEquals("Each reading time is reachable", 4, scenes.toSet().size)
        controller.prepareAdoption()
        await("P4 prepared") { !controller.busy.value }
        assertTrue(errors.toString(), errors.isEmpty())
        assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
        assertTrue(receipts.isEmpty())
        assertEquals("A P4 preview is read-only", before, repo.current())

        controller.confirmAdoption()
        await("canonical receipt") { receipts.size == 1 }
        val receipt = receipts.single()
        val goal = Snapshot(repo.current(), true).goals.single()
        assertEquals("free", goal.metric)
        assertEquals(GoalStatus.ACTIVE, goal.status)
        assertEquals(receipt.entity, goal.id)
        assertEquals(goal.id, controller.adoptedGoalId.value)
        assertEquals(ActionPhase.DONE, controller.action.value?.phase)
        await("draft cleared after committed adoption") { drafts.saved == null }
        assertEquals("A new repository reader sees the same canonical goal", goal,
            Snapshot(Repository(db).current(), true).goals.single())
        val page = AmbitionPageBinding.read(repo, ContentPack.load(), goal.id)
        assertEquals(goal, page.goal)
        assertTrue(page.isCurrent)
        assertEquals("Reçu de l'adoption", page.notesLabelFr)
        controller.confirmAdoption()
        assertEquals("The reviewed action is consumed once", listOf(goal), Snapshot(repo.current(), true).goals)
        assertEquals(1, receipts.size)
        repo.undoJournalChange(receipt.undo)
        assertTrue(Snapshot(Repository(db).current(), true).goals.isEmpty())
        assertTrue(errors.toString(), errors.isEmpty())
    }

    @Test fun committedAdoptionRemainsDoneWhenTheReceiptDisplayFailsAndCannotBeReplayed() = fixture {
        val controller = controller(onReceipt = {
            receipts += it
            throw IllegalStateException("SYNTHETIC receipt display failure")
        })
        controller.edit(phrase)
        controller.confirmUnderstanding()
        await("path composed") { !controller.busy.value }
        controller.prepareAdoption()
        await("explicit review prepared") { !controller.busy.value }
        assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
        await("draft really persisted before confirmation") { drafts.saved != null }
        controller.confirmAdoption()
        await("post-commit presentation problem reported") { errors.isNotEmpty() }
        val goal = Snapshot(repo.current(), true).goals.single()
        assertEquals(receipts.single().entity, goal.id)
        assertEquals(goal.id, controller.adoptedGoalId.value)
        assertEquals(ActionPhase.DONE, controller.action.value?.phase)
        assertEquals(listOf("Ambition enregistrée ; son reçu n’a pas pu être affiché."), errors)
        await("draft cleanup still completes after receipt failure") { drafts.saved == null }
        val committed = repo.backup().entries
        controller.confirmAdoption()
        assertEquals(committed, repo.backup().entries)
        assertEquals(1, receipts.size)
        assertEquals(goal, Snapshot(Repository(db).current(), true).goals.single())
        repo.undoJournalChange(receipts.single().undo)
        assertTrue(Snapshot(repo.current(), true).goals.isEmpty())
    }

    @Test fun aFailingErrorPresenterCannotReclassifyAnAlreadyCommittedAdoption() = fixture {
        val controller = controller(onReceipt = {
            receipts += it
            throw IllegalStateException("SYNTHETIC receipt display failure")
        }, onError = {
            errors += it
            throw IllegalStateException("SYNTHETIC error display failure")
        })
        controller.edit(phrase)
        controller.confirmUnderstanding()
        await("path composed") { !controller.busy.value }
        controller.prepareAdoption()
        await("explicit review prepared") { !controller.busy.value }
        await("draft really persisted before confirmation") { drafts.saved != null }
        controller.confirmAdoption()
        await("post-commit presentation problem attempted") { errors.isNotEmpty() }
        assertEquals(ActionPhase.DONE, controller.action.value?.phase)
        assertEquals(receipts.single().entity, Snapshot(repo.current(), true).goals.single().id)
        await("cleanup is not skipped by the error presenter") { drafts.saved == null }
        assertEquals(listOf("Ambition enregistrée ; son reçu n’a pas pu être affiché."), errors)
    }

    @Test fun committedCleanupCannotEraseTheNextCreationStartedAfterDone() = fixture {
        val nextPhrase = "Courir 10 km en 50 minutes"
        val nextSaved = java.util.concurrent.CountDownLatch(1)
        val callbackReturned = java.util.concurrent.atomic.AtomicBoolean()
        drafts.onSave = { if (it.phrase == nextPhrase) nextSaved.countDown() }
        lateinit var controller: AmbitionAtelierController
        controller = controller(onReceipt = { receipt ->
            receipts += receipt
            // These are the real host's post-adoption navigation and New ambition commands.
            // They are allowed only after DONE; never bypass the writing/busy UI guard.
            assertEquals(ActionPhase.DONE, controller.action.value?.phase)
            assertFalse(controller.busy.value)
            controller.consumeAdoptionNavigation(receipt.entity)
            controller.edit(nextPhrase)
            check(nextSaved.await(10, java.util.concurrent.TimeUnit.SECONDS)) { "Next draft was not persisted" }
            callbackReturned.set(true)
        })
        controller.edit(phrase)
        controller.confirmUnderstanding()
        await("first path composed") { !controller.busy.value }
        controller.prepareAdoption()
        await("first explicit review prepared") { !controller.busy.value }
        await("first draft actually saved") { drafts.saved?.phrase == phrase }
        controller.confirmAdoption()
        await("post-commit cleanup and next draft both finished") { callbackReturned.get() && drafts.clears == 1 }
        assertEquals(nextPhrase, drafts.saved?.phrase)
        assertFalse(drafts.saved!!.understandingConfirmed)
        assertEquals(nextPhrase, controller.presentation.value.phrase)
        assertNull(controller.action.value)
        assertEquals(phrase, Snapshot(repo.current(), true).goals.single().name)
        assertEquals(1, receipts.size)
        assertTrue(errors.toString(), errors.isEmpty())
    }

    @Test fun editingThePhraseInvalidatesAnAlreadyPreparedActionAndRequiresAnotherUnderstandingConfirmation() = fixture {
        val before = repo.current()
        val controller = controller()
        controller.edit(phrase)
        controller.confirmUnderstanding()
        await("initial path") { !controller.busy.value }
        controller.prepareAdoption()
        await("initial P4 review") { !controller.busy.value }
        assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)

        controller.edit("Courir 10 km en 50 minutes")
        assertNull(controller.action.value)
        controller.confirmAdoption()
        controller.prepareAdoption()
        assertFalse(controller.busy.value)
        assertNull(controller.action.value)
        assertTrue(receipts.isEmpty())
        assertEquals(before, repo.current())

        controller.confirmUnderstanding()
        await("edited path recomputed") { !controller.busy.value }
        controller.prepareAdoption()
        await("new P4 review") { !controller.busy.value }
        assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
        assertEquals(before, repo.current())
        assertTrue(errors.toString(), errors.isEmpty())
    }

    @Test fun recreatingAControllerRestoresOnlyTheDraftAndCannotReplayTheFormerReviewOrPermit() = fixture {
        val before = repo.current()
        val first = controller()
        first.edit(phrase)
        first.confirmUnderstanding()
        await("first path") { !first.busy.value }
        first.prepareAdoption()
        await("first P4 review") { !first.busy.value }
        assertEquals(ActionPhase.PREPARED, first.action.value?.phase)
        await("draft persisted at path step") { drafts.saved?.step == AtelierStep.PATH.name }
        assertEquals(phrase, drafts.saved?.phrase)
        assertEquals(true, drafts.saved?.understandingConfirmed)
        scopes.last().cancel()
        scopes.last().coroutineContext[Job]?.join()

        val restored = controller()
        // Wait for loading and fresh composition, rather than assuming constructor completion.
        await("restored draft recomputed") { restored.presentation.value.understanding.confirmed &&
            restored.presentation.value.path.canonicalRevision != null }
        await("restored current path") { !restored.busy.value }
        assertNull(restored.action.value)
        assertNull(restored.adoptedGoalId.value)
        restored.confirmAdoption()
        assertTrue(receipts.isEmpty())
        assertEquals("Restoration must never grant an adoption permit", before, repo.current())
        restored.prepareAdoption()
        await("new explicit review after restoration") { !restored.busy.value }
        assertEquals(ActionPhase.PREPARED, restored.action.value?.phase)
        assertEquals(before, repo.current())
        assertTrue(errors.toString(), errors.isEmpty())
    }
}
