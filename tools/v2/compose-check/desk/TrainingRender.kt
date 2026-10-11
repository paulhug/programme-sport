@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.programmesport.*
import com.programmesport.adaptive.*
import com.programmesport.experience.training.*
import java.io.File
import java.time.ZoneId
import javax.imageio.ImageIO

/**
 * Captures de la séance vivante (Entraînement 2027) sur un plan de DÉMONSTRATION, piloté par le vrai
 * réducteur en mémoire. Format téléphone (430 × 932 dp) : la barre d'action du bas est visible.
 */
private object TrainingOwner : LifecycleOwner {
    override val lifecycle = object : androidx.lifecycle.BenchForegroundLifecycle() {
        override fun addObserver(observer: LifecycleObserver) {}
        override fun removeObserver(observer: LifecycleObserver) {}
    }
}

private fun ex(id: String, fr: String, type: String = "strength") = Exercise(id, fr, fr, emptyList(), type, emptySet(), emptyMap(), emptyMap(),
    emptySet(), Technique("", "Omoplates serrées, pieds ancrés ; descendre la barre au bas du sternum puis pousser sans décoller les fesses.", "", "", "", "", ""))

private val exercises = listOf(ex("arm_circle", "Cercles d’épaules et de bras", "mobility"), ex("bench", "Développé couché à la barre"),
    ex("db_row", "Tirage d’un haltère avec appui"), ex("pullup", "Tractions pronation"), ex("front_plank", "Gainage sur avant-bras", "core"),
    ex("breathing", "Respiration calme", "recovery")).associateBy { it.id }

private fun st(id: String, e: String, b: Block, sets: Int, reps: Int? = null, seconds: Int? = null, load: Load = Load(LoadKind.BODYWEIGHT),
    rest: Int, tempo: String? = null, rir: Int? = null, perSide: Boolean = false, dependsOn: Set<String> = emptySet(), prepares: String? = null) =
    Step(id, e, b, sets, reps, seconds, load = load, rest = rest, tempo = tempo, rir = rir, perSide = perSide,
        instruction = exercises.getValue(e).technique.execution, purpose = "Démonstration", dependsOn = dependsOn, prepares = prepares)

private val plan = Plan("demo-upper", "Haut du corps", "strength", listOf(
    st("w1", "arm_circle", Block.WARMUP, 1, seconds = 60, rest = 0),
    st("w2", "bench", Block.WARMUP, 1, reps = 4, load = Load(LoadKind.BAR_TOTAL, 40.0, "bar20", 20.0), rest = 90, tempo = "2 / 1 / 2", prepares = "m1"),
    st("m1", "bench", Block.MAIN, 3, reps = 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 120, tempo = "3/1/1", rir = 2, dependsOn = setOf("w2")),
    st("m2", "db_row", Block.MAIN, 3, reps = 10, load = Load(LoadKind.OBJECT, 22.0, "single_db"), rest = 90, rir = 2, perSide = true),
    st("m3", "pullup", Block.MAIN, 3, reps = 6, rest = 120, rir = 1),
    st("c1", "front_plank", Block.CORE, 2, seconds = 40, rest = 45),
    st("cd", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0),
), reasons = listOf("Démonstration : plan synthétique pour les captures."))

private class DemoStore {
    var session by mutableStateOf(SessionReducer.start("demo", plan, 1_791_540_000_000L))
    var cue by mutableStateOf<Pair<Long, Cue>?>(null)
    var wall by mutableLongStateOf(1_791_540_000_000L)
    var mono by mutableLongStateOf(10_000L)
    private var n = 0L
    fun wait(s: Int) { wall += s * 1000L; mono += s * 1000L }
    fun send(c: TrainingCommand) {
        val id = "a${++n}"
        val a = when (c) {
            is TrainingCommand.Act -> Action(id, session.id, c.kind, wall, mono, "1", target = c.target)
            is TrainingCommand.Validate -> Action(id, session.id, ActionKind.VALIDATE, wall, mono, "1", c.result)
            is TrainingCommand.Correct -> Action(id, session.id, ActionKind.EDIT_RESULT, wall, mono, "1", c.result, c.result.id)
            is TrainingCommand.UndoEdit -> Action(id, session.id, ActionKind.UNDO_PLAN_EDIT, wall, mono, "1")
        }
        val before = session
        session = SessionReducer.apply(session, a)
        TrainingCues.forAction(a.kind, before, session) { exercises[it]?.fr ?: it }?.let { cue = n to it }
    }
    val timers = TimerReader { t -> t.frozen?.let { it * 1000L } ?: (t.seconds * 1000L - (mono - t.mono)).coerceAtLeast(0) }
}

fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val store = DemoStore()
    var preview by mutableStateOf(true)
    var home by mutableStateOf(false)
    var programs by mutableStateOf(false)
    var progress by mutableStateOf(false)
    var progressOpen by mutableStateOf<String?>(null)
    var sheet by mutableStateOf(false)
    var sheetId by mutableStateOf("dead_bug")
    var outdoor by mutableStateOf(false)
    var outing by mutableStateOf(false)
    var bars by mutableStateOf(false)
    val zone = ZoneId.of("Europe/Paris")
    runSkikoComposeUiTest(DeskWindow.size(932f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun frames(n: Int = 3) = repeat(n) { mainClock.advanceTimeByFrame() }
        fun shot(name: String) {
            frames(40)
            ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png"))
            println("capture $name")
        }
        // Sous horloge manuelle, un toucher injecté peut atteindre un autre nœud pendant un défilement : on passe par l'action
        // d'accessibilité (les parcours, à horloge automatique, vérifient les vrais touchers).
        fun click(tag: String) { onNodeWithTag(tag).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); frames(20) }
        fun scrollClick(tag: String) { onNodeWithTag(tag).performScrollTo(); frames(5); click(tag) }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context(), androidx.lifecycle.compose.LocalLifecycleOwner provides TrainingOwner) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface {
                        val s = store.session
                        when {
                            // Barres de reprise (recette 0.46) : séance au repos avec minuteur, puis restée ouverte depuis la veille.
                            bars -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().padding(vertical = 24.dp),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp)) {
                                val rest = LivePresence.badge(s, exercises, store.wall, zone)
                                LiveSessionBar(rest, { 74L }, {})
                                LiveSessionBar(LivePresence.badge(s, exercises, store.wall + 26 * 3_600_000L, zone), { null }, {})
                                val paused = SessionReducer.apply(s, Action("p", s.id, ActionKind.PAUSE, store.wall, store.mono, "1"))
                                LiveSessionBar(LivePresence.badge(paused, exercises, store.wall + 25 * 60_000L, zone), { null }, {})
                            }
                            outing -> {
                                val (r, legs) = demoOutdoor()
                                val inputs = com.programmesport.experience.outdoor.OutdoorInputs(r, legs, tracking = true,
                                    location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE),
                                    progress = OutdoorRouteProgress(progressM = 1300.0, remainingM = 5100.0, progressFraction = 1300 / 6400.0, nextWaypoint = r.waypoints.first(),
                                        distanceToNextWaypointM = 1400.0, reason = OutdoorProgressReason.RELIABLE))
                                OutdoorOuting2027(com.programmesport.experience.outdoor.OutdoorOuting.scene(inputs), {}, {}) { m -> DemoMap(r, m) }
                            }
                            outdoor -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 24.dp)) {
                                val (r, legs) = demoOutdoor()
                                val scene = com.programmesport.experience.outdoor.OutdoorScenes.route(com.programmesport.experience.outdoor.OutdoorInputs(r, legs,
                                    offline = com.programmesport.experience.outdoor.OfflineCoverage.OUTDATED, tracking = true,
                                    location = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, OutdoorLocationPermission.PRECISE),
                                    progress = OutdoorRouteProgress(progressM = 2100.0, remainingM = 4300.0, nextWaypoint = r.waypoints.first(),
                                        distanceToNextWaypointM = 650.0, reason = OutdoorProgressReason.RELIABLE)))
                                OutdoorRoute2027(scene, scene.profile?.samples?.get(9), {}, {}, {}, onSave = {}, onExport = {})
                            }
                            sheet -> androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 24.dp)) {
                                val g = com.programmesport.experience.pedagogy.EssentialGuide.parse(File("experience-2027/src/main/resources/pedagogy/$sheetId.json").readText())
                                ExerciseSheet2027(com.programmesport.experience.pedagogy.ExerciseSheets.of(exercises.getValue("bench").copy(id = sheetId, fr = sheetId), g, false))
                            }
                            progress -> {
                                val input = demoProgress(store.wall, zone)
                                val key = progressOpen
                                if (key == null) Progress2027(com.programmesport.experience.progress.ProgressUniverse.home(input), {}, { progressOpen = it }, {}, {}, {}, {})
                                else ProgressDetail2027(if (key == "run") com.programmesport.experience.progress.ProgressUniverse.runDetail(input)
                                    else com.programmesport.experience.progress.ProgressUniverse.exerciseDetail(input, key.removePrefix("exercise:"))) { progressOpen = null }
                            }
                            programs -> Programs2027(demoPrograms(store.wall, zone), {}, { _, _ -> }, {}, {}, {})
                            home -> TrainingHome2027(TrainingHome.scene(TrainingHomeInputs(
                                com.programmesport.experience.today.Trajectory.Ready(listOf(
                                    com.programmesport.experience.today.PlannedSession(plan, 46, "Modérée", "principale", listOf("Force du haut du corps")),
                                    com.programmesport.experience.today.PlannedSession(plan.copy(id = "demo-legs", name = "Jambes et gainage"), 40, "Modérée", "principale", emptyList()),
                                    com.programmesport.experience.today.PlannedSession(plan.copy(id = "demo-mobility", name = "Mobilité"), 25, "Légère", "entretien", emptyList()))),
                                null, listOf(store.session), exercises, java.time.Instant.ofEpochMilli(store.wall), zone)),
                                {}, {}, {}, {}, {}, {}, {}, {})
                            preview -> TrainingPreview2027(PlanPreviews.of(plan, exercises), false, null, { preview = false }, {}, {})
                            s.finished == null -> TrainingLive2027(LiveSessions.scene(LiveInputs(s, exercises, ProbeClock(store.wall, store.mono, "1"))),
                                store.timers, false, store::send, {}, TrainingTools(adapt = {}, interruption = {}, pain = {},
                                    timeline = { TrainingReports.timeline(s, exercises, zone) }),
                                elapsedFr = "${(store.wall - s.started) / 60_000} min depuis le début", cue = store.cue,
                                newId = { "set-${s.actual.size + 1}" }, now = { store.wall }, minimize = {})
                            else -> TrainingRecap2027(TrainingReports.of(s, exercises, DurationView.Elapsed(s.finished!! - s.started), zone), {}, {},
                                correction = { id -> s.actual.find { it.id == id }?.let { r -> SetDraft.correcting(s.plan.steps.first { it.id == r.step }, r) } })
                        }
                    }
                }
            }
        }
        frames(10); shot("t01-preview")
        click("training-start")
        frames(10); shot("t02-warmup")
        click("training-validate"); store.wait(20); click("training-ready")
        click("training-validate"); store.wait(95); click("training-ready")
        scrollClick("training-reps-minus"); scrollClick("training-load-minus"); scrollClick("training-rir-1")
        frames(10); shot("t03-set")
        click("training-validate"); store.wait(48)
        frames(10); shot("t04-rest")
        bars = true; frames(10); shot("t04b-resume-bars"); bars = false
        store.wait(80); frames(30); shot("t05-rest-ended")
        click("training-ready"); click("training-validate"); store.wait(120); click("training-ready")
        click("training-validate"); store.wait(120); click("training-ready")
        frames(10); shot("t06-row")
        scrollClick("training-occupied")
        click("training-rail-m2")
        shot("t07-transition-detail")
        click("training-pause"); shot("t08-paused")
        click("training-resume")
        scrollClick("training-tools-entry"); frames(20); shot("t08b-tools")
        click("training-finish-tool"); frames(20); shot("t09-finish-confirm")
        click("training-finish-confirm")
        frames(10); shot("t10-recap")
        home = true; frames(10); shot("t11-home")
        programs = true; frames(10); shot("t12-programs")
        progress = true; frames(10); shot("t13-progress")
        onNodeWithTag("progress-rhythm").performScrollTo(); frames(10); shot("t13b-progress-rhythm")
        click("progress-rhythm-previous"); frames(5); shot("t13c-progress-rhythm-previous")
        click("progress-line-run"); frames(10); shot("t14-progress-run")
        click("progress-detail-back"); scrollClick("progress-line-exercise:bench"); frames(10); shot("t15-progress-exercise")
        sheet = true; frames(10); shot("t16-sheet")
        onNodeWithTag("exercise-sheet-errors").performScrollTo(); frames(10); shot("t17-sheet-errors")
        sheetId = "kb_swing"; frames(10); onNodeWithTag("exercise-sheet-tier").performScrollTo(); frames(10); shot("t20-sheet-coached")
        sheet = false
        outing = true; frames(10); shot("t21-outing")
        outing = false; outdoor = true; frames(10); shot("t18-outdoor")
        onNodeWithTag("outdoor-profile").performScrollTo(); frames(10); shot("t19-outdoor-profile")
    }
}

/** DÉMONSTRATION : protocoles et objectifs synthétiques (le catalogue réel n'est pas sur le classpath du banc). */
private fun demoPrograms(now: Long, zone: ZoneId): com.programmesport.experience.programs.ProgramsScene {
    fun run(id: String, name: String, mode: BenchmarkMode, km: Double? = null, cap: Int? = null, metric: String, unit: String) =
        TestProtocol(id, name, metric, unit, "", "", guided = BenchmarkProtocol("run", mode, capSeconds = cap, minimumDays = 42, windowDays = 70, family = "run", conditionsHint = "", distanceM = km?.let { it * 1000 }))
    val protocols = listOf(
        run("leger_20m", "Luc Léger · navettes de 20 m", BenchmarkMode.SHUTTLE, metric = "leger_20m_shuttles", unit = "navettes"),
        run("cooper_720", "Cooper · 12 minutes", BenchmarkMode.RUN_DISTANCE, cap = 720, metric = "cooper_distance_m", unit = "mètres"),
        run("run_5k", "Course · 5 km", BenchmarkMode.RUN_TIME, 5.0, metric = "run_5k_seconds", unit = "secondes"),
        run("run_10k", "Course · 10 km", BenchmarkMode.RUN_TIME, 10.0, metric = "run_10k_seconds", unit = "secondes"),
        run("run_21k", "Course · 21 km", BenchmarkMode.RUN_TIME, 21.0, metric = "run_21k_seconds", unit = "secondes"),
        run("run_42k", "Course · 42 km", BenchmarkMode.RUN_TIME, 42.0, metric = "run_42k_seconds", unit = "secondes"),
        TestProtocol("pullup_max", "Tractions strictes MAX", "pullup_max", "répétitions", "", "", guided = BenchmarkProtocol("pullup", BenchmarkMode.MAX_REPS, minimumDays = 21, windowDays = 35, family = "pull", conditionsHint = "")),
        TestProtocol("hang_max", "Suspension · préhension", "hang_max", "secondes", "", "", guided = BenchmarkProtocol("dead_hang", BenchmarkMode.HOLD, minimumDays = 21, windowDays = 35, family = "pull", conditionsHint = "")),
    )
    val day = 86_400_000L
    val five = Goal("g5", "Course · 5 km en 25 min", "run", "run_5k_seconds", 1500.0, "s", 1.0, now + 42 * day, GoalStatus.ACTIVE, 0, 0)
    val pull = Goal("gp", "12 tractions strictes", "pull", "pullup_max", 12.0, "répétitions", 1.0, null, GoalStatus.ACTIVE, 0, 0)
    val analysis = GoalAnalysis(five, emptyList(), Point(now - 60 * day, 1680.0), Point(now - 3 * day, 1590.0), null, null, null, null, "", "", null, "", "")
    return com.programmesport.experience.programs.ProgramsHub.scene(com.programmesport.experience.programs.ProgramsInputs(
        listOf(five, pull), emptyList(), protocols, listOf(TestResult("t", "leger_20m", 54.0, now - 10 * day, true, true)),
        analyses = mapOf("g5" to analysis), now = java.time.Instant.ofEpochMilli(now), zone = zone))
}

/** DÉMONSTRATION : courses et séances synthétiques (aucune donnée personnelle). */
private fun demoProgress(now: Long, zone: ZoneId): com.programmesport.experience.progress.ProgressInputs {
    val day = 86_400_000L
    val src = listOf(Source(Origin.MANUAL, "Démonstration", at = now))
    fun run(id: String, daysAgo: Int, km: Double, seconds: Long, context: String = "normal") =
        Activity(id, "run", now - daysAgo * day - 7 * 3_600_000L, "Europe/Paris", duration = seconds, distanceM = km * 1000, sources = src, context = context)
    fun bench(id: String, daysAgo: Int, reps: List<Int>, kg: Double, context: String = "normal"): Activity {
        val at = now - daysAgo * day - 5 * 3_600_000L
        return Activity(id, "strength", at, "Europe/Paris", duration = 2700, sources = src,
            sets = reps.mapIndexed { i, r -> SetResult("$id-$i", "m1", "bench", Block.MAIN, i + 1, at + i, Load(LoadKind.BAR_TOTAL, kg, "bar20", 20.0), reps = r, techniqueOk = true, context = context) })
    }
    val activities = listOf(
        run("r1", 150, 5.0, 1790), run("r2", 140, 5.0, 1760), run("r3", 60, 5.0, 1700), run("r4", 46, 10.0, 3480),
        run("r5", 32, 5.0, 1655), run("r6", 18, 5.0, 1640, "light"), run("r7", 9, 5.0, 1610), run("r8", 2, 5.0, 1585),
        bench("b1", 70, listOf(6, 6, 5), 60.0), bench("b2", 49, listOf(7, 6, 6), 60.0), bench("b3", 35, listOf(8, 7, 7), 60.0),
        bench("b4", 21, listOf(8, 8, 7), 60.0, "light"), bench("b5", 7, listOf(9, 8, 8), 60.0), bench("b6", 1, listOf(10, 9, 8), 60.0),
    )
    return com.programmesport.experience.progress.ProgressInputs(activities, emptyList(), emptyList(), emptyList(), emptyMap(), exercises,
        com.programmesport.experience.progress.ProgressPeriod.MONTHS3, java.time.Instant.ofEpochMilli(now), zone)
}

/** DÉMONSTRATION : trois tronçons synthétiques, relief manquant sur le deuxième, aucune position réelle. */
private fun demoOutdoor(): Pair<RunningRoute, List<RouteSegmentResult>> {
    fun line(from: Double, n: Int, z0: Double?, f: (Int) -> Double) = (0 until n).map { k -> GeoPoint(45.0 + (from + k) * 0.002, 6.0 + k * 0.0004, z0?.let { it + f(k) }) }
    val a = line(0.0, 16, 1180.0) { k -> k * 14.0 + (if (k % 5 == 0) 6.0 else 0.0) }
    val b = line(15.0, 10, null) { 0.0 }
    val c = line(24.0, 16, 1390.0) { k -> -k * 9.0 }
    val r = RunningRoute("demo", "Tour du lac Sainte-Anne (démonstration)", a.first(), a + b + c, 6400.0, 6000.0, 6600, mode = RunMode.TRAIL,
        computedAt = 1_790_000_000_000, segments = listOf(a, b, c), elevationSegments = listOf(a, emptyList(), c), travel = TravelMode.WALK,
        shape = RouteShape.ORDERED, trailShare = .62, waypoints = listOf(RouteWaypoint("w1", "Refuge", b.first()), RouteWaypoint("w2", "Col", c.first())))
    val legs = listOf(RouteSegmentResult(0, "Départ", "Refuge", RouteSegmentStatus.READY, route = r.copy(distanceM = 2700.0)),
        RouteSegmentResult(1, "Refuge", "Col", RouteSegmentStatus.READY, route = r.copy(distanceM = 1600.0), reused = true),
        RouteSegmentResult(2, "Col", "Arrivée", RouteSegmentStatus.FAILED, error = "Aucun chemin praticable trouvé"))
    return r to legs
}

/** DÉMONSTRATION : la carte native de la plateforme est remplacée par le seul tracé, sur un fond neutre. */
@androidx.compose.runtime.Composable
private fun DemoMap(r: RunningRoute, m: androidx.compose.ui.Modifier) {
    val ink = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val ground = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
    val muted = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    androidx.compose.foundation.layout.Box(m) {
        androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
            drawRect(ground)
            val pts = r.segments.flatten(); val lat = pts.map { it.lat }; val lon = pts.map { it.lon }
            fun x(p: GeoPoint) = (40 + (p.lon - lon.min()) / (lon.max() - lon.min()).coerceAtLeast(1e-6) * (size.width - 80)).toFloat()
            fun y(p: GeoPoint) = (40 + (lat.max() - p.lat) / (lat.max() - lat.min()).coerceAtLeast(1e-6) * (size.height - 80)).toFloat()
            r.segments.forEach { seg -> seg.zipWithNext { a, b -> drawLine(ink, androidx.compose.ui.geometry.Offset(x(a), y(a)), androidx.compose.ui.geometry.Offset(x(b), y(b)), 8f) } }
        }
        androidx.compose.material3.Text("Carte de la plateforme (démonstration)", androidx.compose.ui.Modifier.padding(12.dp),
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = muted)
    }
}
