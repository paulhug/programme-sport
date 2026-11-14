package com.programmesport.adaptive

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real Studio replacement confirmation and canonical draft/template; no auto reload on repository emission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class StudioTemplateRereadJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val models=ViewModelStore()
    @After fun clear() {compose.runOnIdle {models.clear()}}
    private fun tap(tag:String) {
        compose.awaitOrDump(tag,20_000) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        val node=compose.onNodeWithTag(tag)
        if(!node.isDisplayed())node.performScrollTo()
        node.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }
    @Test fun theOpenModelCanBeRereadAfterAnExternalRevisionOnlyAfterReplacementConfirmation() {
        val vm=AppModel(ApplicationProvider.getApplicationContext<Application>());models.put("studio",vm)
        val initial=compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.saveWorkoutTemplate(WorkoutDraft(name="SYNTHETIC modèle initial",steps=listOf(
                Step("synthetic-push","pushup",Block.MAIN,2,reps=6,rest=30,rir=4,
                    instruction="Geste contrôlé.",purpose="Choix personnel."))))
        }
        // A completed seed transaction can precede the asynchronous dashboard emission.
        // Builder remembers its initial draft once, so admit its first composition only
        // after the exact seeded draft and template head have reached the real StateFlow.
        compose.repositoryFixture {
            vm.state.first { snapshot -> snapshot.loaded &&
                snapshot.values<WorkoutDraft>(WorkoutStudio.DRAFT).singleOrNull()==initial &&
                snapshot.entries.any {it.kind==WorkoutStudio.TEMPLATE && it.id==initial.templateRevision} }
        }
        var shown by mutableStateOf(true)
        compose.setContent {MaterialTheme {
            val state by vm.state.collectAsState()
            if(shown)Builder(vm,state,{shown=false},preview={fail("Rereading must not start or prepare a session")})
        }}
        compose.awaitOrDump("original independent draft",20_000) {
            compose.onAllNodesWithText("Nom de la séance").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Nom de la séance").performScrollTo().assertTextContains(initial.name)
        val newer=compose.repositoryFixture {vm.repo.saveWorkoutTemplate(initial.copy(
            name="SYNTHETIC version enregistrée récente",steps=initial.steps.map {it.copy(sets=4)}))}
        compose.awaitOrDump("new template head read",20_000) {
            !vm.busy.value && vm.state.value.entries.any {it.kind==WorkoutStudio.TEMPLATE && it.id==newer.templateRevision}
        }
        // Receiving a new canonical revision must not silently replace the open independent draft.
        compose.onNodeWithText("Nom de la séance").performScrollTo().assertTextContains(initial.name)
        val before=compose.repositoryFixture {vm.repo.backup().entries}
        tap("studio-tab-MODELS")
        tap("studio-open-${initial.templateId}")
        compose.onNodeWithText("Remplacer le brouillon ouvert ?").performScrollTo().assertIsDisplayed()
        assertEquals(before,compose.repositoryFixture {vm.repo.backup().entries})
        compose.onNodeWithText("Annuler").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(before,compose.repositoryFixture {vm.repo.backup().entries})
        tap("studio-open-${initial.templateId}")
        compose.onNodeWithText("Remplacer le brouillon").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("replacement acknowledged",20_000) {
            !vm.busy.value && compose.onAllNodesWithText("Remplacer le brouillon ouvert ?").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithTag("builder-step-synthetic-push").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Nom de la séance").performScrollTo().assertTextContains(newer.name)
        val stored=compose.repositoryFixture {vm.repo.currentKinds(setOf(WorkoutStudio.DRAFT)).single {it.entity==WorkoutStudio.CURRENT}}
        val restored=Codec.json.decodeFromString<WorkoutDraft>(stored.payload)
        assertEquals(newer.templateId,restored.templateId)
        assertEquals(newer.templateRevision,restored.templateRevision)
        assertEquals(newer.name,restored.name);assertEquals(newer.steps,restored.steps)
        tap("studio-close")
        compose.awaitOrDump("closed after canonical draft flush",20_000) {!shown && !vm.busy.value}
        val after=compose.repositoryFixture {vm.repo.backup().entries}
        assertEquals(before.filter {it.kind!=WorkoutStudio.DRAFT},after.filter {it.kind!=WorkoutStudio.DRAFT})
        assertTrue(after.none {it.kind in setOf("session","activity")})
    }
}
