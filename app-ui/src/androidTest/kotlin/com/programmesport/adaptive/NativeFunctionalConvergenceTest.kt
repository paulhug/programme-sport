package com.programmesport.adaptive

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.getOrNull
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

    @Test fun contentResolverTcxPreviewSurvivesActivityRecreationAndFailedReplacementWithoutImplicitImport() {
        val vm=model()
        fun activityFacts()=runBlocking {vm.repo.current().filter {it.kind in setOf("activity","raw_activity")}}
        val before=activityFacts()
        val root="content://com.programmesport.adaptive.native-test-documents/"
        compose.runOnIdle { vm.readActivityFile(android.net.Uri.parse(root+"valid.disguised")) }
        waitFor("TCX provider read") { !vm.activityImportReading.value }
        val reviewed=vm.activityImportPreview.value
        assertEquals(1,reviewed.size)
        assertEquals(2000.0,reviewed.single().activity.distanceM!!,0.0)
        compose.runOnIdle {
            vm.activityImportSelected.value=emptySet()
            vm.outdoorBackupBytes.value=byteArrayOf(7,8,9)
            vm.outdoorBackupPassword.value="SYNTHETIC-private-password".toCharArray()
        }
        phase="recreate TCX review and pending document picker"
        compose.activityRule.scenario.recreate()
        assertSame(vm,model())
        assertEquals(reviewed,model().activityImportPreview.value)
        assertTrue(model().activityImportSelected.value.isEmpty())
        assertArrayEquals(byteArrayOf(7,8,9),model().outdoorBackupBytes.value)
        assertEquals("SYNTHETIC-private-password",String(model().outdoorBackupPassword.value))
        for(name in listOf("empty.tcx","failed.tcx")) {
            compose.runOnIdle { vm.readActivityFile(android.net.Uri.parse(root+name)) }
            waitFor("failed TCX replacement $name") { !vm.activityImportReading.value }
            assertEquals(reviewed,vm.activityImportPreview.value)
            assertTrue(vm.activityImportSelected.value.isEmpty())
            assertNotNull(vm.activityImportError.value)
        }
        assertEquals(before,activityFacts())
        compose.activityRule.scenario.onActivity { activity -> activity.setContent { MaterialTheme {
            ActivityFileImportScreen(vm) {}
        } } }
        compose.onAllNodes(isToggleable()).onLast().performClick()
        click("Confirmer l’import")
        waitFor("explicit TCX commit") { !vm.busy.value && vm.activityImportPreview.value.isEmpty() }
        assertEquals(before.count {it.kind=="raw_activity"}+1,activityFacts().count {it.kind=="raw_activity"})
        phase="portrait photo orientation before EXIF removal"
        val photo=File(compose.activity.cacheDir,"SYNTHETIC-oriented-photo.jpg")
        try {
            val bitmap=android.graphics.Bitmap.createBitmap(12,6,android.graphics.Bitmap.Config.ARGB_8888)
            try {photo.outputStream().use {assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,it))}}
            finally {bitmap.recycle()}
            android.media.ExifInterface(photo.absolutePath).apply {
                setAttribute(android.media.ExifInterface.TAG_ORIENTATION,android.media.ExifInterface.ORIENTATION_ROTATE_90.toString())
                setAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE,"48/1,51/1,0/1")
                saveAttributes()
            }
            val copy=checkNotNull(OutdoorPhotoIntake.privateCopy(photo.readBytes()))
            val dimensions=android.graphics.BitmapFactory.Options().apply {inJustDecodeBounds=true}
            android.graphics.BitmapFactory.decodeByteArray(copy,0,copy.size,dimensions)
            assertEquals(6,dimensions.outWidth);assertEquals(12,dimensions.outHeight)
            copy.inputStream().use {input -> assertNull(android.media.ExifInterface(input).getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE))}
            copy.fill(0)
        } finally {photo.delete()}
        compose.runOnIdle {
            vm.outdoorBackupBytes.value?.fill(0);vm.outdoorBackupBytes.value=null
            vm.outdoorBackupPassword.value.fill('\u0000');vm.outdoorBackupPassword.value=CharArray(0)
        }
    }

    private fun waitFor(label: String, condition: () -> Boolean) {
        phase = label
        compose.waitUntil(120_000, condition)
    }
    private fun click(label: String) {
        waitFor(label) { !model().busy.value && compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onAllNodesWithText(label).onLast()
        if (!node.isDisplayed()) node.performScrollTo()
        waitFor("ready $label") { !model().busy.value && node.fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Disabled) == null }
        node.performClick()
    }
    private fun field(label: String, value: String) {
        val node = compose.onNodeWithText(label)
        if (!node.isDisplayed()) node.performScrollTo()
        node.performTextReplacement(value)
    }
    private fun tap(tag: String) {
        waitFor(tag) { !model().busy.value && compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onNodeWithTag(tag)
        if (!node.isDisplayed()) node.performScrollTo()
        waitFor("ready $tag") { !model().busy.value && node.fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Disabled) == null }
        node.performClick()
    }
    private fun openStudio() {
        compose.onNodeWithTag("find-feature").performClick()
        field("Que cherchez-vous ?", "composer")
        waitTag("global-search-hit-feature-builder")
        compose.onNodeWithTag("global-search-hit-feature-builder").performScrollTo().performClick()
        waitTag("studio")
    }

    @Test fun programCatalogDisclosureCreatesOnlyTheChosenGoalAndOpensItsExactProtocol() {
        waitTag("today-2027")
        val protocol = model().pack.tests.first { it.guided?.mode == BenchmarkMode.FIXED_REPS }
        val guide = requireNotNull(protocol.guided)
        compose.onNodeWithTag("nav-training").performClick()
        tap("training-place-programmes")
        tap("program-catalog-open-${protocol.id}")
        tap("program-aim-${protocol.id}")
        field("Nom de l’objectif", "SYNTHETIC-native-goal")
        click("Enregistrer l’objectif")
        waitFor("objectif canonique enregistré") { model().state.value.goals.any { it.name == "SYNTHETIC-native-goal" } }
        val goal = model().state.value.goals.single()
        assertEquals(guide.exercise, goal.exerciseTarget!!.exercise)
        assertEquals(GoalMeasure.REPS, goal.exerciseTarget!!.measure)
        assertEquals(guide.capSeconds, goal.exerciseTarget!!.windowSeconds)
        waitFor("catalogue libéré après écriture") { model().message.value == null && !model().busy.value &&
            compose.onAllNodesWithText("Objectif par exercice").fetchSemanticsNodes().isEmpty() }
        compose.activityRule.scenario.recreate()
        waitTag("program-catalog-open-${protocol.id}")
        assertEquals(goal, model().state.value.goals.single())
        if (compose.onAllNodesWithTag("program-test-${protocol.id}").fetchSemanticsNodes().isEmpty())
            tap("program-catalog-open-${protocol.id}")
        tap("program-test-${protocol.id}")
        waitFor("protocole exact affiché") { compose.onAllNodesWithText(protocol.instruction).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Tous les tests").assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitTag("program-test-${protocol.id}")
        val journal = runBlocking { Snapshot(model().repo.current(), true) }
        assertEquals(listOf(goal), journal.goals)
        assertTrue(journal.tests.isEmpty())
        assertTrue(journal.activities.isEmpty())
        assertNull(journal.live)
    }

    @Test fun studioModelCorrectionRecreationAndPerformedWorkRemainCanonical() {
        waitTag("today-2027")
        waitFor("Journal chargé") { model().state.value.loaded && model().state.value.activities.isEmpty() &&
            model().state.value.live == null && model().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).isEmpty() }
        openStudio()
        field("Nom de la séance", "Ma force durable")
        click("Ajouter cet exercice")
        click("Enregistrer mon modèle")
        waitFor("Modèle enregistré") { !model().busy.value && model().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size == 1 }
        val saved = model().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single()
        click("Fermer")
        waitFor("Studio fermé") { compose.onAllNodesWithTag("studio").fetchSemanticsNodes().isEmpty() }
        compose.activityRule.scenario.recreate()
        waitFor("Journal chargé après recréation") { model().state.value.loaded && !model().busy.value }
        openStudio()
        assertTrue(compose.onAllNodesWithText("Ma force durable", substring = true).fetchSemanticsNodes().isNotEmpty())
        click("Modifier la dose")
        field("Répétitions", "6")
        click("Enregistrer cet exercice")
        click("Mettre à jour mon modèle")
        waitFor("Dose conservée") { model().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single().steps.single().reps == 6 }
        assertEquals(saved.id, model().state.value.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single().id)
        click("Vérifier la séance complète")
        tap("training-start")
        waitFor("Séance active") { model().state.value.live != null }
        val id = model().state.value.live!!.id
        assertEquals("Ma force durable", model().state.value.live!!.plan.name)
        assertEquals(6, model().state.value.live!!.plan.steps.single { it.id == saved.steps.single().id }.reps)
        val warmupSets = model().state.value.live!!.plan.steps.takeWhile { it.id != saved.steps.single().id }.sumOf { it.sets }
        repeat(warmupSets) { index ->
            tap("training-validate")
            waitFor("Échauffement réellement écrit") { model().state.value.live?.actual?.size == index + 1 }
            tap("training-ready")
            waitFor("Étape suivante prête") { model().state.value.live?.stage in setOf(Stage.WARMUP, Stage.WORK, Stage.COOLDOWN) }
        }
        assertEquals(saved.steps.single().id, model().state.value.live!!.current)
        tap("training-validate")
        waitFor("Série personnelle réellement écrite") { model().state.value.live?.actual?.size == warmupSets + 1 }
        assertEquals(6, model().state.value.live!!.actual.single { it.step == saved.steps.single().id }.reps)
        tap("training-tools")
        tap("training-finish-tool")
        tap("training-finish-confirm")
        waitFor("Bilan consultable") { compose.onAllNodesWithTag("training-recap").fetchSemanticsNodes().isNotEmpty() }
        val journal = runBlocking { Snapshot(model().repo.current(), true) }
        assertNull(journal.live)
        assertEquals(id, journal.sessions.single().id)
        assertEquals(warmupSets + 1, journal.sessions.single().actual.size)
        assertEquals(warmupSets + 1, journal.activities.single().sets.size)
        assertEquals(6, journal.activities.single().sets.single { it.step == saved.steps.single().id }.reps)
        assertEquals(1, journal.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size)
    }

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
        compose.onNodeWithTag("nav-training").performClick()
        click("Natation · mon parcours aquatique")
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
        // The reviewed proposal belongs to this conversation and survives a real Activity recreation.
        val demand=OnDemandConversationState(kind=SessionKind.WALK,minutes=45,startedAt=System.currentTimeMillis())
        val owner=vm.assistantConversation.value
        val otherChoice=vm.sessionSwitchRetention.choiceState.value.copy(minutes=35)
        compose.runOnIdle {
            vm.sessionSwitchRetention.choiceState.value=otherChoice
            vm.openAssistantOnDemand(owner,demand)
        }
        compose.onNodeWithTag("nav-assistant").performClick()
        waitTag("switch-proposal")
        val reviewed=vm.assistantSessionSwitchRetention.controller.displayed!!
        assertNull(reviewed.consultation.started)
        assertNull(current(vm))
        phase="recreating_reviewed_assistant_proposal"
        compose.activityRule.scenario.recreate()
        waitTag("switch-proposal")
        assertSame(vm,model())
        assertSame(reviewed,model().assistantSessionSwitchRetention.controller.displayed)
        assertEquals(owner,model().assistantOnDemandOwner.value)
        assertNull(current(model()))
        compose.runOnIdle {model().newAssistantConversation()}
        compose.waitUntil(15_000) {compose.onAllNodesWithTag("switch-proposal").fetchSemanticsNodes().isEmpty()}
        assertNull(model().assistantOnDemand.value)
        assertEquals(otherChoice,model().sessionSwitchRetention.choiceState.value)
        compose.onNodeWithTag("assistant-back").performClick()
        waitTag("today-2027")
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
        tap("training-tools")
        waitTag("voice-coach-switch")
        val voiceSwitch = compose.onNodeWithTag("voice-coach-switch")
        if (!voiceSwitch.isDisplayed()) voiceSwitch.performScrollTo()
        voiceSwitch.assertIsOff().performClick()
        compose.waitUntil(60_000) { model().activeSession.voiceCoach.enabled(session.id) }
        voiceSwitch.assertIsOn().performClick()
        compose.waitUntil(60_000) { !model().activeSession.voiceCoach.enabled(session.id) }
        voiceSwitch.assertIsOff()
        assertEquals(session, current(model()))
        phase="dismissing_voice_tools_with_system_back"
        // ModalBottomSheet owns a separate Android window. Send the real Back key to
        // that focused window; calling the Activity dispatcher bypasses the sheet.
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitUntil(60_000) { compose.onAllNodesWithTag("training-tools-sheet").fetchSemanticsNodes().isEmpty() }
        waitTag("training-live")
        assertEquals(session, current(model()))
        phase="background_active_session"
        val backgroundModel = model()
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        assertEquals(session.id, current(backgroundModel)!!.id)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        waitTag("training-live")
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
