package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c5.D35Downhill
import com.programmesport.chemin.c5.D35ManualProtocols
import com.programmesport.experience.actions.ActionPhase
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real product clicks, real canonical heads; all facts are explicitly SYNTHETIC test fixtures. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionMeasuredMethodsApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val kinds = setOf("test", "activity", "session", "observation", "benchmark")
    private fun setup(vm: AppModel, now: Long) = compose.repositoryFixture {
        vm.repo.reset()
        vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, coachMaxMinutes = 60,
            timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
        vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
    }
    private fun open(vm: AppModel, phrase: String, protocol: String): String {
        compose.awaitOrDump("product ready", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("qualified method protocol inventory", 20_000) {
            vm.ambitionAtelier.clarifications.value.questions.any { q -> q.options.any { it.protocol.id == protocol } }
        }
        val id = vm.ambitionAtelier.clarifications.value.questions.single { q -> q.options.any { it.protocol.id == protocol } }.requirementId
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-step-known").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-option-$id-$protocol").performScrollTo().performClick()
        return id
    }
    private fun save(id: String, vm: AppModel) {
        compose.onNodeWithTag("ambition-protocol-save-$id").performScrollTo().performClick()
        compose.awaitOrDump("configured fresh C4", 20_000) { !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.path.canonicalRevision != null }
    }
    private fun adoptAndReopen(vm: AppModel, id: String, protocol: String, fields: Map<String, String?>): Goal {
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.openAmbitionPathIfPresent()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("explicit P4 review only", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("adopted canonical page", 20_000) { vm.ambitionPage.value?.isCurrent == true && vm.state.value.goals.size == 1 }
        val goal = vm.state.value.goals.single()
        assertNotNull(goal.heldPath)
        assertEquals(AmbitionProtocolChoice(id, protocol, vm.pack.tests.single { it.id == protocol }.version, fields),
            goal.ambitionConfiguration!!.choices.single())
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val second = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val read = compose.repositoryFixture { Repository(second).readAmbitionPath(goal.id, vm.pack) }
            assertEquals(goal, read.goal)
            assertEquals(goal.ambitionConfiguration, read.goal.ambitionConfiguration)
        } finally { second.close() }
        compose.openAmbitionProgramDetails()
        val clarify = compose.onNodeWithTag("ambition-detail-clarify").performScrollTo()
        val detail = compose.onNodeWithTag("ambition-detail")
        val bounds = detail.fetchSemanticsNode().boundsInRoot
        if (clarify.fetchSemanticsNode().boundsInRoot.center.y > bounds.top + bounds.height * .65f)
            detail.performTouchInput { swipeUp(startY = height * .65f, endY = height * .4f, durationMillis = 600) }
        compose.waitForIdle()
        // The longer detail (sources now shown) can carry the row past the lazy window: bring it back, never skip it.
        if (clarify.fetchSemanticsNode().boundsInRoot.height <= 0f) clarify.performScrollTo()
        clarify.assertIsDisplayed().performClick()
        compose.awaitOrDump("same saved conditions in actual editor", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.clarifications.value.questions.any { it.requirementId == id && it.selected?.conditions == fields }
        }
        assertNull(vm.ambitionAtelier.action.value)
        return goal
    }

    @Test fun anExactMeasuredPlankOpensTheRealGuidedTestThenAdoptsAndReopensItsConditionsWithoutEditingFacts() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis(); setup(vm, now)
        val description = "SYNTHETIC · avant-bras au sol"
        compose.repositoryFixture {
            val p = vm.pack.tests.single { it.id == "plank_120" }
            val t = TestResult("SYNTHETIC-measured-plank", p.id, 60.0, now - 86_400_000L, true, true,
                context = "standardized", version = p.version, attempt = "SYNTHETIC-measured-plank",
                conditions = BenchmarkConditions(description, warmupDose = 2), seconds = 60.0)
            vm.repo.put("test", t.id, Codec.json.encodeToString(t), t.at)
            val at = now - 4 * 86_400_000L
            val work = Step("SYNTHETIC-recorded-work", "front_plank", Block.MAIN, 2, seconds = 20, rest = 90,
                instruction = "SYNTHETIC · prescription enregistrée", purpose = "SYNTHETIC · travail enregistré")
            val base = vm.pack.templates.first { it.id == "foundation" }
            val plan = base.copy(id = "SYNTHETIC-plank-session", sport = "strength", steps = base.steps.filter { it.block != Block.MAIN } + work)
            val sets = (1..2).map { SetResult("SYNTHETIC-set-$it", work.id, work.exercise, Block.MAIN, it, at + it * 1000,
                work.load, seconds = 20, rpe = 4.0, techniqueOk = true) }
            vm.repo.saveActivity(Activity(plan.id, "strength", at, "UTC", duration = 1200,
                sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · réalisé", at = at)), targets = plan.steps, sets = sets))
            vm.repo.put("session", plan.id, Codec.json.encodeToString(Session(plan.id, plan, at, null, stage = Stage.COMPLETE,
                actual = sets, done = plan.steps.map { it.id }.toSet(), finished = at + 1_200_000)), at)
        }
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        val id = open(vm, "Je veux tenir une planche de 60 secondes.", "plank_120")
        compose.onNodeWithTag("ambition-protocol-field-$id-description").performScrollTo().performTextReplacement(description)
        compose.onNodeWithTag("ambition-protocol-measure-$id").performScrollTo().performClick()
        compose.awaitOrDump("real guided benchmark prepared, not a model", 20_000) { compose.onAllNodesWithTag("benchmark-ready").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        compose.onNodeWithText("Retour à Programmes").performScrollTo().performClick()
        compose.awaitOrDump("same conditions and actual measured C3 state", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.state.rows.any { row -> row.id == id && row.nature == CapacityNature.MEASUREMENT &&
                row.sources.any { it.id == "SYNTHETIC-measured-plank" } }
        }
        assertTrue(vm.ambitionAtelier.presentation.value.path.reasonsFr.toString(), vm.ambitionAtelier.presentation.value.path.sessions.any { it.candidate.methodId == "d35-plank_120" })
        adoptAndReopen(vm, id, "plank_120", mapOf("description" to description))
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
    }

    @Test fun aDeclaredNonTechnicalRunningDescentUsesOnlyTheActualPrerequisiteAndKeepsItsFirstTenMinutesAfterReopening() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis(); setup(vm, now)
        compose.repositoryFixture {
            val p = vm.pack.tests.single { it.id == "run_continuous_minutes" }
            val t = TestResult("SYNTHETIC-continuous-reference", p.id, 60.0, now - 60_000, true, true, context = "standardized", version = p.version,
                conditions = D35ManualProtocols.benchmarkConditions(ManualProtocolConditions(p.id, terrain = "SYNTHETIC · route")))
            vm.repo.put("test", t.id, Codec.json.encodeToString(t), t.at)
        }
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        val id = open(vm, "Je veux préparer les descentes en course.", "run_continuous_minutes")
        fun field(key: String, value: String) = compose.onNodeWithTag("ambition-protocol-field-$id-$key").performScrollTo().performTextReplacement(value)
        field("terrain", "SYNTHETIC · route"); field("slope_percent", "8")
        compose.onNodeWithTag("ambition-protocol-condition-$id-technical-false").performScrollTo().performClick()
        save(id, vm)
        val scene = vm.ambitionAtelier.presentation.value
        val candidates = scene.path.sessions.map { it.candidate }.filter { it.methodId == "eccentric-downhill-run" }
        assertTrue(candidates.isNotEmpty())
        assertTrue(candidates.all { it.plan.steps.single { s -> s.id == D35Downhill.SEGMENT }.seconds == 600 })
        assertTrue(scene.state.rows.filter { it.id == id }.all { it.valueFr == null && it.nature != CapacityNature.MEASUREMENT })
        assertEquals(HealthReadGrant.absent(), compose.repositoryFixture { vm.repo.ambitionFacts(vm.pack) }.journal.health)
        val goal = adoptAndReopen(vm, id, "run_continuous_minutes", mapOf("terrain" to "SYNTHETIC · route", "slope_percent" to "8", "technical" to "false"))
        val held = compose.repositoryFixture { vm.repo.readAmbitionPath(goal.id, vm.pack) }
        assertEquals(HealthReadGrant.absent(), held.facts.journal.health)
        assertTrue(held.current!!.sessions.filter { it.methodId == "eccentric-downhill-run" }.all { it.plan.steps.single { s -> s.id == D35Downhill.SEGMENT }.seconds == 600 })
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
    }
}
