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
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import com.programmesport.chemin.c5.D35ManualProtocols
import com.programmesport.experience.ambition.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SYNTHETIC facts, real catalogue/admission/selection pipeline; legacy evidence is never edited. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionProtocol2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val spec = AmbitionUnderstanding.understand("SYNTHÉTIQUE · Je veux tenir un dead hang de 60 secondes.")
    private val protocol = pack.tests.single { it.id == "hang_max" }
    private val legacy = TestResult("synthetic-legacy-hang", protocol.id, 40.0, at - 86_400_000L, true, true,
        context = "standardized", version = protocol.version, attempt = "synthetic-legacy-hang", seconds = 40.0)
    private val facts = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(timeZoneId = "UTC")), tests = listOf(legacy)), at, "synthetic-protocol-r1", true)
    private var configuration: AmbitionConfiguration? = null
    private var project = CheminProjector.project(spec, facts)
    private var atelier by mutableStateOf(AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, true))
    private var clarification by mutableStateOf(AmbitionProtocolScenes.read(pack, atelier, AmbitionProtocols.catalogue(facts, spec.phrase)))
    private var lastChoice: AmbitionProtocolChoice? = null
    private var openedTest: String? = null
    private var dark by mutableStateOf(false)
    private fun update(choice: AmbitionProtocolChoice, source: PathFacts = facts) {
        lastChoice = choice
        configuration = AmbitionProtocols.configure(spec.phrase, pack,
            configuration?.choices.orEmpty().filterNot { it.requirementId == choice.requirementId } + choice)
        project = CheminProjector.project(spec, source, AmbitionProtocols.selections(spec.phrase, pack, configuration))
        atelier = AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, true)
        clarification = AmbitionProtocolScenes.read(pack, atelier, AmbitionProtocols.catalogue(source, spec.phrase, configuration))
    }
    private fun show(locked: Boolean = false, source: PathFacts = facts) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(360.dp, 720.dp)) {
                    AmbitionAtelier2027(atelier, {}, {}, {}, {}, {}, {}, clarification = clarification,
                        onConfigurationChange = { update(it, source) }, onOpenTest = { openedTest = it }, phraseEditable = !locked,
                        noticeFr = if (locked) "Le catalogue a changé : relis ces conditions avant de les valider." else null,
                        closeLabelFr = if (locked) "Fermer sans valider les conditions" else "Garder le brouillon et fermer")
                }
            }
        }
    }
    private val id get() = project.requirements.single { it.selection.capacityId == "muscle.grip_endurance" }.id
    private fun inGripQuestion(tag: String) = hasTestTag(tag) and hasAnyAncestor(hasTestTag("ambition-protocol-question-$id"))
    private fun selectProtocol() = compose.onNodeWithTag("ambition-protocol-option-$id-hang_max").performScrollTo().performClick()

    @Test fun explicitProtocolLoadAndGripChangeAdmissionWithoutRetrofittingAnOldMeasurement() {
        assertEquals(PathSeal.OUT_OF_SCOPE, project.seal)
        show()
        compose.onNodeWithTag("ambition-protocol-option-$id-hang_max").performScrollTo().assertIsNotSelected()
        selectProtocol()
        compose.onNodeWithTag("ambition-protocol-condition-$id-load-bodyweight").performScrollTo().assertIsNotSelected()
        compose.onNodeWithTag("ambition-protocol-save-$id").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-protocol-field-$id-grip").performScrollTo().performTextReplacement("pronation")
        compose.onNodeWithTag("ambition-protocol-condition-$id-load-bodyweight").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-save-$id").performScrollTo().performClick()
        assertEquals(protocol.id, lastChoice!!.protocolId)
        assertEquals(protocol.version, lastChoice!!.protocolVersion)
        val readableName = clarification.questions.single { it.requirementId == id }.options.single { it.protocol.id == protocol.id }.labelFr ?: protocol.name
        compose.onNode(inGripQuestion("ambition-protocol-selected")).assertTextEquals("Choisi · $readableName")
        compose.onNodeWithText("Version ${protocol.version}").assertDoesNotExist()
        compose.onNode(inGripQuestion("ambition-protocol-declaration")).assertTextEquals("Précise comment tu veux le mesurer.")
        assertEquals(mapOf("grip" to "pronation", "load" to "bodyweight"), lastChoice!!.conditions)
        val gripRequirement = project.requirements.single { it.selection.capacityId == "muscle.grip_endurance" }
        val offered = PathMethods.evaluate(listOf(gripRequirement), facts).single()
        assertTrue("selection=${gripRequirement.selection}; reasons=${project.reasonsFr}", offered.method?.let(PathMethods::admits) == true)
        assertTrue(project.sessions.isEmpty()) // The legacy result has no measured grip conditions.
        assertEquals(listOf(legacy), facts.journal.tests)
        assertNull(legacy.conditions)
    }

    @Test fun unknownRemainsUnknownAndMeasuringOpensTheExactExistingPackProtocol() {
        show(); selectProtocol()
        compose.onNodeWithTag("ambition-protocol-measure-$id").performScrollTo().performClick()
        assertEquals(protocol.id, openedTest)
        assertTrue(lastChoice!!.conditions.values.all { it == null })
        assertTrue(project.sessions.isEmpty())
        compose.onNodeWithTag("ambition-protocol-unknown-$id").performScrollTo().performClick()
        assertNull(lastChoice!!.protocolId)
        assertNull(lastChoice!!.protocolVersion)
        assertEquals(PathSeal.OUT_OF_SCOPE, project.seal)
        assertTrue(project.sessions.isEmpty())
        assertEquals(listOf(legacy), facts.journal.tests)
    }

    @Test fun aComparableMeasuredReferenceIsNotAskedAgainAndQualifiedD35OptionsRemainAvailable() {
        val choice = AmbitionProtocolChoice(id, protocol.id, protocol.version, mapOf("grip" to "pronation", "load" to "bodyweight"))
        val configured = AmbitionProtocols.configure(spec.phrase, pack, listOf(choice))
        val measuredFacts = facts.copy(journal = facts.journal.copy(tests = listOf(legacy.copy(conditions = BenchmarkConditions("pronation", warmupDose = 1)))))
        val current = CheminProjector.project(spec, measuredFacts, AmbitionProtocols.selections(spec.phrase, pack, configured))
        val currentAtelier = AmbitionScenes.atelier(spec, current, AtelierStep.KNOWN, true)
        val inventory = AmbitionProtocols.catalogue(measuredFacts, spec.phrase, configured)
        val visible = AmbitionProtocolScenes.read(pack, currentAtelier, inventory).questions
        assertTrue(visible.none { it.requirementId == id })
        val otherQuestions = inventory.filter { it.requirement.id != id }
        assertTrue("Other qualified requirements remain in the catalogue", otherQuestions.isNotEmpty())
        assertTrue(otherQuestions.all { it.needsClarification })
        assertEquals(otherQuestions.map { it.requirement.id }.toSet(), visible.map { it.requirementId }.toSet())
        assertEquals(1, AmbitionProtocolScenes.read(pack, currentAtelier, inventory, requestedEdit = true).questions.count { it.requirementId == id })
        val split = AmbitionUnderstanding.understand("SYNTHÉTIQUE · Réussir le grand écart")
        val hip = AmbitionProtocols.catalogue(facts, split.phrase).single { question -> question.options.any { it.protocol.id == "split_straddle_gap" } }
        val manual = hip.options.single { it.protocol.id == "split_straddle_gap" }.protocol
        assertEquals(pack.tests.single { it.id == manual.id }, manual)
        assertTrue(D35ManualProtocols.supports(manual))
    }

    @Test fun aKnownChoiceCanBeEditedAndBecomesUnknownWithoutLosingItsQuestionAtTwoHundredPercent() {
        val choice = AmbitionProtocolChoice(clarification.questions.single { q -> q.options.any { it.protocol.id == protocol.id } }.requirementId, protocol.id, protocol.version,
            mapOf("grip" to "pronation", "load" to "bodyweight"))
        val measured = facts.copy(journal = facts.journal.copy(tests = listOf(legacy.copy(
            conditions = BenchmarkConditions("pronation", warmupDose = 1)))))
        update(choice, measured)
        val req = choice.requirementId
        assertTrue(clarification.questions.none { it.requirementId == choice.requirementId })
        assertEquals(choice, clarification.selections.single().selected)
        show(source = measured)
        for (theme in listOf(false, true)) {
            dark = theme
            compose.onNodeWithTag("ambition-protocol-selected-$req").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("ambition-protocol-edit-$req").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-protocol-question-$req").assertExists()
            compose.onNodeWithTag("ambition-protocol-unknown-$req").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-protocol-question-$req").assertExists()
            assertNull(lastChoice!!.protocolId)
            assertTrue(clarification.selections.isEmpty())
            compose.onNodeWithTag("ambition-protocol-option-$req-hang_max").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-protocol-field-$req-grip").performScrollTo().performTextReplacement("pronation")
            compose.onNodeWithTag("ambition-protocol-condition-$req-load-bodyweight").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-protocol-save-$req").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-protocol-edit-close-$req").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-protocol-selected-$req").performScrollTo().assertIsDisplayed()
            assertEquals(choice, lastChoice)
            assertEquals(40.0, measured.journal.tests.single().value, 0.0)
        }
    }

    @Test fun threeUsefulQuestionsReplaceLegacyRowsAndLockedGoalModeRemainsReadableAtTwoHundredPercent() {
        val base = AmbitionProtocols.catalogue(facts, spec.phrase).single { it.requirement.id == id }
        val many = (0..3).map { index -> base.copy(requirement = base.requirement.copy(id = "synthetic-$index")) }
        clarification = AmbitionProtocolScenes.read(pack, atelier, many)
        atelier = atelier.copy(state = atelier.state.copy(questions = listOf(QuestionScene("legacy", "Legacy", "Why", "Effect", listOf(CapacityAnswer.I_DO_NOT_KNOW)))))
        show(locked = true)
        val questionMatcher = SemanticsMatcher("protocol question") { it.config.contains(SemanticsProperties.TestTag) && it.config[SemanticsProperties.TestTag].startsWith("ambition-protocol-question-") }
        compose.onAllNodes(questionMatcher).assertCountEquals(3)
        compose.onAllNodesWithTag("ambition-question-legacy").assertCountEquals(0)
        assertFalse(compose.onNodeWithTag("ambition-phrase").fetchSemanticsNode().config.contains(SemanticsActions.SetText))
        listOf(false, true).forEach { theme ->
            dark = theme
            compose.onNodeWithTag("ambition-notice").performScrollTo().assertIsDisplayed()
            val node = compose.onAllNodesWithTag("ambition-protocol-declaration").onFirst().performScrollTo().fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            assertFalse("360 dp, 200 %, dark=$theme", layouts.first().hasVisualOverflow)
        }
        compose.onNodeWithTag("ambition-close").performScrollTo().assertTextContains("Fermer sans valider les conditions")
    }
    @Test fun anEditedFourthChoiceRemainsVisibleAfterUnknownWhileOnlyThreePanelsAreDisplayed() {
        val measured = facts.copy(journal = facts.journal.copy(tests = listOf(legacy.copy(
            conditions = BenchmarkConditions("pronation", warmupDose = 1)))))
        val req = AmbitionProtocols.catalogue(measured, spec.phrase).single { it.options.any { o -> o.protocol.id == protocol.id } }.requirement.id
        fun rebuild(choice: AmbitionProtocolChoice) {
            update(choice, measured)
            val actual = AmbitionProtocols.catalogue(measured, spec.phrase, configuration).single { it.requirement.id == req }
            val preceding = (0..2).map { index -> actual.copy(requirement = actual.requirement.copy(id = "synthetic-before-$index"), selected = null, needsClarification = true) }
            clarification = AmbitionProtocolScenes.read(pack, atelier, preceding + actual)
        }
        rebuild(AmbitionProtocolChoice(req, protocol.id, protocol.version, mapOf("grip" to "pronation", "load" to "bodyweight")))
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(360.dp, 720.dp)) {
                    AmbitionAtelier2027(atelier, {}, {}, {}, {}, {}, {}, clarification = clarification,
                        onConfigurationChange = ::rebuild)
                }
            }
        }
        val panels = SemanticsMatcher("protocol panels") { it.config.contains(SemanticsProperties.TestTag) &&
            it.config[SemanticsProperties.TestTag].startsWith("ambition-protocol-question-") }
        compose.onAllNodes(panels).assertCountEquals(3)
        compose.onNodeWithTag("ambition-protocol-edit-$req").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-unknown-$req").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-question-$req").assertExists()
        compose.onAllNodes(panels).assertCountEquals(3)
        compose.onNodeWithTag("ambition-protocol-option-$req-hang_max").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-field-$req-grip").performScrollTo().performTextReplacement("pronation")
        compose.onNodeWithTag("ambition-protocol-condition-$req-load-bodyweight").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-save-$req").performScrollTo().performClick()
        assertEquals(protocol.id, lastChoice!!.protocolId)
        assertEquals(listOf(legacy.copy(conditions = BenchmarkConditions("pronation", warmupDose = 1))), measured.journal.tests)
    }

}
