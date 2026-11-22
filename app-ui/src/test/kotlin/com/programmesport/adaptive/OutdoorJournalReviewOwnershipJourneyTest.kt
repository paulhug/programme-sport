package com.programmesport.adaptive

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/** Real Panel/runtime/Room. Only the existing database transaction is held to order the race. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1400dp", application = RecordingTestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(InternalComposeApi::class)
class OutdoorJournalReviewOwnershipJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun aReviewReturningAfterHistoryNavigationCannotOpenThePreviousTracesConfirmation() = reviewOwnership(false)

    @Test fun returningToTheSameTraceDoesNotReviveItsEarlierPendingReview() = reviewOwnership(true)

    private fun reviewOwnership(returnToFirst: Boolean) {
        val app = ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        var now = Instant.ofEpochMilli(1_800_000_000_000L)
        val runtime = OutdoorRecordingRuntime(app.outdoorRecording.store) { now }
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var blocker: Job? = null
        lateinit var compositionJob: Job
        fun jobsBelow(job: Job): Set<Job> = buildSet {
            job.children.forEach { child -> add(child); addAll(jobsBelow(child)) }
        }
        try {
            val ids = compose.repositoryFixture {
                suspend fun record(title: String): String {
                    runtime.start(OutdoorKind.RUN, title, null, null, true, true)
                    runtime.accept(45.0, 6.0, now, 4.0, null)
                    now = now.plusSeconds(10)
                    runtime.accept(45.0001, 6.0, now, 4.0, null)
                    runtime.finish()
                    return requireNotNull(runtime.state.value.metadata).id
                }
                val first = record("SYNTHETIC first trace")
                now = now.plusSeconds(3600)
                val second = record("SYNTHETIC second trace")
                runtime.inspect(first)
                first to second
            }
            compose.setContent {
                val job = checkNotNull(currentComposer.applyCoroutineContext[Job])
                SideEffect { compositionJob = job }
                MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutdoorRecordingPanel(runtime, null, {})
                } }
            }
            compose.awaitOrDump("initial completed trace and real repository ready") {
                vm.state.value.loaded && runtime.state.value.metadata?.id == ids.first &&
                    compose.onAllNodesWithTag("recording-journal-add").fetchSemanticsNodes().size == 1
            }
            val before = compose.repositoryFixture { app.repo.backup().entries }
            val repoMutex = ReflectionHelpers.getField<Mutex>(app.repo, "mutex")
            compose.waitUntil(20_000) { !repoMutex.isLocked }
            // Room transaction contention is real; no fake publication, review or deferred gateway.
            blocker = worker.launch {
                app.fixtureJournalDatabase.withTransaction {
                    entered.complete(Unit)
                    release.await()
                }
            }
            compose.waitUntil(20_000) { entered.isCompleted }
            compose.onNodeWithTag("recording-journal-add").performScrollTo()
            compose.waitForIdle()
            val jobsBeforeReview = jobsBelow(compositionJob)
            // The actual Button's accessibility action invokes its real onClick without creating touch/ripple jobs.
            compose.onNodeWithTag("recording-journal-add").performSemanticsAction(SemanticsActions.OnClick) { it() }
            // reviewOutdoor owns this mutex only AFTER publication(first) has completed.
            // Its transaction must now wait for the fixture's real Room transaction to finish.
            compose.waitUntil(20_000) { repoMutex.isLocked }
            // Capture the actual launched read, not a UI-enabled surrogate for its completion.
            // Any unrelated new coroutine makes this fixture refuse rather than pass prematurely.
            compose.waitForIdle() // Settle UI effects while the real read remains blocked by Room.
            val newScopeRoots = compositionJob.children.filter { it !in jobsBeforeReview }.toList()
            val readingScopes = newScopeRoots.map { root -> root to root.children.filter { it.isActive }.toList() }
                .filter { (_, launches) -> launches.isNotEmpty() }
            fun jobInventory() = newScopeRoots.take(12).joinToString { root ->
                "${root.javaClass.simpleName}(active=${root.isActive},done=${root.isCompleted},children=" +
                    root.children.take(8).joinToString { "${it.javaClass.simpleName}:${it.isActive}:${it.isCompleted}" } + ")"
            }
            assertEquals("One live read scope must remain after UI idle: ${jobInventory()}", 1, readingScopes.size)
            val launchedReads = readingScopes.single().second
            assertEquals("Capture the enclosing launch, not Room's nested transaction coroutine", 1, launchedReads.size)
            val pendingReview = launchedReads.single()
            assertFalse(pendingReview.isCompleted)
            compose.onNodeWithText("SYNTHETIC second trace", substring = true).performScrollTo().performClick()
            compose.awaitOrDump("history navigation changes the real runtime while the first review waits") {
                runtime.state.value.metadata?.id == ids.second
            }
            compose.waitForIdle() // Apply the Panel's source-change reset before releasing the old result.
            // La liste réelle affiche « titre · date » : lecture en sous-chaîne, comme la navigation.
            compose.onNodeWithText("SYNTHETIC second trace", substring = true).assertExists()
            if (returnToFirst) {
                compose.onNodeWithText("SYNTHETIC first trace", substring = true).performScrollTo().performClick()
                compose.awaitOrDump("return to the same source is a new UI ownership epoch") {
                    runtime.state.value.metadata?.id == ids.first
                }
                compose.waitForIdle()
                compose.onNodeWithText("SYNTHETIC first trace", substring = true).assertExists()
            }
            release.complete(Unit)
            compose.awaitOrDump("the actual old review coroutine completes after the Room transaction is released") {
                pendingReview.isCompleted
            }
            compose.waitForIdle() // Its completion includes onSuccess/finally; now apply their UI publication.
            compose.onNodeWithTag("recording-journal-confirm").assertDoesNotExist()
            compose.onNodeWithTag("recording-journal-add").assertIsEnabled()
            assertEquals(if (returnToFirst) ids.first else ids.second, runtime.state.value.metadata?.id)
            assertEquals(before, compose.repositoryFixture { app.repo.backup().entries })
        } finally {
            release.complete(Unit)
            compose.repositoryFixture { blocker?.join() }
            worker.cancel()
        }
    }
}
