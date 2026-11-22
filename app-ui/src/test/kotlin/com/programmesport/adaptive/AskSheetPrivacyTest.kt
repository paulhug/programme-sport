package com.programmesport.adaptive

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.copilot.*
import java.time.ZoneId
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Une mesure Santé sans accord : la lentille ne lit rien, ne dessine rien, et propose le réglage — rien de plus. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp")
class AskSheetPrivacyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun journalRefreshKeepsOnlyTheSameNodesDraftAndIntentWhileReadingTheNewScene() {
        val date=LocalDate.of(2026,11,6)
        val now=date.atTime(12,0).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val initial=SelfWorld(now=now,zone=ZoneId.of("UTC"))
        val refreshed=initial.copy(activities=listOf(Activity("synthetic-refresh","walk",now,"UTC",duration=600,
            sources=listOf(Source(Origin.MEASURED,"Synthetic",at=now)))))
        val world=mutableStateOf<SelfWorld?>(initial)
        val node=mutableStateOf<SelfNode>(SelfNode.Period(date,date.plusDays(1)))
        val callbackRevision=mutableStateOf("before")
        var sentScene:AskScene?=null
        var sentPrompt:String?=null
        var calledRevision:String?=null
        compose.setContent {
            val revision=callbackRevision.value
            androidx.compose.material3.MaterialTheme(colorScheme=sportColors(false)) {
                AskSheet(listOf(node.value),world.value,AskHandlers({}) { scene,prompt,_ ->
                    sentScene=scene;sentPrompt=prompt;calledRevision=revision
                },{},{},{})
            }
        }
        compose.onNodeWithTag("ask-intent-period-plan").performScrollTo().performClick()
        compose.onNodeWithTag("ask-free").performScrollTo().performTextInput("Ma question synthétique")
        compose.runOnIdle { world.value=null }
        compose.onNodeWithTag("ask-loading").assertExists()
        compose.onNodeWithTag("ask-free").assertDoesNotExist()
        compose.onNodeWithTag("ask-free-send").assertDoesNotExist()
        compose.onNodeWithTag("ask-title",useUnmergedTree=true).assertDoesNotExist()
        compose.runOnIdle { callbackRevision.value="after";world.value=refreshed }
        compose.onNodeWithTag("ask-free").performScrollTo().assertTextContains("Ma question synthétique")
        compose.onNodeWithTag("ask-intent-period-plan").assertContentDescriptionEquals("Préparer : Planifier la suite, ouvert")
        compose.onNodeWithTag("ask-situation",useUnmergedTree=true).assertTextEquals("1 activité")
        compose.onNodeWithTag("ask-free-send").performScrollTo().performClick()
        assertEquals(AskComposer.scene(node.value,refreshed),sentScene)
        assertEquals(sentScene!!.promptPrefixFr+"Ma question synthétique",sentPrompt)
        assertEquals("after",calledRevision)
        // Explicitly closing every door is a choice too; a refresh must not reopen the default.
        compose.onNodeWithTag("ask-intent-period-plan").performScrollTo().performClick()
        compose.runOnIdle { world.value=null }
        compose.onNodeWithTag("ask-loading").assertExists()
        compose.runOnIdle { world.value=refreshed.copy(now=now+1) }
        compose.onNodeWithTag("ask-intent-period-summary").assertContentDescriptionEquals("Comprendre : Que s'est-il passé ?")
        compose.runOnIdle { node.value=SelfNode.Period(date.minusDays(1),date) }
        assertEquals("",compose.onNodeWithTag("ask-free").performScrollTo().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("ask-intent-period-summary").assertContentDescriptionEquals("Comprendre : Que s'est-il passé ?, ouvert")
    }

    @Test fun aHealthMetricWithoutConsentShowsTheRefusalAndItsRemedyOnly() {
        val now = System.currentTimeMillis()
        val obs = (1..5).map { Observation("o$it", "resting_hr", 50.0 + it, "bpm", now - it * 86_400_000L, "UTC", Source(Origin.MEASURED, "Montre", at = now)) }
        val world = SelfWorld(observations = obs, healthAllowed = false, now = now, zone = ZoneId.of("UTC"))
        val acted = mutableListOf<AskAction>()
        compose.setContent {
            androidx.compose.material3.MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                AskSheet(listOf(SelfNode.HealthMetric("resting_hr", "FC de repos")), world, AskHandlers({ acted += it }) { _, _, _ -> }, {}, {}, {})
            }
        }
        compose.onNodeWithTag("ask-title", useUnmergedTree = true).assertTextEquals("FC de repos")
        compose.onNodeWithTag("live-card-unknown", useUnmergedTree = true).assertExists()
        assertTrue(compose.onAllNodesWithTag("live-card-trend", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue("aucune valeur lue n'est affichée", compose.onAllNodesWithText("51", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("live-card-remedy", useUnmergedTree = true).performClick()
        assertEquals(listOf<AskAction>(AskAction.OpenHealthSettings), acted)
    }
}
