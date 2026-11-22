package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Test-only draft storage is outside this read-only journey; canonical facts use the real Room journal. */
class ProofSourceJourneyApplication : TestSportApplication() {
    var databaseCreations = 0
        private set
    override fun createDatabase(): LocalDatabase { databaseCreations++; return super.createDatabase() }
    internal override fun createAmbitionDraftPersistence(): AmbitionDraftPersistence = object : AmbitionDraftPersistence {
        private var draft: AmbitionDraft? = null
        override fun load() = draft
        override fun save(draft: AmbitionDraft) { this.draft = draft }
        override fun clear() { draft = null }
    }
}

/** Actual MainActivity, canonical database and real clicks; only the initial journal is synthetic. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h720dp", application = ProofSourceJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ProofSourceApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun realAmbitionProofOpensItsVersionSurvivesAmendmentAndDeletionAndReturnsWithoutWrites() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."
        val p = vm.pack.tests.single { it.id == "hang_max" }
        val test = TestResult("SYNTHETIC-proof-application", p.id, 40.0, now - 86_400_000L, true, true,
            context = "standardized", version = p.version, attempt = "SYNTHETIC-proof-application",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
        val goal = compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 })), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            vm.repo.put("test", test.id, Codec.json.encodeToString(test), test.at)
            val configuration = AmbitionProtocols.configure(phrase, vm.pack, listOf(AmbitionProtocolChoice(
                "a0/muscle.grip_endurance", p.id, p.version, mapOf("load" to "bodyweight", "grip" to "pronation"))))
            val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), vm.repo.ambitionFacts(vm.pack),
                AmbitionProtocols.selections(phrase, vm.pack, configuration))
            AmbitionAdoption.goal(project, 0, now).copy(ambitionConfiguration = configuration).also { vm.repo.createGoals(listOf(it)) }
        }
        compose.awaitOrDump("canonical app loaded", 20_000) {
            vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty()
        }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-goal-${goal.id}").performScrollTo().performClick()
        compose.awaitOrDump("real ambition and current proof", 20_000) {
            vm.ambitionPage.value?.goalId == goal.id && vm.ambitionPage.value?.proofs?.any { it.valueFr == "40 secondes" } == true &&
                compose.onAllNodesWithTag("ambition-detail").fetchSemanticsNodes().isNotEmpty()
        }
        val first = compose.repositoryFixture { vm.repo.currentKinds(setOf("test")).single { it.entity == test.id } }
        assertEquals(first.id, vm.ambitionPage.value!!.proofs.flatMap { it.sources }.single { it.kind == "test" && it.id == test.id }.revision)
        compose.openAmbitionProgramDetails()
        compose.onNodeWithTag("space-tabs").performScrollTo()
        compose.onNodeWithTag("space-tab-preuves").performScrollTo().performClick()
        val kinds = setOf("goal", "test", "activity", "session", "benchmark", "assistant_turn", "conversation_meta")
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        compose.onNodeWithTag("ambition-source-test-${test.id}").performScrollTo().performClick()
        compose.awaitOrDump("exact canonical source dialog", 20_000) {
            vm.proofInspector.state.value?.scene?.statusFr == "Version citée · actuelle"
        }
        compose.onNodeWithTag("proof-source-status").assertTextEquals("Version citée · actuelle")
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        assertEquals(1, ApplicationProvider.getApplicationContext<ProofSourceJourneyApplication>().databaseCreations)
        assertNull(vm.ambitionAtelier.action.value)
        compose.repositoryFixture { vm.repo.put("test", test.id, Codec.json.encodeToString(test.copy(value = 41.0, seconds = 41.0)), test.at) }
        compose.awaitOrDump("cited source remains historical after a real amendment", 20_000) {
            vm.proofInspector.state.value?.scene?.statusFr == "Version citée · historique"
        }
        compose.onNodeWithTag("proof-source-status").assertTextEquals("Version citée · historique")
        assertTrue(vm.proofInspector.state.value!!.scene!!.fields.any { it.valueFr == "40 s" })
        assertTrue(vm.proofInspector.state.value!!.scene!!.fields.none { it.valueFr == "41 s" })
        compose.repositoryFixture { vm.repo.delete("test", test.id) }
        compose.awaitOrDump("actual tombstone clears the open source", 20_000) {
            vm.proofInspector.state.value?.scene?.statusFr == "Source supprimée"
        }
        compose.onNodeWithTag("proof-source-status").assertTextEquals("Source supprimée")
        compose.onAllNodesWithTag("proof-source-field").assertCountEquals(0)
        compose.onAllNodesWithTag("proof-source-current-distinct").assertCountEquals(0)
        val afterDelete = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        compose.onNodeWithTag("proof-source-return").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("same canonical ambition and proof tab restored", 20_000) {
            vm.proofInspector.state.value == null && compose.onAllNodesWithTag("ambition-detail-proofs").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(goal.id, vm.ambitionPage.value!!.goalId)
        assertEquals(goal, vm.state.value.goals.single())
        assertEquals(afterDelete, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        assertTrue(vm.state.value.activities.isEmpty())
    }
}
