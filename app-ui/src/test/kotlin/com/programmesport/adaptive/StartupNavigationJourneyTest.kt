package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.programmesport.LocalDatabase
import java.util.concurrent.Executor
import java.util.concurrent.ForkJoinPool
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Hold actual Room queries, not a fabricated Snapshot or a replacement screen. */
class DeferredJournalApplication : TestSportApplication() {
    val queries = DeferredJournalQueries()
    override fun createDatabase(): LocalDatabase =
        Room.inMemoryDatabaseBuilder(this, LocalDatabase::class.java)
            .setQueryExecutor(queries).build()
}

class DeferredJournalQueries : Executor {
    private val pending = mutableListOf<Runnable>()
    private var released = false
    val pendingCount: Int get() = synchronized(pending) { pending.size }
    override fun execute(command: Runnable) {
        synchronized(pending) {
            if (!released) { pending.add(command); return }
        }
        ForkJoinPool.commonPool().execute(command)
    }
    fun release() {
        val work = synchronized(pending) {
            released = true
            pending.toList().also { pending.clear() }
        }
        work.forEach { ForkJoinPool.commonPool().execute(it) }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = DeferredJournalApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StartupNavigationJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun openWhileJournalLoads(destination: String, entry: String) {
        val app = compose.activity.application as DeferredJournalApplication
        val model = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("une vraie lecture Room retenue avant le premier Snapshot") {
            app.queries.pendingCount > 0 && !model.state.value.loaded
        }
        // Deliberately model a slow disk read. This is fixture latency, not a sleep added
        // to the navigation helper or an increase of any existing test timeout.
        val disk = thread(isDaemon = true, name = "synthetic-journal-latency") {
            try { Thread.sleep(2_000) } catch (_: InterruptedException) { }
            finally { app.queries.release() }
        }
        try {
            compose.openProductDestination(destination)
            if (destination == "sync") {
                val advanced = compose.onNodeWithTag("health-sync-advanced").performScrollTo()
                if (advanced.fetchSemanticsNode().config[SemanticsProperties.ToggleableState] == ToggleableState.Off) advanced.performClick()
                advanced.assertIsOn()
            }
            try {
                compose.onNodeWithText(entry).performScrollTo().assertIsDisplayed()
            } catch (failure: AssertionError) {
                throw AssertionError("destination=$destination; journalLoaded=${model.state.value.loaded}\n${compose.screen()}", failure)
            }
            assertTrue("The real repository snapshot must be loaded", model.state.value.loaded)
        } finally {
            app.queries.release()
            disk.interrupt()
            disk.join(1_000)
        }
    }

    @Test fun settingsWaitsForTheJournalBeforeDataManagement() =
        openWhileJournalLoads("settings", "Ouvrir la gestion des données")

    @Test fun synchronizationWaitsForTheJournalBeforeSourceActions() =
        openWhileJournalLoads("sync", "Samsung Health")
}
