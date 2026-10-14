package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.discovery.FirstUse
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.HealthDataStore
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/*
 * Captures de revue (L-CL-11 à L-CL-14), régénérables : les PNG ne sont pas versionnés (`docs/evidence/**/*.png`).
 *   CAPTURES_DIR=/chemin ./gradlew :app-ui:testDebugUnitTest --tests '*ExperienceCaptures2027*'
 * Sans CAPTURES_DIR, ces classes sont ignorées (aucune écriture de fichier dans une exécution ordinaire).
 * Données SYNTHÉTIQUES ; Robolectric, pas un téléphone ni un Galaxy.
 */
private val capturesDir: String? = System.getenv("CAPTURES_DIR")

private fun SemanticsNodeInteraction.save(name: String) {
    val b = captureToImage().asAndroidBitmap()
    java.io.File(capturesDir!!).mkdirs()
    java.io.File(capturesDir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h3000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExperienceCaptures2027Test {
    @get:Rule val compose = createComposeRule()
    @Before fun only() = assumeTrue("CAPTURES_DIR absent : captures non demandées", capturesDir != null)

    private val today = LocalDate.of(2026, 10, 12)
    private val zone = ZoneId.of("Europe/Paris")

    private fun page(scale: Float, dark: Boolean, width: Int, content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Surface { Box(Modifier.width(width.dp).testTag("capture")) { content() } }
            }
        }
    }

    // ------------------------------------------------------------------ L-CL-12 historique Santé

    private fun b(src: String, from: LocalDate, through: LocalDate, count: Long, mean: Int, spread: Int = 7) =
        HistoryBucket(SeriesKey("resting_heart_rate", "bpm", src), if (src == "samsung") "Samsung Health" else "Health Connect", from, through, count,
            BigDecimal(mean.toLong() * count), BigDecimal(mean - spread), BigDecimal(mean + spread + 3), BigDecimal(mean), Instant.parse("${through}T07:00:00Z"))

    private fun read(r: HistoryResolution, from: LocalDate, through: LocalDate): HistoryRead = HistoryRead.Ready(when (r) {
        HistoryResolution.YEAR -> (2019..2026).filter { it != 2021 }.map { y -> b("samsung", LocalDate.of(y, 1, 1), minOf(LocalDate.of(y, 12, 31), today), if (y == 2026) 270 else 360, 64 - (y - 2019)) } +
            (2024..2026).map { y -> b("hc", LocalDate.of(y, 1, 1), minOf(LocalDate.of(y, 12, 31), today), 80, 60) }
        HistoryResolution.MONTH -> generateSequence(from.withDayOfMonth(1)) { it.plusMonths(1) }.takeWhile { !it.isAfter(through) }.filter { it.monthValue != 7 }
            .map { m -> b("samsung", m, minOf(m.plusMonths(1).minusDays(1), today), 28, 58 + (m.monthValue % 5)) }.toList()
        HistoryResolution.DAY -> generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(minOf(through, today)) }.filter { it.dayOfMonth % 6 != 0 }
            .map { d -> b("samsung", d, d, 1, 55 + (d.dayOfMonth % 7), 0) }.toList()
    })

    private val all = Crumb("Tout l'historique", LocalDate.of(2019, 3, 4), today, HistoryResolution.YEAR)

    private fun history(name: String, scale: Float, dark: Boolean, width: Int, r: HistoryResolution, from: LocalDate, rd: HistoryRead = read(r, from, today)) {
        val scene = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", from, today, r, rd, null, today, zone), all)
        page(scale, dark, width) { HealthHistory2027(scene, null, {}, {}, {}, {}, {}, {}, {}, {}) }
        repeat(10) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag("capture").save(name)
    }

    @Test fun years() = history("years-411-100", 1f, false, 411, HistoryResolution.YEAR, all.from)
    @Test fun years200() = history("years-360-200", 2f, false, 360, HistoryResolution.YEAR, all.from)
    @Test fun months() = history("months-411-100", 1f, false, 411, HistoryResolution.MONTH, LocalDate.of(2024, 1, 1))
    @Test fun monthsDark200() = history("dark-months-360-200", 2f, true, 360, HistoryResolution.MONTH, LocalDate.of(2026, 1, 1))
    @Test fun days() = history("days-411-100", 1f, false, 411, HistoryResolution.DAY, LocalDate.of(2026, 10, 1))
    @Test fun daysDark200() = history("dark-days-360-200", 2f, true, 360, HistoryResolution.DAY, LocalDate.of(2026, 10, 1))
    @Test fun reading() = history("reading-360-200", 2f, false, 360, HistoryResolution.YEAR, all.from, HistoryRead.Reading(184_000))
    @Test fun refused() = history("refused-360-200", 2f, false, 360, HistoryResolution.MONTH, LocalDate.of(2024, 1, 1), HistoryRead.Refused)
    @Test fun dense() = history("dense-360-200", 2f, false, 360, HistoryResolution.MONTH, LocalDate.of(2024, 1, 1), HistoryRead.TooDense)

    // ------------------------------------------------------------------ L-CL-14 Outdoor, la coque

    private fun outdoor(name: String, dark: Boolean, initial: OutdoorSheet, layers: Boolean, route: Boolean, scale: Float = 1f, width: Int = 411) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Box(Modifier.width(width.dp).height(891.dp).testTag("capture")) { OutdoorShellDemoScreen(initial, layers, route) }
                }
            }
        }
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag("capture").save(name)
    }
    @Test fun outdoorArrival() = outdoor("outdoor-arrival-411-100", false, OutdoorSheet.PEEK, false, false)
    @Test fun outdoorArrivalDark() = outdoor("dark-outdoor-arrival-411-100", true, OutdoorSheet.PEEK, false, false)
    @Test fun outdoorRoute() = outdoor("outdoor-route-411-100", false, OutdoorSheet.HALF, false, true)
    @Test fun outdoorRouteDark() = outdoor("dark-outdoor-route-411-100", true, OutdoorSheet.HALF, false, true)
    @Test fun outdoorRoute200() = outdoor("outdoor-route-360-200", false, OutdoorSheet.HALF, false, true, 2f, 360)
    @Test fun outdoorLayersDark() = outdoor("dark-outdoor-layers-411-100", true, OutdoorSheet.FULL, true, false)

    // ------------------------------------------------------------------ L-CL-15 synchronisation Santé d'un coup d'œil

    private fun sync(name: String, dark: Boolean, scale: Float, width: Int, which: String) {
        val stale = com.programmesport.experience.health.HealthSync.scene(HealthSyncGlance2027JourneyTest.stale)
        val fresh = com.programmesport.experience.health.HealthSync.scene(HealthSyncGlance2027JourneyTest.fresh)
        page(scale, dark, width) {
            Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                if (which == "glance") { HealthSyncGlance2027(stale.glance, {}); HealthSyncGlance2027(fresh.glance, {}, compact = true) }
                else HealthSyncOverview2027(stale, {}, {})
            }
        }
        compose.onNodeWithTag("capture").save(name)
    }

    @Test fun syncGlance() = sync("sync-glance-411-100", false, 1f, 411, "glance")
    @Test fun syncGlanceDark200() = sync("dark-sync-glance-360-200", true, 2f, 360, "glance")
    @Test fun syncPageStale() = sync("sync-page-stale-411-100", false, 1f, 411, "page")

    // ------------------------------------------------------------------ L-CL-16 « Changer ma séance »

    private fun switch(name: String, dark: Boolean, scale: Float, width: Int, choice: com.programmesport.experience.training.SwitchChoice,
                       proposal: com.programmesport.experience.training.SwitchProposal? = null) {
        page(scale, dark, width) { Column(Modifier.padding(16.dp)) { SessionSwitchDemoHost(choice, proposal) } }
        repeat(10) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag("capture").save(name)
    }

    @Test fun switchSport() = switch("switch-sport-411-100", false, 1f, 411, com.programmesport.experience.training.SwitchChoice())
    @Test fun switchTypeDark200() = switch("dark-switch-type-360-200", true, 2f, 360, com.programmesport.experience.training.SwitchChoice("strength"))
    @Test fun switchDuration() = switch("switch-duration-411-100", false, 1f, 411, com.programmesport.experience.training.SwitchChoice("strength", "full"))
    @Test fun switchProposal() = switch("switch-proposal-411-100", false, 1f, 411, com.programmesport.experience.training.SwitchChoice("strength", "full", 45), SessionSwitchDemo.ready)
    @Test fun switchProposalDark200() = switch("dark-switch-proposal-360-200", true, 2f, 360, com.programmesport.experience.training.SwitchChoice("strength", "full", 45), SessionSwitchDemo.ready)

    // ------------------------------------------------------------------ L-CL-17 planches redessinées avec le personnage 2027

    /** Planche d'origine (à gauche) et figure 2027 (à droite), exercice par exercice, rendues hors fil comme dans l'app. */
    private fun sketches(name: String, ids: List<String>, dark: Boolean) {
        val theme = dark
        ids.forEach { id -> SketchFigureCache.get(SketchFigureCache.Key(id, theme, false)) }
        page(1f, dark, 411) {
            Column(Modifier.padding(8.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                ids.forEach { id ->
                    androidx.compose.material3.Text(id, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                        SketchDrawing(ExerciseSketches.getValue(id), 1, Modifier.width(196.dp).height(147.dp))
                        SketchFigure2027(id, id, Modifier.width(196.dp).height(147.dp), false) {}
                    }
                }
            }
        }
        repeat(10) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag("capture").save(name)
    }

    private val covered by lazy { ExerciseSketches.keys.filter(SketchFigureCache::covers).sorted() }
    private fun sketchPage(k: Int, dark: Boolean = false) = sketches("sketch2027-$k", covered.drop(8 * k).take(8), dark)
    @Test fun sketches0() = sketchPage(0)
    @Test fun sketches1() = sketchPage(1)
    @Test fun sketches2() = sketchPage(2)
    @Test fun sketches3() = sketchPage(3)
    @Test fun sketches4() = sketchPage(4, dark = true)
    @Test fun sketchesCount() {
        println("SKETCH2027 covered=${covered.size} of ${ExerciseSketches.size}: $covered")
        println("SKETCH2027 postures=" + ExerciseSketches.keys.filter { com.programmesport.visual.SketchRig2027.settingOf(ExerciseSketches.getValue(it).backdrop) != null }
            .groupBy { SketchFigureCache.posture(it) }.mapValues { it.value.sorted() })
    }

    // ------------------------------------------------------------------ L-CL-13 fidélité du journal

    private fun recent(name: String, dark: Boolean) {
        page(2f, dark, 360) { TrainingHome2027(JournalFidelity2027JourneyTest.scene, {}, {}, {}, {}, {}, {}, {}, {}) }
        compose.onNodeWithTag("capture").save(name)
    }
    @Test fun recentLight() = recent("training-recent-360-200", false)
    @Test fun recentDark() = recent("dark-training-recent-360-200", true)

    // ------------------------------------------------------------------ L-CL-11 première utilisation

    private fun hint(name: String, dark: Boolean) {
        page(2f, dark, 360) { Column(Modifier.padding(16.dp)) { FirstUseHint2027(FirstUse.TODAY_CALIBRATION, {}) } }
        compose.onNodeWithTag("capture").save(name)
    }
    @Test fun hintLight() = hint("hint-360-200", false)
    @Test fun hintDark() = hint("dark-hint-360-200", true)

    private fun healthEmpty(name: String, dark: Boolean) {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(app).callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
            override fun onUpgrade(db: SupportSQLiteDatabase, a: Int, b: Int) = HealthDataStore.upgradeSchema(db, a, b)
        }).build())
        val data = HealthDataStore(helper.writableDatabase)
        page(2f, dark, 360) { Health2027({}, {}, { _, _ -> }, dataOverride = data) }
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Connecter une source").fetchSemanticsNodes().isNotEmpty() }
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag("capture").save(name)
    }
    @Test fun healthEmptyLight() = healthEmpty("health-empty-360-200", false)
    @Test fun healthEmptyDark() = healthEmpty("dark-health-empty-360-200", true)
}

/** Aujourd'hui sur la vraie application, installation vierge (L-CL-11). */
abstract class ExperienceCapturesToday2027(private val name: String) {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun today() {
        assumeTrue("CAPTURES_DIR absent : captures non demandées", capturesDir != null)
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("first-use-${FirstUse.TODAY_CALIBRATION.id}").fetchSemanticsNodes().isNotEmpty() }
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        compose.onAllNodes(isRoot()).onFirst().save(name)
    }
}

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1100dp", application = TestSportApplication::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExperienceCaptures2027TodayLight : ExperienceCapturesToday2027("today-fresh-411-100")

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1100dp-night", application = TestSportApplication::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExperienceCaptures2027TodayDark : ExperienceCapturesToday2027("dark-today-fresh-411-100")
