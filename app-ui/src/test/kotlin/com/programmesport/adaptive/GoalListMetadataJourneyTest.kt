package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoalListMetadataJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val rawDate = Instant.parse("2001-01-01T12:00:00Z").toEpochMilli()
    private val parent = GoalProgram("parent", "SYNTHETIC parent", defaultPriority = 1.5,
        defaultDeadline = Instant.parse("2030-01-01T12:00:00Z").toEpochMilli(), created = 10, modified = 20)
    private val inherited = Goal("inherited", "Z objectif hérité", null, "weight", 70.0, "kg", 0.5, rawDate,
        GoalStatus.ACTIVE, 10, 20, programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true)
    private val own = Goal("own", "A objectif propre", null, "weight", 75.0, "kg", 1.0,
        Instant.parse("2027-01-01T12:00:00Z").toEpochMilli(), GoalStatus.ACTIVE, 10, 20)
    private fun snapshot(goals: List<Goal>, program: GoalProgram? = parent): Snapshot {
        val entries = goals.map { Entry("head-${it.id}", it.id, "goal", 20, 20, "UTC", Codec.json.encodeToString(it)) } +
            listOfNotNull(program?.let { Entry("parent-head-${it.modified}", it.id, "goal_program", 20, 20, "UTC", Codec.json.encodeToString(it)) }) +
            Entry("settings-head", "preferences", "settings", 20, 20, "UTC", Codec.json.encodeToString(Settings(timeZoneId = "UTC")))
        return Snapshot(entries, true)
    }
    private fun choose(label: String, text: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNode(hasText(text) and hasAnyAncestor(isPopup())).performScrollTo().performClick()
    }
    private fun before(first: String, second: String) {
        val top = compose.onNodeWithText(first).fetchSemanticsNode().positionInRoot.y
        val bottom = compose.onNodeWithText(second).fetchSemanticsNode().positionInRoot.y
        assertTrue("Expected $first before $second", top < bottom)
    }
    private fun model() = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())

    @Test fun coachOrderAndDisplayedDateUseTheSameEffectiveMetadataAcrossAParentUpdateAndRotation() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-coach-sort", vm) }
        var state by mutableStateOf(snapshot(listOf(own, inherited)))
        val restoration = StateRestorationTester(compose)
        try {
            restoration.setContent { MaterialTheme { CoachScreen(vm, state, {}, {}, {}, {}, {}, {}) } }
            choose("Vue du Coach", "Tous mes objectifs")
            before(inherited.name, own.name)
            compose.onNodeWithText("Priorité héritée du programme « ${parent.title} ». Un choix ici devient une exception individuelle.")
                .performScrollTo().assertExists()
            choose("Trier les objectifs", "Échéance la plus proche")
            before(own.name, inherited.name)
            compose.onNodeWithText("Échéance 01/01/2030").performScrollTo().assertExists()
            compose.onNodeWithText("Échéance 01/01/2001").assertDoesNotExist()
            val updated = parent.copy(defaultDeadline = null, defaultPriority = 0.5, modified = 30)
            compose.runOnIdle { state = snapshot(listOf(own, inherited), updated) }
            compose.onNodeWithText("Aucune échéance effective").performScrollTo().assertExists()
            compose.onNodeWithText("Échéance 01/01/2001").assertDoesNotExist()
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("choice-Trier les objectifs").performScrollTo().assertTextContains("Échéance la plus proche")
            before(own.name, inherited.name)
            choose("Trier les objectifs", "Actifs d’abord, puis priorité")
            before(own.name, inherited.name)
            assertEquals(0.5, state.goals.single { it.id == inherited.id }.priority, 0.0)
            assertEquals(rawDate, state.goals.single { it.id == inherited.id }.deadline)
        } finally { compose.runOnIdle { models.clear() } }
    }
    @Test fun aMissingParentProgramStaysVisibleWithoutAnInheritedRawDeadlineAndOpensOnlyItsExactParentIdentity() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-program-sort", vm) }
        val state = snapshot(listOf(inherited, own), null)
        var opened: ProgramEntry? = null
        try {
            compose.setContent { MaterialTheme { ProgramsHost(vm, state, {}, {}) { opened = it } } }
            compose.awaitOrDump("missing programme context remains a real visible card") {
                compose.onAllNodesWithTag("program-${inherited.id}").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("program-${inherited.id}").performScrollTo()
                .assertTextContains("Rattachement à relire", substring = true, ignoreCase = true).performClick()
            assertEquals("goal-projects", opened!!.destination)
            assertEquals(parent.id, opened!!.destinationId)
            assertEquals(inherited, state.goals.single { it.id == inherited.id })
            compose.onNode(hasTestTag("program-${inherited.id}") and hasText("ÉCHÉANCE DÉPASSÉE", substring = true)).assertDoesNotExist()
            compose.onAllNodesWithText(inherited.id).assertCountEquals(0)
        } finally { compose.runOnIdle { models.clear() } }
    }
    @Test fun anUntouchedHistoricalPriorityRemainsVisibleAsTwoWithoutSelectingOrSavingOnePointFive() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-legacy-priority", vm) }
        val historical = own.copy(priority = 2.0, deadline = null)
        val state = snapshot(listOf(historical), null)
        try {
            compose.setContent { MaterialTheme { CoachScreen(vm, state, {}, {}, {}, {}, {}, {}) } }
            choose("Vue du Coach", "Tous mes objectifs")
            compose.onNodeWithText("Priorité historique hors de la plage actuelle : 2. Cette lecture ne la modifie pas.").performScrollTo().assertExists()
            compose.onNodeWithTag("choice-Priorité de ${historical.name}").performScrollTo().assertTextContains("Priorité conservée : 2", substring = true)
            assertEquals(2.0, state.goals.single().priority, 0.0)
        } finally { compose.runOnIdle { models.clear() } }
    }
}
