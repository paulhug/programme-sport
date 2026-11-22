package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class WeekReviewJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val vm by lazy { ViewModelProvider(compose.activity)[AppModel::class.java] }
    private val now=System.currentTimeMillis()
    private val activityAt=java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.of("Europe/Paris")).toLocalDate()
        .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY)).minusDays(3)
        .atTime(12,0).atZone(java.time.ZoneId.of("Europe/Paris")).toInstant().toEpochMilli()
    private val activity=Activity("SYNTHETIC-review", "walk", activityAt, "Europe/Paris", duration=1234, sources=emptyList())
    private fun seed(includeActivity:Boolean=true) {
        vm
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(easyPace=390,timeZoneId="Europe/Paris",weeklyMinutes=(1..7).associateWith {60},windows=listOf("00:00","23:59"))))
            vm.repo.put("goal","review-goal",Codec.json.encodeToString(Goal("review-goal","SYNTHETIC course","run","run_5k_seconds",null,"s",1.0,now+60L*86_400_000,GoalStatus.ACTIVE,now,now)))
            if(includeActivity) vm.repo.saveActivity(activity)
        }
        compose.awaitOrDump("journal revue") {vm.state.value.goals.any {it.id=="review-goal"} && (!includeActivity || vm.state.value.activities.any {it.id==activity.id})}
    }
    private fun open() {
        // The asynchronously populated Today layout can move after scrolling at
        // 200 %. This host journey checks the review and its writes; the native
        // journey separately exercises the actual pointer target.
        // Scroll, check and tap as one gesture, repeated until the moving layout lets it land.
        compose.awaitOrDump("bouton de la semaine touché") {
            runCatching {
                compose.onNodeWithTag("open-week-review").performScrollTo().assertIsDisplayed().assertIsEnabled()
                    .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) {assertTrue(it())}
            }.isSuccess
        }
        compose.awaitOrDump("revue actuelle") {compose.onAllNodesWithTag("week-review-current").fetchSemanticsNodes().isNotEmpty()}
    }
    @Test fun sourceAndRecreationRetainReviewAndJournalCorrectionReplacesDisplayedFacts() {
        seed();open()
        compose.onNodeWithText("20 min 34 s",substring=false).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ouvrir l’activité et sa source").performScrollTo().performClick()
        compose.onNodeWithText("Fermer").performClick()
        compose.awaitOrDump("retour à la revue relue") {compose.onAllNodesWithTag("week-review-current").fetchSemanticsNodes().isNotEmpty()}
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("revue recréée") {compose.onAllNodesWithTag("week-review-current").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {vm.repo.saveActivity(activity.copy(duration=4321))}
        compose.awaitOrDump("correction affichée") {compose.onAllNodesWithText(HumanDuration.seconds(4321L),substring=true).fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodesWithText("20 min 34 s",substring=true).assertCountEquals(0)
        compose.repositoryFixture {assertEquals(4321L,vm.repo.activity(activity.id)?.duration)}
    }
    @Test fun copilotReceivesTheReviewedPeriodAndBackRestoresItsSectionAfterRecreation() {
        seed();open()
        compose.onNodeWithTag("week-review-section-1").performScrollTo().performClick()
        compose.onNodeWithText("Interroger le Copilote sur cette semaine").performScrollTo().performClick()
        compose.awaitOrDump("copilote avec période") {compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("assistant-selected-context").assertExists()
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("copilote recréé") {compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("assistant-selected-context").assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.awaitOrDump("retour revue depuis copilote") {compose.onAllNodesWithTag("week-review-current").fetchSemanticsNodes().isNotEmpty()}
        compose.assertTagShowsText("week-review-section-1", "Ce que l’application a appris · ouvert")
        assertEquals("Fais la revue de ma semaine",vm.assistantDraft)
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithTag("nav-assistant").performClick()
        compose.awaitOrDump("copilote avant envoi") {compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("assistant-send").performClick()
        compose.awaitOrDump("revue sourcée dès le premier tour") {compose.onAllNodesWithText("Revue sportive.",substring=true).fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {
            assertEquals(1234L,vm.repo.activity(activity.id)?.duration)
            assertTrue(Snapshot(vm.repo.current(),true).activities.none {it.state==ActivityState.PLANNED})
        }
    }
    @Test fun copilotAdoptionOpensTheCanonicalPlannedActivityAndItsStartPreview() {
        seed(includeActivity=false);open()
        compose.onNodeWithText("Interroger le Copilote sur cette semaine").performScrollTo().performClick()
        compose.awaitOrDump("copilote avant adoption") {compose.onAllNodesWithTag("assistant-send").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("assistant-send").performClick()
        compose.awaitOrDump("revue avant adoption") {compose.onAllNodesWithText("Revue sportive.",substring=true).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Préparer la semaine proposée").performScrollTo().performClick()
        compose.awaitOrDump("préparation à relire") {compose.onAllNodesWithTag("assistant-action-review").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("assistant-action-review").performScrollTo().performClick()
        compose.awaitOrDump("aperçu réel") {compose.onAllNodesWithTag("action-card-prepared").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {assertTrue(Snapshot(vm.repo.current(),true).activities.isEmpty())}
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("activité prévue relue") {vm.state.value.activities.any {it.state==ActivityState.PLANNED}}
        val planned=compose.repositoryFixture {Snapshot(vm.repo.current(),true).activities.single()}
        assertTrue(planned.targets.isNotEmpty())
        compose.awaitOrDump("reçu de confirmation") {compose.onAllNodesWithTag("action-card-done").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("action-receipt").assertExists()
        compose.onNodeWithTag("action-close").performScrollTo().performClick()
        compose.awaitOrDump("feuille du reçu fermée") {vm.actionView.value==null}
        compose.awaitOrDump("lien du reçu") {compose.onAllNodesWithTag("assistant-action-open_activity").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("assistant-action-open_activity").performScrollTo().performClick()
        compose.awaitOrDump("ouvrir la séance prévue du reçu") {compose.onAllNodesWithTag("activity-start-planned").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("activity-start-planned").performScrollTo().performClick()
        compose.awaitOrDump("aperçu de démarrage") {compose.onAllNodesWithTag("training-start").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {assertEquals(planned,Snapshot(vm.repo.current(),true).activities.single());assertNull(Snapshot(vm.repo.current(),true).live)}
    }
    @Test fun changedJournalRemovesTheOldP4PreviewBeforeAnyConfirmation() {
        seed();open()
        compose.onNodeWithTag("week-review-section-2").performScrollTo().performClick()
        compose.onNodeWithTag("week-review-prepare").performScrollTo().performClick()
        compose.awaitOrDump("aperçu avant correction") { vm.actionDraft.value != null }
        val obsolete=vm.actionDraft.value!!
        compose.repositoryFixture {vm.repo.saveActivity(activity.copy(duration=4321))}
        compose.awaitOrDump("ancien aperçu retiré") {vm.actionDraft.value==null && vm.actionView.value==null}
        compose.onAllNodesWithTag("action-card-prepared").assertCountEquals(0)
        compose.runOnIdle { vm.confirmCapabilityAction(obsolete) }
        compose.awaitOrDump("confirmation périmée refusée") {!vm.busy.value}
        compose.repositoryFixture {
            assertEquals(4321L,vm.repo.activity(activity.id)?.duration)
            assertTrue(Snapshot(vm.repo.current(),true).activities.none {it.state==ActivityState.PLANNED})
        }
    }
    private fun prepareAndCapture(label:String) {
        seed();val before=compose.repositoryFixture {vm.repo.current()};open()
        compose.onNodeWithTag("week-review-section-1").performScrollTo().performClick()
        compose.onNodeWithText("Ce que l’application a appris",substring=false).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("week-review-section-2").performScrollTo().performClick()
        compose.onNodeWithTag("week-review-prepare").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            val view=requireNotNull(org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView)
            val bitmap=android.graphics.Bitmap.createBitmap(view.width,view.height,android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            val file=java.io.File("build/reports/week-review/$label.png");file.parentFile.mkdirs()
            file.outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
        }
        compose.repositoryFixture {assertEquals(before,vm.repo.current())}
        compose.onNodeWithTag("week-review-prepare").performClick()
        compose.awaitOrDump("aperçu P4 réel") {compose.onAllNodesWithTag("action-card-prepared").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {assertEquals(before,vm.repo.current())}
        compose.onNodeWithTag("action-dismiss").performScrollTo().performClick()
        compose.repositoryFixture {assertEquals(before,vm.repo.current())}
    }
    @Test fun light360PreviewDoesNotWrite()=prepareAndCapture("light-360")
    @Test @Config(qualifiers="fr-rFR-w360dp-h800dp-night") fun dark360PreviewDoesNotWrite()=prepareAndCapture("dark-360")
    @Test @Config(fontScale=2f) fun largeTextPreviewDoesNotWrite()=prepareAndCapture("large-360")
}
