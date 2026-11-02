package com.programmesport.adaptive

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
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
    private var copilotGeometry:org.json.JSONObject?=null
    private var contextWindow:org.json.JSONObject?=null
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
                    .put("copilot_geometry",copilotGeometry)
                    .put("context_window",contextWindow)
                    .put("scenario_intent_matches",scenarioIntentMatches)
                    .put("lifecycle_before_recreation",lifecycleBeforeRecreation)
                    .put("source_frames",org.json.JSONArray().also { frames ->
                        failure.stackTrace.filter { frame ->
                            (frame.className.startsWith("com.programmesport.") || frame.className.startsWith("androidx.test.") ||
                                frame.className.startsWith("androidx.compose.") || frame.className.startsWith("androidx.lifecycle.") || frame.className.startsWith("android.app.")) &&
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

    /** Bounded relay to Claude: the installed application's real Activity, never setContent. */
    @Test fun assembledExperienceCapturesForClaude() = captureExperience(false)
    @Test fun assembledExperienceCriticalCorrectionsForClaude() = captureExperience(true)

    private fun captureExperience(criticalOnly: Boolean) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val directory = File(compose.activity.filesDir, "experience-captures").apply { mkdirs() }
        val views = org.json.JSONArray()
        val captureStates = org.json.JSONArray()
        fun capture(name: String) {
            phase = "waiting for $name"
            compose.waitForIdle()
            compose.onAllNodesWithTag("exercise-explorer").fetchSemanticsNodes().forEach { node ->
                val actions=node.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.CustomActions).orEmpty()
                assertTrue("ANDROID_CUSTOM_ACTION_LIMIT",actions.size<=32)
            }
            // This rule has already refused user databases and any non-debug package.
            // Only the disposable synthetic fixture can temporarily expose its own window.
            // No production screenshot/privacy setting is modified.
            var flags = 0
            compose.activityRule.scenario.onActivity {
                flags = it.window.attributes.flags
                it.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
            try {
                instrumentation.waitForIdleSync()
                var captured: android.graphics.Bitmap? = null
                repeat(10) { attempt ->
                    if(captured == null) {
                        compose.activityRule.scenario.onActivity { it.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
                        instrumentation.waitForIdleSync()
                        android.os.SystemClock.sleep(500)
                        var secure = false
                        var focused = false
                        compose.activityRule.scenario.onActivity {
                            secure = it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0
                            focused = it.window.decorView.hasWindowFocus()
                        }
                        val activePackage=instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString()
                        val ownedWindow=activePackage==compose.activity.packageName ||
                            (focused && activePackage=="com.google.android.inputmethod.latin")
                        captured = if(ownedWindow) instrumentation.uiAutomation.takeScreenshot() else null
                        captureStates.put(org.json.JSONObject().put("name",name).put("attempt",attempt+1)
                            .put("window_secure",secure).put("activity_focused",focused).put("owned_window",ownedWindow).put("captured",captured!=null))
                    }
                }
                val bitmap = requireNotNull(captured) { "NATIVE_SCREENSHOT_UNAVAILABLE" }
                File(directory, "$name.png").outputStream().use {
                    check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
                bitmap.recycle()
                views.put(name)
            } finally {
                compose.activityRule.scenario.onActivity { it.window.setFlags(flags, android.view.WindowManager.LayoutParams.FLAG_SECURE) }
                File(directory, "index.json").writeText(org.json.JSONObject()
                    .put("application", compose.activity.packageName)
                    .put("entry", "MainActivity / production SportApp")
                    .put("samsung_sdk_build", BuildConfig.SAMSUNG_HEALTH_SDK)
                    .put("critical_only", criticalOnly)
                    .put("data", "SYNTHETIC disposable fixture; no Samsung connection or Gemma weights")
                    .put("secure_window_restored_after_each_capture", true)
                    .put("font_scale", compose.activity.resources.configuration.fontScale)
                    .put("native_capture_attempts", captureStates)
                    .put("views", views).toString(2))
            }
        }
        fun back() {
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitForIdle()
        }
        fun closeReturnedSearch() {
            if (compose.onAllNodesWithTag("global-search-close").fetchSemanticsNodes().isNotEmpty()) tap("global-search-close")
        }
        fun feature(id: String, query: String) {
            tap("find-feature")
            field("Que cherchez-vous ?", query)
            tap("global-search-hit-feature-$id")
            compose.waitForIdle()
        }
        fun scrollCapture(name: String) {
            // Real touch scroll on the Activity; no replacement composable or injected UI.
            phase="waiting for capture-window"
            compose.waitUntil(30_000) {
                instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString()==compose.activity.packageName
            }
            compose.onAllNodes(isRoot()).onLast().performTouchInput {
                swipeUp(startY=height*.72f,endY=height*.3f,durationMillis=300)
            }
            capture(name)
        }
        waitTag("today-2027")
        waitFor("Journal chargé") { model().state.value.loaded && !model().busy.value }
        if (criticalOnly) {
            check(BuildConfig.SAMSUNG_HEALTH_SDK) { "OFFICIAL_SDK_VARIANT_REQUIRED" }
            fun shell(command: String) {
                android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
            }
            tap("nav-training"); waitTag("training-home-choose-session"); capture("30-training-hero-r3")
            tap("nav-health"); tap("space-tab-progress"); waitTag("progress-no-active-day"); capture("31-progress-empty-r4")
            val now = System.currentTimeMillis()
            runBlocking { model().repo.saveActivity(Activity("SYNTHETIC-experience-walk", "walk", now,
                java.time.ZoneId.systemDefault().id, duration=600,
                sources=listOf(Source(Origin.MANUAL,"SYNTHETIC Experience fixture",at=now)),reviewState=ReviewState.VERIFIED)) }
            waitFor("activité synthétique relue") { model().state.value.activities.any { it.id=="SYNTHETIC-experience-walk" } }
            waitFor("régularité avec donnée") { compose.onAllNodesWithTag("progress-no-active-day").fetchSemanticsNodes().isEmpty() }
            capture("32-progress-active-r4")
            try {
                shell("settings put system font_scale 2.0")
                waitFor("waiting for navigation-large") { compose.activity.resources.configuration.fontScale >= 1.99f }
                waitTag("primary-navigation")
                val bar = compose.onNodeWithTag("primary-navigation").fetchSemanticsNode().boundsInRoot
                // Coque 2027 : à 200 %, le dock passe sur deux rangées de deux espaces (aucun nom coupé), l'orbe au-dessus.
                assertTrue(bar.height / compose.activity.resources.displayMetrics.density <= 170f)
                compose.onNodeWithTag("dock-orb").assertExists()
                compose.onNodeWithTag("nav-assistant").assertExists()
                val tabs = listOf("today","training","health","map")
                for (tag in tabs) {
                    val text = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                    compose.onNodeWithTag("nav-label-$tag",useUnmergedTree=true)
                        .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(text) }
                    assertEquals(1,text.single().lineCount)
                    assertFalse(text.single().isLineEllipsized(0))
                    val node = compose.onNodeWithTag("nav-$tag").fetchSemanticsNode()
                    assertFalse(node.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].single().isBlank())
                }
                capture("33-navigation-360dp-200-r2")
                assertEquals(360,compose.activity.resources.configuration.screenWidthDp)
                compose.onAllNodes(hasScrollAction()).onFirst()
                    .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f,100000f) }
                capture("34-progress-footer-200-r2")
                shell("settings put system font_scale 1.0")
                waitFor("waiting for navigation-normal") { compose.activity.resources.configuration.fontScale <= 1.01f }
                feature("routes","outdoor"); waitTag("outdoor-secondary")
                for (night in listOf(false,true)) {
                    shell(if(night)"cmd uimode night yes" else "cmd uimode night no")
                    waitFor("waiting for outdoor-theme") {
                        ((compose.activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                            android.content.res.Configuration.UI_MODE_NIGHT_YES) == night
                    }
                    waitTag("outdoor-secondary")
                    val colors = sportColors(night)
                    val a = colors.surface.luminance(); val b = colors.onSurface.luminance()
                    assertEquals(1f,colors.surface.alpha,0f)
                    assertTrue((maxOf(a,b)+.05f)/(minOf(a,b)+.05f)>=4.5f)
                    capture(if(night)"36-outdoor-dark-r1" else "35-outdoor-light-r1")
                }
            } finally {
                shell("settings put system font_scale 1.0")
                shell("cmd uimode night no")
            }
            return
        }
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            val data = com.programmesport.healtharchive.HealthDataFiles.open(compose.activity.applicationContext)
            check(data.bounds() == null) { "NONEMPTY_HEALTH_FIXTURE_REFUSED" }
            val spec = kotlinx.serialization.json.JsonObject(emptyMap())
            val task = com.programmesport.healtharchive.HealthImportTask("synthetic-experience", spec)
            val importRun = data.begin(spec, listOf(task))
            val before = com.programmesport.healtharchive.ArchiveCursor(task.id, importRun.id, null)
            val now = java.time.Instant.now()
            val records = (0 until 180).map { index ->
                val at = now.minusSeconds(index * 86400L * 7)
                com.programmesport.healtharchive.RawHealthRecord(
                    com.programmesport.healtharchive.RecordKey("samsung_direct", "HeartRateType", "SYNTHETIC-experience-$index"),
                    com.programmesport.healtharchive.MeasureTime(at.toString()),
                    com.programmesport.healtharchive.Provenance("test.synthetic", sdkVersion = "SYNTHETIC"), now.toString(),
                    kotlinx.serialization.json.buildJsonObject {
                        put("HEART_RATE", kotlinx.serialization.json.buildJsonObject {
                            put("value", kotlinx.serialization.json.JsonPrimitive(65 + index % 26))
                            put("unit", kotlinx.serialization.json.JsonPrimitive("bpm"))
                        })
                    })
            }
            data.append(importRun.id, task.id, com.programmesport.healtharchive.ArchiveBatch(before,
                before.copy(page = 1, complete = true), records, requestContext = spec))
            data.confirm(importRun.id, true)
        }
        capture("01-today")
        scrollCapture("02-today-anatomy")
        tap("nav-training"); capture("03-training")
        tap("space-tab-programs")
        val protocol = model().pack.tests.first { it.guided?.mode == BenchmarkMode.FIXED_REPS }
        tap("program-catalog-open-${protocol.id}"); capture("04-programs-protocol")
        back()
        tap("nav-health"); tap("space-tab-progress"); capture("05-progress")
        tap("nav-health"); tap("space-tab-digital"); waitTag("digital-body"); capture("27-digital-body"); tap("space-tab-health"); waitTag("health-2027-home"); capture("06-health")
        scrollCapture("07-health-sources")
        tap("nav-assistant"); capture("08-assistant")
        back()
        feature("assistant-settings", "gemma"); capture("09-model-preparation")
        back(); closeReturnedSearch()
        tap("nav-training")
        openStudio(); capture("10-studio")
        field("Nom de la séance", "SYNTHETIC — revue Experience")
        click("Ajouter cet exercice"); capture("11-studio-prescription")
        click("Vérifier la séance complète"); capture("12-session-preview")
        tap("training-start")
        waitFor("Séance active") { model().state.value.live != null }
        capture("13-session-live")
        tap("training-tools"); capture("14-session-controls")
        tap("training-finish-tool"); tap("training-finish-confirm")
        waitTag("training-recap"); capture("15-session-recap")
        click("Fermer"); closeReturnedSearch()
        feature("routes", "outdoor"); capture("16-outdoor")
        scrollCapture("17-outdoor-controls")
        back(); closeReturnedSearch()
        for ((index, id) in listOf("leg_press", "wall_ball", "sled_push").withIndex()) {
            val exercise = model().pack.exercises.single { it.id == id }
            tap("find-feature")
            field("Que cherchez-vous ?", exercise.fr)
            tap("global-search-hit-exercise-$id"); waitTag("exercise-sheet")
            capture("${18 + index * 2}-pedagogy-$id")
            scrollCapture("${19 + index * 2}-pedagogy-cues-$id")
            back(); tap("global-search-close")
        }
        val received = model().pack.exercises.single { it.id == "lat_pulldown" }
        tap("find-feature"); field("Que cherchez-vous ?", received.fr)
        tap("global-search-hit-exercise-${received.id}"); waitTag("exercise-sheet")
        waitTag("exercise-explorer")
        assertNotNull(com.programmesport.visual.guide.Guides.of(received.id))
        capture("24-pedagogy-received-machine")
        scrollCapture("25-pedagogy-written-cues")
        back(); closeReturnedSearch()
        tap("nav-today"); tap("space-tab-story"); waitTag("story")
        tap("story-view-self"); waitTag("self-knowledge")
        capture("26-self-knowledge-real-journal")
        fun nativeShell(command: String) {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
        }
        try {
            nativeShell("settings put system font_scale 2.0")
            waitFor("native font 200 percent") { compose.activity.resources.configuration.fontScale >= 1.99f }
            waitTag("self-knowledge"); capture("28-self-knowledge-200")
            tap("nav-health"); tap("space-tab-digital"); waitTag("digital-body")
            nativeShell("cmd uimode night yes")
            waitFor("native dark body") {
                (compose.activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
            waitTag("digital-body"); capture("29-digital-body-dark-200")
            compose.onNodeWithTag("nav-training").assertIsDisplayed()
            compose.onNodeWithTag("nav-map").assertIsDisplayed()
        } finally {
            nativeShell("settings put system font_scale 1.0")
            nativeShell("cmd uimode night no")
            waitFor("configuration restaurée avant fermeture") {
                compose.activity.resources.configuration.fontScale < 1.01f &&
                    (compose.activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
            instrumentation.waitForIdleSync()
        }

    }

    @Test fun widgetHostAndChapterImageUseRealAndroidAndReturnWithoutSharingPrivateData() {
        waitTag("today-2027")
        val app = compose.activity.application as SportApplication
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        val manager = android.appwidget.AppWidgetManager.getInstance(app)
        val host = android.appwidget.AppWidgetHost(app, 20271027)
        val widgetIds = mutableListOf<Int>()
        val views = mutableListOf<android.appwidget.AppWidgetHostView>()
        // Shell identity is scoped to binding this disposable laboratory host. No app permission
        // is declared/granted and the fixture rule refuses any pre-existing owner database.
        ui.adoptShellPermissionIdentity(android.Manifest.permission.BIND_APPWIDGET)
        try {
            host.startListening()
            for (provider in listOf(GlanceSmallWidget::class.java, GlanceWideWidget::class.java)) {
                val component = android.content.ComponentName(app, provider)
                val info = manager.installedProviders.single { it.provider == component }
                val id = host.allocateAppWidgetId().also { widgetIds += it }
                assertTrue("Native host binding ${provider.simpleName}", manager.bindAppWidgetIdIfAllowed(id, component))
                compose.runOnIdle { views += host.createView(app, id, info) }
            }
        } finally { ui.dropShellPermissionIdentity() }
        try {
            val now = System.currentTimeMillis()
            runBlocking { app.repo.saveActivity(Activity("SYNTHETIC-native-widget-walk", "walk", now - 86_400_000,
                java.time.ZoneId.systemDefault().id, duration = 1200,
                sources = listOf(Source(Origin.MANUAL, "SYNTHETIC lab", at = now - 86_400_000)), reviewState = ReviewState.VERIFIED)) }
            waitFor("native_widget_journal") { model().state.value.activities.any { it.id == "SYNTHETIC-native-widget-walk" } }
            runBlocking { HomeWidgets.refresh(app)?.join() }
            fun words(v: android.view.View): String = when (v) {
                is android.widget.TextView -> v.text.toString()
                is android.view.ViewGroup -> (0 until v.childCount).joinToString(" ") { words(v.getChildAt(it)) }
                else -> ""
            }
            // The compact widget displays an activity count, the wide widget a weekly summary.
            val expected = runBlocking { GlanceSource.snapshot(app, app.repo.current()) }
            assertEquals(1, expected.weekCount)
            fun readViews(): List<String> {
                var result = emptyList<String>()
                compose.runOnIdle { result = views.map(::words) }
                return result
            }
            waitFor("native_widget_views") {
                val rendered = readViews()
                rendered[0].contains(expected.weekCount.toString()) && rendered[1].contains(expected.weekFr)
            }
            views.forEach {
                assertFalse(words(it).contains("SYNTHETIC lab"))
                assertFalse(it.findViewById<android.view.View>(R.id.widget_root).contentDescription.isNullOrBlank())
            }
            val before = runBlocking { app.repo.backup().entries }
            // The wide widget returns to the actual Activity's Jour destination.
            scenarioIntent.action = HomeWidgets.OPEN_TODAY
            compose.runOnIdle { views.last().findViewById<android.view.View>(R.id.widget_root).performClick() }
            waitTag("today-2027")
            tap("space-tab-story"); waitTag("story-book")
            val month = java.time.YearMonth.from(java.time.LocalDate.now().minusDays(1))
            val chapter = "chapter-month-m-$month"
            compose.onNodeWithTag("story-book").performScrollToNode(hasTestTag(chapter))
            tap(chapter); waitTag("chapter-page")
            compose.onNodeWithTag("chapter-page").performScrollToNode(hasTestTag("chapter-share"))
            tap("chapter-share")
            waitTag("chapter-share-image")
            val text = compose.onNodeWithTag("chapter-share-text").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
            assertFalse(text.contains("SYNTHETIC lab"))
            tap("chapter-share-image-send")
            // Open the real Android chooser but select no external recipient.
            waitFor("native_widget_chooser") {
                !compose.activity.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
            }
            ui.executeShellCommand("input keyevent KEYCODE_BACK").close()
            waitFor("native_widget_cleanup") {
                File(app.cacheDir, ChapterShareImage.DIR).listFiles().isNullOrEmpty()
            }
            waitTag("chapter-page")
            assertEquals(before, runBlocking { app.repo.backup().entries })
            compose.activityRule.scenario.recreate()
            waitTag("chapter-page")
            assertEquals(before, runBlocking { app.repo.backup().entries })
        } finally {
            widgetIds.forEach(host::deleteAppWidgetId)
            host.stopListening(); host.deleteHost(); HomeWidgets.disarm(app)
            ChapterShareImage.purge(app, 0)
        }
    }

    @Test fun recordsOpenTheirCanonicalSourceAndBodyPeriodSurvivesShareAndThreadReturn() {
        waitTag("today-2027")
        val vm=model(); val now=System.currentTimeMillis()
        runBlocking {
            listOf(370L to 5000.0,1L to 6000.0).forEachIndexed { i,(days,distance) ->
                vm.repo.saveActivity(Activity("SYNTHETIC-record-$i","run",now-days*86_400_000,"Europe/Paris",duration=2000,distanceM=distance,
                    sources=listOf(Source(Origin.MANUAL,"SYNTHETIC record fixture",at=now))))
                // P7 shares solicitation derived from recorded sets, never inferred from a run distance.
                val at=now-days*86_400_000
                val id="SYNTHETIC-body-$i"
                val step=Step("SYNTHETIC-body-step","pushup",Block.MAIN,1,reps=8,rest=0,instruction="SYNTHETIC",purpose="fixture")
                val plan=Plan("SYNTHETIC-body-plan","SYNTHETIC body fixture","strength",listOf(step))
                val set=SetResult("SYNTHETIC-body-set-$i",step.id,step.exercise,Block.MAIN,1,at+1000,Load(LoadKind.BODYWEIGHT),reps=8,techniqueOk=true)
                val session=Session(id,plan,at,null,stage=Stage.COMPLETE,actual=listOf(set),finished=at+60_000)
                vm.repo.put("session",id,Codec.json.encodeToString(Session.serializer(),session),at)
                vm.repo.saveActivity(SessionReducer.activity(session,"Europe/Paris").copy(sources=listOf(Source(Origin.MANUAL,"SYNTHETIC body fixture",at=at))))
            }
        }
        waitFor("quatre sources relues") {vm.state.value.activities.size==4 && vm.state.value.sessions.size==2}
        val before=runBlocking {vm.repo.current()}
        tap("nav-today");tap("space-tab-story");waitTag("story");tap("story-view-records")
        waitTag("record-dist-RUN");tap("record-dist-RUN")
        waitTag("activity-record-details")
        compose.onNodeWithTag("activity-record-time").assertExists()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
        waitTag("records-wall")
        tap("nav-health");tap("space-tab-digital");waitTag("digital-body")
        compose.onNodeWithTag("body-voyage").performScrollTo()
        val bodyScroll = compose.onAllNodes(SemanticsMatcher("horizontal body period selector") {
            it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange)!=null
        } and hasAnyDescendant(hasTestTag("body-voyage-YEAR")))
        if(bodyScroll.fetchSemanticsNodes().isNotEmpty()) {
            bodyScroll.onFirst().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) {
                it(10000f,0f)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("body-voyage-YEAR").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag("body-voyage-YEAR").assertIsDisplayed().performClick()
        waitTag("body-voyage-label")
        tap("body-voyage-previous")
        val label=compose.onNodeWithTag("body-voyage-label").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString {it.text}
        tap("body-share");waitTag("body-share-sheet");waitTag("body-share-image")
        compose.onNodeWithTag("body-share-text").assertExists()
        tap("body-share-cancel");waitTag("body-voyage-label")
        compose.onNodeWithTag("body-voyage-label").assertTextEquals(label)
        tap("body-open-thread");waitTag("timeline")
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
        waitTag("body-voyage-label")
        compose.onNodeWithTag("body-voyage-label").assertTextEquals(label)
        assertEquals(before,runBlocking {vm.repo.current()})
    }

    @Test fun journalCorrectionAfterSixMonthsRecreatesWithoutAFalseCompletedActivity() {
        val vm=model()
        val fixture=FunctionalConvergenceFixture
        val id=runBlocking {
            fixture.seed(vm.repo,vm.pack)
            val session=fixture.closed(vm.repo,vm.pack)
            val action=Action("SYNTHETIC-native-reset",session.id,ActionKind.RESET_STEP,fixture.now,0,"SYNTHETIC",target=session.actual.first().step)
            assertEquals(SessionCommit.APPLIED,vm.repo.commitSession(SessionCommand(action,SessionRevision.of(session))))
            val heads=vm.repo.current()
            assertEquals(SessionCommit.REPLAY,vm.repo.commitSession(SessionCommand(action,SessionRevision.of(session))))
            assertEquals(heads,vm.repo.current())
            assertEquals(ActivityState.PARTIAL,vm.repo.activity(session.id)!!.state)
            session.id
        }
        waitFor("corrected-journal") {vm.state.value.activities.any {it.id==id && it.state==ActivityState.PARTIAL}}
        compose.activityRule.scenario.recreate()
        waitFor("corrected-journal-recreated") {model().state.value.activities.any {it.id==id && it.state==ActivityState.PARTIAL}}
        runBlocking {
            val snapshot=Snapshot(model().repo.current(),true)
            assertEquals(1,snapshot.activities.count {it.id==id})
            assertEquals(2,snapshot.goals.size)
            assertFalse(snapshot.settings.assistantHealthAccess)
            assertEquals(snapshot.sessions.single {it.id==id}.actual,snapshot.activities.single {it.id==id}.sets)
            val cancelled=snapshot.activities.single {it.id==id}.copy(state=ActivityState.CANCELLED)
            vm.repo.put("activity",id,Codec.json.encodeToString(Activity.serializer(),cancelled),cancelled.at)
            val session=snapshot.sessions.single {it.id==id}
            val reset=Action("SYNTHETIC-native-cancelled-reset",id,ActionKind.RESET_STEP,fixture.now,0,"SYNTHETIC",target=session.actual.first().step)
            vm.repo.commitSession(SessionCommand(reset,SessionRevision.of(session)))
            assertEquals(ActivityState.CANCELLED,vm.repo.activity(id)!!.state)
            assertFalse(Snapshot(vm.repo.current(),true).input(vm.pack).activities.any {it.id==id})
        }
    }

    @Test fun weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity() = receiveWeeklyCopilot(qualifyOrb = true)

    @Test fun healthSourceReturnSurvivesARealConversationAndItsEvidenceDialog() {
        val vm=model()
        val f=FunctionalConvergenceFixture
        val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val data=com.programmesport.healtharchive.HealthDataFiles.open(app)
        val from=f.instant.atZone(f.zone).toLocalDate().minusMonths(6)
        val through=f.instant.atZone(f.zone).toLocalDate()
        val raw=com.programmesport.healtharchive.RawHealthRecord(
            com.programmesport.healtharchive.RecordKey("health_connect","WeightRecord","SYNTHETIC-native-health"),
            com.programmesport.healtharchive.MeasureTime(from.atTime(10,0).atZone(f.zone).toInstant().toString()),
            com.programmesport.healtharchive.Provenance("synthetic.convergence",deviceId="SYNTHETIC",sdkVersion="SYNTHETIC"),f.instant.toString(),
            kotlinx.serialization.json.buildJsonObject {
                put("weight",kotlinx.serialization.json.buildJsonObject {
                    put("value",kotlinx.serialization.json.JsonPrimitive(70));put("unit",kotlinx.serialization.json.JsonPrimitive("kg"))
                })
            })
        runBlocking {
            f.seed(vm.repo,vm.pack)
            val spec=kotlinx.serialization.json.buildJsonObject {put("legacyArchive",kotlinx.serialization.json.JsonPrimitive("SYNTHETIC"))}
            val run=data.begin(spec,listOf(com.programmesport.healtharchive.HealthImportTask("synthetic",spec)))
            val cursor=com.programmesport.healtharchive.ArchiveCursor("synthetic",run.id,null)
            data.append(run.id,"synthetic",com.programmesport.healtharchive.ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(raw),requestContext=spec))
            data.confirm(run.id,true)
        }
        val sourceKey=com.programmesport.healtharchive.HealthMetricExplorer.sourceKey(raw)
        val metricKey=com.programmesport.experience.health.SeriesKey("weight","kg",sourceKey)
        var selection by androidx.compose.runtime.mutableStateOf<AssistantContextSelection?>(null)
        compose.activityRule.scenario.onActivity {activity->activity.setContent {MaterialTheme {
            val holder=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            val state by vm.state.collectAsState()
            if(selection==null) holder.SaveableStateProvider("health") {
                HealthHistoryHost2027(data,metricKey,from to through,f.zone,through,0,{_,_->},{},onAssistant={_,s->selection=s})
            } else holder.SaveableStateProvider("assistant") {
                AssistantScreen(vm,state,{selection=null},"Explique cette période.",selection,1)
            }
        }}}
        waitTag("health-history-chart")
        compose.onNodeWithTag("health-history-explain").performScrollTo().performClick()
        // A typed attachment is consumed once. Later questions explicitly request health
        // analysis, whose denial retains real evidence; generic replies need not offer Why.
        repeat(4) { index ->
            val before=vm.assistantTurns.value
            val question=if(index==0) "Explique cette période."
                else "Quelle est la tendance de ma fréquence cardiaque au repos ?"
            compose.onNodeWithTag("assistant-input").performTextReplacement(question)
            compose.onNodeWithTag("assistant-send").performClick()
            waitFor("health-turn") {vm.assistantPending.value==null && vm.assistantTurns.value>before}
        }
        runBlocking {
            val turns=vm.repo.conversation(vm.assistantConversation.value)
            assertEquals(selection,turns.first().selectedContext)
            assertTrue(turns.last().answer.contains("désactivé"))
            assertTrue(turns.last().engineFacts.any {AssistantHealthAnalysis.VERSION in it})
        }
        compose.onAllNodesWithText("Voir pourquoi").onLast().performScrollTo().performClick()
        compose.onNodeWithText("Pourquoi cette réponse").assertExists()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.Dismiss)).onFirst()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.Dismiss) {it()}
        compose.onNodeWithTag("assistant-return-health").assertIsDisplayed().performClick()
        waitTag("health-history-chart")
        assertNull(selection)
        runBlocking {assertFalse(Snapshot(vm.repo.current(),true).settings.assistantHealthAccess)}
    }

    /** Reuse the previously qualified orb action; receive only the changed IME and decision boundaries. */
    @Test fun originReturnAfterLongConversationSurvivesShortLandscapeFontAndRealIme() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val automation=instrumentation.uiAutomation
        val originalInfo=automation.serviceInfo
        automation.serviceInfo=android.accessibilityservice.AccessibilityServiceInfo().also {
            it.eventTypes=originalInfo.eventTypes;it.feedbackType=originalInfo.feedbackType
            it.flags=originalInfo.flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        fun shell(value:String) {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(value)).use {it.readBytes()}
        }
        fun configuration(font:Float,landscape:Boolean) {
            waitFor("waiting for origin-configuration") {
                var ready=false
                instrumentation.runOnMainSync {
                    ready=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).filterIsInstance<MainActivity>()
                        .any { !it.isChangingConfigurations && !it.isDestroyed && kotlin.math.abs(it.resources.configuration.fontScale-font)<.01f &&
                            it.resources.configuration.orientation==if(landscape)android.content.res.Configuration.ORIENTATION_LANDSCAPE else android.content.res.Configuration.ORIENTATION_PORTRAIT }
                }
                ready
            }
        }
        fun ime()=compose.activity.window.decorView.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())==true
        fun waitOriginTitle() {
            // AskContent merges its heading for accessibility; inspect its actual title child.
            waitFor("waiting for origin-title") {
                compose.onAllNodesWithTag("ask-title",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
            }
        }
        fun enterCopilot() {
            waitTag("ask-sheet")
            val match=SemanticsMatcher("exercise Copilot entry") {
                it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.startsWith("ask-copilot-exercise-")==true
            }
            waitFor("waiting for origin-copilot-entry") {compose.onAllNodes(match).fetchSemanticsNodes().isNotEmpty()}
            val entry=compose.onAllNodes(match).onFirst()
            entry.performScrollTo().assertIsDisplayed().performClick()
            waitTag("assistant-input");waitTag("assistant-selected-context")
        }
        fun accessibleReturn(node:android.view.accessibility.AccessibilityNodeInfo?):Boolean {
            node?:return false
            val label=node.contentDescription?.toString() ?: node.text?.toString().orEmpty()
            if(label.startsWith("Revenir") && node.isVisibleToUser && node.isClickable)return true
            return (0 until node.childCount).any {accessibleReturn(node.getChild(it))}
        }
        try {
            waitTag("today-2027")
            val vm=model();val exercise=vm.pack.exercises.single {it.id=="bench"}
            tap("find-feature");field("Que cherchez-vous ?",exercise.fr)
            tap("global-search-hit-exercise-${exercise.id}");waitTag("exercise-sheet")
            tap("exercise-ask");waitOriginTitle()
            val title=compose.onNodeWithTag("ask-title",useUnmergedTree=true).fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
            enterCopilot();tap("assistant-send")
            waitFor("waiting for origin-reply") {vm.assistantPending.value==null && runBlocking {vm.repo.conversation(vm.assistantConversation.value,20)}.isNotEmpty()}
            val thread=vm.assistantConversation.value
            val original=runBlocking {vm.repo.conversation(thread,20)}.single()
            assertEquals("exercise",original.selectedContext?.kind);assertEquals(exercise.id,original.selectedContext?.id)
            runBlocking {repeat(15) {i->
                val turn=AssistantTurn("SYNTHETIC-native-origin-$i",thread,original.at+i+1,"SYNTHETIC question $i",
                    "SYNTHETIC longue réponse conservée. ".repeat(120)+" FIN-ORIGIN-$i","fixture",selectedContext=original.selectedContext)
                vm.repo.put("assistant_turn",turn.id,Codec.json.encodeToString(AssistantTurn.serializer(),turn),turn.at)
            }}
            compose.runOnIdle {vm.assistantTurns.value++}
            val retained=runBlocking {vm.repo.conversation(thread,100)}
            val sport=runBlocking {vm.repo.sportSnapshot(vm.pack)}.input
            val modes=listOf(1f to false,1f to true,2f to true,2f to false)
            for((index,mode) in modes.withIndex()) {
                if(index>0)enterCopilot()
                val draft="SYNTHETIC brouillon $index\n".repeat(8)
                compose.onNodeWithTag("assistant-input").performTextReplacement(draft)
                shell("settings put system font_scale ${mode.first}")
                configuration(mode.first,index>0 && modes[index-1].second)
                compose.activityRule.scenario.onActivity {it.requestedOrientation=if(mode.second)
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
                configuration(mode.first,mode.second)
                waitTag("assistant-input")
                compose.onNodeWithTag("assistant-input").assertTextContains(draft)
                if(index>0) {tap("assistant-input");waitFor("waiting for origin-keyboard") {ime()}}
                else if(ime()) {instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);waitFor("waiting for origin-keyboard-hidden") {!ime()}}
                compose.onNodeWithTag("assistant-thread").performScrollToIndex(0)
                compose.onAllNodesWithTag("assistant-origin-back").assertCountEquals(1)
                compose.onNodeWithTag("assistant-thread").performScrollToNode(hasText("FIN-ORIGIN-14",substring=true))
                compose.onAllNodesWithTag("assistant-origin-back").assertCountEquals(1)
                val back=compose.onNodeWithTag("assistant-origin-back")
                back.assertHasClickAction().assertIsDisplayed()
                compose.onNodeWithTag("assistant-input").assertIsDisplayed()
                compose.onNodeWithTag("assistant-send").assertIsDisplayed()
                val transcript=compose.onNodeWithTag("assistant-thread").getUnclippedBoundsInRoot()
                assertTrue(transcript.bottom.value-transcript.top.value>=24f)
                if(index>0) {
                    var root=back.fetchSemanticsNode();while(root.parent!=null)root=requireNotNull(root.parent)
                    val top=root.boundsInWindow.top
                    val keyboardTop=compose.activity.window.decorView.height-requireNotNull(compose.activity.window.decorView.rootWindowInsets)
                        .getInsets(android.view.WindowInsets.Type.ime()).bottom
                    for(tag in listOf("assistant-origin-back","assistant-input","assistant-send")) {
                        val bounds=compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
                        assertTrue("$tag above real IME",top+with(compose.density){bounds.bottom.toPx()}<=keyboardTop+1)
                    }
                }
                waitFor("waiting for origin-accessibility") {
                    if(android.os.Build.VERSION.SDK_INT>=33)automation.clearCache()
                    accessibleReturn(automation.rootInActiveWindow) || automation.windows.any {accessibleReturn(it.root)}
                }
                assertEquals(thread,model().assistantConversation.value)
                phase="waiting for origin-return-$index"
                back.performClick()
                waitOriginTitle()
                compose.onNodeWithTag("ask-title",useUnmergedTree=true).assertTextEquals(title)
                assertEquals(thread,model().assistantConversation.value)
                assertEquals(retained,runBlocking {model().repo.conversation(thread,100)})
                val after=runBlocking {model().repo.sportSnapshot(model().pack)}.input
                assertEquals(sport.activities,after.activities);assertEquals(sport.sessions,after.sessions)
                if(ime()) {instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);waitFor("waiting for origin-lens-keyboard-hidden") {!ime()}}
            }
        } finally {
            val phaseBeforeCleanup=phase
            automation.serviceInfo=originalInfo
            shell("settings put system font_scale 1.0")
            // Wait through recreation before querying ActivityScenario again.
            waitFor("waiting for origin-font-restored") {
                var ready=false
                instrumentation.runOnMainSync {ready=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).filterIsInstance<MainActivity>()
                    .any {it.resources.configuration.fontScale<=1.01f && !it.isChangingConfigurations}}
                ready
            }
            compose.activityRule.scenario.onActivity {it.requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
            configuration(1f,false)
            phase=phaseBeforeCleanup
        }
    }

    /** D-10 and civil-day invalidation together, with no sports facts to extend the history. */
    @Test fun healthOnlyTimelineKeepsItsOriginFreshAndDropsItWhenConsentIsRevoked() {
        waitTag("today-2027")
        val vm=model()
        val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val zone=java.time.ZoneId.of("Europe/Paris")
        val now=java.time.Instant.now();val today=now.atZone(zone).toLocalDate()
        val data=com.programmesport.healtharchive.HealthDataFiles.open(app)
        check(data.bounds()==null) {"EXISTING_HEALTH_ARCHIVE_REFUSED"}
        val spec=kotlinx.serialization.json.buildJsonObject {put("legacyArchive",kotlinx.serialization.json.JsonPrimitive("SYNTHETIC-D10"))}
        fun seed() {
            val records=listOf(today.minusYears(2),today).map { day ->
                com.programmesport.healtharchive.RawHealthRecord(
                    com.programmesport.healtharchive.RecordKey("health_connect","StepsRecord","SYNTHETIC-D10-$day"),
                    com.programmesport.healtharchive.MeasureTime(day.atStartOfDay(zone).toInstant().toString(),day.plusDays(1).atStartOfDay(zone).toInstant().toString()),
                    com.programmesport.healtharchive.Provenance("synthetic.d10",sdkVersion="SYNTHETIC"),now.toString(),
                    kotlinx.serialization.json.buildJsonObject {put("count",kotlinx.serialization.json.buildJsonObject {
                        put("value",kotlinx.serialization.json.JsonPrimitive(123));put("unit",kotlinx.serialization.json.JsonPrimitive("count"))
                    })})
            }
            val run=data.begin(spec,listOf(com.programmesport.healtharchive.HealthImportTask("d10",spec)),source=com.programmesport.healtharchive.HealthImportSource.UNKNOWN)
            val cursor=com.programmesport.healtharchive.ArchiveCursor("d10",run.id,null)
            data.append(run.id,"d10",com.programmesport.healtharchive.ArchiveBatch(cursor,cursor.copy(page=1,complete=true),records,requestContext=spec))
            data.confirm(run.id,true)
        }
        fun has(text:String)=compose.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty()
        fun noSports() {
            val sport=runBlocking {model().repo.sportSnapshot(model().pack)}.input
            assertTrue(sport.activities.isEmpty());assertTrue(sport.sessions.isEmpty())
        }
        val settings=Settings(timeZoneId=zone.id,assistantHealthAccess=true)
        try {
            seed()
            runBlocking {vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings.serializer(),settings))}
            waitFor("waiting for d10-consent") {model().state.value.settings.assistantHealthAccess}
            tap("nav-today");tap("space-tab-thread");waitTag("timeline-river")
            waitFor("waiting for d10-origin") {has("ta santé remonte au") && has("Lecture locale · sources séparées")}
            noSports()
            data.clear(true)
            waitFor("waiting for d10-deletion") {!has("ta santé remonte au") && has("Aucune mesure reçue sur cette période.")}
            seed()
            waitFor("waiting for d10-new-revision") {has("ta santé remonte au") && has("Lecture locale · sources séparées")}
            runBlocking {model().repo.put("settings","preferences",Codec.json.encodeToString(Settings.serializer(),settings.copy(assistantHealthAccess=false)))}
            waitFor("waiting for d10-revoked") {!has("ta santé remonte au") && has("Lecture Santé désactivée dans les réglages Assistant.")}
            assertNotNull(data.bounds())
            noSports()
        } finally {data.clear(true)}
    }

    @Test fun copilotImeRotationRecreationAndDecisionKeepControlsAndJournalCanonical() = receiveWeeklyCopilot(qualifyOrb = false, imeOnly = true)

    @Test fun copilotContextRecreationAndBothBackStepsRestoreReviewedSection() = receiveWeeklyCopilot(qualifyOrb = false, contextOnly = true)

    private fun receiveWeeklyCopilot(qualifyOrb:Boolean, imeOnly:Boolean=false, contextOnly:Boolean=false) {
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        val recordedWindows=mutableSetOf<String>()
        fun sampleWindow(stage:String):org.json.JSONObject {
            val activity=compose.activity
            val decor=activity.window.decorView
            val insets=decor.rootWindowInsets
            val inputs=compose.onAllNodesWithTag("assistant-input").fetchSemanticsNodes()
            if(android.os.Build.VERSION.SDK_INT>=33)automation.clearCache()
            val activePackage=automation.rootInActiveWindow?.packageName?.toString()
            val keyboardPackage=android.content.ComponentName.unflattenFromString(
                android.provider.Settings.Secure.getString(activity.contentResolver,
                    android.provider.Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty())?.packageName
            val owner=when {
                activePackage==null -> "NONE"
                activePackage==activity.packageName -> "APP"
                activePackage==keyboardPackage -> "IME"
                activePackage=="com.android.systemui" -> "SYSTEM_UI"
                activePackage in setOf("com.android.launcher3","com.google.android.apps.nexuslauncher") -> "LAUNCHER"
                activePackage in setOf("com.android.permissioncontroller","com.google.android.permissioncontroller") -> "PERMISSION_CONTROLLER"
                activePackage=="android" -> "ANDROID_PLATFORM"
                else -> "OTHER"
            }
            val keyguard=activity.getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
            val power=activity.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
            val sample=org.json.JSONObject().put("phase",stage)
                .put("ime_visible",insets?.isVisible(android.view.WindowInsets.Type.ime())==true)
                .put("window_focused",decor.hasWindowFocus()).put("decor_attached",decor.isAttachedToWindow)
                .put("activity_destroyed",activity.isDestroyed).put("insets_present",insets!=null)
                .put("editor_focused",inputs.singleOrNull()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Focused)==true)
                .put("input_displayed",inputs.size==1 && compose.onNodeWithTag("assistant-input").isDisplayed())
                .put("active_owner",owner).put("semantic_roots",compose.onAllNodes(isRoot()).fetchSemanticsNodes().size)
                .put("keyguard_locked",keyguard.isKeyguardLocked).put("device_locked",keyguard.isDeviceLocked)
                .put("interactive",power.isInteractive)
                .put("ime_bottom_px",insets?.getInsets(android.view.WindowInsets.Type.ime())?.bottom ?: 0)
            contextWindow=sample
            if(recordedWindows.size<20 && recordedWindows.add(sample.toString())) {
                InstrumentationRegistry.getInstrumentation().sendStatus(0,android.os.Bundle().apply {putString("native_context_window",sample.toString())})
            }
            return sample
        }
        compose.waitForIdle()
        waitTag("today-2027")
        val vm=model(); val now=System.currentTimeMillis()
        val settings=Settings(easyPace=390,windows=listOf("00:00","23:59"),timeZoneId="Europe/Paris",
            weeklyMinutes=(1..7).associateWith {60},assistantHealthAccess=false)
        runBlocking {
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings.serializer(),settings),now)
            val goal=Goal("SYNTHETIC-week-goal","SYNTHETIC course hebdomadaire","run","run_5k_seconds",null,"s",1.0,now+60L*86_400_000,GoalStatus.ACTIVE,now,now)
            vm.repo.put("goal",goal.id,Codec.json.encodeToString(Goal.serializer(),goal),now)
        }
        waitFor("objectif hebdomadaire relu") {vm.state.value.goals.any {it.id=="SYNTHETIC-week-goal"} && vm.state.value.settings.easyPace==390}
        // Receive the rich read-only surface before the existing Copilot/P4 transaction.
        tap("open-week-review");waitTag("week-review-current")
        click("Fermer")
        if(qualifyOrb) {
            // Invoke the actual Android accessibility action, not its Kotlin callback.
            fun reviewAction(node: android.view.accessibility.AccessibilityNodeInfo?): Pair<android.view.accessibility.AccessibilityNodeInfo, Int>? {
                if (node == null) return null
                node.actionList.firstOrNull { it.label?.toString() == "Revue de semaine" }?.let { return node to it.id }
                for (i in 0 until node.childCount) reviewAction(node.getChild(i))?.let { return it }
                return null
            }
            waitTag("dock-orb")
            compose.waitForIdle()
            var nativeAction:Pair<android.view.accessibility.AccessibilityNodeInfo,Int>?=null
            waitFor("waiting for weekly-accessibility") {
                // Synchronize Compose after service connection/dialog dismissal, then read a fresh Android node.
                compose.onAllNodes(isRoot()).fetchSemanticsNodes()
                if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
                nativeAction=reviewAction(automation.rootInActiveWindow)
                nativeAction!=null
            }
            val action=requireNotNull(nativeAction)
            assertTrue(action.first.performAction(action.second))
        } else {
            // MainActivity/Orb semantics are unchanged since the received D candidate.
            // Keep their complete qualification available in the original method.
            tap("open-week-review")
        }
        waitTag("week-review-current")
        if(!imeOnly) {
            tap("week-review-section-1")
            compose.activityRule.scenario.recreate()
            waitTag("week-review-current")
            click("Interroger le Copilote sur cette semaine")
            waitTag("assistant-input");waitTag("assistant-selected-context")
            compose.activityRule.scenario.recreate()
            waitTag("assistant-input");waitTag("assistant-selected-context")
            // Recreation may restore IME/focus. Establish a known keyboard state and
            // receive both Android Back contracts rather than assuming it is closed.
            // Focus the actual editor without creating a text-selection popup. Pointer
            // entry is received independently in the IME/P4 and 200 % review journey.
            compose.onNodeWithTag("assistant-input")
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus) {assertTrue(it())}
            compose.waitForIdle()
            sampleWindow("context-before-ime")
            val editorActivity=compose.activity
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val editor=requireNotNull(editorActivity.currentFocus)
                val input=editorActivity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                input.showSoftInput(editor,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            }
            waitFor("waiting for review-context-ime-visible") {
                val window=sampleWindow("context-await-ime")
                window.getBoolean("ime_visible") && window.getBoolean("editor_focused") &&
                    window.getString("active_owner") in setOf("APP","IME")
            }
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            waitFor("waiting for review-context-ime-hidden") {
                !sampleWindow("context-after-ime-back").getBoolean("ime_visible")
            }
            phase="waiting for review-context-ime-idle"
            automation.waitForIdle(300,5_000)
            compose.onNodeWithTag("assistant-input").assertTextContains("Fais la revue de ma semaine")
            compose.onNodeWithTag("assistant-selected-context").assertExists()
            waitFor("waiting for review-context-window-focused") {sampleWindow("context-before-review-back").getString("active_owner")=="APP"}
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            waitTag("week-review-current")
            compose.onNodeWithTag("week-review-section-1").performScrollTo().assertTextContains("Ce que l’application a appris · ouvert")
        }
        if(!imeOnly) {
            tap("week-review-section-2")
            waitTag("week-review-prepare")
        }
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        fun fontScale(value: String) {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("settings put system font_scale $value")).use { it.readBytes() }
        }
        fun waitConfiguration(tag:String, predicate:(android.content.res.Configuration)->Boolean) {
            // A configuration transition temporarily has no resumed Activity. Query the
            // lifecycle monitor atomically on main, rather than ActivityScenario mid-relaunch.
            waitFor("waiting for $tag") {
                var ready=false
                instrumentation.runOnMainSync {
                    ready=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                        .filterIsInstance<MainActivity>().any {
                            !it.isChangingConfigurations && !it.isFinishing && !it.isDestroyed && predicate(it.resources.configuration)
                        }
                }
                ready
            }
            instrumentation.waitForIdleSync()
        }
        if(!imeOnly) {
            try {
                fontScale("2.0")
                waitConfiguration("weekly-large") {it.fontScale>=1.99f}
                waitTag("week-review-current")
                // Keep actual pointer coverage of the entry at 200 % separate from
                // the host journey's deterministic semantic entry action.
                click("Fermer")
                tap("open-week-review")
                waitTag("week-review-current")
                compose.onNodeWithTag("week-review-prepare").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("week-review-section-0").performScrollTo().assertIsDisplayed()
            } finally {
                fontScale("1.0")
                waitConfiguration("weekly-normal") {it.fontScale<=1.01f}
            }
            assertTrue(runBlocking {Snapshot(vm.repo.current(),true)}.activities.isEmpty())
        }
        if(contextOnly)return
        if(imeOnly) {
            tap("week-review-section-1")
            click("Interroger le Copilote sur cette semaine")
            waitTag("assistant-input");waitTag("assistant-selected-context")
        } else {
            click("Fermer")
            tap("nav-assistant");waitTag("assistant-input")
        }
        tap("assistant-input")
        compose.onNodeWithTag("assistant-input").assertTextContains("Fais la revue de ma semaine")
        compose.onNodeWithTag("assistant-input").performTextClearance()
        compose.onNodeWithTag("assistant-input").performTextInput("Fais la revue de ma semaine")
        sampleWindow("critical-before-send")
        tap("assistant-send")
        waitFor("revue déterministe sans modèle") {runBlocking {vm.repo.conversation(vm.assistantConversation.value,10)}.any {it.userText=="Fais la revue de ma semaine"}}
        assertTrue(runBlocking {Snapshot(vm.repo.current(),true)}.activities.isEmpty())
        waitFor("weekly_review_ready") {vm.assistantPending.value==null}
        compose.waitForIdle()
        fun imeVisible() = compose.activity.window.decorView.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())==true
        fun composerRootTop():Float {
            // Text selection handles can add Popup roots. Measure the root owning
            // this field, rather than assuming the entire application has one root.
            var node=compose.onNodeWithTag("assistant-input").fetchSemanticsNode()
            while(node.parent!=null)node=requireNotNull(node.parent)
            return node.boundsInWindow.top
        }
        fun assertComposer(label:String) {
            waitFor(label) {
                // Pending can clear before the persisted turn reaches ChatThread.
                // waitUntil does not retry a failed fetchOneOrThrow. First wait for
                // unique measured nodes; every real-IME/viewport assertion remains.
                if(listOf("assistant-thread","assistant-input","assistant-send").any {tag->
                    compose.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).size!=1
                })return@waitFor false
                val activity=compose.activity
                val decor=activity.window.decorView
                val ime=imeVisible()
                val imeBottom=decor.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.ime())?.bottom ?: 0
                val keyboardTop=decor.height-imeBottom
                val rootTop=composerRootTop()
                val thread=compose.onNodeWithTag("assistant-thread").getUnclippedBoundsInRoot()
                val input=compose.onNodeWithTag("assistant-input").getUnclippedBoundsInRoot()
                val send=compose.onNodeWithTag("assistant-send").getUnclippedBoundsInRoot()
                val inputBottom=rootTop+with(compose.density){input.bottom.toPx()}
                val sendBottom=rootTop+with(compose.density){send.bottom.toPx()}
                val inputDisplayed=compose.onNodeWithTag("assistant-input").isDisplayed()
                val sendDisplayed=compose.onNodeWithTag("assistant-send").isDisplayed()
                val visible=android.graphics.Rect().also(decor::getWindowVisibleDisplayFrame)
                val location=IntArray(2).also(decor::getLocationOnScreen)
                copilotGeometry=org.json.JSONObject()
                    .put("phase",label.removePrefix("waiting for ")).put("ime_visible",ime)
                    .put("input_displayed",inputDisplayed).put("send_displayed",sendDisplayed)
                    .put("orientation",activity.resources.configuration.orientation)
                    .put("font_scale",activity.resources.configuration.fontScale)
                    .put("decor_height_px",decor.height).put("display_height_px",activity.resources.displayMetrics.heightPixels)
                    .put("visible_bottom_px",visible.bottom).put("decor_top_on_screen_px",location[1])
                    .put("ime_bottom_px",imeBottom).put("soft_input_mode",activity.window.attributes.softInputMode)
                    .put("root_top_px",rootTop).put("thread_height_dp",thread.bottom.value-thread.top.value)
                    .put("input_bottom_px",inputBottom).put("send_bottom_px",sendBottom)
                ime && inputDisplayed && sendDisplayed && thread.bottom.value-thread.top.value>=24f &&
                    inputBottom<=keyboardTop+1f && sendBottom<=keyboardTop+1f
            }
            compose.onNodeWithTag("assistant-send").assertIsDisplayed()
            compose.onNodeWithTag("assistant-input").assertIsDisplayed()
            val transcriptBounds=compose.onNodeWithTag("assistant-thread").getUnclippedBoundsInRoot()
            assertTrue("$label / transcript must retain a scrollable viewport",
                transcriptBounds.bottom.value-transcriptBounds.top.value>=24f)
            val keyboardTop=compose.activity.window.decorView.height-
                requireNotNull(compose.activity.window.decorView.rootWindowInsets).getInsets(android.view.WindowInsets.Type.ime()).bottom
            val rootTop=composerRootTop()
            for(tag in listOf("assistant-input","assistant-send")) {
                val bounds=compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
                assertTrue("$label / $tag must fit entirely above keyboard",
                    rootTop+with(compose.density){bounds.bottom.toPx()}<=keyboardTop+1f)
            }
            instrumentation.sendStatus(0,android.os.Bundle().apply {putString("native_copilot_geometry",copilotGeometry.toString())})
        }
        assertComposer("waiting for copilot-ime-long")
        InstrumentationRegistry.getInstrumentation().sendStatus(0,android.os.Bundle().apply {
            putString("native_weekly_viewport","111")
        })
        val durableReply=runBlocking {vm.repo.conversation(vm.assistantConversation.value,10)}.single()
        val draft="SYNTHETIC brouillon conservé\n".repeat(20)
        compose.onNodeWithTag("assistant-input").performTextInput(draft)
        try {
            fontScale("2.0")
            waitConfiguration("copilot-font-200") {it.fontScale>=1.99f}
            tap("assistant-input")
            assertComposer("waiting for copilot-ime-font-200")
            compose.onNodeWithTag("assistant-input").assertTextContains(draft)
            compose.activityRule.scenario.onActivity {it.requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
            waitConfiguration("copilot-landscape") {it.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE}
            tap("assistant-input")
            assertComposer("waiting for copilot-ime-landscape-200")
            compose.onNodeWithTag("assistant-input").assertTextContains(draft)
            compose.activityRule.scenario.recreate()
            waitTag("assistant-input")
            compose.onNodeWithTag("assistant-input").assertTextContains(draft)
            tap("assistant-input")
            assertComposer("waiting for copilot-ime-recreated")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            waitFor("waiting for copilot-ime-back") {!imeVisible()}
            compose.onNodeWithTag("assistant-input").assertTextContains(draft)
            assertEquals(durableReply,runBlocking {model().repo.conversation(model().assistantConversation.value,10)}.single())
        } finally {
            fontScale("1.0")
            waitConfiguration("copilot-font-normal") {it.fontScale<=1.01f}
            phase="waiting for copilot-portrait-request"
            compose.activityRule.scenario.onActivity {it.requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
            waitConfiguration("copilot-portrait") {it.fontScale<=1.01f &&
                it.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT}
        }
        compose.onNodeWithTag("assistant-input").performTextClearance()
        tap("assistant-input")
        assertComposer("waiting for copilot-ime-portrait")
        // Actual Android accessibility tree; this is not a physical TalkBack service claim.
        fun accessible(node:android.view.accessibility.AccessibilityNodeInfo?, predicate:(android.view.accessibility.AccessibilityNodeInfo)->Boolean):Boolean {
            node?:return false
            if(predicate(node))return true
            return (0 until node.childCount).any {accessible(node.getChild(it),predicate)}
        }
        waitFor("waiting for copilot-ime-accessibility") {
            if(android.os.Build.VERSION.SDK_INT>=33)automation.clearCache()
            val root=automation.rootInActiveWindow
            accessible(root){it.isEditable && it.isVisibleToUser} &&
                accessible(root){it.contentDescription?.toString()=="Envoyer le message" && it.isVisibleToUser}
        }
        instrumentation.sendStatus(0,android.os.Bundle().apply {putString("native_copilot_ime","11111111")})
        instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        waitFor("weekly_keyboard_hidden") {!imeVisible()}
        click("Préparer la semaine proposée")
        waitTag("assistant-action-review");tap("assistant-action-review")
        waitTag("action-card-prepared")
        try {
            fontScale("2.0")
            waitConfiguration("copilot-preview-font-200") {it.fontScale>=1.99f}
            compose.onNodeWithTag("action-confirm").performScrollTo().assertIsDisplayed()
            compose.activityRule.scenario.recreate()
            waitTag("action-card-prepared")
            compose.onNodeWithTag("action-confirm").performScrollTo().assertIsDisplayed()
            assertTrue(runBlocking {Snapshot(vm.repo.current(),true)}.activities.isEmpty())
        } finally {
            fontScale("1.0")
            waitConfiguration("copilot-preview-font-normal") {it.fontScale<=1.01f}
        }
        assertTrue(runBlocking {Snapshot(vm.repo.current(),true)}.activities.isEmpty())
        tap("action-confirm")
        waitFor("adoption relue") {vm.state.value.activities.any {it.state==ActivityState.PLANNED}}
        val planned=runBlocking {Snapshot(vm.repo.current(),true)}.activities.single()
        assertTrue(planned.id.startsWith("week-"));assertTrue(planned.sets.isEmpty())
        waitTag("action-card-done")
        compose.onNodeWithTag("action-receipt").assertExists()
        try {
            fontScale("2.0")
            waitConfiguration("copilot-receipt-font-200") {it.fontScale>=1.99f}
            compose.activityRule.scenario.recreate()
            waitTag("action-card-done")
            compose.onNodeWithTag("action-receipt").assertExists()
            compose.onNodeWithTag("action-close").performScrollTo().assertIsDisplayed()
        } finally {
            fontScale("1.0")
            waitConfiguration("copilot-receipt-font-normal") {it.fontScale<=1.01f}
        }
        tap("action-close")
        waitFor("reçu fermé avant ouverture de sa séance") {vm.actionView.value==null}
        waitTag("assistant-action-open_activity");tap("assistant-action-open_activity")
        waitTag("activity-start-planned");tap("activity-start-planned")
        waitTag("training-start");tap("training-start")
        waitTag("training-live")
        assertEquals(planned.id,current(vm)!!.id)
        assertEquals(planned.targets,current(vm)!!.plan.steps)
        tap("training-tools");tap("training-finish-tool");tap("training-finish-confirm")
        waitTag("training-recap")
        val after=runBlocking {Snapshot(vm.repo.current(),true)}
        assertNull(after.live)
        assertEquals(1,after.activities.count {it.id==planned.id})
        assertTrue(after.sessions.single {it.id==planned.id}.actual.isEmpty())
        assertTrue(after.activities.single {it.id==planned.id}.sources.containsAll(planned.sources))
        assertFalse(after.activities.single {it.id==planned.id}.state==ActivityState.COMPLETED)
        // Intentionally shortened without invented performance. The full set/pause path is separate.
    }

    /** Real Activity + encrypted journal; all records and the declared civil zone are synthetic.
     * Keep this owned fixture at 08:xx civil time, so the explicitly entered 10:17 is future on
     * every UTC run date. This declares fixture settings; it never changes the device clock.
     */
    @Test fun ambitionPhraseReviewReopenAndExplicitPlacementStayCanonical() {
        val vm = model()
        File(compose.activity.filesDir, "native-c6-undo-timing.json").delete()
        val now = System.currentTimeMillis()
        val utcHour = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneOffset.UTC).hour
        val offsetHours = Math.floorMod(8 - utcHour + 12, 24) - 12
        val zone = java.time.ZoneId.of(if (offsetHours == 0) "Etc/GMT" else
            "Etc/GMT" + if (offsetHours > 0) "-$offsetHours" else "+${-offsetHours}")
        val protocol = vm.pack.tests.single { it.id == "run_10k" }
        val reference = TestResult("SYNTHETIC-native-c6-reference", protocol.id, 3600.0, now - 2 * 86_400_000L,
            true, true, context = "standardized", version = protocol.version, attempt = "SYNTHETIC-native-c6-reference",
            conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0,
            distanceM = 10000.0, lowerIsBetter = true)
        val easy = Activity("SYNTHETIC-native-c6-easy", "run", now - 4 * 86_400_000L, zone.id,
            duration = 2700, distanceM = 6000.0, rpe = 4.0,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = now - 4 * 86_400_000L)))
        runBlocking {
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), Settings(
                easyPace = 390, timeZoneId = zone.id, weeklyMinutes = (1..7).associateWith { 180 },
                windows = listOf("00:00", "23:59"))), now)
            vm.repo.put("test", reference.id, Codec.json.encodeToString(TestResult.serializer(), reference), reference.at)
            vm.repo.put("activity", easy.id, Codec.json.encodeToString(Activity.serializer(), easy), easy.at)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id,
                Codec.json.encodeToString(Equipment.serializer(), it.copy(confirmed = true)), now) }
        }
        waitFor("C6 synthetic journal loaded") { vm.state.value.loaded && vm.state.value.tests.any { it.id == reference.id } }
        tap("nav-training"); tap("space-tab-programs"); tap("ambition-new")
        val phrase = "Je veux courir 10 km sur route en moins de 50 minutes."
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        tap("ambition-confirm-understanding")
        waitFor("C6 path ready for review") { vm.ambitionAtelier.presentation.value.path.canRequestAdoption }
        tap("ambition-step-path"); tap("ambition-prepare-adoption")
        waitFor("C6 adoption reviewed without a goal write") {
            vm.ambitionAtelier.action.value?.phase == com.programmesport.experience.actions.ActionPhase.PREPARED
        }
        assertTrue(runBlocking { Snapshot(vm.repo.current(), true).goals.isEmpty() })
        tap("action-confirm")
        waitFor("C6 canonical ambition page") { vm.ambitionPage.value?.isCurrent == true }
        val goal = requireNotNull(vm.ambitionPage.value).goal
        assertEquals(phrase, goal.name); assertEquals("free", goal.metric); assertNull(goal.target)
        // A second production SQLCipher/Keystore reader, not a claim of process death.
        val fresh = LocalDatabase.open(compose.activity)
        try { assertEquals(goal, runBlocking { Snapshot(Repository(fresh).current(), true).goals.single() }) }
        finally { fresh.close() }
        // Let the first receipt expire before navigation, avoiding a snackbar over the next tap.
        waitFor("C6 initial undo window closed") { vm.journalUndo.value == null }
        tap("ambition-detail-back"); tap("ambition-goal-${goal.id}")
        waitFor("C6 goal reread") { vm.ambitionPage.value?.goal == goal && vm.ambitionPage.value?.isCurrent == true }
        val candidate = requireNotNull(vm.ambitionPage.value).path.sessions.first().candidate
        val exactSteps = Codec.json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Step.serializer()), candidate.plan.steps)
        tap("ambition-detail-session-${candidate.id}")
        waitTag("ambition-placement")
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().assertIsNotEnabled()
        tap("ambition-placement-preview"); waitTag("training-preview"); tap("training-preview-close")
        tap("ambition-placement-confirm-date")
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().performTextReplacement("10:17")
        val beforePlacement = runBlocking { vm.repo.current() }
        val priorHistoryIds = runBlocking { vm.repo.backup().entries.map { it.id }.toSet() }
        tap("ambition-placement-prepare")
        waitFor("C6 placement P4 ready") { vm.ambitionPlacement.state.value.reviewCurrent }
        assertEquals(beforePlacement, runBlocking { vm.repo.current() })
        val review = vm.ambitionPlacement.state.value.result as com.programmesport.chemin.c6.PathPlacement.Result.Ready
        assertEquals("10:17", review.review.choice.localTime.toString())
        // Passive, bounded clock witness. Read the receipt's immutable deadline without changing
        // it or invoking undo; timestamps are persisted only after the real gesture/failure.
        val times = java.util.concurrent.atomic.AtomicLongArray(8)
        val plannedWitness = java.util.concurrent.atomic.AtomicReference<Activity?>()
        val plannedCount = java.util.concurrent.atomic.AtomicInteger(-1)
        val expectedId = review.review.adoption.activities.single().id
        val androidQueries = org.json.JSONArray()
        val androidGesture = org.json.JSONObject()
        val timingScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined + kotlinx.coroutines.SupervisorJob())
        timingScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            val receipt = requireNotNull(vm.journalUndo.first { it != null })
            val deadline = JournalUndo::class.java.getDeclaredField("expiresAt").apply { isAccessible = true }.getLong(receipt)
            times.set(0, deadline - 8_000); times.set(1, deadline); times.set(2, System.currentTimeMillis())
        }
        timingScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            val observed = vm.state.first { state -> state.activities.any { it.id == expectedId && it.state == ActivityState.PLANNED } }
            plannedCount.set(observed.activities.count { it.state == ActivityState.PLANNED })
            plannedWitness.set(observed.activities.single { it.id == expectedId && it.state == ActivityState.PLANNED })
        }
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val ownedPackage = InstrumentationRegistry.getInstrumentation().targetContext.packageName
        data class AndroidButton(val bounds: android.graphics.Rect, val visible: Boolean, val enabled: Boolean,
            val clickable: Boolean)
        fun androidButton(text: String): AndroidButton? {
            val root = automation.rootInActiveWindow ?: return null
            if (root.packageName?.toString() != ownedPackage) return null
            val matches = root.findAccessibilityNodeInfosByText(text)
            var node = matches.firstOrNull { it.text?.toString() == text && it.packageName?.toString() == ownedPackage }
                ?: return null
            while (!node.isClickable) {
                val parent = node.parent ?: break
                if (parent.packageName?.toString() != ownedPackage) break
                node = parent
            }
            return AndroidButton(android.graphics.Rect().also(node::getBoundsInScreen), node.isVisibleToUser,
                node.isEnabled, node.isClickable)
        }
        fun touch(button: AndroidButton) {
            check(button.visible && button.enabled && button.clickable && !button.bounds.isEmpty)
            val downAt = android.os.SystemClock.uptimeMillis()
            val x = button.bounds.exactCenterX(); val y = button.bounds.exactCenterY()
            fun inject(action: Int, at: Long) {
                val event = android.view.MotionEvent.obtain(downAt, at, action, x, y, 0)
                event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                try { check(automation.injectInputEvent(event, true)) { "ANDROID_TOUCH_REJECTED" } }
                finally { event.recycle() }
            }
            inject(android.view.MotionEvent.ACTION_DOWN, downAt)
            Thread.sleep(30)
            inject(android.view.MotionEvent.ACTION_UP, android.os.SystemClock.uptimeMillis())
        }
        try {
            // Compose is used only BEFORE the commit. Its idle wait consumed the whole real
            // undo window in the preceding attempt; both critical taps now use Android events.
            compose.onNodeWithTag("action-confirm").performScrollTo().assertIsDisplayed()
            phase = "C6 Android P4 confirm"
            val confirmEnd = android.os.SystemClock.uptimeMillis() + 30_000
            var confirm = androidButton("Valider")
            while (confirm?.let { it.visible && it.enabled && it.clickable && !it.bounds.isEmpty } != true &&
                android.os.SystemClock.uptimeMillis() < confirmEnd) {
                Thread.sleep(20); confirm = androidButton("Valider")
            }
            touch(requireNotNull(confirm) { "ANDROID_P4_CONFIRM_NOT_FOUND" })
            val receiptEnd = android.os.SystemClock.uptimeMillis() + 120_000
            while (times.get(1) == 0L && android.os.SystemClock.uptimeMillis() < receiptEnd) Thread.sleep(10)
            assertTrue("CANONICAL_RECEIPT_NOT_OBSERVED", times.get(1) > 0)
            phase = "C6 Android undo window"
            var undoButton: AndroidButton? = null
            while (System.currentTimeMillis() < times.get(1)) {
                val started = System.currentTimeMillis()
                val observed = androidButton("Annuler")
                val finished = System.currentTimeMillis()
                if (times.get(3) == 0L) times.set(3, started)
                times.set(4, finished)
                val bounds = observed?.bounds
                val probe = org.json.JSONObject().put("started_epoch_ms", started).put("finished_epoch_ms", finished)
                    .put("present", observed != null).put("visible", observed?.visible == true)
                    .put("enabled", observed?.enabled == true).put("clickable", observed?.clickable == true)
                    .put("bounds", org.json.JSONArray(listOf(bounds?.left ?: 0, bounds?.top ?: 0, bounds?.right ?: 0, bounds?.bottom ?: 0)))
                if (androidQueries.length() < 16) androidQueries.put(probe) else androidQueries.put(15, probe)
                if (observed != null && observed.visible && observed.enabled && observed.clickable && !observed.bounds.isEmpty &&
                    finished < times.get(1)) { undoButton = observed; break }
                Thread.sleep(20)
            }
            assertNotNull("ANDROID_UNDO_NOT_USABLE_DURING_CANONICAL_WINDOW", undoButton)
            times.set(5, 1)
            androidGesture.put("bounds", org.json.JSONArray(listOf(undoButton!!.bounds.left, undoButton!!.bounds.top,
                undoButton!!.bounds.right, undoButton!!.bounds.bottom)))
            times.set(6, System.currentTimeMillis())
            assertTrue("ANDROID_UNDO_GESTURE_EXPIRED", times.get(6) < times.get(1))
            touch(undoButton!!)
            times.set(7, System.currentTimeMillis())
            waitFor("C6 canonical placement undo") {
                !vm.busy.value && vm.journalUndo.value == null &&
                    vm.state.value.activities.none { it.state == ActivityState.PLANNED }
            }
            // Every original invariant is checked after the gesture; no assertion is dropped.
            assertEquals(1, plannedCount.get())
            val planned = requireNotNull(plannedWitness.get()) { "COMMITTED_PLANNED_STATE_NOT_OBSERVED" }
            assertTrue(compose.onAllNodesWithTag("ambition-placement").fetchSemanticsNodes().isEmpty())
            assertEquals(review.review.startAt, planned.at); assertEquals(zone.id, planned.zone)
            assertEquals(exactSteps, Codec.json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Step.serializer()), planned.targets))
            assertTrue(planned.sets.isEmpty())
            assertTrue(runBlocking { vm.repo.currentKinds(setOf("session")).isEmpty() })
            val history = runBlocking { vm.repo.backup().entries }
            val created = history.filter { it.id !in priorHistoryIds && it.kind == "activity" && !it.deleted }
            val head = created.single()
            assertEquals(planned, Codec.json.decodeFromString(Activity.serializer(), head.payload))
            val tombstone = history.last { it.kind == "activity" && it.entity == planned.id }
            assertTrue(tombstone.deleted); assertEquals(head.id, tombstone.supersedes)
            assertEquals(beforePlacement, runBlocking { vm.repo.current() })
            assertEquals(reference, runBlocking { vm.repo.currentKinds(setOf("test")).map {
                Codec.json.decodeFromString(TestResult.serializer(), it.payload) }.single() })
        } finally {
            timingScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
            File(compose.activity.filesDir, "native-c6-undo-timing.json").writeText(org.json.JSONObject()
                .put("receipt_created_epoch_ms", times.get(0)).put("receipt_expires_epoch_ms", times.get(1))
                .put("receipt_observed_epoch_ms", times.get(2)).put("button_query_started_epoch_ms", times.get(3))
                .put("button_query_finished_epoch_ms", times.get(4)).put("button_visible", times.get(5) == 1L)
                .put("gesture_started_epoch_ms", times.get(6)).put("gesture_finished_epoch_ms", times.get(7))
                .put("critical_driver", "AndroidUiAutomationTouch").put("android_queries", androidQueries)
                .put("android_gesture", androidGesture).put("planned_state_count", plannedCount.get()).toString())
        }
    }

    @Test fun programCatalogDisclosureCreatesOnlyTheChosenGoalAndOpensItsExactProtocol() {
        waitTag("today-2027")
        val protocol = model().pack.tests.first { it.guided?.mode == BenchmarkMode.FIXED_REPS }
        val guide = requireNotNull(protocol.guided)
        compose.onNodeWithTag("nav-training").performClick()
        tap("space-tab-programs")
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
            if (id == "progress") { tap("nav-health"); tap("space-tab-progress") }
            else compose.onNodeWithTag("nav-$id").performClick()
            waitTag("live-session-bar")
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
        click("Mettre en pause")
        compose.waitUntil(60_000) {model().state.value.live?.stage==Stage.PAUSED}
        click("Reprendre")
        compose.waitUntil(60_000) {model().state.value.live?.stage==Stage.WORK}
        compose.onNodeWithTag("training-reps-plus").performScrollTo().performClick()
        compose.onNodeWithTag("training-validate").performClick()
        compose.waitUntil(60_000) {model().state.value.live?.actual?.size==1}
        val result=current(model())!!.actual.single();assertEquals(9,result.reps)
        compose.onNodeWithTag("training-minimize").performClick();waitTag("live-session-bar")
        tap("nav-health"); tap("space-tab-progress")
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
    @Test fun timelineP5ReadsCivilHistoryAndDeclaredFutureWithoutWritingTheJournal() {
        val vm=model()
        val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val zone=java.time.ZoneId.of("Europe/Paris")
        val now=java.time.Instant.now()
        val today=now.atZone(zone).toLocalDate()
        val from=today.minusYears(5).plusDays(1)
        var data=com.programmesport.healtharchive.HealthDataFiles.open(app)
        check(data.bounds()==null) {"EXISTING_HEALTH_ARCHIVE_REFUSED"}
        val types=com.programmesport.healtharchive.HealthImportSource.UNKNOWN
        val spec=kotlinx.serialization.json.buildJsonObject {put("legacyArchive",kotlinx.serialization.json.JsonPrimitive("SYNTHETIC-P5"))}
        val records=buildList {
            var day=from
            while(day<=today) {
                for(source in 0..1) add(com.programmesport.healtharchive.RawHealthRecord(
                    com.programmesport.healtharchive.RecordKey("health_connect","StepsRecord","SYNTHETIC-P5-$source-$day"),
                    com.programmesport.healtharchive.MeasureTime(day.atStartOfDay(zone).toInstant().toString(),day.plusDays(1).atStartOfDay(zone).toInstant().toString()),
                    com.programmesport.healtharchive.Provenance("synthetic.p5.$source",sdkVersion="SYNTHETIC"),now.toString(),
                    kotlinx.serialization.json.buildJsonObject {put("count",kotlinx.serialization.json.buildJsonObject {
                        put("value",kotlinx.serialization.json.JsonPrimitive(100+source));put("unit",kotlinx.serialization.json.JsonPrimitive("count"))
                    })}))
                day=day.plusDays(1)
            }
            for((type,field,unit) in listOf(Triple("RestingHeartRateRecord","beatsPerMinute","bpm"),
                Triple("HeartRateVariabilityRmssdRecord","heartRateVariabilityMillis","ms"),Triple("SleepSessionRecord","duration","s"))) {
                val start=today.atStartOfDay(zone).toInstant()
                add(com.programmesport.healtharchive.RawHealthRecord(
                    com.programmesport.healtharchive.RecordKey("health_connect",type,"SYNTHETIC-P5-$type"),
                    com.programmesport.healtharchive.MeasureTime(start.toString(),start.plusSeconds(900).toString()),
                    com.programmesport.healtharchive.Provenance("synthetic.p5.0",sdkVersion="SYNTHETIC"),now.toString(),
                    kotlinx.serialization.json.buildJsonObject {put(field,kotlinx.serialization.json.buildJsonObject {
                        put("value",kotlinx.serialization.json.JsonPrimitive(if(unit=="s")900 else 42));put("unit",kotlinx.serialization.json.JsonPrimitive(unit))
                    })}))
            }
        }
        val settings=Settings(timeZoneId=zone.id,assistantHealthAccess=true)
        try {
            val run=data.begin(spec,listOf(com.programmesport.healtharchive.HealthImportTask("p5",spec)),source=types)
            var cursor=com.programmesport.healtharchive.ArchiveCursor("p5",run.id,null)
            records.chunked(250).forEachIndexed {i,rows ->
                val complete=(i+1)*250>=records.size
                val next=cursor.copy(page=cursor.page+1,complete=complete,token=if(complete)null else "p5-$i")
                data.append(run.id,"p5",com.programmesport.healtharchive.ArchiveBatch(cursor,next,rows,requestContext=spec));cursor=next
            }
            data.confirm(run.id,true)
            var coldMs=0L;var warmMs=0L
            runBlocking {
                vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings.serializer(),settings))
                for(i in 0 until 2000) {
                    val at=from.plusDays(i.toLong()*java.time.temporal.ChronoUnit.DAYS.between(from,today)/2000).atTime(9,0).atZone(zone).toInstant().toEpochMilli()
                    val a=Activity("SYNTHETIC-p5-$i",if(i%2==0)"run" else "strength",at,zone.id,1800,
                        sources=listOf(Source(Origin.MANUAL,"SYNTHETIC journal",at=at)))
                    vm.repo.put("activity",a.id,Codec.json.encodeToString(Activity.serializer(),a))
                }
                vm.repo.saveSportEngagement(SportEngagement("SYNTHETIC-p5-club","SYNTHETIC club","swim",SportEngagement.Recurrence.RECURRENT,
                    dayIso=today.dayOfWeek.value,startMinute=18*60,minutes=60,zoneId=zone.id,untilAt=today.plusDays(120).atStartOfDay(zone).toInstant().toEpochMilli()))
                val start=System.nanoTime()
                val cold=readTimelineHealth(data,today,zone,now,from=from)
                coldMs=(System.nanoTime()-start)/1_000_000
                assertEquals(5,cold.scenes.size)
                assertEquals(setOf("steps","sleep_duration","resting_heart_rate","hrv_rmssd"),cold.scenes.map {it.key.metric}.toSet())
                val warmStart=System.nanoTime()
                assertEquals(cold,readTimelineHealth(data,today,zone,now,from=from))
                warmMs=(System.nanoTime()-warmStart)/1_000_000
                assertEquals(records.size,cold.scenes.sumOf {it.slots.filterIsInstance<com.programmesport.experience.health.DaySlot.Present>().size})
            }
            waitFor("P5 journal loaded") {model().state.value.activities.size==2000 && model().state.value.settings.assistantHealthAccess}
            val journalBefore=runBlocking {vm.repo.current()}
            tap("nav-today");tap("space-tab-thread");waitTag("timeline-river");waitTag("timeline-health")
            waitFor("P5 health complete") {compose.onAllNodesWithText("Lecture locale · sources séparées").fetchSemanticsNodes().isNotEmpty()}
            for(scale in com.programmesport.experience.timeline.TimeScale.entries) {
                compose.onNodeWithTag("timeline-scale-${scale.name}").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                waitFor("P5 scale ${scale.name}") {compose.onAllNodesWithTag("timeline-scale-${scale.name}").fetchSemanticsNodes().singleOrNull()?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Selected)==true}
            }
            fun periodAction(label:String) {
                // Fetch synchronizes with Compose and must run on the test thread.
                val action=compose.onNodeWithTag("timeline-river").fetchSemanticsNode()
                    .config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].first {it.label==label}
                compose.runOnIdle { assertTrue(action.action()) }
            }
            repeat(2) {periodAction("Période suivante");compose.waitForIdle()}
            waitFor("P5 declared future beyond 14 days") {
                compose.onAllNodesWithText("Engagement récurrent déclaré",substring=true).fetchSemanticsNodes().isNotEmpty()
            }
            periodAction("Revenir à maintenant");compose.waitForIdle()
            waitFor("P5 current health restored") {compose.onAllNodesWithText("Lecture locale · sources séparées").fetchSemanticsNodes().isNotEmpty()}
            val instrumentation=InstrumentationRegistry.getInstrumentation()
            android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("settings put system font_scale 2.0")).use {it.readBytes()}
            waitFor("P5 font 200") {
                var ready=false
                instrumentation.runOnMainSync {
                    ready=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).any {it.resources.configuration.fontScale>=1.99f}
                }
                ready
            }
            waitTag("timeline-river")
            compose.activityRule.scenario.onActivity {it.requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
            waitFor("P5 landscape") {
                var ready=false
                instrumentation.runOnMainSync {
                    ready=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).any {it.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE}
                }
                ready
            }
            waitTag("timeline-river")
            compose.activityRule.scenario.recreate();waitTag("timeline-river")
            compose.onNodeWithTag("timeline-scale-YEARS").assertIsSelected()
            assertEquals(journalBefore,runBlocking {model().repo.current()})
            // A new archive handle must replace the closed reader while the Fil stays open.
            com.programmesport.healtharchive.HealthDataFiles.close()
            data=requireNotNull(com.programmesport.healtharchive.HealthDataFiles.openExisting(app))
            waitFor("P5 archive reopened on the same screen") {compose.onAllNodesWithText("Lecture locale · sources séparées").fetchSemanticsNodes().isNotEmpty()}
            // Refuse a vacuous deletion check: the current, measured window must be visible first.
            waitFor("P5 measured window before deletion") {compose.onAllNodesWithText("Lecture locale · sources séparées").fetchSemanticsNodes().isNotEmpty()}
            // A deletion committed through the canonical archive invalidates the visible band.
            data.clear(true)
            waitFor("P5 deletion reflected") {compose.onAllNodesWithText("Aucune mesure reçue sur cette période.").fetchSemanticsNodes().isNotEmpty()}
            runBlocking {model().repo.put("settings","preferences",Codec.json.encodeToString(Settings.serializer(),settings.copy(assistantHealthAccess=false)))}
            waitFor("P5 consent revoked") {compose.onAllNodesWithText("Lecture Santé désactivée dans les réglages Assistant. Le Fil sportif reste disponible.").fetchSemanticsNodes().isNotEmpty()}
            assertTrue(compose.onAllNodesWithText("Lecture locale · sources séparées").fetchSemanticsNodes().isEmpty())
            println("P5_NATIVE_METRICS coldMs=$coldMs warmMs=$warmMs records=${records.size} activities=2000; SQLCipher ART, not Galaxy")
        } finally {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("settings put system font_scale 1.0")).use {it.readBytes()}
            data.clear(true)
        }
    }


    /** P6 only: actual navigation and ART kernel, canonical synthetic journal, no adoption. */
    @Test fun timelineP6ComparesThreeHypothesesAndInvalidatesWithoutWriting() {
        val vm=model();val zone=java.time.ZoneId.of("Europe/Paris")
        val now=System.currentTimeMillis();val today=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        runBlocking {
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings.serializer(),Settings(
                timeZoneId=zone.id,easyPace=390,coachMaxMinutes=60,assistantHealthAccess=false)))
            val goal=RunningGoals.timedGoal(vm.pack,RunningGoalRequest(21000.0,null,now+90L*86400000),now,"SYNTHETIC-p6-goal")
            vm.repo.put("goal",goal.id,Codec.json.encodeToString(Goal.serializer(),goal))
            repeat(36) {i->
                val at=today.minusDays((i*2+1).toLong()).atTime(8,0).atZone(zone).toInstant().toEpochMilli()
                val a=Activity("SYNTHETIC-p6-$i",if(i%2==0)"run" else "strength",at,zone.id,1800,
                    sources=listOf(Source(Origin.MANUAL,"SYNTHETIC",at=at)))
                vm.repo.put("activity",a.id,Codec.json.encodeToString(Activity.serializer(),a))
            }
            vm.repo.saveSportEngagement(SportEngagement("SYNTHETIC-p6-club","SYNTHETIC club","swim",SportEngagement.Recurrence.RECURRENT,
                dayIso=today.dayOfWeek.value,startMinute=23*60+59,minutes=30,zoneId=zone.id))
        }
        waitFor("P6 facts loaded") {model().state.value.activities.size==36}
        val before=runBlocking {vm.repo.current()}
        fun command(tag:String) {compose.onNodeWithTag(tag).performScrollTo().performClick()}
        tap("nav-today");tap("space-tab-thread");waitTag("simulation-open")
        command("simulation-open");command("simulation-kind-SESSION")
        compose.onNodeWithTag("simulation-amount").performScrollTo().performClick()
        waitFor("P6 actual IME") {
            var visible=false
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                visible=android.view.inspector.WindowInspector.getGlobalWindowViews().any {
                    it.hasWindowFocus() && it.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())==true
                }
            }
            visible
        }
        compose.onNodeWithTag("simulation-amount").performTextReplacement("30")
        command("simulation-add")
        command("simulation-open");command("simulation-kind-SUSPEND");command("simulation-target-SYNTHETIC-p6-club");command("simulation-add")
        command("simulation-open");command("simulation-kind-DEADLINE");command("simulation-target-SYNTHETIC-p6-goal")
        compose.onNodeWithTag("simulation-amount").performScrollTo().performTextReplacement("28");command("simulation-add")
        command("simulation-horizon-2000")
        val start=System.nanoTime();command("simulation-calculate")
        waitFor("P6 report") {model().trajectoryState.value.reading?.report?.arms?.size==3}
        val elapsed=(System.nanoTime()-start)/1_000_000
        val reading=requireNotNull(model().trajectoryState.value.reading)
        assertEquals(2000,reading.report.horizonDays)
        assertTrue(reading.arms.first().unknown.isNotEmpty())
        assertTrue(reading.arms.all {it.dated.size<=160})
        compose.onNodeWithTag("futures-arm-choices").performScrollTo()
        val selected="suspend-SYNTHETIC-p6-club"
        compose.onNodeWithTag("futures-arm-$selected").performScrollTo().performClick()
        waitFor("P6 selected") {model().trajectoryState.value.selectedId==selected}
        compose.onNodeWithTag("simulation-read-only").performScrollTo().assertIsDisplayed()
        assertEquals(before,runBlocking {model().repo.current()})
        // Read-only comparison is shared by the two actual hosts, not copied by a test router.
        compose.onNodeWithTag("timeline-river").performScrollTo()
        val planned=SemanticsMatcher("declared event") {it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.startsWith("timeline-event-plan-")==true}
        if(compose.onAllNodes(planned).fetchSemanticsNodes().isEmpty()) {
            val action=compose.onNodeWithTag("timeline-river").fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].first {it.label=="Période suivante"}
            compose.runOnIdle {assertTrue(action.action())}
        }
        waitFor("P6 declared event") {compose.onAllNodes(planned).fetchSemanticsNodes().isNotEmpty()}
        val tag=compose.onAllNodes(planned).fetchSemanticsNodes().first().config[androidx.compose.ui.semantics.SemanticsProperties.TestTag]
        compose.onNodeWithTag(tag).performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitTag("sport-planning-live")
        assertSame(reading,model().trajectoryState.value.reading)
        compose.onNodeWithTag("futures-arm-$selected").assertIsSelected()
        click("Retour");waitTag("timeline-river")
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        fun shell(command:String) {android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use {it.readBytes()}}
        try {
            shell("settings put system font_scale 2.0")
            waitFor("P6 text 200") {compose.activity.resources.configuration.fontScale>=1.99f}
            waitTag("simulation-panel")
            compose.onNodeWithTag("simulation-clear").performScrollTo().assertIsDisplayed()
            assertEquals(selected,model().trajectoryState.value.selectedId)
            compose.activityRule.scenario.onActivity {it.requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
            waitFor("P6 landscape") {compose.activity.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE}
            waitTag("simulation-panel")
            compose.activityRule.scenario.recreate();waitTag("simulation-panel")
            assertEquals(selected,model().trajectoryState.value.selectedId)
            assertSame(reading,model().trajectoryState.value.reading)
            compose.onNodeWithTag("simulation-clear").performScrollTo().assertIsDisplayed()
            assertEquals(before,runBlocking {model().repo.current()})
            // An explicit canonical edit, outside the simulator, must withdraw the old reading.
            runBlocking {
                val goal=model().repo.sportSnapshot(model().pack).input.goals.single()
                model().repo.put("goal",goal.id,Codec.json.encodeToString(Goal.serializer(),goal.copy(name="SYNTHETIC correction")))
            }
            waitFor("P6 source invalidated") {model().trajectoryState.value.reading==null && model().trajectoryController.hypotheses.value.isEmpty()}
            assertTrue(compose.onAllNodesWithTag("futures-river-alt").fetchSemanticsNodes().isEmpty())
            assertFalse(model().state.value.settings.assistantHealthAccess)
            File(compose.activity.filesDir,"native-p6-metrics.json").writeText(org.json.JSONObject()
                .put("activities",36).put("hypotheses",3).put("horizon_days",2000)
                .put("compute_ms",reading.computeNanos/1_000_000).put("request_to_visible_ms",elapsed)
                .put("font_scale",compose.activity.resources.configuration.fontScale.toDouble())
                .put("screen_width_dp",compose.activity.resources.configuration.screenWidthDp)
                .put("selection_preserved",true).put("journal_read_only",true).put("source_invalidated",true).toString())
        } finally {shell("settings put system font_scale 1.0")}
    }

}
