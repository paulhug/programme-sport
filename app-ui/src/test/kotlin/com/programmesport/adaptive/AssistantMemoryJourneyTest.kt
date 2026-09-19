package com.programmesport.adaptive

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantMemoryJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Test fun olderFactsRemainReachableWithoutLoadingTheWholeArchive() {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            runBlocking {
                repeat(25) {i ->
                    val goal=Goal("g$i","Adresse $i",null,"custom_progress",null,"",1.0,null,GoalStatus.ACTIVE,i.toLong(),i.toLong())
                    repo.put("goal",goal.id,Codec.json.encodeToString(goal),i.toLong())
                }
            }
            compose.setContent {MaterialTheme {Page("Recherche","Journal") {AssistantMemoryPanel(repo,MemoryQuery("Adresse",setOf("goal")))}}}
            compose.waitUntil(10000) {compose.onAllNodesWithText("Faits plus anciens").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithText("Faits plus anciens").performScrollTo()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) {it()}
            compose.waitUntil(10000) {compose.onAllNodesWithText("Page 2 · les faits plus anciens restent conservés.").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithText("Adresse 0",substring=true).performScrollTo().assertExists()
            compose.onNodeWithText("Faits plus récents").performScrollTo()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) {it()}
            compose.waitUntil(10000) {compose.onAllNodesWithText("Page 1 · les faits plus anciens restent conservés.").fetchSemanticsNodes().isNotEmpty()}
        } finally {db.close()}
    }
}
