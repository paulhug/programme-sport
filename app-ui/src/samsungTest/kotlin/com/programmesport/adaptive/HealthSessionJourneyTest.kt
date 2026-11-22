package com.programmesport.adaptive

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.io.File
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Real Activity / journal / local context with synthetic device measurements. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class,shadows=[ShadowUpgradeHealthDataFiles::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthSessionJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun waitFor(label:String)=compose.waitUntil(20000) { compose.onAllNodesWithText(label,substring=true).fetchSemanticsNodes().isNotEmpty() }
    private fun click(label:String)=compose.onNodeWithText(label).performScrollTo().performClick()
    @After fun cleanup() { SamsungUpgradeFixture.reset() }
    @Test fun activeProgrammeAnnotationAndLateDeviceObservationAppearOnSeparateTimelineLevels() {
        SamsungUpgradeFixture.reset()
        compose.awaitTodayAfterOptionalWelcome()
        compose.awaitOrDump("Today 2027 ready",20000) { compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty() }
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        assertSame("Fixture and UI must use this Activity's Application",compose.activity.application,vm.getApplication<android.app.Application>())
        val started=System.currentTimeMillis()-600000
        val running=vm.pack.exercises.first { it.type=="run" }
        val template=vm.pack.templates.first()
        val step=template.steps.first().copy(id="SYNTHETIC-run",exercise=running.id,block=Block.MAIN,sets=1,reps=null,seconds=480,rest=120,paceLow=240,paceHigh=240)
        val plan=template.copy(steps=listOf(step),sport="run")
        val session=SessionReducer.start("SYNTHETIC-session",plan,started)
        runBlocking { vm.repo.start(session,Decision("SYNTHETIC-decision",started,plan.id,emptyList())) }
        compose.awaitOrDump("la séance ouverte", 20000) {
            compose.onAllNodesWithTag("training-tools-entry").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("training-tools-entry").performScrollTo().performClick()
        waitFor("Noter une interruption (facultatif)")
        click("Noter une interruption (facultatif)");click("Remplir la gourde")
        // Query rendered state so Robolectric drains the main looper/Room continuations.
        // Polling only StateFlow here leaves the UI scheduler idle indefinitely.
        waitFor("Interruption notée")
        // Let the displayed snackbar leave the touch target before opening the timeline.
        compose.mainClock.advanceTimeBy(5000);compose.waitForIdle()
        val raw=EpisodeFixtures.record(999,"ExerciseType",buildJsonObject { put("EXERCISE_TYPE","RUNNING") }).copy(
            time=MeasureTime(Instant.ofEpochMilli(started+60000).toString(),Instant.ofEpochMilli(started+540000).toString()))
        val data=SamsungUpgradeFixture.database();data.confirm(EpisodeFixtures.put(data,listOf(raw)).id,true)
        click("Chronologie de cette séance")
        compose.awaitOrDump("le dialogue de chronologie ouvert",20000) { compose.onAllNodesWithText("Chronologie prévu / réalisé").fetchSemanticsNodes().isNotEmpty() }
        compose.awaitOrDump("l’effort appareil concordant sans validation manuelle",20000) { compose.onAllNodesWithText("Effort compatible",substring=true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Interruption annotée : remplissage gourde").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Effort compatible",substring=true).performScrollTo().assertTextContains("sans validation manuelle",substring=true)
        assertTrue(compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE!=0)
        click("Voir les prescriptions prévues")
        compose.onNodeWithText("Séries : 1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Durée : 8 min").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Repos : 2 min").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Allure basse prévue : 4 min / km").performScrollTo().assertIsDisplayed()
        val file=File("build/screenshots/health-session-planned.png");file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
        compose.activityRule.scenario.recreate();waitFor("Chronologie prévu / réalisé")
        compose.onNodeWithText("Fermer").performClick()
        waitFor("Noter une interruption (facultatif)")
    }
}
