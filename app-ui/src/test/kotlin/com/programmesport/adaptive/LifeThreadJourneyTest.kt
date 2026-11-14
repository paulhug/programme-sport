package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * P5 — le Fil du temps dans l'application réelle (journal réel, planning réel) : trois ans d'histoire puis un journal
 * vide. Les captures (`LIFE_THREAD_TOUR=1`, dossier `LIFE_THREAD_OUT`) couvrent clair, sombre et grand texte.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class LifeThreadJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private val out = File(System.getenv("LIFE_THREAD_OUT") ?: "build/screenshots/fil")
    private var n = 0
    private var seededToday: LocalDate? = null
    private val shots get() = System.getenv("LIFE_THREAD_TOUR") == "1"
    private fun capture(name: String) {
        if (!shots) return
        compose.waitForIdle(); out.mkdirs()
        val bitmap = compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        File(out, "%02d-%s.png".format(++n, name)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun await(tag: String, ms: Long = 30_000) = compose.awaitOrDump(tag, ms) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun river(action: String) = compose.runOnIdle {
        compose.onNodeWithTag("timeline-river").fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == action }.action()
    }

    /** Comme TalkBack : l'action de la puce, sans dépendre de ce que le dock flottant recouvre. */
    private fun scale(name: String) { compose.onNodeWithTag("timeline-scale-$name").performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        compose.onNodeWithTag("timeline-scale-$name").assertIsSelected() }

    private fun seed(years: Boolean) {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        if (years) compose.repositoryFixture {
            val zone = ZoneId.systemDefault()
            val now = System.currentTimeMillis()
            val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            seededToday = today
            fun at(daysAgo: Long, h: Int) = today.minusDays(daysAgo).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
            suspend fun put(a: Activity) = model.repo.put("activity", a.id, Codec.json.encodeToString(a))
            // Une course par semaine depuis trois ans, la force deux fois par semaine depuis six mois (durée parfois absente),
            // un trail importé à vérifier, un test, une douleur, un objectif à échéance.
            for (w in 1..(3 * 52 + 2).toLong()) put(Activity("run-$w", "run", at(w * 7, 7), zone.id, 2400 + (w % 5) * 300, 7000.0 + (w % 7) * 500,
                sources = listOf(Source(Origin.MEASURED, "Montre", at = at(w * 7, 7)))))
            for (w in 0..25L) listOf(2L, 5L).forEach { d -> put(Activity("str-$w-$d", "strength", at(w * 7 + d, 18), zone.id,
                if (w % 4 == 0L) null else 3000, sources = listOf(Source(Origin.MANUAL, "Programme Sport", at = at(w * 7 + d, 18))))) }
            put(Activity("trail-1", "trail", at(12, 9), zone.id, 7200, 18_000.0, sources = listOf(Source(Origin.IMPORTED, "Samsung Health", at = at(12, 9))),
                reviewState = ReviewState.TO_REVIEW))
            model.repo.put("test", "t-1", Codec.json.encodeToString(TestResult("t-1", "pushup_max", 31.0, at(9, 10), warmupDone = true, respected = true)))
            model.repo.put("pain", "p-1", Codec.json.encodeToString(Pain("p-1", "genou", "gauche", 3, at(20, 12), "course", emptySet())))
            model.repo.put("goal", "g-1", Codec.json.encodeToString(Goal("g-1", "Semi-marathon en 1 h 50", null, "time", 6600.0, "s", 1.0,
                at(-120, 9), GoalStatus.ACTIVE, now, now)))
        }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
        compose.onNodeWithTag("nav-today").performClick(); compose.waitForIdle()
        compose.onNodeWithTag("space-tab-thread").performClick()
        await("timeline-river")
    }

    private fun journey(prefix: String) {
        seed(years = true)
        compose.onNodeWithText("ans de pratique", substring = true).assertExists()
        assertTrue(has("timeline-lens-now"))
        capture("$prefix-fil-maintenant")
        // On recule d'une semaine : un fait du journal, ouvert à sa source.
        river("Période précédente")
        await("timeline-lens-past")
        compose.onNodeWithTag("timeline-lens").performScrollTo(); capture("$prefix-fil-semaine-passee")
        compose.onAllNodes(hasTestTag("timeline-event-act-run-1")).fetchSemanticsNodes().isNotEmpty().let { assertTrue("la course de la semaine dernière est sur le fil", it) }
        // La période lue garde sa date, même au début du mois quand la semaine précédente est déjà dans le mois passé.
        val today = requireNotNull(seededToday)
        var selectedMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
        // Rendre ce passage de mois explicite à toute date, sans changer l'horloge de l'application ni perdre les assertions ci-dessus.
        while (YearMonth.from(selectedMonday) == YearMonth.from(today)) {
            river("Période précédente")
            selectedMonday = selectedMonday.minusWeeks(1)
        }
        scale("YEARS"); compose.waitForIdle()
        await("timeline-lens-past")
        val selectedMonth = selectedMonday.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRENCH)).replaceFirstChar { it.uppercase() }
        compose.onNodeWithTag("timeline-lens-title").assertTextEquals(selectedMonth)
        river("Revenir à maintenant")
        await("timeline-lens-now")
        compose.onNodeWithTag("timeline-river").performScrollTo(); capture("$prefix-fil-annees")
        scale("MONTHS"); compose.waitForIdle()
        river("Revenir à maintenant"); await("timeline-lens-now")
        capture("$prefix-fil-mois")
        // L'échéance à quatre mois : une intention, au-delà de l'horizon du planning.
        repeat(4) { river("Période suivante") }
        await("timeline-lens-fog")
        compose.onNodeWithTag("timeline-lens").performScrollTo(); capture("$prefix-fil-brouillard-echeance")
        compose.onNodeWithTag("timeline-event-goal-g-1").assertExists()
        scale("WEEKS"); compose.waitForIdle()
        river("Revenir à maintenant"); river("Période précédente"); await("timeline-lens-past")
        compose.onNodeWithTag("timeline-event-act-run-1").performScrollTo().performSemanticsAction(SemanticsActions.OnClick); compose.waitForIdle()
        await("activity-record-details")
        capture("$prefix-fil-ouvre-le-fait")
    }

    private fun empty(prefix: String) {
        seed(years = false)
        compose.onNodeWithText("Ton fil commence aujourd'hui", substring = true).assertExists()
        assertTrue(has("timeline-lens-now"))
        capture("$prefix-fil-vide")
        river("Période précédente"); await("timeline-lens-past")
        compose.onNodeWithTag("timeline-lens-empty").assertExists()
    }

    @Test fun threeYearsOfFactsAreTraversedAndEachOpensAtItsSource() = journey("clair")
    @Test fun anEmptyJournalStartsTheThreadToday() = empty("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() { journey("sombre"); }
    @Test @Config(fontScale = 2f) fun large() = journey("grand")
    @Test @Config(fontScale = 2f) fun largeEmpty() = empty("grand")
}
