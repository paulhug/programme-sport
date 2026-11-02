package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionConfiguredPageBindingTest {
    @Test fun legacyGoalStaysReadableAndStaleConfigurationNeverSilentlyBecomesAnUnconfiguredPlan() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val pack = ContentPack.load()
            val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
            val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), repo.ambitionFacts(pack))
            val legacy = AmbitionAdoption.goal(project, 0, System.currentTimeMillis())
            repo.createGoals(listOf(legacy))
            val legacyPage = AmbitionPageBinding.read(repo, pack, legacy.id)
            assertTrue(legacyPage.isCurrent)
            assertEquals(legacy, legacyPage.goal)
            assertNull(legacy.ambitionConfiguration)
            val obsolete = legacy.copy(ambitionConfiguration = AmbitionProtocols.configure(phrase, pack, emptyList())
                .copy(packFingerprint = "0".repeat(64)))
            repo.put("goal", obsolete.id, Codec.json.encodeToString(obsolete))
            val before = repo.current()
            val page = AmbitionPageBinding.read(repo, pack, obsolete.id)
            assertFalse(page.isCurrent)
            assertEquals(obsolete, page.goal)
            assertNull(page.seal)
            assertTrue(page.path.sessions.isEmpty())
            assertTrue(page.proofs.isEmpty())
            assertTrue(page.path.waitingFr!!.contains("conditions"))
            assertEquals(before, repo.current())
        } finally { db.close() }
    }
}
