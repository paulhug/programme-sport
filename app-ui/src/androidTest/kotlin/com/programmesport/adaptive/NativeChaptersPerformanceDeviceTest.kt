package com.programmesport.adaptive

import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import com.programmesport.experience.chapters.Chapters
import com.programmesport.experience.copilot.SelfWorld
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZoneId
import java.util.Random
import com.programmesport.anatomy.AnatomyV2
import java.util.Collections
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** C-18 collection, not a performance visa. No repository, settings or network writes. */
@RunWith(AndroidJUnit4::class)
class NativeChaptersPerformanceDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val arguments get() = InstrumentationRegistry.getArguments()

    @Before fun admitOnlyTheExplicitD20Collection() {
        requireNativeD20Fixture()
        check(arguments.getString("nativeChaptersPerformanceFixture") == "c18-v1")
        check(arguments.getString("nativeChaptersPerformanceRun").orEmpty()
            .matches(Regex("[a-z0-9][a-z0-9-]{7,39}")))
    }

    // Generator copied unchanged from ChaptersBenchmarkTest.denseWorld at d3defdcf.
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.of(2026, 10, 27)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun ts(d: LocalDate, h: Int, m: Int) = d.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    private fun src(t: Long) = listOf(Source(Origin.MEASURED, "Programme Sport", at = t))

    private fun denseWorld(n: Int): SelfWorld {
        val rnd = Random(n.toLong())
        val first = LocalDate.of(2021, 10, 27)
        val span = 1826L // cinq ans jusqu'à « aujourd'hui »
        val acts = mutableListOf<Activity>()
        val sessions = mutableListOf<Session>()
        val sports = listOf("run", "walk", "bike", "swim", "strength")
        for (i in 0 until n) {
            val day = first.plusDays(((i.toLong() * span / n + rnd.nextInt(2)) % span))
            val t = ts(day, rnd.nextInt(19) + 5, rnd.nextInt(60))
            val sport = sports[rnd.nextInt(sports.size)]
            val id = "a-$i"
            if (sport == "strength") {
                val sets = (1..3).map { SetResult("$id-s$it", "st", "back_squat", Block.MAIN, it, t + it * 90_000L, Load(LoadKind.BAR_TOTAL, 40.0 + rnd.nextInt(50)), reps = 5) }
                val plan = Plan("p-$id", "Force", "strength", listOf(Step("st", "back_squat", Block.MAIN, 3, 5, rest = 120, instruction = "", purpose = "")))
                sessions += Session(id, plan, t, null, actual = sets, finished = t + 1_500_000L)
                acts += Activity(id, sport, t, zone.id, 1500, sources = src(t), sets = sets)
            } else {
                acts += Activity(id, sport, t, zone.id, 1800 + rnd.nextInt(1800).toLong(), (2.0 + rnd.nextInt(80) / 2.0) * 1000, sources = src(t))
            }
        }
        return SelfWorld(acts.toList(), sessions.toList(), now = now, zone = zone, anatomy = AnatomyV2.default.exercises)
    }

    private fun world(): SelfWorld {
        val first = LocalDate.of(2021, 1, 1)
        val sessions = (0 until 300).map { index ->
            // Exactly five calendar years, five signatures in every month.
            val day = first.plusMonths((index / 5).toLong()).plusDays((index % 5 * 5).toLong())
            val at = day.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
            val id = "SYNTHETIC-c18-$index"
            val steps = listOf(Step("st", "back_squat", Block.MAIN, 3, reps = 5,
                rest = 120, instruction = "SYNTHETIC", purpose = "SYNTHETIC"))
            val sets = (1..3).map { set -> SetResult("$id-$set", "st", "back_squat",
                Block.MAIN, set, at + set * 60_000L, Load(LoadKind.BAR_TOTAL, 40.0 + index % 20), reps = 5) }
            Session(id, Plan("SYNTHETIC-c18-plan", "SYNTHETIC", "strength", steps), at,
                null, actual = sets, finished = at + 1_800_000L)
        }
        val activities = sessions.map { session -> Activity(session.id, "strength", session.started,
            "UTC", 1800, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC C18", at = session.started)),
            sets = session.actual) }
        return SelfWorld(activities, sessions, now = LocalDate.of(2026, 1, 1)
            .atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), zone = ZoneOffset.UTC)
    }

    @Test fun collectFiveYearBookAndThreeHundredSignatureGalleryWithoutClaimingQualification() {
        check(Looper.myLooper() != Looper.getMainLooper()) { "C18_READING_MUST_BE_OFF_MAIN" }
        val source = arguments.getString("nativeSourceSha")!!
        val world = world()
        val report = JSONObject().put("contract", "c18-native-collection-v1")
            .put("source", source).put("run", arguments.getString("nativeChaptersPerformanceRun"))
            .put("device_model", android.os.Build.MODEL).put("android_sdk", android.os.Build.VERSION.SDK_INT)
            .put("synthetic", true).put("repository_modified", false)
            .put("performance_qualified", false).put("collection_complete", false)
            .put("started_at_utc", java.time.Instant.now().toString())
            .put("repository_read_time_ns", JSONObject.NULL)
            .put("facts_source", "in_memory_synthetic_not_Room")
            .put("cleanup_complete", false).put("gesture_count", 0)
            .put("physical_display_fps", JSONObject.NULL)
            .put("read_budget_ms", 250).put("gallery_target_hz", 60)
            .put("read_kind", "first_read_of_this_fixture_in_existing_instrumentation_process")
        try {
            report.put("stage", "book_profile_preparation")
            val preparationStart = SystemClock.elapsedRealtimeNanos()
            // All worlds and the lazy AnatomyV2 catalogue are prepared before any timed book call.
            val profiles = listOf(36, 2000, 10000).map { it to denseWorld(it) }
            report.put("book_profile_preparation_ns", SystemClock.elapsedRealtimeNanos() - preparationStart)
                .put("book_generator", "ChaptersBenchmarkTest.denseWorld")
                .put("book_generator_source", "experience-2027/src/test/kotlin/com/programmesport/experience/chapters/ChaptersBenchmarkTest.kt")
                .put("book_generator_source_revision", "d3defdcf29b347bed92b2243aee7c6474d0901da")
                .put("book_generator_function_sha256", "9c32b43eda0372af74e552a65e672175d1890e0d49bd225117f7b536a60c2d8b")
                .put("book_profile_order", JSONArray(listOf(36, 2000, 10000)))
                .put("jit_scope", "single instrumentation process; earlier profiles and repetitions may warm later profiles")
                .put("oracle_measured", false).put("before_after_comparison", false)
            val measuredProfiles = JSONArray()
            report.put("book_profiles", measuredProfiles)
            profiles.forEachIndexed { index, (requestedActivities, facts) ->
                check(Looper.myLooper() != Looper.getMainLooper())
                report.put("stage", "book_profile_$requestedActivities")
                val measured = JSONObject().put("order", index + 1)
                    .put("requested_activities", requestedActivities).put("activities", facts.activities.size)
                    .put("observed_facts", facts.facts.size).put("sessions", facts.sessions.size)
                    .put("closed_sessions", facts.sessions.count { it.finished != null })
                    .put("sets", facts.sessions.sumOf { it.actual.size })
                    .put("anatomy", "AnatomyV2.default.exercises")
                    .put("zone", facts.zone.id).put("facts_now_ms", facts.now)
                    .put("generator_first_date", "2021-10-27").put("generator_span_days", 1826)
                    .put("first_activity_at_ms", facts.activities.minOf { it.at })
                    .put("last_activity_at_ms", facts.activities.maxOf { it.at })
                    .put("timing_includes_world_preparation", false)
                    .put("read_kind", "first call for this world; not process-cold")
                measuredProfiles.put(measured)
                assertEquals(requestedActivities, facts.activities.size)
                assertEquals(requestedActivities, facts.facts.size)
                assertTrue(facts.sessions.all { it.finished != null && it.actual.size == 3 })
                val begin = SystemClock.elapsedRealtimeNanos()
                val firstBook = Chapters.book(facts)
                val firstNs = SystemClock.elapsedRealtimeNanos() - begin
                measured.put("first_book_read_ns", firstNs)
                    .put("first_book_under_250ms", firstNs < 250_000_000L)
                    .put("year_chapters", firstBook.years.size)
                    .put("month_chapters", firstBook.years.sumOf { it.months.size })
                val repeatedNs = JSONArray()
                val repeatedBudget = JSONArray()
                measured.put("repeat_book_reads_ns", repeatedNs).put("repeat_books_under_250ms", repeatedBudget)
                repeat(if (requestedActivities >= 9000) 3 else 5) {
                    val repeatedStart = SystemClock.elapsedRealtimeNanos()
                    val repeatedBook = Chapters.book(facts)
                    val ns = SystemClock.elapsedRealtimeNanos() - repeatedStart
                    repeatedNs.put(ns); repeatedBudget.put(ns < 250_000_000L)
                    // Same-implementation repeat stability only, not the unmeasured historical oracle.
                    assertEquals(firstBook, repeatedBook)
                }
                val projection = Chapters.Projection()
                val projectionStart = SystemClock.elapsedRealtimeNanos()
                val projected = projection.update(facts)
                measured.put("projection_initial_read_ns", SystemClock.elapsedRealtimeNanos() - projectionStart)
                assertEquals(firstBook, projected)
                val projectionRepeats = JSONArray()
                repeat(3) {
                    val beginProjection = SystemClock.elapsedRealtimeNanos()
                    val next = projection.update(facts)
                    projectionRepeats.put(SystemClock.elapsedRealtimeNanos() - beginProjection)
                    assertEquals(firstBook, next)
                }
                measured.put("projection_repeat_reads_ns", projectionRepeats)
                measured.put("collection_complete", true)
            }
            report.put("stage", "gallery_world_book_read")
            val started = SystemClock.elapsedRealtimeNanos()
            val book = Chapters.book(world)
            val elapsed = SystemClock.elapsedRealtimeNanos() - started
            report.put("gallery_world_first_book_read_ns", elapsed)
                .put("gallery_world_first_book_under_250ms", elapsed < 250_000_000L)
            assertEquals((2026 downTo 2021).toList(), book.years.map { it.year })
            val current = book.years.first()
            assertEquals(2026, current.year)
            assertEquals(listOf("m-2026-01"), current.months.map { it.id })
            assertEquals(0, current.chapter.figures.activities)
            assertTrue(current.months.single().signatures.isEmpty())
            val signatures = book.years.flatMap { it.months }.flatMap { it.signatures }
            assertEquals(61, book.years.sumOf { it.months.size })
            assertEquals(300, signatures.size)
            assertEquals(world.sessions.map { it.id }.toSet(), signatures.toSet())
            report.put("years", 6).put("months", 61).put("signatures", 300)
            val repeatReads = JSONArray()
            repeat(3) {
                val begin = SystemClock.elapsedRealtimeNanos()
                val repeated = Chapters.book(world)
                repeatReads.put(SystemClock.elapsedRealtimeNanos() - begin)
                assertEquals(book, repeated)
            }
            report.put("gallery_world_repeat_book_reads_ns", repeatReads)
            val pack = ContentPack.load()
            val exercise = pack.exercises.singleOrNull { it.id == "back_squat" }
            assertNotNull("C18 fixture exercise must exist uniquely in the actual ContentPack", exercise)
            report.put("fixture_exercise_id", requireNotNull(exercise).id)
                .put("fixture_exercise_fr", exercise.fr)
            // The existing ui-test-manifest ComponentActivity avoids MainActivity's
            // Today/editorial startup writes. It exists only in debug/D20 test builds.
            report.put("stage", "gallery_launch")
            ActivityScenario.launch(ComponentActivity::class.java).use { scene ->
                scene.onActivity { activity -> activity.setContent { MaterialTheme {
                    Story2027(world, pack.exercises.associateBy { it.id }, null, {}, {})
                } } }
                compose.waitUntil(30_000) {
                    compose.onAllNodesWithTag("story-loading").fetchSemanticsNodes().isEmpty() &&
                        compose.onAllNodesWithTag("story-view-gallery").fetchSemanticsNodes().size == 1
                }
                compose.onNodeWithTag("story-view-gallery").performClick()
                compose.onNodeWithTag("gallery").assertExists()
                compose.onNodeWithText("300 œuvres, chacune dessinée par une séance réelle").assertExists()
                report.put("gallery_fixture_reached", true)
                val firstVisible = visibleSignatures()
                assertTrue(firstVisible.isNotEmpty())
                val samples = Collections.synchronizedList(mutableListOf<Pair<Long, Long>>())
                var droppedReports = 0
                val thread = HandlerThread("SYNTHETIC-C18-frames").apply { start() }
                val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
                    synchronized(samples) {
                        samples.add(metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP) to
                            metrics.getMetric(FrameMetrics.TOTAL_DURATION))
                        droppedReports += dropped
                    }
                }
                // All registration state belongs to Main and to the exact Window that accepted it.
                var registeredWindow: Window? = null
                var registeredOwner: LifecycleOwner? = null
                lateinit var destroyObserver: LifecycleEventObserver
                fun removeFrameListener() {
                    check(Looper.myLooper() == Looper.getMainLooper())
                    registeredWindow?.let { window ->
                        window.removeOnFrameMetricsAvailableListener(listener)
                        registeredWindow = null
                    }
                    registeredOwner?.lifecycle?.removeObserver(destroyObserver)
                    registeredOwner = null
                }
                destroyObserver = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_DESTROY) removeFrameListener()
                }
                try {
                    lateinit var touch: NativeMapTestTouchInput
                    scene.onActivity { activity ->
                        val window = activity.window
                        window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
                        registeredWindow = window
                        registeredOwner = activity
                        activity.lifecycle.addObserver(destroyObserver)
                        val view = activity.window.decorView
                        touch = NativeMapTestTouchInput(view, compose)
                        val metrics = activity.resources.displayMetrics
                        val declaredRate = view.display?.refreshRate?.takeIf { it.isFinite() && it > 0f }
                        report.put("display_context", JSONObject()
                            .put("window_width_px", view.width).put("window_height_px", view.height)
                            .put("density", metrics.density).put("density_dpi", metrics.densityDpi)
                            .put("declared_display_refresh_hz", declaredRate ?: JSONObject.NULL)
                            .put("refresh_rate_is_observed_fps", false))
                    }
                    report.put("stage", "native_scroll_and_frames")
                    val gestureStart = System.nanoTime()
                    var completedGestures = 0
                    repeat(12) {
                        touch.down(touch.width * .5f, touch.height * .8f)
                        try {
                            repeat(24) { step ->
                                Thread.sleep(16) // Real time, not simulated Compose gesture timestamps.
                                touch.moveTo(touch.width * .5f, touch.height * (.8f - .5f * (step + 1) / 24f))
                            }
                        } finally { touch.releaseAll() }
                        completedGestures++
                        report.put("gesture_count", completedGestures)
                    }
                    assertEquals(12, completedGestures)
                    val gestureEnd = System.nanoTime()
                    val lastVisible = visibleSignatures()
                    assertTrue("The actual gallery must have scrolled", lastVisible.isNotEmpty() && lastVisible != firstVisible)
                    instrumentation.runOnMainSync { removeFrameListener() }
                    // Retire and join the callback owner before freezing either samples or losses.
                    val drained = java.util.concurrent.CountDownLatch(1)
                    Handler(thread.looper).post { drained.countDown() }
                    check(drained.await(5, java.util.concurrent.TimeUnit.SECONDS))
                    thread.quitSafely()
                    thread.join(5_000)
                    check(!thread.isAlive) { "C18_FRAME_THREAD_NOT_STOPPED" }
                    val captured = synchronized(samples) { samples.filter { it.first in gestureStart..gestureEnd } }
                    report.put("gesture_start_monotonic_ns", gestureStart).put("gesture_end_monotonic_ns", gestureEnd)
                        .put("frame_metrics_dropped_reports", droppedReports)
                        .put("frame_metrics", JSONArray().apply { captured.forEach { (vsync, total) ->
                            put(JSONObject().put("intended_vsync_ns", vsync).put("total_duration_ns", total))
                        } })
                        .put("first_visible_signatures", JSONArray(firstVisible))
                        .put("last_visible_signatures", JSONArray(lastVisible))
                    assertTrue("No usable native FrameMetrics collected", captured.size >= 2)
                    assertTrue("Invalid native FrameMetrics", captured.all { it.first > 0 && it.second > 0 })
                    assertEquals("Dropped callbacks invalidate the collection", 0, droppedReports)
                } finally {
                    try { instrumentation.runOnMainSync { removeFrameListener() } }
                    finally {
                        thread.quitSafely()
                        thread.join(5_000)
                        check(!thread.isAlive) { "C18_FRAME_THREAD_NOT_STOPPED" }
                    }
                }
            }
            report.put("cleanup_complete", true).put("collection_complete", true)
                .put("stage", "collected_requires_performance_review")
        } catch (failure: Throwable) {
            report.put("collection_complete", false).put("failure_class", failure.javaClass.simpleName)
            throw failure
        } finally {
            report.put("finished_at_utc", java.time.Instant.now().toString())
            instrumentation.sendStatus(0, Bundle().apply { putString("native_chapters_c18", report.toString()) })
        }
    }

    private fun visibleSignatures(): List<String> = compose.onAllNodes(SemanticsMatcher("gallery signature") {
        it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("gallery-tile-") == true
    }).fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag] }.sorted()
}
