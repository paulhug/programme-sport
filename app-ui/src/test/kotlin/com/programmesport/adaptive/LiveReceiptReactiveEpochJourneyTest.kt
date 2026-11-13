package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.Job
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** SDK written only. Actual rememberLiveSheetReceipt + AppModel; no G/H lookup API, no fake store or journal receipt. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class LiveReceiptReactiveEpochJourneyTest {
    @get:Rule val compose = createComposeRule()
    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }
    private val clock = BenchmarkClock(1800000000000, 1000, "SYNTHETIC-reactive")
    private val source = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(
        Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = ""))), clock.wall, clock)
    private var last: LiveSheetReceipt? = null
    private var memory: LiveSheetReceiptMemory? = null
    private fun show(vm: AppModel, owner: Owner, session: MutableState<Session>): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MaterialTheme {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                val receipt = rememberLiveSheetReceipt(vm, session.value, "budget")
                val storeOwner = requireNotNull(LocalViewModelStoreOwner.current)
                Text("receipt:${receipt.record.key}:${receipt.pending}:${receipt.saved}")
                SideEffect {
                    last = receipt
                    memory = ViewModelProvider(storeOwner).get("training-live-sheet-receipts", LiveSheetReceiptMemory::class.java)
                }
            }
        } }
        compose.waitForIdle()
        return restoration
    }

    @Test fun reactiveEpochStillInvalidatesTheRenderedReceiptWhileLifecycleCollectionIsStopped() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        vm.dataEpoch.value = 1
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.CREATED }
        show(vm, owner, mutableStateOf(source))
        val first = requireNotNull(last)
        compose.runOnIdle { assertNotNull(first.begin()) }
        compose.runOnIdle { vm.dataEpoch.value = 2 }
        compose.awaitOrDump("standalone reactive collection while CREATED", 15000) { last?.record !== first.record }
        val stale = requireNotNull(last)
        assertEquals(1L, stale.record.epoch) // Old saved opening, never rebased to replacement data.
        compose.runOnIdle {
            assertFalse(stale.belongs(source, "budget")); assertNull(stale.begin())
            stale.retire()
        }
        assertEquals(1L, requireNotNull(last).record.epoch)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertFalse(requireNotNull(last).belongs(source, "budget"))
        assertNull(requireNotNull(last).begin())
        assertTrue(source.actual.isEmpty())
    }

    @Test fun sameEpochRecreationKeepsTheOriginalPendingTokenAndAcknowledgesOnlyThatRecordWithoutRebasingItsSource() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        vm.dataEpoch.value = 1
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.RESUMED }
        val current = mutableStateOf(source)
        val restoration = show(vm, owner, current)
        val first = requireNotNull(last)
        var token: LiveSheetReceiptMemory.Attempt? = null
        compose.runOnIdle { token = first.begin() }
        assertNotNull(token)
        val paused = SessionReducer.apply(source, Action("pause", source.id, ActionKind.PAUSE,
            clock.wall + 10, clock.mono + 10, clock.boot))
        compose.runOnIdle { current.value = paused }
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        val recreated = requireNotNull(last)
        assertSame(first.record, recreated.record)
        assertEquals(source, recreated.source)
        assertNotEquals(paused, recreated.source)
        assertTrue(recreated.pending)
        compose.runOnIdle { first.saved(requireNotNull(token)) }
        assertTrue(recreated.saved); assertFalse(recreated.pending)
        assertTrue(source.actual.isEmpty()); assertTrue(paused.actual.isEmpty())
    }

    @Test fun actualFactoryCallbacksReadFreshVmEpochBeforeCollectorsOrAnotherFrameCanRetireTheCache() {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        vm.dataEpoch.value = 1
        val owner = Owner().also { it.registry.currentState = Lifecycle.State.RESUMED }
        show(vm, owner, mutableStateOf(source))
        val first = requireNotNull(last)
        compose.runOnIdle {
            val token = requireNotNull(first.begin())
            val cache = requireNotNull(memory)
            ReflectionHelpers.getField<Job>(cache, "epochJob").cancel()
            vm.dataEpoch.value = 2
            assertTrue(cache.owns(first.record, 1)) // Callback proof cannot accidentally pass because the observer already removed the record.
            assertFalse(first.belongs(source, "budget")); assertNull(first.begin())
            first.saved(token); first.failed(token, "late failure"); first.retire()
            assertFalse(first.saved); assertNull(first.error)
            assertTrue(cache.owns(first.record, 1))
        }
        compose.awaitOrDump("old opening stays detached after reactive update", 15000) { last?.record !== first.record }
        assertEquals(1L, requireNotNull(last).record.epoch) // retire must not promote this stale screen to epoch2.
        assertFalse(requireNotNull(last).belongs(source, "budget"))
    }
}
