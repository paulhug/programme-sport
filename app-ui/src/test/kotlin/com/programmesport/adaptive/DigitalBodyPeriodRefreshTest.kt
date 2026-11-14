package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.ContentPack
import com.programmesport.Pain
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.body.BodySpan
import com.programmesport.experience.body.BodyVoyage
import com.programmesport.experience.body.BodyWindow
import com.programmesport.experience.body.VoyagePeriod
import com.programmesport.experience.body.VoyageUnit
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34], application=TestSportApplication::class)
class DigitalBodyPeriodRefreshTest {
    @get:Rule val compose=createComposeRule()
    private fun has(tag:String)=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
    private fun text(tag:String)=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes()
        .singleOrNull()?.config?.getOrElseNullable(SemanticsProperties.Text) {null}?.joinToString {it.text}
    private fun click(tag:String) {
        compose.revealBodyTag(tag)
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) {it()}
    }

    @Test fun historicalMonthNeverServesTheCurrentWeekWhileFreshPeriodsArePending() {
        val now=1_800_000_000_000L
        val sample=SelfWorld(pack=ContentPack.load(),anatomy=AnatomyV2.default.exercises,now=now,zone=ZoneId.of("UTC"),
            pains=listOf(Pain("old","genou","both",2,now-100*86_400_000L,"",emptySet()),
                Pain("recent","genou","both",2,now,"",emptySet())))
        val fresh=sample.copy(now=now+60_000L)
        val snapshot=mutableStateOf<SelfWorld?>(sample)
        val periods=BodyVoyage.periods(sample,VoyageUnit.MONTH)
        assertTrue("Le journal doit offrir un vrai mois historique",periods.size>=3)
        val selected=periods[periods.lastIndex-1]
        val release=CountDownLatch(1)
        val entered=AtomicBoolean()
        val worker=AtomicBoolean()
        val failPeriods=AtomicBoolean()
        val reader:(SelfWorld,VoyageUnit)->List<VoyagePeriod> = {w,u->
            check(!failPeriods.get()) {"synthetic fresh-period failure"}
            if(w===fresh) {
                worker.set(Looper.myLooper()!=Looper.getMainLooper())
                entered.set(true)
                check(release.await(45,TimeUnit.SECONDS))
            }
            BodyVoyage.periods(w,u)
        }
        try {
            compose.setContent {MaterialTheme {DigitalBody2027(snapshot.value,null,{}, {},
                readPeriods=reader,prepareFigure={null},openPlan={})}}
            compose.awaitOrDump("Corps avant choix mensuel") {has("body-details")}
            click("body-voyage-MONTH")
            compose.awaitOrDump("mois présent") {text("body-voyage-label")==periods.last().labelFr}
            click("body-voyage-previous")
            compose.awaitOrDump("mois historique réellement choisi") {text("body-voyage-label")==selected.labelFr}
            compose.onNodeWithTag("body-voyage-period-${selected.key}",useUnmergedTree=true)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"affichée"))
            val chosenWindow=selected.window
            val week=BodyWindow.ending(BodySpan.WEEK,fresh.today,null)
            assertNotEquals(chosenWindow,week)
            compose.runOnIdle {snapshot.value=null}
            compose.onNodeWithTag("digital-body-loading").performScrollTo().assertIsDisplayed()
            compose.runOnIdle {snapshot.value=fresh}
            compose.awaitOrDump("seconde lecture mensuelle bloquée hors Main") {entered.get()}
            assertTrue("Le blocage doit rester hors du fil principal",worker.get())
            // Leave the second period read blocked. A loader is acceptable; neither stale
            // monthly data nor a newly computed rolling-week command may be substituted.
            compose.awaitOrDump("lecture en attente ou commandes fraîches") {
                has("body-details") || has("digital-body-loading") || has("body-voyage-reading")
            }
            val servedWindow=text("body-window-label")
            assertNotEquals("Le mois ${selected.labelFr} ne doit pas servir la semaine courante ${week.labelFr} pendant readPeriods",week.labelFr,servedWindow)
            compose.onNodeWithTag("body-window-label").assertDoesNotExist()
            compose.onNodeWithTag("body-open-thread").assertDoesNotExist()
            compose.onNodeWithTag("body-layer-LOAD").assertDoesNotExist()
            release.countDown()
            compose.awaitOrDump("même mois après la relecture fraîche") {text("body-voyage-label")==selected.labelFr}
            compose.onNodeWithTag("body-voyage-period-${selected.key}",useUnmergedTree=true)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"affichée"))
            // A failed fresh read must also stay in the chosen monthly mode, with an
            // honest error and a working explicit exit rather than a hidden WEEK fallback.
            compose.runOnIdle {snapshot.value=null;failPeriods.set(true)}
            compose.onNodeWithTag("digital-body-loading").performScrollTo().assertIsDisplayed()
            val afterFailure=fresh.copy(now=fresh.now+60_000L)
            compose.runOnIdle {snapshot.value=afterFailure}
            compose.awaitOrDump("échec honnête des nouvelles périodes") {
                text("body-voyage-reading")?.startsWith("Calcul indisponible.")==true
            }
            compose.onNodeWithTag("body-voyage-MONTH").assertIsSelected()
            compose.onNodeWithTag("body-window-label").assertDoesNotExist()
            compose.onNodeWithTag("body-voyage-label").assertDoesNotExist()
            compose.onNodeWithTag("body-open-thread").assertDoesNotExist()
            compose.onNodeWithTag("body-voyage-off").performClick()
            compose.awaitOrDump("fenêtre glissante demandée explicitement") {has("body-details")}
            compose.onNodeWithTag("body-window-label").assertTextEquals(
                BodyWindow.ending(BodySpan.WEEK,afterFailure.today,null).labelFr)
        } finally {release.countDown()}
    }
}
