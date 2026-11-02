package com.programmesport.adaptive

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import java.time.*
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class BodyAmbitionHostRevisionTest {
    @get:Rule val compose = createComposeRule()
    @Test fun rawHeadsRefreshTheBodyEvenWhenDashboardRowsNeverChange() = runBlocking {
        val at = Instant.parse("2026-11-02T12:00:00Z").toEpochMilli()
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(at), ZoneOffset.UTC))
        val shown = AtomicReference<String?>(null)
        try {
            val before = repo.ambitionRevision()
            compose.setContent {
                BodyAmbitionHost(repo, ContentPack.load(), AnatomyV2.default.taxonomy, emptyList()) { state ->
                    val revision = (state as? BodyAmbitionState.Read)?.scene?.canonicalRevision
                    shown.set(revision)
                    Text(revision ?: "Lecture")
                }
            }
            compose.waitUntil(15_000) { shown.get() == before }
            val raw = RawActivityObservation("SYNTHETIC-body-raw",
                Activity("SYNTHETIC-body-activity", "bike", at, "UTC", duration = 600, sources = emptyList()), receivedAt = at)
            repo.put("raw_activity", raw.id, Codec.json.encodeToString(raw), at)
            val after = repo.ambitionRevision()
            assertNotEquals(before, after)
            // Main's dashboard deliberately excludes this kind, so the supplied list stays empty.
            compose.waitUntil(15_000) { shown.get() == after }
            assertEquals(after, shown.get())
        } finally { compose.runOnIdle { }; db.close() }
    }
}
