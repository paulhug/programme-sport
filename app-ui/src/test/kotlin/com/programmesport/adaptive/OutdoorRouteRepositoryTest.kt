package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
class OutdoorRouteRepositoryTest {
    @Test fun dashboardExcludesRoutesButExpeditionReadsPageAndOlderReferencesWithoutRevivingDeletedRoutes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val points = listOf(GeoPoint(48.0, 2.0), GeoPoint(48.001, 2.001))
            val saved = (1..12).map { n ->
                RunningRoute("route-$n", "Parcours $n", points.first(), points, 140.0, null, null,
                    mode=RunMode.TRAIL, computedAt=n.toLong())
            }
            saved.forEach { repo.put("route", it.id, Codec.json.encodeToString(it), it.computedAt) }
            assertTrue(Snapshot(repo.dashboard.first(), true).routes.isEmpty())
            val first = repo.routeSummaries(0).first()
            assertEquals(11, first.size)
            val pageIds = first.take(10).map { it.id }
            val older = saved.first { it.id !in pageIds }
            val loaded = readOutdoorRoutes(repo, pageIds, setOf(older.id, pageIds.first(), "absent"))
            assertEquals(11, loaded.size)
            assertEquals(older, loaded.single { it.id == older.id })
            assertEquals(2, repo.routeSummaries(10).first().size)
            repo.delete("route", older.id)
            assertFalse(readOutdoorRoutes(repo, pageIds, setOf(older.id)).any { it.id == older.id })
            assertNull(repo.route(older.id))
        } finally { db.close() }
    }
}
