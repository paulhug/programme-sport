package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import java.io.File
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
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
class GoalLifecycleJourneyTest {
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

    private fun click(s:String) {
        compose.waitUntil(10000) { compose.onAllNodesWithText("Enregistré sur cet appareil").fetchSemanticsNodes().isEmpty() && compose.onAllNodesWithText("Supprimé de l’affichage ; correction conservée dans le journal").fetchSemanticsNodes().isEmpty() }
        compose.onAllNodesWithText(s).onLast().performScrollTo().performClick()
    }
    fun field(s:String,v:String)=compose.onNodeWithText(s).performScrollTo().performTextReplacement(v)
    private fun capture(name:String) {
        val f=File("build/screenshots/027-$name-api${android.os.Build.VERSION.SDK_INT}.png");f.parentFile!!.mkdirs()
        val d=org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf{it.isShowing}
        val b=if(d==null) compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap() else compose.runOnIdle { val v=d.window!!.decorView;Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888).also{v.draw(android.graphics.Canvas(it))} }
        f.outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun DirectGoalCreationFrenchDeadlineFreeDistancePauseDeleteAndRestore() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("shortcut-running-program").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded && vm.state.value.entries.isEmpty() }
        compose.onNodeWithTag("shortcut-running-program").performScrollTo().performClick()
        click("Définir mes objectifs")
        compose.onNodeWithText("Objectifs de course").assertExists()
        capture("objectifs")
        for(p in RunningGoals.protocols(vm.pack)) {
            click("Nouvel objectif · ${p.name}")
            field("Échéance facultative","25/11/2026")
            click("Enregistrer l’objectif")
            compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm.busy.value && vm.state.value.goals.any{it.metric==p.metric} }
            assertEquals("25/11/2026",GoalDates.display(vm.state.value.goals.single{it.metric==p.metric}.deadline!!))
        }
        click("Créer un objectif sur une distance libre")
        field("Distance en kilomètres","7,5")
        click("Continuer vers l’objectif")
        field("Nom de l’objectif","Course personnelle")
        field("Temps visé · facultatif","40:00")
        field("Échéance facultative","31/02/2026")
        click("Enregistrer l’objectif")
        compose.onNodeWithText("Date attendue : JJ/MM/AAAA, par exemple 25/11/2026.").assertExists()
        field("Échéance facultative","26/11/2026")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("26/11/2026").assertExists()
        capture("date-francaise")
        click("Enregistrer l’objectif")
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm.busy.value && vm.state.value.goals.size==9 }
        val custom=vm.state.value.goals.single{it.name=="Course personnelle"}
        assertEquals(7500.0,RunningGoals.customDistance(custom)!!,0.0)
        assertEquals(2400.0,custom.target!!,0.0)
        manageGoal("Course personnelle", "goal-action-pause")
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.goals.any{it.id==custom.id && it.status==GoalStatus.PAUSED} }
        manageGoal("Course personnelle", "goal-action-resume")
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.goals.any{it.id==custom.id && it.status==GoalStatus.ACTIVE} }
        runBlocking {
            val a=Activity("retained-run","run",System.currentTimeMillis(),"Europe/Paris",duration=1800,distanceM=4000.0,sources=emptyList())
            vm.repo.put("activity",a.id,Codec.json.encodeToString(Activity.serializer(),a))
        }
        // La suppression passe par la feuille commune et un dialogue qui dit ce qui part ET ce
        // qui reste — ce que la recette 0.38 exigeait. Le bouton porte désormais le caractère
        // définitif de l'action.
        click("Gérer : Course personnelle")
        compose.waitUntil(15000) { compose.onAllNodesWithTag("goal-action-delete").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("goal-action-delete").performScrollTo().performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("Supprimer définitivement").fetchSemanticsNodes().isNotEmpty() }
        capture("suppression")
        compose.onNodeWithText("Supprimer définitivement").assertIsDisplayed().performClick()
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm.busy.value && vm.state.value.goals.size==8 }
        runBlocking {
            val backup=vm.repo.backup()
            vm.repo.reset()
            vm.repo.restore(Journal.inspect(Codec.json.encodeToString(Backup.serializer(),backup)))
        }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.goals.size==8 }
        assertFalse(vm.state.value.goals.any{it.id==custom.id})
        assertEquals("retained-run",vm.state.value.activities.single().id);assertTrue(vm.state.value.tests.isEmpty())
    }
}
