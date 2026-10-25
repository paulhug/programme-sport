package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class HealthMultiYearResumeTest {
    @Test fun interruptedThreeYearReadResumesPersistedPagesAndPublishesBeforeProviderCall() = runBlocking {
        HealthFactDatabase().use { fixture ->
            val calls = mutableListOf<Instant>()
            val caller = Thread.currentThread()
            var published: HealthImportRun? = null
            val transport = object : HealthConnectArchiveTransport {
                override suspend fun allowed(type: String) = true
                override suspend fun reserve(type: String) = "SYNTHETIC-token"
                override suspend fun changes(type: String, token: String) =
                    HealthConnectSourceChanges(emptyList(), "SYNTHETIC-next", false, false)
                override suspend fun snapshot(type: String, from: Instant, until: Instant, cursor: ArchiveCursor): ArchiveBatch {
                    assertNotSame("Mapping must not occupy the collector/UI thread", caller, Thread.currentThread())
                    assertNotNull(published?.diagnostic)
                    calls.add(from)
                    return ArchiveBatch(cursor, cursor.copy(page=cursor.page+1, complete=true), emptyList())
                }
            }
            val importer = HealthConnectDataImport(fixture.data, transport)
            val initial = importer.begin(HealthConnectImportChoice("2023-01-01", "2026-01-01", "UTC", listOf("StepsRecord")))
            assertTrue(initial.tasks.size > 36)
            try {
                importer.collect(initial.id) {
                    published = it
                    if (it.pages == 3) throw CancellationException("SYNTHETIC interruption")
                }
                fail("Expected interruption")
            } catch (_: CancellationException) { }
            assertEquals(HealthImportStatus.PAUSED, fixture.data.run(initial.id)!!.status)
            assertEquals(3, fixture.data.run(initial.id)!!.pages)
            // New store and importer, using the durable cursor rather than screen state.
            val reopened = HealthDataStore(fixture.db)
            val completed = HealthConnectDataImport(reopened, transport).collect(initial.id) { published = it }
            assertEquals(HealthImportStatus.REVIEW, completed.status)
            assertEquals(calls.size, calls.distinct().size)
            assertEquals(initial.tasks.size, completed.pages)
            assertTrue(completed.tasks.all { it.cursor?.complete == true })
            assertNull(reopened.healthConnectCheckpoint("StepsRecord"))
        }
    }
}
