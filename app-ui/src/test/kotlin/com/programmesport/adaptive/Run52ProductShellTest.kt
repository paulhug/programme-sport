package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Run52ProductShellTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @org.junit.After fun restoreFontScale() { RuntimeEnvironment.setFontScale(1f) }
    // Today now commits editorial references on opening; an empty journal is no longer a stable UI precondition.
    private fun model():AppModel {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded && vm.state.value.activities.isEmpty() }
        return vm
    }
    private fun capture(name:String) {
        val f=File("build/screenshots/run52-$name-SYNTHETIC.png");f.parentFile!!.mkdirs()
        f.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun populatedDarkPhoneShowsTheWeekTrainingAndProgressAndSupportsLargeText() {
        val vm=model();val now=System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(theme="dark")))
            repeat(8) { i->
                val activity=Activity("SYNTHETIC-$i",if(i%2==0)"run" else "strength",now-i*86_400_000L,"UTC",duration=1800L+i*60,
                    distanceM=if(i%2==0)5000.0 else null,sources=emptyList())
                vm.repo.put("activity",activity.id,Codec.json.encodeToString(activity),activity.at)
            }
        }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.activities.size==8 && vm.state.value.settings.theme=="dark" }
        capture("today-dark-360")
        // Aujourd'hui 2027 : le rythme des 14 jours remplace l'ancienne semaine dépliable ; un
        // toucher sur un jour en donne le détail exact (activités, durées vérifiées).
        compose.onNodeWithTag("today-rhythm").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithTag("today-rhythm-detail").assertExists()
        capture("week-dark-360")
        compose.openProductDestination("training")
        compose.onNodeWithTag("training-why").performScrollTo().performClick()
        capture("training-dark-360")
        compose.openProductDestination("progress")
        compose.awaitOrDump("Progress facts calculated",15000) { compose.onAllNodesWithText("8 activités réalisées").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("8 activités réalisées").assertExists()
        capture("progress-dark-360")
        // Progrès 2027 : la régularité dessinée remplace l'ancien calendrier. Le dernier jour actif s'ouvre lu,
        // et l'on passe au jour actif précédent ; chaque jour donne son détail exact, jamais un jour vide inventé.
        fun day() = compose.onNodeWithTag("progress-rhythm-day").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString(" | ")
        compose.onNodeWithTag("progress-rhythm-grid").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("progress-rhythm-summary").assertTextContains("jours actifs", substring = true)
        val last = day()
        assertTrue(last, !last.contains("Aucune activité enregistrée"))
        compose.onNodeWithTag("progress-rhythm-previous").performScrollTo().performClick()
        compose.waitForIdle()
        val previous = day()
        assertTrue(previous, previous != last && !previous.contains("Aucune activité enregistrée"))
        capture("calendar-dark-360")
        compose.runOnIdle { RuntimeEnvironment.setFontScale(1.3f) }
        compose.openProductDestination("training")
        compose.onNodeWithTag("space-tab-exercises").assertIsDisplayed()
        capture("training-large-text-360")
        // Coque 2027 : quatre espaces du dock et l'étincelle de l'Assistant (Progrès vit dans l'espace Corps).
        listOf("nav-today","nav-training","nav-assistant","nav-health","nav-map").forEach { tag ->
            val layouts=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithTag(tag).assertIsDisplayed().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue("$tag label must be measured",layouts.isNotEmpty())
            // Compose's integer box rounds fractional native glyph widths: didOverflowWidth can
            // be true for a subpixel difference (81 px box inside 114 px available). Check
            // all characters and actual glyph bounds, with only that 1 px raster tolerance.
            assertTrue("$tag label must fit completely at 130%",layouts.all { layout ->
                layout.lineCount==1 && !layout.isLineEllipsized(0) &&
                    layout.getLineEnd(0,visibleEnd=true)==layout.layoutInput.text.length &&
                    layout.getLineRight(0)<=layout.size.width+1f && !layout.didOverflowHeight
            })
        }
        compose.runOnIdle { RuntimeEnvironment.setFontScale(1f) }
    }
    @Test fun explicitAssistantContextIsStoredForOneMessageWithoutAnImplicitWrite() {
        val vm=model();val now=System.currentTimeMillis()
        val goal=Goal("SYNTHETIC-GOAL","SYNTHETIC objectif choisi","run","run_5k_seconds",1800.0,"s",1.0,null,GoalStatus.ACTIVE,now,now)
        compose.repositoryFixture { vm.repo.put("goal",goal.id,Codec.json.encodeToString(goal)) }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.goals.size==1 }
        compose.openProductDestination("assistant")
        compose.onNodeWithTag("assistant-add-context").performClick()
        compose.onNodeWithText(goal.name).performClick()
        compose.onNodeWithText("Retirer").assertExists()
        compose.onNodeWithTag("assistant-input").performTextInput("Explique ce contexte.")
        compose.onNodeWithTag("assistant-send").performClick()
        compose.waitUntil(20000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.assistantPending.value==null && vm.assistantTurns.value>0 }
        val turn=compose.repositoryFixture { vm.repo.conversation(vm.assistantConversation.value) }.last()
        assertEquals(goal.id,turn.selectedContext?.id)
        assertTrue(turn.engineFacts.any { goal.name in it })
        assertEquals(listOf(goal),vm.state.value.goals)
        compose.onAllNodesWithText("Retirer").assertCountEquals(0)
        assertTrue(turn.actions.any { it.kind==AssistantActions.OPEN_GOAL && it.target==goal.id })
        compose.waitUntil(10000) { compose.onAllNodesWithTag("assistant-reply").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("assistant-reply").performClick()
        compose.onNodeWithText("Copier").assertIsDisplayed()
        compose.onNodeWithText("Partager cet échange").assertIsDisplayed()
        compose.onNodeWithText("Copier").performClick()
        compose.onAllNodesWithText("Partager cet échange").assertCountEquals(0)
    }
}
