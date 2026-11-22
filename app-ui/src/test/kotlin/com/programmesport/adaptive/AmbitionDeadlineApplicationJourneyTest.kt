package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Real Main gestures and P4, synthetic disk Room; no hardware or process-death claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionDeadlineApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun click(tag: String) {
        compose.waitForIdle()
        val node = compose.onNodeWithTag(tag)
        if (compose.onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty())
            node.performScrollTo()
        node.performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test fun choosingAnInitialDateOnlyPreparesP4ThenOneConfirmationAndUndoPreserveTheAdoptedPath() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("Main ready", 20_000) { vm.state.value.loaded && has("nav-today") }
        compose.openProductDestination("programs") // Leave Today before its editorial writes can race the fixture.
        compose.waitForIdle()
        vm.cloudPreferences.enabled = false
        vm.cloudPreferences.forced = "ENGINE"
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 })), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id,
                Codec.json.encodeToString(it.copy(confirmed = true)), now) }
        }
        compose.awaitOrDump("ambition inventory", 20_000) { has("ambition-new") }
        click("ambition-new")
        val phrase = "Marathon de Paris l'an prochain"
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        click("ambition-confirm-understanding")
        compose.awaitOrDump("C4 read", 20_000) { !vm.ambitionAtelier.busy.value &&
            vm.ambitionAtelier.presentation.value.path.seal != null }
        compose.openAmbitionCreationDetails()
        click("ambition-step-known")
        val question = vm.ambitionAtelier.clarifications.value.questions.single { q ->
            q.options.any { it.protocol.id == "run_marathon_42195" } }
        click("ambition-protocol-option-${question.requirementId}-run_marathon_42195")
        click("ambition-protocol-condition-${question.requirementId}-terrain-road")
        click("ambition-protocol-save-${question.requirementId}")
        compose.awaitOrDump("explicit official protocol", 20_000) { !vm.ambitionAtelier.busy.value &&
            vm.ambitionAtelier.configuration.value?.choices?.any { it.protocolId == "run_marathon_42195" } == true }
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        if (compose.onAllNodesWithTag("ambition-step-path").fetchSemanticsNodes().isNotEmpty()) click("ambition-step-path")
        click("ambition-prepare-adoption")
        compose.awaitOrDump("adoption P4", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        click("action-confirm")
        compose.awaitOrDump("canonical ambition detail", 20_000) { vm.ambitionPage.value?.isCurrent == true && has("ambition-detail") }
        val original = vm.state.value.goals.single { it.name == phrase }
        assertNull(original.deadline)
        assertNotNull(original.ambitionConfiguration)
        assertNotNull(original.heldPath)
        val sports = setOf("activity", "test", "session", "pain", "observation", "benchmark")
        val sportingBefore = compose.repositoryFixture { vm.repo.currentKinds(sports) }
        click("ambition-detail-deadline")
        compose.onNodeWithTag("ambition-deadline-prepare").assertIsNotEnabled()
        val civilDate = LocalDate.now(ZoneId.of("UTC")).plusDays(180)
        val expected = civilDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        compose.onNodeWithTag("ambition-deadline-date").performTextReplacement(
            civilDate.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")))
        val before = compose.repositoryFixture { vm.repo.current() }
        click("ambition-deadline-prepare")
        compose.awaitOrDump("deadline P4 without write", 20_000) { vm.actionView.value?.phase == ActionPhase.PREPARED }
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        assertEquals(original, vm.state.value.goals.single { it.id == original.id })
        assertEquals("Échéance", vm.actionView.value!!.changes.single().labelFr)
        click("action-confirm")
        compose.awaitOrDump("one canonical deadline", 20_000) {
            vm.state.value.goals.single { it.id == original.id }.deadline == expected && has("action-undo") }
        val changed = vm.state.value.goals.single { it.id == original.id }
        assertEquals(original, changed.copy(deadline = null, modified = original.modified))
        click("action-undo")
        compose.awaitOrDump("deadline undo", 20_000) {
            vm.state.value.goals.single { it.id == original.id } == original }
        assertEquals(sportingBefore, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val reopened = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val restored = compose.repositoryFixture { Repository(reopened).currentKinds(setOf("goal"))
                .single { it.entity == original.id }.let { Codec.json.decodeFromString<Goal>(it.payload) } }
            assertEquals(original, restored)
            val history = compose.repositoryFixture { Repository(reopened).backup().entries.filter {
                it.kind == "goal" && it.entity == original.id && !it.deleted }.map { Codec.json.decodeFromString<Goal>(it.payload) } }
            assertEquals(1, history.count { it.deadline == expected })
            assertEquals(original.heldPath, history.single { it.deadline == expected }.heldPath)
            assertEquals(original.ambitionConfiguration, history.single { it.deadline == expected }.ambitionConfiguration)
        } finally { reopened.close() }
    }
}
