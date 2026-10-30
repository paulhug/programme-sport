package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import java.security.MessageDigest
import java.time.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual MainActivity/components, synthetic journal. Images are Robolectric renders, never Galaxy captures. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class P6SurfaceCaptureTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun vm()=ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun wait(tag:String)=compose.awaitOrDump(tag,30_000) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    private fun click(tag:String)=compose.onNodeWithTag(tag).performScrollTo().performClick()
    private fun capture(name:String) {
        if(System.getenv("P6_TOUR")!="1")return
        compose.waitForIdle()
        val out=File(System.getenv("P6_TOUR_OUT") ?: "build/screenshots/p6");out.mkdirs()
        val dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog()?.takeIf {it.isShowing}
        val bitmap=if(dialog==null)compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
            else compose.runOnIdle {val view=dialog.window!!.decorView;Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888).also {view.draw(android.graphics.Canvas(it))}}
        val file=File(out,"P6-SYNTHETIC-ROBO-$name.png")
        file.outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
        val c=compose.activity.resources.configuration
        File(out,"P6-SYNTHETIC-ROBO-$name.json").writeText(buildJsonObject {
            put("source_sha",System.getenv("GITHUB_SHA") ?: "uncommitted-development")
            put("classification","Actual MainActivity rendered by Robolectric NATIVE graphics, SYNTHETIC journal, not device instrumentation")
            put("width_px",bitmap.width);put("height_px",bitmap.height);put("screen_width_dp",c.screenWidthDp);put("font_scale",c.fontScale)
            put("night",c.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK==android.content.res.Configuration.UI_MODE_NIGHT_YES)
            put("sha256",MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") {"%02x".format(it)})
        }.toString())
    }
    private fun journey(mode:String) {
        val model=vm();val now=System.currentTimeMillis();val zone=ZoneId.of("Europe/Paris")
        val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,easyPace=390,coachMaxMinutes=60,assistantHealthAccess=false)))
            val goal=RunningGoals.timedGoal(model.pack,RunningGoalRequest(21000.0,null,now+90L*86400000),now,"p6-capture-goal").copy(name="SYNTHETIC semi-marathon")
            model.repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            model.repo.saveSportEngagement(SportEngagement("p6-capture-club","SYNTHETIC club","swim",SportEngagement.Recurrence.RECURRENT,
                dayIso=today.dayOfWeek.value,startMinute=23*60+59,minutes=30,zoneId=zone.id))
            repeat(36) {i->val at=today.minusDays((i*2+1).toLong()).atTime(8,0).atZone(zone).toInstant().toEpochMilli()
                val a=Activity("p6-capture-$i",if(i%2==0)"run" else "strength",at,zone.id,1800,sources=listOf(Source(Origin.MANUAL,"SYNTHETIC",at=at)))
                model.repo.put("activity",a.id,Codec.json.encodeToString(a))}
        }
        compose.onNodeWithTag("nav-today").performClick();compose.onNodeWithTag("space-tab-thread").performClick();wait("simulation-open")
        val before=compose.repositoryFixture {model.repo.current()}
        click("simulation-open");click("simulation-kind-SESSION")
        compose.onNodeWithTag("simulation-amount").performScrollTo().assertIsDisplayed().performTextReplacement("30")
        capture("$mode-form")
        click("simulation-add")
        click("simulation-open");click("simulation-kind-SUSPEND");click("simulation-target-p6-capture-club");click("simulation-add")
        click("simulation-open");click("simulation-kind-FEWER");click("simulation-add")
        click("simulation-calculate")
        compose.awaitOrDump("Comparaison P6 réelle") {model.trajectoryState.value.reading?.report?.arms?.size==3}
        compose.onNodeWithTag("futures-arm-choices").performScrollTo()
        compose.onNodeWithTag("futures-arm-suspend-p6-capture-club").performScrollTo().performClick()
        compose.awaitOrDump("Choix d'avenir") {model.trajectoryState.value.selectedId=="suspend-p6-capture-club"}
        compose.onNodeWithTag("futures-canvas-base",useUnmergedTree=true).performScrollTo();capture("$mode-current")
        compose.onNodeWithTag("futures-canvas-alt",useUnmergedTree=true).performScrollTo();capture("$mode-hypothesis")
        compose.onNodeWithTag("simulation-clear").performScrollTo().assertIsDisplayed()
        assertEquals(before,compose.repositoryFixture {model.repo.current()})
        // A declared course opens the actual Planning host. Use both scroll axes, not a synthetic route swap.
        compose.onNodeWithTag("timeline-river").performScrollTo()
        val planned=SemanticsMatcher("declared timeline event") {it.config.getOrElse(SemanticsProperties.TestTag) {""}.startsWith("timeline-event-plan-")}
        if(compose.onAllNodes(planned).fetchSemanticsNodes().isEmpty()) {
            val action=compose.onNodeWithTag("timeline-river").fetchSemanticsNode().config[SemanticsActions.CustomActions].first {it.label=="Période suivante"}
            compose.runOnIdle {assertTrue(action.action())}
        }
        compose.awaitOrDump("Cours déclaré lisible") {compose.onAllNodes(planned).fetchSemanticsNodes().isNotEmpty()}
        val tag=compose.onAllNodes(planned).fetchSemanticsNodes().first().config[SemanticsProperties.TestTag]
        compose.onNodeWithTag(tag).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        wait("sport-planning-live")
        compose.onNodeWithTag("futures-arm-suspend-p6-capture-club").assertIsSelected()
        capture("$mode-planning")
        compose.onNodeWithText("Retour").performScrollTo().performClick();wait("timeline-river")
        compose.onNodeWithTag("futures-arm-suspend-p6-capture-club").assertIsSelected()
        click("simulation-clear")
        assertEquals(before,compose.repositoryFixture {model.repo.current()})
    }
    @Test fun light()=journey("light")
    @Test @Config(qualifiers="fr-rFR-w360dp-h800dp-night") fun dark()=journey("dark")
    @Test @Config(fontScale=2f) fun text200()=journey("text200")
}
