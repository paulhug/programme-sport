package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Audit bêta : l'écran Assistant reçoit le Snapshot du tableau de bord, qui ne porte jamais les
 * preuves raw_activity. Une activité saisie à la main (sans aucune donnée de santé) doit rester
 * lisible par l'assistant quand l'accès Santé est coupé, exactement comme avec le journal complet.
 * Activité synthétique.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AssistantDashboardProvenanceTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L

    @Test fun `a manual activity stays readable by the assistant without health access on the dashboard snapshot`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "Europe/Paris", assistantHealthAccess = false)), now - 10_000)
            repo.saveActivity(Activity("manual-run", "run", now - 3_600_000, "Europe/Paris", duration = 1_800, distanceM = 5_000.0,
                sources = listOf(Source(Origin.MANUAL, "Saisie", at = now - 3_600_000))))
            fun visible(entries: List<Entry>) = AssistantModelPrivacy.world(assistantWorld(Snapshot(entries, true), pack, now)).activities.map { it.id }
            val full = visible(repo.current())
            assertEquals("Le journal complet prouve que l'activité est une saisie publique", listOf("manual-run"), full)
            val dashboard = Snapshot(repo.dashboard.first(), true)
            val sent = AssistantModelPrivacy.world(assistantWorld(dashboard, pack, now, provenanceEntries = activityProofHeads(repo, dashboard)))
            assertEquals("L'écran lit le Snapshot du tableau de bord : même réponse attendue", full, sent.activities.map { it.id })
            assertEquals("Les révisions du journal lues par l'assistant restent celles du tableau de bord",
                assistantWorld(dashboard, pack, now).journalRevisions, sent.journalRevisions)
        } finally { db.close() }
    }
}
