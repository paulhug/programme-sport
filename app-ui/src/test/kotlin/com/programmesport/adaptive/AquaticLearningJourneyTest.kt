package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", fontScale=2f, application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AquaticLearningJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun vm()=ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun click(text:String) {
        compose.awaitOrDump(text,20_000) { !vm().busy.value && compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        val n=compose.onAllNodesWithText(text).onLast()
        if(!n.isDisplayed())n.performScrollTo()
        n.assertIsEnabled().performClick()
    }
    @Test fun aquaticPreparationManualPoolReportAndRecreationKeepHumanEvidenceSeparate() {
        fun click(text: String) {
            compose.waitUntil(60_000) { !vm().busy.value && compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
            val node = compose.onAllNodesWithText(text).onLast()
            if (!node.isDisplayed()) node.performScrollTo()
            node.assertIsEnabled().performClick()
        }
        fun field(label: String, value: String) {
            val node = compose.onNodeWithText(label)
            if (!node.isDisplayed()) node.performScrollTo()
            node.performTextReplacement(value)
        }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Accueil",20_000) { compose.onAllNodesWithTag("today-2027").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("find-feature").performClick()
        compose.onNodeWithText("Que cherches-tu ?").performTextInput("composer")
        compose.awaitOrDump("Studio",20_000) { compose.onAllNodesWithTag("global-search-hit-feature-builder").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        click("Mon parcours aquatique · préparer et faire le bilan")
        compose.runOnIdle { assertTrue(compose.activity.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0) }
        click("Conserver cette préparation")
        compose.waitUntil(60_000) { vm().state.value.values<AquaticLesson>(AquaticLearning.KIND).size == 1 }
        assertTrue(vm().state.value.activities.isEmpty())
        val id = vm().state.value.values<AquaticLesson>(AquaticLearning.KIND).single().id
        compose.activityRule.scenario.recreate()
        compose.waitUntil(60_000) { compose.onAllNodesWithText("Renseigner une séance après la piscine").fetchSemanticsNodes().isNotEmpty() }
        click("Renseigner une séance après la piscine")
        field("Durée en minutes · facultatif", "20")
        click("Enregistrer")
        compose.waitUntil(60_000) { vm().state.value.activities.size == 1 && !vm().busy.value }
        val swim = vm().state.value.activities.single()
        assertEquals("swim", swim.sport)
        assertEquals(1200L, swim.duration)
        assertNull(swim.distanceM)
        val choice = compose.onNodeWithTag("choice-Séance réellement effectuée")
        if (!choice.isDisplayed()) choice.performScrollTo()
        choice.performClick()
        compose.onNode(hasText(swim.id.takeLast(6), substring = true)).performClick()
        val evidenceChoice = compose.onNodeWithTag("choice-Nature de mon observation")
        if (!evidenceChoice.isDisplayed()) evidenceChoice.performScrollTo()
        evidenceChoice.performClick()
        click("Travail réellement pratiqué")
        field("Constat, confort, aides et difficultés", "Entrée par les marches, appui au bord")
        click("Enregistrer le bilan pédagogique")
        compose.waitUntil(60_000) { vm().state.value.values<AquaticLesson>(AquaticLearning.KIND).single().observations.size == 1 }
        val lesson = vm().state.value.values<AquaticLesson>(AquaticLearning.KIND).single()
        assertEquals(id, lesson.id)
        assertEquals(swim.id, lesson.activityId)
        assertEquals(AquaticEvidence.PRACTICED, lesson.observations.single().evidence)
        assertNull(lesson.observations.single().teacher)
        assertEquals(AquaticSkill.ENTRY, AquaticLearning.suggested(listOf(lesson)))
        assertEquals(swim, vm().state.value.activities.single())
    }

    @Test fun prepareBeforePoolAndRecordDeclarationAfterRecreationWithoutInventingAnActivity() {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        compose.awaitOrDump("chargé",20_000) { vm().state.value.loaded }
        compose.onNodeWithTag("find-feature").performClick()
        compose.onNodeWithText("Que cherches-tu ?").performTextInput("composer")
        compose.awaitOrDump("Studio",20_000) { compose.onAllNodesWithTag("global-search-hit-feature-builder").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        click("Mon parcours aquatique · préparer et faire le bilan")
        click("Conserver cette préparation")
        compose.awaitOrDump("préparation durable",20_000) { vm().state.value.values<AquaticLesson>(AquaticLearning.KIND).size==1 }
        assertTrue(vm().state.value.activities.isEmpty())
        val id=vm().state.value.values<AquaticLesson>(AquaticLearning.KIND).single().id
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("carnet recréé",20_000) { compose.onAllNodesWithText("Constat, confort, aides et difficultés").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Constat, confort, aides et difficultés").performScrollTo().performTextInput("Entrée par les marches, plus sereine")
        click("Enregistrer le bilan pédagogique")
        compose.awaitOrDump("bilan durable",20_000) { vm().state.value.values<AquaticLesson>(AquaticLearning.KIND).single().observations.size==1 }
        val lesson=vm().state.value.values<AquaticLesson>(AquaticLearning.KIND).single()
        assertEquals(id,lesson.id)
        assertEquals(AquaticEvidence.DECLARED,lesson.observations.single().evidence)
        assertNull(lesson.activityId)
        assertTrue(vm().state.value.activities.isEmpty())
    }
}
