package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.actions.ActionPhase
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual Room, atelier controller, existing guided benchmark actions and P4; no model or app clone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class AmbitionAtelierReturnContinuityTest {
    private val pack = ContentPack.load()
    private val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
    private val creation = "Courir un marathon en 3 h 30 l'an prochain"
    private class DraftMemory : AmbitionDraftPersistence {
        @Volatile var saved: AmbitionDraft? = null
        var beforeLoad: () -> Unit = {}
        override fun load(): AmbitionDraft? { beforeLoad(); return saved }
        override fun save(draft: AmbitionDraft) { saved = draft }
        override fun clear() { saved = null }
    }
    private class Fixture(val repo: Repository, val db: LocalDatabase) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val drafts = DraftMemory()
        val receipts = CopyOnWriteArrayList<ActionReceipt>()
        val errors = CopyOnWriteArrayList<String>()
    }
    private fun test(body: suspend Fixture.() -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val f = Fixture(Repository(db), db)
        try { f.body() } finally { f.scope.cancel(); f.scope.coroutineContext[Job]?.join(); db.close() }
    }
    private suspend fun await(label: String, condition: () -> Boolean) {
        try { withTimeout(15_000) { while (!condition()) delay(10) } }
        catch (e: TimeoutCancellationException) { throw AssertionError(label, e) }
    }
    private fun choice(grip: String, text: String = phrase): AmbitionProtocolChoice {
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(text)), pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val protocol = pack.tests.single { it.id == "hang_max" }
        return AmbitionProtocolChoice(requirement.id, protocol.id, protocol.version,
            mapOf("grip" to grip, "load" to "bodyweight"))
    }
    private fun config(grip: String, text: String = phrase) = AmbitionProtocols.configure(text, pack, listOf(choice(grip, text)))
    private suspend fun Fixture.adopt(text: String = phrase): Goal {
        val selected = config("pronation", text)
        val facts = repo.ambitionFacts(pack)
        val project = CheminProjector.project(AmbitionUnderstanding.understand(text), facts,
            AmbitionProtocols.selections(text, facts, selected))
        val review = repo.prepareAmbition(project, 0, pack, configuration = selected)
        val gateway = AssistantGateway()
        val receipt = repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), pack)
        return Snapshot(repo.current(), true).goals.single { it.id == receipt.entity }
    }
    private fun Fixture.controller(receipt: (ActionReceipt) -> Unit = { receipts += it }) =
        AmbitionAtelierController(scope, repo, pack, drafts, receipt, errors::add)
    private suspend fun opened(controller: AmbitionAtelierController, id: String) {
        controller.openGoal(id)
        await("adopted editor read") { !controller.busy.value && controller.editingGoalId.value == id && controller.presentation.value.phrase == phrase }
    }
    private suspend fun Fixture.recordGuidedReference(): TestResult {
        val protocol = pack.tests.single { it.id == "hang_max" }
        val start = System.currentTimeMillis() - 1_800_000
        fun clock(elapsed: Long) = BenchmarkClock(start + elapsed, elapsed, "synthetic-boot")
        pack.equipment.forEach { repo.saveEquipment(null, it.copy(confirmed = true)) }
        val preparationAt = start - 6 * 86_400_000L
        val step = Step("SYNTHETIC-preparation-step", "dead_hang", Block.MAIN, 1,
            seconds = 10, load = Load(LoadKind.BODYWEIGHT), rest = 0, instruction = "", purpose = "")
        val plan = Plan("SYNTHETIC-preparation-plan", "SYNTHETIC préparation facile", "strength", listOf(step), calibration = true)
        var preparation = SessionReducer.start("SYNTHETIC-preparation", plan, preparationAt)
        preparation = SessionReducer.apply(preparation, Action("validate", preparation.id, ActionKind.VALIDATE,
            preparationAt + 10_000, 10_000, "synthetic-preparation-boot",
            SetResult("SYNTHETIC-easy-hang", step.id, step.exercise, step.block, 1, preparationAt + 10_000,
                step.load, seconds = 10, rir = 4, rpe = 6.0, techniqueOk = true, context = "calibration")))
        preparation = SessionReducer.apply(preparation, Action("ready", preparation.id, ActionKind.READY,
            preparationAt + 11_000, 11_000, "synthetic-preparation-boot"))
        preparation = SessionReducer.apply(preparation, Action("finish", preparation.id, ActionKind.FINISH,
            preparationAt + 12_000, 12_000, "synthetic-preparation-boot"))
        repo.saveActivity(null, SessionReducer.activity(preparation, "UTC"))
        val planner = BenchmarkPlanning(pack, start)
        val input = repo.ambitionFacts(pack).journal.input
        assertTrue(planner.errors(protocol, input, emptyList()).toString(), planner.errors(protocol, input, emptyList()).isEmpty())
        val run = planner.create("SYNTHETIC-measured-hang", protocol,
            BenchmarkConditions("pronation", warmupDose = 1), input, emptyList(), clock(0))
        val warmup = run.warmup
        repo.startBenchmark(run, repo.current().map { it.id }.toSet())
        suspend fun act(action: BenchmarkAction) = repo.actBenchmark(action, repo.current().map { it.id }.toSet())
        var elapsed = 0L
        warmup.forEachIndexed { index, step ->
            elapsed += maxOf(step.seconds ?: 0, 60) * 1000L
            act(BenchmarkAction("warmup-$index", run.id, BenchmarkActionKind.WARMUP_DONE, clock(elapsed),
                BenchmarkWarmupFact(step.id, start + elapsed, step.reps, step.seconds, true, step.distanceM)))
        }
        act(BenchmarkAction("begin", run.id, BenchmarkActionKind.BEGIN, clock(960_000)))
        act(BenchmarkAction("stop", run.id, BenchmarkActionKind.STOP, clock(980_000)))
        act(BenchmarkAction("save", run.id, BenchmarkActionKind.SAVE, clock(1_000_000), value = 20.0,
            seconds = 20.0, respected = true))
        return Snapshot(repo.current(), true).tests.single { it.id == run.id }
    }

    @Test fun adoptedProtocolDraftSurvivesLockAndAnActualGuidedReferenceThenOnlyItsExplicitP4UpdatesTheSameGoal() = test {
        val source = adopt()
        val controller = controller()
        await("initial restoration") { controller.creationInputReady.value }
        controller.edit(creation)
        controller.confirmUnderstanding(); await("creation calculation") { !controller.busy.value }
        opened(controller, source.id)
        controller.updateProtocolChoice(choice("supination")); await("draft protocol") { !controller.busy.value }
        val selected = controller.configuration.value
        controller.setInteractive(false); controller.setInteractive(true)
        await("unlocked original draft") { !controller.busy.value }
        assertEquals(selected, controller.configuration.value)
        assertEquals(phrase, controller.presentation.value.phrase)
        assertEquals(source, Snapshot(repo.current(), true).goals.single())
        val reference = recordGuidedReference()
        assertEquals(20.0, reference.value, 0.0)
        controller.refresh(); await("return from true benchmark") { !controller.busy.value }
        controller.openGoal(source.id); await("same goal explicit return") { !controller.busy.value }
        assertEquals(selected, controller.configuration.value)
        assertEquals(source, Snapshot(repo.current(), true).goals.single())
        controller.prepareAdoption(); await("configuration P4") { !controller.busy.value }
        assertEquals(errors.toString(), ActionPhase.PREPARED, controller.action.value?.phase)
        controller.confirmAdoption(); controller.confirmAdoption()
        await("one configuration acknowledgement") { receipts.size == 1 }
        val stored = Snapshot(repo.current(), true).goals.single()
        assertEquals(source.id, stored.id); assertEquals(source.name, stored.name)
        assertEquals(selected, stored.ambitionConfiguration)
        assertEquals(listOf(reference), Snapshot(repo.current(), true).tests)
        controller.consumeAdoptionNavigation(stored.id)
        assertEquals(creation, controller.presentation.value.phrase)
        assertNull(controller.editingGoalId.value); assertNull(controller.action.value)
        assertEquals(1, receipts.size)
    }

    @Test fun anUpdatedSourceCannotSilentlyRebaseThePreservedProtocolDraftOrPrepareARevision() = test {
        val source = adopt()
        val controller = controller(); opened(controller, source.id)
        controller.updateProtocolChoice(choice("supination")); await("draft conditions") { !controller.busy.value }
        val selected = controller.configuration.value
        val current = source.copy(priority = 1.5, modified = source.modified + 1)
        repo.saveGoal(source, current)
        val before = repo.current()
        controller.setInteractive(false); controller.setInteractive(true)
        await("stale source was reread") { !controller.busy.value }
        assertEquals(selected, controller.configuration.value)
        assertEquals(phrase, controller.presentation.value.phrase)
        assertTrue(controller.notice.value.orEmpty().contains("a changé"))
        controller.prepareAdoption(); await("stale prepare refused") { !controller.busy.value }
        assertNull(controller.action.value); assertTrue(receipts.isEmpty())
        assertEquals(before, repo.current())
        assertEquals(current, Snapshot(repo.current(), true).goals.single())
    }

    @Test fun openingAnAdoptedGoalBeforePrivateDraftRestorationCannotReplaceTheSuspendedCreationWithEmptyText() = test {
        val source = adopt()
        val saved = AmbitionDraft(creation, "UNDERSTOOD", false, null)
        drafts.saved = saved
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        drafts.beforeLoad = { entered.countDown(); check(release.await(10, TimeUnit.SECONDS)) }
        val controller = controller()
        try {
            assertTrue(entered.await(10, TimeUnit.SECONDS))
            controller.openGoal(source.id)
            assertNull(controller.editingGoalId.value)
            release.countDown()
            await("deferred adopted editor") { !controller.busy.value && controller.editingGoalId.value == source.id }
            controller.closeEditor()
            assertEquals(saved.phrase, controller.presentation.value.phrase)
            assertNull(controller.editingGoalId.value)
            assertEquals(source, Snapshot(repo.current(), true).goals.single())
            assertTrue(receipts.isEmpty())
        } finally { release.countDown() }
    }

    @Test fun aStaleExpectedSourcePreparationDoesNotCancelAnotherCurrentReviewedConfiguration() = test {
        val first = adopt(); val second = adopt("Je veux tenir un dead hang de 90 secondes en pronation.")
        val changed = second.copy(priority = 1.5, modified = second.modified + 1)
        repo.saveGoal(second, changed)
        val valid = repo.prepareAmbitionConfiguration(first.id, config("supination"), pack, expectedGoal = first)
        val before = repo.current()
        try { repo.prepareAmbitionConfiguration(second.id, config("supination"), pack, expectedGoal = second); fail("Stale source must refuse") }
        catch (_: IllegalArgumentException) { }
        assertEquals(before, repo.current())
        val gateway = AssistantGateway()
        repo.confirmAmbitionConfiguration(valid, gateway, gateway.approveReviewed(valid.request, false), pack)
        val goals = Snapshot(repo.current(), true).goals
        assertEquals(config("supination"), goals.single { it.id == first.id }.ambitionConfiguration)
        assertEquals(changed, goals.single { it.id == second.id })
        assertEquals(2, goals.size)
    }
    @Test fun aCommittedRevisionReceiptCannotCloseOrReadoptTheNextCanonicalEditor() = test {
        val first = adopt()
        val second = adopt("Je veux tenir un dead hang de 90 secondes en pronation.")
        lateinit var controller: AmbitionAtelierController
        controller = controller { receipt ->
            receipts += receipt
            controller.consumeAdoptionNavigation(receipt.entity)
            controller.openGoal(second.id)
        }
        opened(controller, first.id)
        controller.updateProtocolChoice(choice("supination")); await("first revision draft") { !controller.busy.value }
        controller.prepareAdoption(); await("first revision P4") { !controller.busy.value }
        assertEquals(errors.toString(), ActionPhase.PREPARED, controller.action.value?.phase)
        controller.confirmAdoption(); controller.confirmAdoption()
        await("current second editor after first acknowledgement") {
            receipts.size == 1 && !controller.busy.value && controller.editingGoalId.value == second.id &&
                controller.presentation.value.phrase == second.name
        }
        assertNull(controller.adoptedGoalId.value); assertNull(controller.action.value)
        assertEquals(second.ambitionConfiguration, controller.configuration.value)
        controller.confirmAdoption()
        assertEquals(1, receipts.size)
        val goals = Snapshot(repo.current(), true).goals
        assertEquals(2, goals.size)
        assertEquals(second, goals.single { it.id == second.id })
        assertEquals(config("supination"), goals.single { it.id == first.id }.ambitionConfiguration)
    }

    @Test fun aPausedAmbitionKeepsItsConditionsEditableWithoutDisplayingOrAdoptingANewPrescription() = test {
        val source = adopt()
        val paused = source.copy(status = GoalStatus.PAUSED, modified = source.modified + 1)
        repo.saveGoal(source, paused)
        val controller = controller(); opened(controller, source.id)
        assertTrue(controller.presentation.value.path.sessions.isEmpty())
        assertTrue(controller.notice.value.orEmpty().contains("pause"))
        controller.updateProtocolChoice(choice("supination")); await("paused protocol draft") { !controller.busy.value }
        controller.prepareAdoption(); await("paused metadata P4") { !controller.busy.value }
        assertEquals(errors.toString(), ActionPhase.PREPARED, controller.action.value?.phase)
        controller.confirmAdoption(); await("paused conditions acknowledged") { receipts.size == 1 }
        val state = Snapshot(repo.current(), true)
        assertEquals(GoalStatus.PAUSED, state.goals.single().status)
        assertEquals(config("supination"), state.goals.single().ambitionConfiguration)
        assertTrue(state.activities.isEmpty()); assertTrue(state.sessions.isEmpty()); assertTrue(state.tests.isEmpty())
    }

}
