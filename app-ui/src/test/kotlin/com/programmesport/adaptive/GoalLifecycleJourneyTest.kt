package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import java.io.File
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
@Config(sdk=[34,36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoalLifecycleJourneyTest {
    @get:Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose=createAndroidComposeRule<MainActivity>()
    private fun click(s:String) {
        compose.waitUntil(10000) { compose.onAllNodesWithText("Enregistré sur cet appareil").fetchSemanticsNodes().isEmpty() && compose.onAllNodesWithText("Supprimé de l’affichage ; correction conservée dans le journal").fetchSemanticsNodes().isEmpty() }
        val node=compose.onAllNodesWithText(s).onLast()
        if(s in setOf("Enregistrer l’objectif","Continuer vers l’objectif")) node.performScrollTo().assertIsDisplayed().performClick()
        else node.performScrollTo().performClick()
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
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15000) { compose.onAllNodesWithTag("nav-training").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded && vm.state.value.emptyExceptTodayEditorial }
        compose.openProductDestination("running-program")
        compose.awaitOrDump("le programme de course calculé hors Main") {
            compose.onAllNodesWithText("Définir mes objectifs").fetchSemanticsNodes().isNotEmpty()
        }
        click("Définir mes objectifs")
        compose.onNodeWithText("Objectifs de course").assertExists()
        capture("objectifs")
        val protocols = RunningGoals.protocols(vm.pack)
        assertEquals(10, protocols.size)
        assertEquals(setOf("cooper_720", "run_5k", "run_10k", "run_15k", "run_21k", "run_30k", "run_42k", "leger_20m",
            "run_half_marathon_21097p5", "run_marathon_42195"), protocols.map { it.id }.toSet())
        for(p in protocols) {
            compose.onNodeWithTag("choice-Épreuve").performScrollTo().performClick()
            compose.onNode(hasText(p.name) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
            compose.onNodeWithTag("choice-Épreuve").assertTextEquals(p.name)
            click("Définir un objectif")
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
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm.busy.value && vm.state.value.goals.size==11 }
        val custom=vm.state.value.goals.single{it.name=="Course personnelle"}
        assertEquals(7500.0,RunningGoals.customDistance(custom)!!,0.0)
        assertEquals(2400.0,custom.target!!,0.0)
        compose.manageGoal(vm, "Course personnelle", "goal-action-pause")
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.goals.any{it.id==custom.id && it.status==GoalStatus.PAUSED} }
        compose.manageGoal(vm, "Course personnelle", "goal-action-resume")
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.goals.any{it.id==custom.id && it.status==GoalStatus.ACTIVE} }
        compose.repositoryFixture {
            val a=Activity("retained-run","run",System.currentTimeMillis(),"Europe/Paris",duration=1800,distanceM=4000.0,sources=emptyList())
            vm.repo.put("activity",a.id,Codec.json.encodeToString(Activity.serializer(),a))
        }
        // La suppression passe par la feuille commune et un dialogue qui dit ce qui part ET ce
        // qui reste — ce que la recette 0.38 exigeait. Le bouton porte désormais le caractère
        // définitif de l'action.
        // Même raison que plus haut : « Objectif réactivé » s'affiche encore en bas d'écran,
        // là où le bouton « Gérer » vient d'être amené. openGoalSheet attend qu'il se referme.
        compose.openGoalSheet(vm, "Course personnelle", "goal-action-delete")
        compose.onNodeWithTag("goal-action-delete").performScrollTo().performClick()
        compose.awaitOrDump("le dialogue de confirmation de suppression") {
            compose.onAllNodesWithText("Supprimer définitivement").fetchSemanticsNodes().isNotEmpty()
        }
        capture("suppression")
        compose.onNodeWithText("Supprimer définitivement").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm.busy.value && vm.state.value.goals.size==10 }
        val database=(compose.activity.application as TestSportApplication).fixtureJournalDatabase
        compose.repositoryFixture {
            val backup=vm.repo.backup()
            vm.repo.reset()
            restoreOwner.attach(database)
            val receipt=vm.repo.restore(Journal.inspect(Codec.json.encodeToString(Backup.serializer(),backup)))
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(database,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),vm.repo.automaticJournalBackups())
            assertEquals(backup.entries,vm.repo.backup().entries)
        }
        compose.waitUntil(15000) { compose.onAllNodes(isRoot()).fetchSemanticsNodes();vm.state.value.goals.size==10 }
        assertFalse(vm.state.value.goals.any{it.id==custom.id})
        assertEquals("retained-run",vm.state.value.activities.single().id);assertTrue(vm.state.value.tests.isEmpty())
    }
}
