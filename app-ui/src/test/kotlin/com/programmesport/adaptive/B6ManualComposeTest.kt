package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35PushupSubmax
import com.programmesport.chemin.c5.ManualBenchmarkProtocols
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Actual manual screen and writer, with only explicitly SYNTHETIC physical history. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class B6ManualComposeTest {
    @get:Rule val compose = createComposeRule()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC)
    private val pack = ContentPack.load()
    private val margin = "SYNTHETIC : une marge conservée, sans quantification"

    private fun enter(tag: String, value: String) = compose.onNodeWithTag(tag)
        .performScrollTo().assertIsDisplayed().performTextReplacement(value)

    private fun readable(text: String) {
        val node = compose.onNodeWithText(text, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        assertTrue("A real text layout is required: $text", layouts.isNotEmpty())
        layouts.forEach { layout ->
            assertFalse("360 dp, 200 %, '$text': size=${layout.size}, width=${layout.didOverflowWidth}, " +
                "height=${layout.didOverflowHeight}, lines=${layout.lineCount}", layout.hasVisualOverflow)
        }
    }

    private fun review() {
        compose.onNodeWithTag("manual-benchmark-review").performScrollTo()
            .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()
    }

    private fun fillMeasurement(value: String, time: String) {
        enter("manual-benchmark-value", value)
        enter("manual-benchmark-day", "2026-11-03")
        enter("manual-benchmark-time", time)
        compose.onNodeWithTag("manual-benchmark-warmup").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithTag("manual-benchmark-respected").performScrollTo().assertIsOff().performClick()
    }

    private fun requirement(context: ManualProtocolConditions): PathRequirement {
        val protocol = pack.tests.single { it.id == D35PushupSubmax.ID }
        val selection = requireNotNull(D35PushupSubmax.comparisonSelection(protocol,
            mapOf("variant" to requireNotNull(context.variant), "amplitude" to requireNotNull(context.amplitude),
                "margin" to requireNotNull(context.margin))))
        return PathRequirement("SYNTHETIC-pushup", 0, selection, null,
            RequirementImportance.DETERMINING, "SYNTHETIC explicit submaximal count")
    }

    @Test fun typedManualFactRequiresExplicitConfirmation() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val name = "b6.db"
        app.deleteDatabase(name)
        val db = Room.databaseBuilder(app, LocalDatabase::class.java, name).build()
        try {
            val repo = Repository(db, clock)
            val old = TestResult("SYNTHETIC-old-pushup", D35PushupSubmax.ID, 8.0, clock.millis() - 86_400_000L,
                true, true, context = "standardized", version = "1.0.0")
            val oldEntry = compose.repositoryFixture {
                repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", coachMaxMinutes = 60)), clock.millis())
                pack.equipment.forEach { repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), clock.millis()) }
                val started = clock.millis() - 4 * 86_400_000L
                val work = Step("SYNTHETIC-work", "pushup", Block.MAIN, 2, reps = 3, rest = 90, rir = 3,
                    instruction = "SYNTHETIC recorded prescription", purpose = "SYNTHETIC recorded work")
                val base = pack.templates.first { it.id == "foundation" }
                val plan = base.copy(id = "SYNTHETIC-recorded", sport = "strength",
                    steps = base.steps.filter { it.block != Block.MAIN } + work)
                val sets = (1..2).map { n -> SetResult("SYNTHETIC-set-$n", work.id, "pushup", Block.MAIN, n,
                    started + n * 1000L, work.load, reps = 3, rir = 3, rpe = 4.0, techniqueOk = true) }
                repo.saveActivity(Activity(plan.id, "strength", started, "UTC", duration = 1200,
                    sources = listOf(Source(Origin.MANUAL, "SYNTHETIC completed", at = started)), targets = plan.steps, sets = sets))
                repo.put("session", plan.id, Codec.json.encodeToString(Session(plan.id, plan, started, null,
                    stage = Stage.COMPLETE, actual = sets, done = plan.steps.map { it.id }.toSet(), finished = started + 1_200_000L)), started)
                repo.put("test", old.id, Codec.json.encodeToString(old), old.at)
            }
            val baseline = compose.repositoryFixture { repo.backup().entries }
            val baselineHeads = compose.repositoryFixture { repo.current() }
            val writes = AtomicInteger()
            val writer = manualBenchmarkWriter(repo, pack)
            fun controller(id: String) = ManualBenchmarkController(pack, { result -> writer(result); writes.incrementAndGet() },
                clock, ZoneOffset.UTC, nextId = { id })
            var currentController by mutableStateOf(controller("SYNTHETIC-standard"))
            var results by mutableStateOf(listOf(old))
            val protocol = pack.tests.single { it.id == D35PushupSubmax.ID }
            assertEquals(D35PushupSubmax.VERSION, protocol.version)
            assertNull(protocol.guided)
            assertNull(D35PushupSubmax.qualified(pack, old, clock.millis()))
            compose.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                        Box(Modifier.size(360.dp, 720.dp)) {
                            key(currentController) {
                                ManualBenchmark2027(protocol, results, currentController, focusedResult = old.id,
                                    back = {}, onSaved = { results = results + it })
                            }
                        }
                    }
                }
            }

            for (tag in listOf("manual-pushup-variant", "manual-pushup-amplitude", "manual-pushup-margin")) {
                assertEquals("", compose.onNodeWithTag(tag).performScrollTo().fetchSemanticsNode()
                    .config[SemanticsProperties.EditableText].text)
            }
            compose.onNodeWithTag("manual-pushup-variant-pushup").performScrollTo().assertIsNotSelected()
            compose.onNodeWithTag("manual-pushup-amplitude-catalogue").performScrollTo().assertIsNotSelected()
            fillMeasurement("1", "10:17")
            review()
            compose.onNodeWithTag("manual-benchmark-preview").assertDoesNotExist()
            assertEquals(baseline, compose.repositoryFixture { repo.backup().entries })
            compose.onNodeWithTag("manual-pushup-variant-pushup").performScrollTo().assertIsDisplayed().performClick()
            review()
            compose.onNodeWithTag("manual-benchmark-preview").assertDoesNotExist()
            compose.onNodeWithTag("manual-pushup-amplitude-catalogue").performScrollTo().assertIsDisplayed().performClick()
            review()
            compose.onNodeWithTag("manual-benchmark-preview").assertDoesNotExist()
            assertEquals(0, writes.get())
            enter("manual-pushup-margin", margin)
            for (label in listOf("Pompes au sol, sans lest", "Amplitude de la fiche des pompes au sol",
                "Autre variante utilisée", "Autre amplitude et repère utilisés", "Marge conservée, avec tes mots")) readable(label)
            readable("Relire avant d'enregistrer")
            review()
            compose.onNodeWithTag("manual-benchmark-preview").performScrollTo().assertExists()
            assertEquals(baseline, compose.repositoryFixture { repo.backup().entries })
            assertEquals(0, writes.get())
            // An edit withdraws the real review; only the existing explicit confirm gesture writes.
            enter("manual-pushup-margin", "$margin.")
            compose.onNodeWithTag("manual-benchmark-confirm").assertDoesNotExist()
            review()
            readable("Confirmer cette mesure")
            compose.onNodeWithTag("manual-benchmark-confirm").performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).performClick()
            compose.awaitOrDump("one canonical submaximal count", 20_000) {
                compose.onAllNodesWithTag("manual-benchmark-saved").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(1, writes.get())
            val standardHeads = compose.repositoryFixture { repo.current() }
            val standardEntry = standardHeads.single { it.kind == "test" && it.entity == "SYNTHETIC-standard" }
            val standard = Codec.json.decodeFromString<TestResult>(standardEntry.payload)
            val standardContext = ManualProtocolConditions(D35PushupSubmax.ID, variant = D35PushupSubmax.COACH_VARIANT,
                amplitude = D35PushupSubmax.COACH_AMPLITUDE, margin = "$margin.")
            assertEquals(1.0, standard.value, 0.0)
            assertEquals(Instant.parse("2026-11-03T10:17:00Z").toEpochMilli(), standard.at)
            assertEquals(D35PushupSubmax.VERSION, standard.version)
            assertEquals(standardContext, standard.conditions!!.manual)
            assertEquals(standardContext, ManualBenchmarkProtocols.qualified(pack, standard, clock.millis()))
            assertNull(standard.attempt)
            assertNull(standard.seconds); assertNull(standard.rpe)
            assertEquals(0, standard.conditions!!.warmupDose)
            assertEquals("manual", standardEntry.source)
            assertEquals(standard.id, standardEntry.sourceId)
            assertEquals(oldEntry, standardHeads.single { it.entity == old.id })
            assertEquals(baseline.size + 1, compose.repositoryFixture { repo.backup().entries.size })
            val facts = compose.repositoryFixture { repo.ambitionFacts(pack) }
            val r = requirement(standardContext)
            val offer = D35PushupSubmax.evaluate(r, facts)
            assertTrue(offer.blockersFr.toString(), offer.plans.isNotEmpty())
            assertTrue(PathMethods.admits(requireNotNull(offer.method)))
            val goal = requireNotNull(offer.goal)
            val scoped = facts.journal.input.copy(goals = listOf(goal),
                settings = facts.journal.input.settings.copy(coachGoalIds = setOf(goal.id)))
            val exactCoach = Coach.build(pack, scoped, facts.journal.tests, facts.at, zone = ZoneOffset.UTC)
                .candidates.filter { Coach.serves(pack, it, goal) }
            assertEquals(exactCoach, offer.plans)
            assertEquals(Codec.json.encodeToString(exactCoach), Codec.json.encodeToString(offer.plans))
            assertTrue(offer.plans.any { plan -> plan.steps.any { it.exercise == "pushup" && (it.reps ?: 0) > standard.value } })

            compose.runOnIdle { currentController = controller("SYNTHETIC-other") }
            compose.onNodeWithTag("manual-pushup-variant-pushup").performScrollTo().assertIsNotSelected()
            compose.onNodeWithTag("manual-pushup-amplitude-catalogue").performScrollTo().assertIsNotSelected()
            fillMeasurement("7", "10:18")
            enter("manual-pushup-variant", "SYNTHETIC incline")
            enter("manual-pushup-amplitude", "SYNTHETIC repère")
            enter("manual-pushup-margin", margin)
            review()
            assertEquals(1, writes.get())
            assertEquals(standardHeads, compose.repositoryFixture { repo.current() })
            compose.onNodeWithTag("manual-benchmark-confirm").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("second personal manual count", 20_000) {
                compose.onAllNodesWithTag("manual-benchmark-saved").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(2, writes.get())
            val heads = compose.repositoryFixture { repo.current() }
            val otherEntry = heads.single { it.kind == "test" && it.entity == "SYNTHETIC-other" }
            val other = Codec.json.decodeFromString<TestResult>(otherEntry.payload)
            assertEquals(7.0, other.value, 0.0)
            assertEquals(D35PushupSubmax.VERSION, other.version)
            assertEquals(ManualProtocolConditions(D35PushupSubmax.ID, variant = "SYNTHETIC incline",
                amplitude = "SYNTHETIC repère", margin = margin), other.conditions!!.manual)
            assertEquals(other.conditions!!.manual, ManualBenchmarkProtocols.qualified(pack, other, clock.millis()))
            assertNull(D35PushupSubmax.comparisonSelection(protocol, mapOf("variant" to "SYNTHETIC incline",
                "amplitude" to "SYNTHETIC repère", "margin" to margin)))
            val otherRequirement = r.copy(selection = r.selection.copy(conditions = r.selection.conditions +
                mapOf("variant" to "SYNTHETIC incline", "amplitude" to "SYNTHETIC repère", "margin" to margin)))
            val after = compose.repositoryFixture { repo.ambitionFacts(pack) }
            val otherOffer = D35PushupSubmax.evaluate(otherRequirement, after)
            assertNull(otherOffer.method)
            assertTrue(otherOffer.plans.isEmpty())
            assertEquals(offer.plans, D35PushupSubmax.evaluate(r, after).plans)
            assertEquals(oldEntry, heads.single { it.entity == old.id })
            assertEquals(standardEntry, heads.single { it.entity == standard.id })
            assertEquals(baseline.size + 2, compose.repositoryFixture { repo.backup().entries.size })
            assertEquals(baselineHeads.filter { it.kind != "test" }, heads.filter { it.kind != "test" })
            assertEquals("1.0.0", Codec.json.decodeFromString<TestResult>(heads.single { it.entity == old.id }.payload).version)
            assertNull(D35PushupSubmax.qualified(pack, old, clock.millis()))
            val second = Room.databaseBuilder(app, LocalDatabase::class.java, name).build()
            try {
                val reopened = Repository(second, clock)
                assertEquals(heads, compose.repositoryFixture { reopened.current() })
                val reread = compose.repositoryFixture { reopened.currentKinds(setOf("test")) }
                assertEquals(standard, Codec.json.decodeFromString<TestResult>(reread.single { it.entity == standard.id }.payload))
                assertEquals(other, Codec.json.decodeFromString<TestResult>(reread.single { it.entity == other.id }.payload))
                assertEquals(oldEntry, reread.single { it.entity == old.id })
            } finally { second.close() }
        } finally { db.close(); app.deleteDatabase(name) }
    }
}
