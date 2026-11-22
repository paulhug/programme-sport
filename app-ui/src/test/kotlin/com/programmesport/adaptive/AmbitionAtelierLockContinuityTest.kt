package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.ambition.AtelierStep
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** The exact controller lock signal and Room boundary; no simulated Android biometric admission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AmbitionAtelierLockContinuityTest {
    private val phrase = "Courir un marathon en 3 h 30 l'an prochain"
    private class DraftMemory : AmbitionDraftPersistence {
        @Volatile var saved: AmbitionDraft? = null
        var beforeLoad: () -> Unit = {}
        override fun load(): AmbitionDraft? { beforeLoad(); return saved }
        override fun save(draft: AmbitionDraft) { saved = draft }
        override fun clear() { saved = null }
    }
    private class Fixture(val db: LocalDatabase) {
        val repo = Repository(db)
        val drafts = DraftMemory()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val receipts = CopyOnWriteArrayList<ActionReceipt>()
        val errors = CopyOnWriteArrayList<String>()
        fun controller(reader: (suspend (String) -> String?)? = null) = AmbitionAtelierController(scope, repo, ContentPack.load(), drafts,
            { receipts += it }, { errors += it }, reader, modelDebounceMillis = 0)
        suspend fun close() { scope.coroutineContext.job.cancelAndJoin(); db.close() }
    }
    private fun fixture(block: suspend Fixture.() -> Unit) = runBlocking {
        val f = Fixture(Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build())
        try { f.block() } finally { f.close() }
    }
    private suspend fun await(label: String, condition: () -> Boolean) {
        try { withTimeout(10_000) { while (!condition()) delay(10) } }
        catch (e: TimeoutCancellationException) { throw AssertionError(label, e) }
    }
    @Test fun lockRetainsThePhraseButCancelsTheOldModelAndUnsignedReviewThenUnlockRereadsCurrentFacts() = fixture {
        val started = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>(); val calls = AtomicInteger()
        val controller = controller {
            if (calls.incrementAndGet() == 1) {
                started.complete(Unit); withContext(NonCancellable) { release.await() }
                "SYNTHETIC pre-lock response"
            } else "SYNTHETIC fresh response after unlock"
        }
        try {
            controller.edit(phrase); withTimeout(10_000) { started.await() }
            val oldModel = ReflectionHelpers.getField<Job>(controller, "modelJob")
            controller.confirmUnderstanding(); await("current path") { !controller.busy.value }
            controller.prepareAdoption(); await("unsigned P4") { !controller.busy.value }
            assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
            val before = repo.current()
            controller.setInteractive(false)
            assertEquals(phrase, controller.presentation.value.phrase)
            assertNull(controller.action.value)
            assertNull(controller.modelReading.value)
            controller.edit("SYNTHETIC forbidden background change")
            controller.confirmAdoption(); controller.prepareAdoption(); controller.retryModelRead()
            release.complete(Unit); withTimeout(10_000) { oldModel.join() }
            assertEquals(phrase, controller.presentation.value.phrase)
            assertNull(controller.modelReading.value)
            assertEquals(before, repo.current())
            controller.setInteractive(true)
            await("fresh unlocked projection") { !controller.busy.value && controller.presentation.value.path.canonicalRevision != null }
            await("fresh model request owns unlock") { controller.modelState.value == AmbitionLocalReadState.READY }
            assertEquals(phrase to "SYNTHETIC fresh response after unlock", controller.modelReading.value)
            assertNull("Unlock cannot recreate an old P4 permit", controller.action.value)
            controller.prepareAdoption(); await("new explicit P4") { !controller.busy.value }
            assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
            assertEquals(before, repo.current())
            assertTrue(receipts.isEmpty())
            assertTrue(errors.toString(), errors.isEmpty())
        } finally { release.complete(Unit) }
    }
    @Test fun lockDuringInitialLoadDoesNotLoseThePrivateDraftOnTheNextUnlock() = fixture {
        drafts.saved = AmbitionDraft(phrase, AtelierStep.UNDERSTOOD.name, false)
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val loads = AtomicInteger()
        drafts.beforeLoad = { if (loads.incrementAndGet() == 1) {
            entered.countDown(); check(release.await(10, TimeUnit.SECONDS))
        } }
        val controller = controller()
        try {
            await("initial private load entered") { entered.count == 0L }
            val oldRestore = ReflectionHelpers.getField<Job>(controller, "restoreJob")
            controller.setInteractive(false)
            release.countDown(); withTimeout(10_000) { oldRestore.join() }
            assertEquals("", controller.presentation.value.phrase)
            assertEquals(phrase, drafts.saved?.phrase)
            controller.setInteractive(true)
            await("private draft loaded afresh after unlock") { controller.presentation.value.phrase == phrase }
            assertTrue(loads.get() >= 2)
            assertNull(controller.action.value)
            assertTrue(repo.current().isEmpty())
            assertTrue(errors.toString(), errors.isEmpty())
        } finally { release.countDown() }
    }
    @Test fun anExplicitlyConfirmedWriteFinishesOnceAcrossLockWithoutStartingAnotherReview() = fixture {
        val controller = controller()
        controller.edit(phrase); controller.confirmUnderstanding(); await("path") { !controller.busy.value }
        controller.prepareAdoption(); await("P4") { !controller.busy.value }
        assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
        val queue = ReflectionHelpers.getField<Mutex>(repo, "mutex")
        val owner = Any(); var held = false
        try {
            queue.lock(owner); held = true
            controller.confirmAdoption()
            assertEquals(ActionPhase.WRITING, controller.action.value?.phase)
            controller.setInteractive(false)
            assertEquals(ActionPhase.WRITING, controller.action.value?.phase)
            controller.confirmAdoption()
            queue.unlock(owner); held = false
            await("one actual committed program") { receipts.size == 1 }
            val goal = Snapshot(Repository(db).current(), true).goals.single()
            assertEquals(phrase, goal.name)
            assertEquals(ActionPhase.DONE, controller.action.value?.phase)
            assertEquals(goal.id, controller.adoptedGoalId.value)
            controller.setInteractive(true)
            controller.prepareAdoption(); controller.confirmAdoption()
            assertEquals(listOf(goal), Snapshot(repo.current(), true).goals)
            assertEquals(1, receipts.size)
            controller.consumeAdoptionNavigation(goal.id)
            assertEquals("", controller.presentation.value.phrase)
            assertNull(controller.action.value)
            assertNull(controller.adoptedGoalId.value)
        } finally { if (held) queue.unlock(owner) }
    }
    @Test fun aQueuedCloseOfTheCanonicalEditorCannotRestartTheSuspendedCreationWhileLocked() = fixture {
        val controller = controller()
        controller.edit(phrase); controller.confirmUnderstanding(); await("creation path") { !controller.busy.value }
        val selectedText = "Courir 10 km en 50 minutes"
        val pack = ContentPack.load()
        val project = CheminProjector.project(AmbitionUnderstanding.understand(selectedText), repo.ambitionFacts(pack))
        val goal = AmbitionAdoption.goal(project, 0, System.currentTimeMillis())
        repo.createGoals(listOf(goal))
        controller.openGoal(goal.id)
        await("canonical editor is current") { !controller.busy.value && controller.presentation.value.phrase == selectedText }
        controller.setInteractive(false)
        val before = repo.current()
        val queue = ReflectionHelpers.getField<Mutex>(repo, "mutex")
        val owner = Any(); var held = false
        try {
            queue.lock(owner); held = true
            controller.closeEditor() // A close gesture may already be queued when the lock hides its window.
            assertEquals(phrase, controller.presentation.value.phrase)
            assertNull(controller.editingGoalId.value)
            assertFalse("A hidden restored creation must not launch a canonical calculation", controller.busy.value)
            assertNull(controller.action.value)
            queue.unlock(owner); held = false
            assertEquals(before, repo.current())
            controller.setInteractive(true)
            await("the same creation is freshly read only after unlock") {
                !controller.busy.value && controller.presentation.value.path.canonicalRevision != null
            }
            assertEquals(phrase, controller.presentation.value.phrase)
            assertEquals(listOf(goal), Snapshot(repo.current(), true).goals)
            assertTrue(receipts.isEmpty())
        } finally { if (held) queue.unlock(owner) }
    }

}
