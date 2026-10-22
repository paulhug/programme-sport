package com.programmesport.adaptive

import android.content.Intent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith

/** Actual Android/SQLCipher/Keystore, only in the explicitly disposable debug fixture. */
@RunWith(AndroidJUnit4::class)
class NativeFunctionalConvergenceTest {
    @get:Rule(order=0) val fixture=object:ExternalResource() {
        override fun before() {
            check(InstrumentationRegistry.getArguments().getString("nativePlatformFixture")=="true")
            val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SportApplication
            check(app.packageName=="com.programmesport.adaptive.debug")
            val marker=File(app.noBackupFilesDir,"native-durability-disposable")
            check(marker.readTextOrNull()=="fixture-only" || !app.getDatabasePath(EncryptedDatabase.NAME).exists()) {"EXISTING_USER_DATABASE_REFUSED"}
            marker.writeText("fixture-only")
            runBlocking {app.repo.reset()}
        }
    }
    // ActivityScenario filtre les événements sur l'Intent fourni, conservé par référence.
    // Adapter cet observateur après une notification, sans réécrire l'Intent de l'Activity.
    private val scenarioIntent=Intent(InstrumentationRegistry.getInstrumentation().targetContext,MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    @get:Rule(order=1) val compose=AndroidComposeTestRule<ActivityScenarioRule<MainActivity>,MainActivity>(
        activityRule=ActivityScenarioRule<MainActivity>(scenarioIntent),
        activityProvider={rule ->
            var activity:MainActivity?=null
            rule.scenario.onActivity {activity=it}
            checkNotNull(activity)
        },
    )
    private var phase="not started"
    private var scenarioIntentMatches:Boolean?=null
    private var lifecycleBeforeRecreation:String?=null
    // Inner rule records the body failure before ActivityScenario.close can mask it. Metadata only.
    @get:Rule(order=2) val bodyEvidence=object:TestWatcher() {
        override fun failed(failure:Throwable,description:Description) {
            val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
            android.util.AtomicFile(File(app.filesDir,"native-functional-body-error.json")).let {file ->
                val stream=file.startWrite()
                try {stream.write(org.json.JSONObject().put("test",description.methodName).put("phase",phase)
                    .put("category",failure.javaClass.simpleName)
                    .put("scenario_intent_matches",scenarioIntentMatches)
                    .put("lifecycle_before_recreation",lifecycleBeforeRecreation)
                    .put("source_frames",org.json.JSONArray().also { frames ->
                        failure.stackTrace.filter { frame ->
                            (frame.className.startsWith("com.programmesport.") || frame.className.startsWith("androidx.test.") ||
                                frame.className.startsWith("androidx.compose.ui.test.") || frame.className.startsWith("androidx.lifecycle.")) &&
                                frame.fileName?.matches(Regex("[A-Za-z0-9_]+\\.(kt|java)")) == true && frame.lineNumber > 0
                        }.take(20).forEach { frame -> frames.put(org.json.JSONObject()
                            .put("method",frame.className + "." + frame.methodName).put("file",frame.fileName).put("line",frame.lineNumber)) }
                    }).toString().toByteArray());file.finishWrite(stream)}
                catch(error:Throwable) {file.failWrite(stream);throw error}
            }
        }
    }
    private fun File.readTextOrNull()=if(exists())readText() else null
    private fun waitTag(tag:String) {
        phase="waiting for $tag"
        compose.waitUntil(120_000) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    }
    private fun model()=ViewModelProvider(compose.activity)[AppModel::class.java]
    private fun current(vm:AppModel)=runBlocking {Snapshot(vm.repo.current(),true).live}

    @Test fun aquaticPreparationManualPoolReportAndRecreationKeepHumanEvidenceSeparate() {
        fun click(text: String) {
            compose.waitUntil(60_000) { !model().busy.value && compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
            val node = compose.onAllNodesWithText(text).onLast()
            if (!node.isDisplayed()) node.performScrollTo()
            node.assertIsEnabled().performClick()
        }
        fun field(label: String, value: String) {
            val node = compose.onNodeWithText(label)
            if (!node.isDisplayed()) node.performScrollTo()
            node.performTextReplacement(value)
        }
        waitTag("today-2027")
        compose.onNodeWithTag("find-feature").performClick()
        compose.onNodeWithText("Que cherchez-vous ?").performTextInput("composer")
        waitTag("global-search-hit-feature-builder")
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        click("Mon parcours aquatique · préparer et faire le bilan")
        compose.runOnIdle { assertTrue(compose.activity.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0) }
        click("Conserver cette préparation")
        compose.waitUntil(60_000) { model().state.value.values<AquaticLesson>(AquaticLearning.KIND).size == 1 }
        assertTrue(model().state.value.activities.isEmpty())
        val id = model().state.value.values<AquaticLesson>(AquaticLearning.KIND).single().id
        compose.activityRule.scenario.recreate()
        compose.waitUntil(60_000) { compose.onAllNodesWithText("Renseigner une séance après la piscine").fetchSemanticsNodes().isNotEmpty() }
        click("Renseigner une séance après la piscine")
        field("Durée en minutes · facultatif", "20")
        click("Enregistrer")
        compose.waitUntil(60_000) { model().state.value.activities.size == 1 && !model().busy.value }
        val swim = model().state.value.activities.single()
        assertEquals("swim", swim.sport)
        assertEquals(1200L, swim.duration)
        assertNull(swim.distanceM)
        val choice = compose.onNodeWithTag("choice-Séance réellement effectuée")
        if (!choice.isDisplayed()) choice.performScrollTo()
        choice.performClick()
        compose.onNode(hasText(swim.id.takeLast(6), substring = true)).performClick()
        val evidenceChoice = compose.onNodeWithTag("choice-Nature de mon observation")
        if (!evidenceChoice.isDisplayed()) evidenceChoice.performScrollTo()
        evidenceChoice.performClick()
        click("Travail réellement pratiqué")
        field("Constat, confort, aides et difficultés", "Entrée par les marches, appui au bord")
        click("Enregistrer le bilan pédagogique")
        compose.waitUntil(60_000) { model().state.value.values<AquaticLesson>(AquaticLearning.KIND).single().observations.size == 1 }
        val lesson = model().state.value.values<AquaticLesson>(AquaticLearning.KIND).single()
        assertEquals(id, lesson.id)
        assertEquals(swim.id, lesson.activityId)
        assertEquals(AquaticEvidence.PRACTICED, lesson.observations.single().evidence)
        assertNull(lesson.observations.single().teacher)
        assertEquals(AquaticSkill.ENTRY, AquaticLearning.suggested(listOf(lesson)))
        assertEquals(swim, model().state.value.activities.single())
    }

    @Test fun sessionNavigationNotificationActivityRecreationAndActualFinish() {
        waitTag("today-2027")
        val vm=model();val now=System.currentTimeMillis()-86_400_000L
        val step=Step("SYNTHETIC_NATIVE_STEP","pushup",Block.MAIN,1,reps=8,rest=0,
            instruction="Consigne synthétique",purpose="Fixture native")
        val plan=Plan("SYNTHETIC_NATIVE_PLAN","Séance synthétique native","strength",listOf(step))
        val session=SessionReducer.start("SYNTHETIC_NATIVE_SESSION",plan,now).copy(current=step.id,stage=Stage.WORK)
        runBlocking {vm.repo.start(session,Decision("SYNTHETIC_NATIVE_DECISION",now,plan.id,emptyList()))}
        waitTag("live-session-bar")
        compose.onNodeWithTag("training-live").assertDoesNotExist()
        compose.onNodeWithTag("find-feature").performClick();waitTag("global-search")
        compose.runOnIdle {
            val activity=compose.activity
            val beforeAction=activity.intent.action
            val notification=Intent(scenarioIntent).setAction(ActiveSessionNotification.OPEN_SESSION)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            scenarioIntent.action=notification.action
            // Le changement porte sur l'observateur du banc, pas sur l'application.
            assertEquals(beforeAction,activity.intent.action)
            activity.startActivity(notification)
        }
        waitTag("training-live");compose.onNodeWithTag("global-search").assertDoesNotExist()
        assertEquals(ActiveSessionNotification.OPEN_SESSION,compose.activity.intent.action)
        assertTrue(scenarioIntent.filterEquals(compose.activity.intent))
        compose.onNode(hasText("Durée non mesurée",substring=true)).assertExists()
        assertEquals(session,current(vm))
        compose.onNodeWithTag("training-minimize").performClick();waitTag("today-2027")
        val previous=compose.activity
        phase="recreating_session_first"
        compose.activityRule.scenario.recreate()
        waitTag("today-2027");waitTag("live-session-bar")
        assertNotSame(previous,compose.activity)
        assertEquals(ActiveSessionNotification.OPEN_SESSION,compose.activity.intent.action)
        compose.onNodeWithTag("training-live").assertDoesNotExist()
        assertEquals(session,current(model()))
        for(id in listOf("progress","health","today")) {
            compose.onNodeWithTag("nav-$id").performClick();waitTag("live-session-bar")
            assertEquals(session,current(model()))
        }
        compose.onNodeWithTag("live-session-bar").performClick();waitTag("training-live")
        compose.onNodeWithText("Mettre en pause").performClick()
        compose.waitUntil(60_000) {model().state.value.live?.stage==Stage.PAUSED}
        compose.onNodeWithText("Reprendre").performClick()
        compose.waitUntil(60_000) {model().state.value.live?.stage==Stage.WORK}
        compose.onNodeWithTag("training-reps-plus").performScrollTo().performClick()
        compose.onNodeWithTag("training-validate").performClick()
        compose.waitUntil(60_000) {model().state.value.live?.actual?.size==1}
        val result=current(model())!!.actual.single();assertEquals(9,result.reps)
        compose.onNodeWithTag("training-minimize").performClick();waitTag("live-session-bar")
        compose.onNodeWithTag("nav-progress").performClick()
        phase="recreating_session_with_result"
        compose.activityRule.scenario.recreate();waitTag("live-session-bar")
        assertEquals(ActiveSessionNotification.OPEN_SESSION,compose.activity.intent.action)
        assertEquals(listOf(result.id),current(model())!!.actual.map {it.id})
        compose.onNodeWithTag("live-session-bar").performClick();waitTag("training-live")
        compose.onNodeWithTag("training-finish").performScrollTo().performClick()
        compose.onNodeWithTag("training-finish-confirm").performClick();waitTag("training-recap")
        val facts=runBlocking {Snapshot(model().repo.current(),true)}
        assertNull(facts.live);assertEquals(1,facts.activities.count {it.id==session.id})
        assertEquals(listOf(result.id),facts.sessions.single {it.id==session.id}.actual.map {it.id})
    }
    @Test fun globalSearchKeyboardCanonicalExerciseReturnAndActivityRecreation() {
        waitTag("today-2027")
        compose.onNodeWithTag("find-feature").performClick();waitTag("global-search")
        val field=compose.onNode(hasText("Que cherchez-vous ?") and hasSetTextAction())
        field.performTextReplacement("tractions");waitTag("global-search-hit-exercise-pullup")
        field.assertIsFocused()
        phase="search_opening_exercise"
        compose.onNodeWithTag("global-search-hit-exercise-pullup").performScrollTo().performClick();waitTag("exercise-sheet")
        phase="search_returning_from_exercise"
        compose.runOnIdle {compose.activity.onBackPressedDispatcher.onBackPressed()};waitTag("global-search-hit-exercise-pullup")
        phase="recreating_search"
        val previous=compose.activity
        scenarioIntentMatches=scenarioIntent.filterEquals(previous.intent)
        lifecycleBeforeRecreation=previous.lifecycle.currentState.name
        compose.activityRule.scenario.recreate();waitTag("global-search-hit-exercise-pullup")
        phase="search_recreated_assertions"
        assertNotSame(previous,compose.activity);assertEquals("tractions",model().globalSearchContext.query)
        assertFalse(model().globalSearchContext.personal)
        compose.onNode(hasText("Que cherchez-vous ?") and hasSetTextAction()).performTextReplacement("développée coucher")
        waitTag("global-search-hit-exercise-bench")
    }
}
