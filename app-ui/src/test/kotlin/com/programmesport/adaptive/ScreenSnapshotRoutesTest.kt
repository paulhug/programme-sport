package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Audit bêta, suspicions A et B : l'état de l'écran doit porter les itinéraires courants, sans
 * changer les têtes du tableau de bord (révisions inchangées). Itinéraire synthétique.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ScreenSnapshotRoutesTest {
    private val route = RunningRoute("saved-route", "Boucle synthétique", GeoPoint(45.0, 6.0),
        listOf(GeoPoint(45.0, 6.0), GeoPoint(45.001, 6.001)), 1200.0, null, null,
        ascentM = 40.0, mode = RunMode.ROAD, source = "synthetic", computedAt = 1000L)

    private val pack = Pack("synthetic", "1", 1, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

    private fun <T> withRepo(block: suspend (Repository) -> T): T = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db)) } finally { db.close() }
    }

    @Test fun `the screen state carries saved routes and keeps the dashboard heads`() = withRepo { repo ->
        repo.put("route", route.id, Codec.json.encodeToString(route))
        val screen = screenSnapshots(repo).first()
        assertEquals(listOf(route.id), screen.routes.map { it.id })
        assertEquals(repo.dashboard.first(), screen.entries)
        // A : SelfWorld de la lentille et des faits du corps.
        assertEquals(listOf(route.id), bodyFactsWorld(screen, pack, null, 0L, ZoneOffset.UTC)!!.routes.map { it.id })
    }

    @Test fun `a chosen saved route reaches the assistant context`() = withRepo { repo ->
        repo.put("route", route.id, Codec.json.encodeToString(route))
        val screen = screenSnapshots(repo).first()
        val selection = AssistantContextSelection("route", route.id)
        val lease = repo.beginAssistantCommit("thread")
        // B : ni la source exacte ni le monde de l'assistant ne refusent le parcours choisi.
        assertNull(AssistantScreenContextSource.refusal(repo, screen, selection, lease))
        assertNull(AssistantSelectedContext.missing(selection, assistantWorld(screen, pack, 0L, ZoneOffset.UTC)))
    }
}
