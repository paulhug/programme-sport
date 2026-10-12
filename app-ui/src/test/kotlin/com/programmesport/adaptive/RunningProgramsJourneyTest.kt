package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.runBlocking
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
    private fun capture(name:String) {
        val f=File("build/screenshots/026-$name-api${android.os.Build.VERSION.SDK_INT}.png");f.parentFile!!.mkdirs()
        val d=org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf{it.isShowing}
        val b=if(d==null) compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap() else compose.runOnIdle { val v=d.window!!.decorView;Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888).also{v.draw(android.graphics.Canvas(it))} }
        f.outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun AdaptiveProgramIsReachableShowsCompleteOptionalSessionsAndStartsWithoutInventingAResult() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking {
            vm.repo.reset()
            val now=System.currentTimeMillis()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(easyPace=390)))
            vm.repo.put("goal","goal-5k",Codec.json.encodeToString(Goal("goal-5k","5 km en progression","run","run_5k_seconds",1080.0,"s",1.5,null,GoalStatus.ACTIVE,now,now)))
        }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("shortcut-programs").fetchSemanticsNodes().isNotEmpty() &&
                vm.state.value.goals.size == 1 &&
                vm.state.value.settings.easyPace == 390
        }
        // The shortcut card already shows this title. A recomposition can drop the first click.
        // The subtitle exists only on the opened screen. Work replaced this shortcut on its branch.
        val opened = "Des prochaines séances optionnelles, recalculées depuis vos faits"
        val notice = "Le travail spécifique attend un résultat standardisé de cette épreuve."
        compose.waitUntil(15000) {
            if (compose.onAllNodesWithText(opened).fetchSemanticsNodes().isEmpty())
                runCatching { compose.onNodeWithTag("shortcut-programs").performScrollTo().performClick() }
            compose.onAllNodesWithText(opened).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText(notice).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Programme de course adaptatif").assertExists()
        compose.onNodeWithText("Endurance facile · Course · 5 km").assertExists()
        compose.onNodeWithText("Appuis, mollets, tronc et mobilité · Course · 5 km").assertExists()
        compose.onNodeWithText("Le travail spécifique attend un résultat standardisé de cette épreuve.").assertExists()
        capture("programme")
        compose.onAllNodesWithText("Voir et adapter cette séance").onFirst().performScrollTo().performClick()
        compose.onNodeWithText("Échauffement · Marche facile").assertExists()
        compose.onNodeWithText("Gainage · Insecte mort alterné").performScrollTo().assertExists()
        compose.onNodeWithText("Mobilité · Rotations de hanche assises").performScrollTo().assertExists()
        compose.onAllNodesWithText("Retour au calme · Course facile").onFirst().performScrollTo().assertExists()
        capture("aperçu-endurance")
        compose.onNodeWithText("Commencer cette séance").performScrollTo().performClick()
        compose.waitUntil(15000){compose.onAllNodes(isRoot()).fetchSemanticsNodes();!vm.busy.value && vm.state.value.live!=null}
        compose.onNodeWithText("Séance en cours").assertExists()
        assertTrue(vm.state.value.activities.isEmpty());assertTrue(vm.state.value.tests.isEmpty());assertEquals("custom-running-easy-goal-5k",vm.state.value.live!!.plan.id)
    }
}
