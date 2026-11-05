package com.programmesport.adaptive

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real screen/importer/Room. Holding its actual shared read gate represents another admitted reader. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthConfirmationSkippedRunJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val owner = RestoreBackupOwnerRule()

    @Test fun aConfirmationRefusedByTheSharedReaderGateCannotRecordACompletedImport() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val repo = app.repo
        val db = app.fixtureJournalDatabase
        val gate = Mutex()
        val commits = AtomicInteger()
        val runs = mutableListOf<SyncRun>()
        val shown = mutableStateOf(true)
        val at = 1_789_560_000_000L
        val categories = setOf(HealthCategory.WEIGHT)
        val record = HealthImport.observation(HealthCategory.WEIGHT, "record/gated-weight", "weight", 80.0,
            "kg", at, "UTC", "SYNTHETIC source", at)
        val gateway = object : HealthGateway {
            override suspend fun access() = HealthAccess(HealthAvailability.AVAILABLE, categories)
            override suspend fun read(categories: Set<HealthCategory>, window: HealthWindow) = HealthReadResult(listOf(record))
            override suspend fun disconnect() = Unit
        }
        val importer = HealthImporter(gateway, repo::healthSnapshot, { review, choices ->
            commits.incrementAndGet()
            repo.importHealth(review, choices)
        }, gate = gate)
        var held = false
        try {
            owner.attach(db)
            compose.repositoryFixture { importer.read(categories, HealthWindow(at - 1, at + 1000, "UTC")) }
            assertFalse(importer.state.value.error)
            val preview = requireNotNull(importer.state.value.review)
            val before = compose.repositoryFixture { repo.backup().entries }
            compose.setContent { MaterialTheme {
                if (shown.value) HealthConnectScreen(importer, recordRun = { runs += it }, dismiss = {})
            } }
            compose.awaitOrDump("the actual confirmation is ready", 15_000) {
                !importer.state.value.busy && compose.onAllNodesWithTag("health-confirm").fetchSemanticsNodes().size == 1
            }
            compose.waitForIdle()
            runBlocking { gate.lock() }; held = true
            compose.onNodeWithTag("health-confirm").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("the actual importer declines the occupied shared gate", 15_000) { importer.state.value.skipped }
            compose.waitForIdle()
            assertEquals(0, commits.get())
            assertSame(preview, importer.state.value.review)
            assertEquals(before, compose.repositoryFixture { repo.backup().entries })
            compose.runOnIdle {
                assertTrue("An operation which never acquired the shared gate must not create an import receipt", runs.isEmpty())
            }

            gate.unlock(); held = false
            compose.onNodeWithTag("health-confirm").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("a later explicit confirmation records its real import", 15_000) {
                runs.size == 1 && !importer.state.value.busy
            }
            assertEquals(1, commits.get())
            compose.runOnIdle {
                assertEquals(SyncRunOutcome.COMPLETED.name, runs.single().outcomeName)
                assertEquals(1, runs.single().itemsSeen)
            }
            assertEquals(record.payload, compose.repositoryFixture { repo.current().single { it.entity == record.entity }.payload })
        } finally {
            if (held) gate.unlock()
            try { compose.runOnIdle { shown.value = false }; compose.waitForIdle() } finally { db.close() }
        }
    }
}
