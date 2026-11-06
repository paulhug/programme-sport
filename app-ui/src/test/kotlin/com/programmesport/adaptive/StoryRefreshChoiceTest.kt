package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp")
class StoryRefreshChoiceTest {
    @get:Rule val compose=createComposeRule()

    @Test fun galleryRecordFilterSurvivesAWorldRefreshButResetsWhenLeavingTheView() {
        val initial=SelfWorld(now=1_794_000_000_000,zone=ZoneId.of("UTC"))
        val world=mutableStateOf<SelfWorld?>(initial)
        compose.setContent { MaterialTheme(colorScheme=sportColors(false)) {
            Story2027(world.value,emptyMap(),null,{},{})
        } }
        compose.onNodeWithTag("story-view-gallery").performClick()
        fun awaitGallery() = compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("gallery-records").fetchSemanticsNodes().isNotEmpty()
        }
        awaitGallery()
        compose.onNodeWithTag("gallery-records").performClick().assertIsSelected()
        compose.runOnIdle { world.value=null }
        compose.onNodeWithTag("story-loading").assertExists()
        compose.onNodeWithTag("gallery-records").assertDoesNotExist()
        compose.runOnIdle { world.value=initial.copy(now=initial.now+60_000) }
        awaitGallery()
        compose.onNodeWithTag("story-view-gallery").assertIsSelected()
        compose.onNodeWithTag("gallery-records").assertIsSelected()
        compose.onNodeWithTag("gallery-all").assertIsNotSelected()
        compose.onNodeWithTag("story-view-chapters").performClick()
        compose.onNodeWithTag("story-view-gallery").performClick()
        awaitGallery()
        compose.onNodeWithTag("gallery-all").assertIsSelected()
        compose.onNodeWithTag("gallery-records").assertIsNotSelected()
    }
}
