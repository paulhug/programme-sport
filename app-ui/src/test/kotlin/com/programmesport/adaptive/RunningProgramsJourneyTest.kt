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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RunningProgramsJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun previewStep(vm: AppModel, plan: Plan, block: Block, exercise: String, title: String = exercise) {
        val step = plan.steps.first { it.block == block && vm.pack.exercises.first { e -> e.id == it.exercise }.fr == exercise }
        compose.onNodeWithText(blockLabel(block)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("training-preview-step-${step.id}").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText(title) and hasAnyAncestor(hasTestTag("training-preview-step-${step.id}")))
            .assertIsDisplayed()
    }
    private fun capture(name:String) {
        val f=File("build/screenshots/026-$name-api${android.os.Build.VERSION.SDK_INT}.png");f.parentFile!!.mkdirs()
        val d=org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf{it.isShowing}
        val b=if(d==null) compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap() else compose.runOnIdle { val v=d.window!!.decorView;Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888).also{v.draw(android.graphics.Canvas(it))} }
        f.outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun AdaptiveProgramIsReachableShowsCompleteOptionalSessionsAndStartsWithoutInventingAResult() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {
            vm.repo.reset()
            val now=System.currentTimeMillis()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(easyPace=390)))
            vm.repo.put("goal","goal-5k",Codec.json.encodeToString(Goal("goal-5k","5 km en progression","run","run_5k_seconds",1080.0,"s",1.5,null,GoalStatus.ACTIVE,now,now)))
        }
        compose.waitUntil(15000){compose.onAllNodesWithTag("nav-training").fetchSemanticsNodes().isNotEmpty() && vm.state.value.goals.size==1}
        compose.openProductDestination("running-program")
        // This screen builds a whole adaptive program before it composes, and it was the only
        // wait in the suite budgeted at 10 s instead of 15 s. Waiting for the screen's own marker
        // first — then for its content — also says which of the two never appeared, instead of
        // reporting a bare timeout (run 35508414183).
        try {
            compose.waitUntil(15000) {
                compose.onAllNodesWithText("Programme de course adaptatif").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("The adaptive program screen never appeared after the shortcut click.\n" + compose.onRoot().printToString(), e)
        }
        try {
            compose.waitUntil(15000) {
                compose.onAllNodesWithText("Le travail spécifique attend un résultat standardisé de cette épreuve.")
                    .fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("The screen appeared but its specific-work notice never did.\n" + compose.onRoot().printToString(), e)
        }
        compose.onNodeWithText("Programme de course adaptatif").assertExists()
        compose.onNodeWithText("Endurance facile · Course · 5 km").assertExists()
        compose.onNodeWithText("Appuis, mollets, tronc et mobilité · Course · 5 km").assertExists()
        compose.onNodeWithText("Le travail spécifique attend un résultat standardisé de cette épreuve.").assertExists()
        capture("programme")
        val expectedPlan = RunningPrograms.build(vm.pack, vm.state.value.input(vm.pack), vm.state.value.tests, System.currentTimeMillis(), "goal-5k").plans.first()
        compose.onAllNodesWithText("Voir et adapter cette séance").onFirst().performScrollTo().performClick()
        previewStep(vm, expectedPlan, Block.WARMUP, "Marche facile")
        previewStep(vm, expectedPlan, Block.CORE, "Insecte mort alterné")
        previewStep(vm, expectedPlan, Block.MOBILITY, "Rotations de hanche assises")
        previewStep(vm, expectedPlan, Block.COOLDOWN, "Course facile", "Course · retour au calme")
        capture("aperçu-endurance")
        compose.onNodeWithTag("training-start").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(15000){compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm.busy.value && vm.state.value.live!=null}
        compose.onNodeWithText("Séance en cours").assertExists()
        assertTrue(vm.state.value.activities.isEmpty());assertTrue(vm.state.value.tests.isEmpty());assertEquals("custom-running-easy-goal-5k",vm.state.value.live!!.plan.id)
    }
}
