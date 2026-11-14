package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.experience.ambition.*
import com.programmesport.programme.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirstReferenceProtocolJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val phrase = "Programme de musculation : développé couché 140 kg ; 25 tractions ; améliorer mon grip ; améliorer mon cardio"
    private fun facts(chosen: Boolean = false): Pair<Goal, PathFacts> {
        val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
            .single { it.selection.capacityId == "muscle.grip_endurance" }
        val protocol = pack.tests.single { it.id == "hang_max" }
        val config = if (chosen) AmbitionProtocols.configure(phrase, pack, listOf(AmbitionProtocolChoice(requirement.id,
            protocol.id, protocol.version, mapOf("grip" to "pronation", "load" to "bodyweight")))) else null
        val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null, "", 1.0,
            null, GoalStatus.ACTIVE, now - 1000, now - 1000, ambitionConfiguration = config)
        fun entry(kind: String, id: String, text: String) = Entry("head-$kind-$id", id, kind, now, now, "UTC", text)
        val heads = listOf(entry("goal", goal.id, Codec.json.encodeToString(goal)), entry("settings", "preferences",
            Codec.json.encodeToString(Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))))) +
            pack.equipment.map { entry("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
        return goal to AmbitionAdoption.facts(pack, heads, now)
    }
    private fun projection(goal: Goal, facts: PathFacts): Pair<PathProject, AmbitionAtelierScene> {
        val context = CanonicalProgramContext.read(goal.id, facts, ZoneOffset.UTC)
        val project = CanonicalProgramContext.project(context, facts)
        return project to AmbitionScenes.atelier(project.ambitions.single(), project, AtelierStep.KNOWN, true,
            pack.tests.associate { it.id to it.name })
    }
    private fun reading(goal: Goal, facts: PathFacts): FirstProgramReferenceRead {
        val project = projection(goal, facts).first
        val sessions = project.sessions.map { SessionScene(it, it.plan.name, emptyList(), "Enveloppe du moteur : ${it.envelope?.civilDay}") }
        return FirstProgramReferenceBinding.enrich(FirstProgramReferenceRead(emptyList(), sessions), goal, facts, sessions)
    }
    @Test fun missingCompositeGripOffersItsActualConditionEditorWithoutOpeningAnotherMeasurementsSession() {
        val (goal, facts) = facts()
        val read = reading(goal, facts)
        val grip = read.needs.flatMap { it.protocols }.single { it.option.protocol.id == "hang_max" }
        var requirement: String? = null
        var test: String? = null
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
            FirstProgramReferences2027(read, true, {}, null, {}, null, null,
                onChooseConditions = { requirement = it }, onOpenTest = { test = it })
        } } }
        compose.onNodeWithTag("first-reference-test-${grip.requirementId}-hang_max").assertDoesNotExist()
        compose.onNodeWithTag("first-reference-conditions-${grip.requirementId}").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(grip.requirementId, requirement); assertNull(test); assertTrue(facts.journal.tests.isEmpty()) }
    }
    @Test fun targetedNativeQuestionIsUniqueAndSharesTheExistingThreeQuestionLimitWithoutDefaults() {
        val (goal, facts) = facts()
        val (project, atelier) = projection(goal, facts)
        val questions = AmbitionProtocols.catalogue(facts, goal.name, goal.ambitionConfiguration, setOf(goal.id))
        val clarification = AmbitionProtocolScenes.read(pack, atelier, questions, requestedEdit = true)
        val target = clarification.editableQuestions.single { row -> row.options.any { it.protocol.id == "hang_max" } }
        val changes = mutableListOf<AmbitionProtocolChoice>()
        val memory = VolatileUiStateMemory()
        compose.setContent { MaterialTheme { VolatileUiStateHost(memory) {
            AmbitionAtelier2027(atelier, {}, {}, {}, {}, {}, {}, clarification = clarification,
                onConfigurationChange = { changes += it }, focusedRequirementId = target.requirementId)
        } } }
        compose.waitUntil { compose.onAllNodesWithTag("first-reference-targeted-editor").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("first-reference-targeted-editor").assertExists()
        // La question native ciblée porte l'étiquette de l'éditeur ciblé qui l'enveloppe (modificateur extérieur,
        // AmbitionAtelier2027) : c'est ce nœud-là qui est la question, unique, avec ses propres options.
        assertEquals(1, compose.onAllNodesWithTag("first-reference-targeted-editor").fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodesWithText("Préciser ${target.titleFr}", useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onNode(hasText("Préciser ${target.titleFr}") and hasAnyAncestor(hasTestTag("first-reference-targeted-editor")), useUnmergedTree = true).assertExists()
        compose.onNode(hasTestTag("ambition-protocol-option-${target.requirementId}-hang_max") and
            hasAnyAncestor(hasTestTag("first-reference-targeted-editor")), useUnmergedTree = true).assertExists()
        val cards = compose.onAllNodes(SemanticsMatcher("native protocol question") { node ->
            node.config.getOrElseNullable(SemanticsProperties.TestTag) { null }.let {
                it?.startsWith("ambition-protocol-question-") == true || it == "first-reference-targeted-editor" }
        }).fetchSemanticsNodes()
        assertTrue(cards.size <= 3)
        compose.onNodeWithTag("ambition-protocol-option-${target.requirementId}-hang_max").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-save-${target.requirementId}").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-protocol-field-${target.requirementId}-grip").performScrollTo().performTextReplacement("pronation")
        compose.onNodeWithTag("ambition-protocol-save-${target.requirementId}").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-protocol-condition-${target.requirementId}-load-bodyweight").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-save-${target.requirementId}").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle {
            val saved = changes.single()
            assertEquals(target.requirementId, saved.requirementId)
            assertEquals("hang_max", saved.protocolId)
            assertEquals(mapOf("grip" to "pronation", "load" to "bodyweight"), saved.conditions)
            AmbitionProtocols.configure(goal.name, pack, listOf(saved)) // Same native domain validation, no write.
            assertTrue(facts.journal.tests.isEmpty())
            assertTrue(project.measurementProtocolIds.contains("hang_max"))
        }
    }
    @Test fun chosenGripOpensOnlyItsExistingTestAndStillShowsItsRealBlockingPrerequisites() {
        val (goal, facts) = facts(chosen = true)
        val read = reading(goal, facts)
        val grip = read.needs.flatMap { it.protocols }.single { it.option.protocol.id == "hang_max" }
        assertTrue(grip.blockersFr.isNotEmpty())
        var opened: String? = null
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
            FirstProgramReferences2027(read, true, {}, null, {}, null, null, onOpenTest = { opened = it })
        } } }
        compose.onNodeWithTag("first-reference-test-${grip.requirementId}-hang_max").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("hang_max", opened); assertTrue(facts.journal.tests.isEmpty()) }
        compose.onNodeWithText("Voir le test et ses prérequis").assertExists()
    }
}
