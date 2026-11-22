package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Audit bêta : l'écran Assistant envoie le Snapshot du tableau de bord, qui ne porte jamais les
 * itinéraires. « Liste mes parcours » et la question sur un parcours choisi doivent répondre comme
 * avec le journal complet. Itinéraire synthétique.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AssistantOutdoorDashboardRoutesTest {
    private val route = RunningRoute("saved-route", "Boucle synthétique", GeoPoint(45.0, 6.0),
        listOf(GeoPoint(45.0, 6.0), GeoPoint(45.001, 6.001)), 1200.0, null, null,
        ascentM = 40.0, mode = RunMode.ROAD, source = "synthetic", computedAt = 1000L)

    @Test fun `saved routes are listed and a chosen route is read from the dashboard snapshot`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            repo.put("route", route.id, Codec.json.encodeToString(route))
            val full = Snapshot(repo.current(), true)
            val dashboard = Snapshot(repo.dashboard.first(), true)
            assertTrue("Le tableau de bord ne porte pas les itinéraires", dashboard.routes.isEmpty())
            val lease = repo.beginAssistantCommit("thread")
            val expected = AssistantOutdoorModelScope.read(repo, full, "Liste mes parcours", null, lease).map { it.id }
            assertEquals(listOf(route.id), expected)
            assertEquals(expected, AssistantOutdoorModelScope.read(repo, dashboard, "Liste mes parcours", null, lease).map { it.id })
            assertEquals(expected, AssistantOutdoorModelScope.read(repo, dashboard, "Explique le relief",
                AssistantContextSelection("route", route.id), lease).map { it.id })
        } finally { db.close() }
    }
}
