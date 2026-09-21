package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.runBlocking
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
class RunningGoalsJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    /**
     * Le cycle de vie d'un objectif vit dans la feuille commune depuis le cycle 0.38 : « Gérer »
     * l'ouvre, chaque action y porte son propre testTag, et la feuille se referme sur l'action.
     * Piloter par le tag plutôt que par le libellé évite de recasser ces parcours à chaque
     * reformulation. Voir EntityLifecycle.
     */
    private fun manageGoal(name: String, actionTag: String) {
        click("Gérer : $name")
        compose.awaitOrDump("la feuille d'actions ouverte sur « $name », avec $actionTag") {
            compose.onAllNodesWithTag(actionTag).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(actionTag).performScrollTo().performClick()
        compose.awaitOrDump("la feuille refermée après $actionTag") {
            compose.onAllNodesWithTag(actionTag).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun click(text:String) {
        compose.waitUntil(10000) { compose.onAllNodesWithText("Enregistré sur cet appareil").fetchSemanticsNodes().isEmpty() && compose.onAllNodesWithText("Supprimé de l’affichage ; correction conservée dans le journal").fetchSemanticsNodes().isEmpty() }
        compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()
    }
    private fun field(label:String,value:String)=compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun capture(name:String) {
        val file=File("build/screenshots/025-$name-api${android.os.Build.VERSION.SDK_INT}.png")
        file.parentFile!!.mkdirs()
        val dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }
        val bitmap=if(dialog==null) compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap() else compose.runOnIdle {
            val view=dialog.window!!.decorView
            Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888).also { view.draw(android.graphics.Canvas(it)) }
        }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    @Test fun EightGoalsAreReachableAndLongTargetsSurviveRecreationEditAndBackupWithoutCreatingPerformance() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("shortcut-tests").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded && vm.state.value.entries.isEmpty() }
        compose.onNodeWithTag("shortcut-tests").performScrollTo().performClick()
        try {
            compose.waitUntil(15000) { compose.onAllNodesWithText("Mes objectifs de course").fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("Mes objectifs de course never appeared after shortcut-tests click.\n" + compose.onRoot().printToString(), e)
        }
        click("Mes objectifs de course")
        for(p in RunningGoals.protocols(vm.pack)) {
            compose.onNodeWithTag("choice-Épreuve").performScrollTo().performClick()
            compose.onAllNodesWithText(p.name).onLast().performScrollTo().performClick()
            click("Définir un objectif")
            compose.onNodeWithText("Nom de l’objectif").assertExists()
            if(p.id=="run_42k") {
                field("Temps visé · facultatif","3:30:00")
                compose.activityRule.scenario.recreate()
                compose.onNodeWithText("3:30:00").assertExists()
                capture("objectif-42km")
                click("Enregistrer l’objectif")
                compose.waitUntil(15000) {
                    compose.onAllNodes(isRoot()).fetchSemanticsNodes()
                    !vm.busy.value && vm.state.value.goals.any { it.metric == p.metric }
                }
            } else if(p.id=="leger_20m") {
                field("Palier visé · facultatif","13")
                field("Navette visée dans ce palier","5")
                click("Enregistrer l’objectif")
                compose.waitUntil(15000) {
                    compose.onAllNodes(isRoot()).fetchSemanticsNodes()
                    !vm.busy.value && vm.state.value.goals.any { it.metric == p.metric }
                }
            } else compose.onNodeWithText("Fermer").performClick()
        }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); !vm.busy.value && vm.state.value.goals.size==2 }
        val goal=vm.state.value.goals.single { it.metric=="run_42k_seconds" }
        assertEquals(12600.0,goal.target!!,0.0)
        assertEquals(ShuttleBenchmark.result(13,5).total.toDouble(),vm.state.value.goals.single { it.metric=="leger_20m_shuttles" }.target!!,0.0)
        compose.onNodeWithText("Cible : 3:30:00").assertExists()
        capture("suivi-objectifs")
        manageGoal(goal.name, "goal-action-edit")
        field("Temps visé · facultatif","3:20:00")
        click("Enregistrer l’objectif")
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.goals.any { it.id==goal.id && it.target==12000.0 } }
        val edited=vm.state.value.goals.single { it.id==goal.id }
        assertEquals(goal.created,edited.created);assertEquals(GoalStatus.ACTIVE,edited.status)
        val goals=vm.state.value.goals
        runBlocking {
            val backup=vm.repo.backup();vm.repo.reset()
            vm.repo.restore(Journal.inspect(Codec.json.encodeToString(Backup.serializer(),backup)))
        }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.goals==goals }
        assertTrue(vm.state.value.tests.isEmpty());assertTrue(vm.state.value.activities.isEmpty());assertTrue(vm.state.value.observations.isEmpty())
        assertNull(vm.state.value.liveBenchmark)
    }
}
