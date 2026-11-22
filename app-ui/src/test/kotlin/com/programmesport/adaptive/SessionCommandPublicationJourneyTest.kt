package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * CW-UX27-002 through the real screen gateway (AppModel → ActiveSessionRuntime → Repository).
 *
 * A person taps again as soon as the screen accepts input (`busy` false), from what is rendered
 * (`vm.state`). Before the fix, `busy` was released when the write was durable but before the
 * rendered snapshot carried it: an immediate resume was composed from the pre-pause revision and
 * refused STALE (« La commande n’a pas été engagée »), the session stayed paused and the next
 * validation never committed. No delay or publication wait is added by the test itself.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class SessionCommandPublicationJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }

    private fun start(vm: AppModel): Session {
        compose.awaitOrDump("journal", 20_000) { vm.state.value.loaded }
        val plan = ContentPack.load().templates.first { it.id == "foundation" }
        val clock = vm.activeSession.runtime.clock.now()
        val s = SessionReducer.start(UUID.randomUUID().toString(), plan, clock.wall, clock)
        compose.repositoryFixture { vm.repo.start(s, Decision(UUID.randomUUID().toString(), s.started, plan.id, emptyList())) }
        compose.runOnUiThread { vm.activeSession.startFromVisibleUi(s.id) }
        compose.awaitOrDump("séance rendue et observée", 20_000) {
            vm.state.value.live?.id == s.id && vm.activeSession.runtime.state.value.session?.id == s.id && !vm.busy.value
        }
        return s
    }

    private fun result(s: Session, id: String): SetResult {
        val step = s.plan.steps.first { it.id == s.current }
        return SetResult(id, step.id, step.exercise, step.block, s.actual.count { it.step == step.id } + 1,
            s.started, step.load, step.reps, step.seconds, step.distanceM, perSide = step.perSide)
    }

    /** Sends each intent the instant `busy` becomes false, built from the rendered session. */
    private fun fastUser(vm: AppModel, intents: List<ActionKind>): Int {
        val queue = ArrayDeque(intents)
        var saved = 0
        var sets = 0
        var job: Job? = null
        compose.runOnUiThread {
            job = CoroutineScope(Dispatchers.Main.immediate).launch {
                vm.busy.collect { busy ->
                    if (busy || queue.isEmpty() || vm.message.value != null) return@collect
                    val shown = vm.state.value.live ?: return@collect
                    val kind = queue.removeFirst()
                    vm.action(kind, if (kind == ActionKind.VALIDATE) result(shown, "set-${sets++}") else null,
                        onSaved = { saved++ })
                }
            }
        }
        try {
            compose.awaitOrDump("intentions engagées", 60_000) {
                vm.message.value != null || (queue.isEmpty() && !vm.busy.value)
            }
        } finally { job?.cancel() }
        assertNull("refus : ${vm.message.value} ${vm.activeSession.runtime.diagnostics.snapshot().filterKeys { it.startsWith("command_") }}",
            vm.message.value)
        return saved
    }

    @Test fun pauseThenImmediateResumeAndNextSetsCommitThroughTheScreenGateway() {
        val vm = vm(); val s = start(vm)
        val cycle = listOf(ActionKind.PAUSE, ActionKind.RESUME, ActionKind.VALIDATE, ActionKind.READY)
        val intents = cycle + cycle + cycle + ActionKind.FINISH
        assertEquals(intents.size, fastUser(vm, intents))
        compose.awaitOrDump("séance terminée relue") { vm.state.value.live == null && vm.state.value.activities.any { it.id == s.id } }
        val journal = compose.repositoryFixture { vm.repo.backup().entries }
        val stored = Codec.json.decodeFromString(Session.serializer(),
            journal.filter { it.kind == "session" && it.entity == s.id }.maxBy { it.recorded }.payload)
        assertNotNull(stored.finished)
        assertEquals(listOf("set-0", "set-1", "set-2"), stored.actual.map { it.id })
        assertEquals(intents.size, stored.actions.size)
        assertEquals(stored.actions.size, stored.actions.toSet().size)
        // One durable revision per accepted command plus the start; one activity; nothing duplicated.
        assertEquals(intents.size + 1, journal.count { it.kind == "session" && it.entity == s.id })
        assertEquals(1, journal.count { it.kind == "activity" && it.entity == s.id })
        assertEquals(stored.actual.map { it.id }, vm.state.value.activities.single { it.id == s.id }.sets.map { it.id })
    }

    @Test fun pauseThenActivityRecreationThenImmediateResumeIsApplied() {
        var vm = vm(); val s = start(vm)
        compose.runOnUiThread { vm.action(ActionKind.PAUSE) }
        // Only the screen's own gate: no wait for the rendered snapshot.
        compose.awaitOrDump("pause engagée") { !vm.busy.value }
        compose.activityRule.scenario.recreate()
        vm = vm()
        compose.runOnUiThread {
            assertEquals(Stage.PAUSED, vm.state.value.live?.stage)
            vm.action(ActionKind.RESUME)
        }
        compose.awaitOrDump("reprise engagée") { !vm.busy.value }
        assertNull(vm.message.value)
        val stored = requireNotNull(compose.repositoryFixture { vm.repo.activeSession() })
        assertEquals(s.id, stored.id)
        assertNotEquals(Stage.PAUSED, stored.stage)
        assertEquals(2, stored.timelineActions.size)
    }

    @Test fun doubleTapOnValidateRecordsOneSetAndNoRefusal() {
        val vm = vm(); start(vm)
        compose.awaitOrDump("bouton Valider") { compose.onAllNodesWithTag("training-validate").fetchSemanticsNodes().isNotEmpty() }
        compose.runOnUiThread {
            val shown = requireNotNull(vm.state.value.live)
            // Two taps in the same frame: different gesture identities, same rendered revision.
            vm.action(ActionKind.VALIDATE, result(shown, "first"))
            vm.action(ActionKind.VALIDATE, result(shown, "second"))
        }
        compose.awaitOrDump("validation engagée") { !vm.busy.value }
        assertNull(vm.message.value)
        val stored = requireNotNull(compose.repositoryFixture { vm.repo.activeSession() })
        assertEquals(listOf("first"), stored.actual.map { it.id })
        assertEquals(listOf("first"), vm.state.value.live?.actual?.map { it.id })
    }
}
