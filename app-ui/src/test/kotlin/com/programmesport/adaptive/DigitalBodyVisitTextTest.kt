package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.ContentPack
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.body.BodyLayer
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34], application=TestSportApplication::class)
class DigitalBodyVisitTextTest {
    @get:Rule val compose=createComposeRule()

    @Test fun bodyUsesTheVisitTitleAndKeepsProvenanceInItsDetailInsteadOfChipSubtitles() {
        val world=SelfWorld(pack=ContentPack.load(),anatomy=AnatomyV2.default.exercises,
            now=1_800_000_000_000L,zone=ZoneId.of("UTC"))
        compose.setContent {MaterialTheme {
            DigitalBody2027(world,null,{}, {},prepareFigure={null},openPlan={})
        }}
        compose.awaitOrDump("commandes du corps prêtes") {
            compose.onAllNodesWithTag("body-details").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("body-layer-title").assertTextEquals("Ton corps cette semaine")
        for (subtitle in listOf("estimation","déclaré","pratique")) {
            compose.onNodeWithText(subtitle,useUnmergedTree=true).assertDoesNotExist()
        }
        for (label in listOf("Sollicitation","Charges","Mobilité")) {
            compose.onNodeWithText(label,useUnmergedTree=true).assertExists()
        }
        compose.onNodeWithTag("body-honesty").assertTextEquals(BodyLayer.LOAD.honestyFr)
        compose.onNodeWithTag("body-layer-LOAD",useUnmergedTree=true)
            .assertContentDescriptionContains(BodyLayer.LOAD.honestyFr,substring=true)
    }
}
