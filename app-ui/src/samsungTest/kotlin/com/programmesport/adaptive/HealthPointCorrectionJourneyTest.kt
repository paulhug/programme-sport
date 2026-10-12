package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.healtharchive.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h640dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPointCorrectionJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun isolatedPointCanBeExcludedAndRestoredAndActivityTypeIsSaved() {
        val db=SyntheticHealthDatabase();val data=db.data
        try {
            val activity=CorrectionFixtures.activity(1,5000);val pulse=EpisodeFixtures.record(2)
            data.confirm(EpisodeFixtures.put(data,listOf(activity,pulse)).id,true)
            fun rebuild()=HealthEpisodes.build(data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(4000)).records,corrections=data.corrections()).single()
            var episode by mutableStateOf(rebuild())
            compose.setContent { MaterialTheme { SamsungEpisodeDetail(episode,{},correct={ c->
                withContext(Dispatchers.IO) { data.correct(c) }
                episode=withContext(Dispatchers.Default) { rebuild() }
            }) {} } }
            compose.waitUntil(15000) { compose.onAllNodesWithTag("health-point-decision").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("health-point-decision").performScrollTo().performClick()
            assertTrue(data.corrections().history.isEmpty())
            compose.onNodeWithTag("health-point-confirm").performScrollTo().performClick()
            compose.waitUntil(15000) { data.corrections().history.size==1 }
            compose.waitUntil(15000) { compose.onAllNodesWithText("Points exclus des calculs locaux · 1").fetchSemanticsNodes().isNotEmpty() }
            assertTrue(HealthEpisodes.series(rebuild()).isEmpty())
            compose.onNodeWithText("Points exclus des calculs locaux · 1").performScrollTo().performClick()
            compose.onNodeWithText("Réintégrer ce point aux calculs").performScrollTo().performClick()
            compose.onNodeWithTag("health-point-confirm").performScrollTo().performClick()
            compose.waitUntil(15000) { data.corrections().history.size==2 }
            compose.onNodeWithTag("health-corrections-open").performScrollTo().performClick()
            compose.onNodeWithText("Type : Trail").performScrollTo().performClick()
            compose.onNodeWithTag("health-correction-confirm").performScrollTo().performClick()
            compose.waitUntil(15000) { data.corrections().history.size==3 }
            assertEquals(HealthEpisodeKind.TRAIL,rebuild().kind)
            assertEquals(1,HealthEpisodes.series(rebuild()).single().points.size)
            assertEquals(pulse,data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(4000)).records.single { it.raw.key==pulse.key }.raw)
        } finally { db.helper.close() }
    }
}
