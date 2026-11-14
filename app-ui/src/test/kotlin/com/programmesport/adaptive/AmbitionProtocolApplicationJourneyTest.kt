package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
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

/**
 * This application journey checks the draft persistence boundary and a reopened real Room journal.
 * The draft store is deliberately in memory: Windows cannot fsync Android-style directories.
 * Encrypted draft durability, hardware keys and process death remain separate native qualifications.
 */
class AmbitionProtocolJourneyApplication : TestSportApplication() {
    val databaseName = "p.db"
    override fun createDatabase(): LocalDatabase = Room.databaseBuilder(this, LocalDatabase::class.java, databaseName).build()
    private val draftStore = object : AmbitionDraftPersistence {
        @Volatile private var saved: AmbitionDraft? = null
        override fun load(): AmbitionDraft? = saved
        override fun save(draft: AmbitionDraft) { saved = draft }
        override fun clear() { saved = null }
    }
    internal override fun createAmbitionDraftPersistence(): AmbitionDraftPersistence = draftStore
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionProtocolJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionProtocolApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val requirement = "a0/muscle.grip_endurance"
    private val phrase = "Je veux tenir un dead hang de 60 secondes en pronation."

    @Test fun declaredConditionsReachCanonicalGoalReopenAndReviewedUpdateWithoutInventingOrCorrectingAMeasurement() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val protocol = vm.pack.tests.single { it.id == "hang_max" }
        val originalTest = TestResult("SYNTHETIC-protocol-hang", protocol.id, 40.0, now - 86_400_000L,
            true, true, context = "standardized", version = protocol.version, attempt = "SYNTHETIC-protocol-hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 })), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            vm.repo.put("test", originalTest.id, Codec.json.encodeToString(originalTest), originalTest.at)
        }
        compose.awaitOrDump("canonical application loaded", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("useful protocol clarification", 20_000) { vm.ambitionAtelier.clarifications.value.questions.any { it.requirementId == requirement } }
        assertTrue(vm.ambitionAtelier.clarifications.value.questions.size <= 3)
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-step-known").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-option-$requirement-hang_max").performScrollTo().performClick()
        val beforeTest = compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session")) }
        compose.onNodeWithTag("ambition-protocol-measure-$requirement").performScrollTo().performClick()
        compose.awaitOrDump("real canonical test opened with its honest prerequisite", 20_000) {
            compose.onAllNodesWithText(protocol.name).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("D'abord, un repère facile").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(beforeTest, compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session")) })
        assertNull(vm.ambitionAtelier.action.value)
        val app = ApplicationProvider.getApplicationContext<AmbitionProtocolJourneyApplication>()
        compose.awaitOrDump("typed creation draft handed to its persistence boundary", 20_000) {
            compose.repositoryFixture { app.createAmbitionDraftPersistence().load()?.configuration?.choices?.singleOrNull()?.protocolId == "hang_max" }
        }
        compose.onNodeWithText("Retour à Programmes").performScrollTo().performClick()
        compose.awaitOrDump("return to the same draft without a permit", 20_000) { compose.onAllNodesWithTag("ambition-atelier").fetchSemanticsNodes().isNotEmpty() && !vm.ambitionAtelier.busy.value }
        assertEquals(phrase, vm.ambitionAtelier.presentation.value.phrase)
        assertNull(vm.ambitionAtelier.action.value)
        compose.onNodeWithTag("ambition-protocol-condition-$requirement-load-bodyweight").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-field-$requirement-grip").performScrollTo().performTextReplacement("pronation")
        compose.onNodeWithTag("ambition-protocol-save-$requirement").performScrollTo().performClick()
        compose.awaitOrDump("honest measured state after explicit comparison choice", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.state.rows.any { it.nature == CapacityNature.MEASUREMENT && it.valueFr == "40 secondes" }
        }
        // A grip measurement answers its own requirement, never another capacity in this phrase.
        val clarification = vm.ambitionAtelier.clarifications.value
        assertTrue(clarification.questions.none { it.requirementId == requirement })
        assertEquals(mapOf("grip" to "pronation", "load" to "bodyweight"),
            clarification.selections.single { it.requirementId == requirement }.selected!!.conditions)
        clarification.questions.forEach { question ->
            val proof = vm.ambitionAtelier.presentation.value.state.rows.single { it.id == question.requirementId }
            assertEquals(CapacityNature.UNKNOWN, proof.nature)
            assertTrue("An unrelated capacity must not inherit the hang measurement", proof.sources.isEmpty())
        }
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("configured adoption P4 prepared", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        assertEquals(beforeTest, compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session")) })
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("adopted configured ambition page", 20_000) { vm.ambitionPage.value?.isCurrent == true && compose.onAllNodesWithTag("ambition-detail").fetchSemanticsNodes().isNotEmpty() }
        val adopted = vm.state.value.goals.single()
        assertEquals(phrase, adopted.name)
        assertEquals("pronation", adopted.ambitionConfiguration!!.choices.single().conditions["grip"])
        assertNull(adopted.target)
        assertTrue(vm.ambitionPage.value!!.proofs.any { it.valueFr == "40 secondes" })
        val reopened = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val reloaded = compose.repositoryFixture { AmbitionPageBinding.read(Repository(reopened), vm.pack, adopted.id) }
            assertEquals(adopted, reloaded.goal)
            assertTrue(reloaded.isCurrent)
            assertTrue(reloaded.proofs.any { it.valueFr == "40 secondes" })
        } finally { reopened.close() }
        compose.openAmbitionProgramDetails()
        compose.onNodeWithTag("ambition-detail-clarify").performScrollTo()
        // Bring the control above the still-visible canonical Undo snackbar before the real tap.
        compose.onNodeWithTag("ambition-detail").performTouchInput {
            swipeUp(startY = height * .65f, endY = height * .4f, durationMillis = 600)
        }
        compose.onNodeWithTag("ambition-detail-clarify").performScrollTo().assertIsDisplayed().performClick()
        try {
            compose.awaitOrDump("explicit adopted-goal condition editor", 20_000) { vm.ambitionAtelier.editingGoalId.value == adopted.id && !vm.ambitionAtelier.busy.value }
        } catch (error: AssertionError) {
            throw AssertionError("Editor state: goal=${vm.ambitionAtelier.editingGoalId.value}, busy=${vm.ambitionAtelier.busy.value}, phase=${vm.ambitionAtelier.action.value?.phase}, notice=${vm.ambitionAtelier.notice.value}, adopted=${vm.ambitionAtelier.adoptedGoalId.value}", error)
        }
        compose.onNodeWithTag("ambition-protocol-field-$requirement-grip").performScrollTo().performTextReplacement("supination")
        compose.onNodeWithTag("ambition-protocol-save-$requirement").performScrollTo().performClick()
        compose.awaitOrDump("different grip remains unknown without rewriting the old test", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.configuration.value?.choices?.singleOrNull()?.conditions?.get("grip") == "supination"
        }
        assertTrue(vm.ambitionAtelier.presentation.value.state.rows.none { it.valueFr == "40 secondes" })
        assertEquals(adopted, vm.state.value.goals.single())
        assertEquals(beforeTest, compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session")) })
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("configuration update P4 prepared", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertEquals(adopted, vm.state.value.goals.single())
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("only the declared configuration was updated", 20_000) {
            vm.state.value.goals.singleOrNull()?.ambitionConfiguration?.choices?.singleOrNull()?.conditions?.get("grip") == "supination" &&
                compose.onAllNodesWithTag("ambition-atelier").fetchSemanticsNodes().isEmpty()
        }
        val updated = vm.state.value.goals.single()
        assertEquals(adopted.copy(ambitionConfiguration = updated.ambitionConfiguration, modified = updated.modified), updated)
        assertEquals(beforeTest, compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session")) })
        assertNotNull(vm.journalUndo.value)
        compose.onNodeWithText("Annuler", substring = false).performClick()
        compose.awaitOrDump("canonical configuration undo", 20_000) { vm.state.value.goals.singleOrNull() == adopted }
        assertEquals(originalTest, compose.repositoryFixture { vm.repo.currentKinds(setOf("test")).map { Codec.json.decodeFromString<TestResult>(it.payload) }.single() })
        assertTrue(vm.state.value.activities.isEmpty())
    }
}
