package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.ambition.AtelierStep
import com.programmesport.experience.actions.ActionPhase
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Actual controller, canonical Room journal and deliberately late optional work. No model inference is claimed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AmbitionAtelierAsyncOwnershipTest {
    private val first = "Courir un marathon en 3 h 30 l'an prochain"
    private val second = "Courir 10 km en 50 minutes"
    private class DraftMemory : AmbitionDraftPersistence {
        @Volatile var saved: AmbitionDraft? = null
        var onLoad: () -> Unit = {}
        var onSave: (AmbitionDraft) -> Unit = {}
        override fun load(): AmbitionDraft? { onLoad(); return saved }
        override fun save(draft: AmbitionDraft) { onSave(draft); saved = draft }
        override fun clear() { saved = null }
    }
    private class Fixture(val db: LocalDatabase) {
        val repo = Repository(db)
        val pack = ContentPack.load()
        val drafts = DraftMemory()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val errors = CopyOnWriteArrayList<String>()
        val receipts = CopyOnWriteArrayList<ActionReceipt>()
        fun controller(reader: (suspend (String) -> String?)? = null) = AmbitionAtelierController(scope, repo, pack, drafts,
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
    private fun job(controller: AmbitionAtelierController, name: String): Job? = ReflectionHelpers.getField(controller, name)

    @Test fun returningToTheSamePhraseCannotAcceptTheOlderNonCooperativeModelRequest() = fixture {
        val oldStarted = CompletableDeferred<Unit>(); val oldReturn = CompletableDeferred<Unit>()
        val currentStarted = CompletableDeferred<Unit>(); val currentReturn = CompletableDeferred<Unit>()
        val calls = AtomicInteger()
        val controller = controller { text ->
            if (text != first) return@controller null
            if (calls.incrementAndGet() == 1) {
                oldStarted.complete(Unit)
                withContext(NonCancellable) { oldReturn.await() }
                "SYNTHETIC old model response"
            } else {
                currentStarted.complete(Unit)
                withContext(NonCancellable) { currentReturn.await() }
                "SYNTHETIC current model response"
            }
        }
        try {
            controller.edit(first); withTimeout(10_000) { oldStarted.await() }
            val oldJob = requireNotNull(job(controller, "modelJob"))
            controller.edit(second); controller.edit(first)
            withTimeout(10_000) { currentStarted.await() }
            oldReturn.complete(Unit); withTimeout(10_000) { oldJob.join() }
            assertNull("Equal phrase text is not the old request's owner", controller.modelReading.value)
            assertEquals(first, controller.presentation.value.phrase)
            currentReturn.complete(Unit)
            await("current owned model answer") { controller.modelState.value == AmbitionLocalReadState.READY }
            assertEquals(first to "SYNTHETIC current model response", controller.modelReading.value)
            assertTrue(repo.current().isEmpty())
            assertTrue(errors.isEmpty())
        } finally { oldReturn.complete(Unit); currentReturn.complete(Unit) }
    }

    @Test fun openingACanonicalAmbitionWithTheSameWordsCannotAcquireTheCreationModelResponse() = fixture {
        val started = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val controller = controller {
            started.complete(Unit)
            withContext(NonCancellable) { release.await() }
            "SYNTHETIC old creation model response"
        }
        try {
            controller.edit(first); withTimeout(10_000) { started.await() }
            val oldJob = requireNotNull(job(controller, "modelJob"))
            val facts = repo.ambitionFacts(pack)
            val project = CheminProjector.project(AmbitionUnderstanding.understand(first), facts)
            val goal = AmbitionAdoption.goal(project, 0, System.currentTimeMillis())
            repo.createGoals(listOf(goal))
            val before = repo.current()
            controller.openGoal(goal.id)
            await("the selected canonical editor") { !controller.busy.value && controller.presentation.value.phrase == first }
            release.complete(Unit); withTimeout(10_000) { oldJob.join() }
            assertEquals(goal.id, controller.editingGoalId.value)
            assertNull(controller.modelReading.value)
            assertEquals(AmbitionLocalReadState.IDLE, controller.modelState.value)
            assertEquals(before, repo.current())
            controller.closeEditor()
            assertEquals(first, controller.presentation.value.phrase)
            assertNull(controller.editingGoalId.value)
            assertNull(controller.action.value)
            assertEquals(listOf(goal), Snapshot(Repository(db).current(), true).goals)
        } finally { release.complete(Unit) }
    }

    @Test fun anOlderDraftSaveFailureCannotReplaceTheCurrentDraftOrItsNotice() = fixture {
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        drafts.onSave = { draft -> if (draft.phrase == first) {
            entered.countDown()
            check(release.await(10, TimeUnit.SECONDS))
            throw IOException("SYNTHETIC old private diagnostic")
        } }
        val controller = controller()
        try {
            controller.edit(first)
            await("old private draft save entered") { entered.count == 0L }
            controller.edit(second)
            release.countDown()
            await("newer draft durably owns the persistence queue") { drafts.saved?.phrase == second && job(controller, "persistence")?.isCompleted == true }
            assertEquals(second, controller.presentation.value.phrase)
            assertNull(controller.notice.value)
            assertTrue(errors.toString(), errors.isEmpty())
            assertTrue(repo.current().isEmpty())
        } finally { release.countDown() }
    }

    @Test fun aLateRestorationErrorCannotOverrideThePhraseExplicitlyTypedAfterStartup() = fixture {
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        drafts.onLoad = {
            entered.countDown(); check(release.await(10, TimeUnit.SECONDS))
            throw IOException("SYNTHETIC old restoration failure")
        }
        val controller = controller()
        try {
            await("initial load in flight") { entered.count == 0L }
            controller.edit(second)
            release.countDown()
            withTimeout(10_000) { job(controller, "restoreJob")?.join() }
            await("explicit phrase persisted") { drafts.saved?.phrase == second }
            assertEquals(second, controller.presentation.value.phrase)
            assertNull(controller.notice.value)
            assertTrue(errors.toString(), errors.isEmpty())
            assertTrue(repo.current().isEmpty())
        } finally { release.countDown() }
    }

    @Test fun optionalModelFailureLeavesTheDeterministicProgramAndItsExplicitP4ReviewUsable() = fixture {
        val calls = AtomicInteger()
        val controller = controller {
            if (calls.incrementAndGet() == 1) throw IOException("SYNTHETIC offline model failure")
            "{\"goals\":[]}"
        }
        controller.edit(first)
        await("optional model unavailable") { controller.modelState.value == AmbitionLocalReadState.UNAVAILABLE }
        controller.confirmUnderstanding()
        await("deterministic current proposal") { !controller.busy.value }
        assertEquals(first, controller.presentation.value.phrase)
        assertNotNull(controller.presentation.value.path.canonicalRevision)
        controller.prepareAdoption()
        await("explicit deterministic review") { !controller.busy.value }
        assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
        val action = controller.action.value
        val before = repo.current()
        controller.retryModelRead()
        await("model retry has its own owner") { controller.modelState.value == AmbitionLocalReadState.READY }
        assertSame("Model availability cannot replace the reviewed canonical action", action, controller.action.value)
        assertEquals(before, repo.current())
        controller.confirmAdoption()
        await("one canonical program after P4") { receipts.size == 1 }
        val goal = Snapshot(repo.current(), true).goals.single()
        assertEquals(first, goal.name)
        assertNull(goal.baseline)
        assertNull(goal.target)
        assertTrue(Snapshot(repo.current(), true).activities.isEmpty())
        assertTrue(errors.toString(), errors.isEmpty())
    }

    @Test fun doubleConfirmationAndLateRepeatedPreparationCannotCreateASecondProgramBeforeNavigationIsConsumed() = fixture {
        val controller = controller()
        controller.edit(first); controller.confirmUnderstanding()
        await("initial path") { !controller.busy.value }
        controller.prepareAdoption(); await("initial P4") { !controller.busy.value }
        assertEquals(ActionPhase.PREPARED, controller.action.value?.phase)
        controller.confirmAdoption(); controller.confirmAdoption()
        await("one receipt") { receipts.size == 1 }
        val goal = Snapshot(repo.current(), true).goals.single()
        controller.prepareAdoption(); controller.prepareAdoption(); controller.confirmAdoption()
        assertEquals(ActionPhase.DONE, controller.action.value?.phase)
        assertFalse(controller.busy.value)
        assertEquals(listOf(goal), Snapshot(Repository(db).current(), true).goals)
        assertEquals(1, receipts.size)
        controller.consumeAdoptionNavigation(goal.id)
        controller.edit(second); controller.confirmUnderstanding()
        await("separately requested next draft") { !controller.busy.value }
        controller.prepareAdoption(); await("new explicit P4") { !controller.busy.value }
        controller.confirmAdoption(); await("separately confirmed second goal") { receipts.size == 2 }
        assertEquals(setOf(first, second), Snapshot(repo.current(), true).goals.map { it.name }.toSet())
    }
    @Test fun createDuringInitialLoadAndBackFromPreviewRetainTheSameExplicitProtocolConditions() = fixture {
        val text = "Je veux tenir un dead hang de 60 secondes en pronation."
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(text)), pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val protocol = pack.tests.single { it.id == "hang_max" }
        val choice = AmbitionProtocolChoice(requirement.id, protocol.id, protocol.version,
            mapOf("grip" to "pronation", "load" to "bodyweight"))
        val configuration = AmbitionProtocols.configure(text, pack, listOf(choice))
        drafts.saved = AmbitionDraft(text, AtelierStep.KNOWN.name, true, configuration)
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        drafts.onLoad = { entered.countDown(); check(release.await(10, TimeUnit.SECONDS)) }
        val controller = controller()
        try {
            await("slow initial draft read") { entered.count == 0L }
            controller.closeEditor(); controller.openCreation()
            assertEquals(text, drafts.saved?.phrase)
            release.countDown()
            await("the actual saved draft resumes at its phrase") { controller.presentation.value.phrase == text }
            assertFalse(controller.presentation.value.understanding.confirmed)
            assertEquals(configuration, controller.configuration.value)
            controller.confirmUnderstanding(); await("current protocol projection") { !controller.busy.value }
            controller.edit(text) // The real compact Back / Modify ambition callback supplies the same text.
            assertFalse(controller.presentation.value.understanding.confirmed)
            assertEquals(text, controller.presentation.value.phrase)
            assertEquals(configuration, controller.configuration.value)
            await("same conditions retained in the private draft") { drafts.saved?.understandingConfirmed == false && drafts.saved?.configuration == configuration }
            assertTrue(repo.current().isEmpty())
            assertNull(controller.action.value)
            assertTrue(errors.toString(), errors.isEmpty())
        } finally { release.countDown() }
    }

}
