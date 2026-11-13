package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D38LoadedMethods
import com.programmesport.chemin.c6.*
import com.programmesport.experience.ambition.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual catalogue and declaration form. No default weather, mass, duration or fabricated outing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class D38ConfigurationFormJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val phrase = "Finir la Diagonale des Fous"
    private val spec = AmbitionUnderstanding.understand(phrase)
    private val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val facts = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment,
        Settings(timeZoneId = "UTC"))), at, "SYNTHETIC-d38-form", true)
    private var configuration: AmbitionConfiguration? = null
    private var project = CheminProjector.project(spec, facts)
    private val id = project.requirements.single { it.selection.capacityId == "terrain.loaded_carry_endurance" }.id
    private var question by mutableStateOf(readQuestion())
    private var lastChoice: AmbitionProtocolChoice? = null
    private var openedTest: String? = null

    private fun readQuestion(): AmbitionProtocolQuestionScene {
        val atelier = AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, true)
        return AmbitionProtocolScenes.read(pack, atelier, AmbitionProtocols.catalogue(facts, phrase, configuration))
            .editableQuestions.single { it.requirementId == id }
    }
    private fun change(choice: AmbitionProtocolChoice) {
        lastChoice = choice
        configuration = AmbitionProtocols.configure(phrase, pack,
            configuration?.choices.orEmpty().filterNot { it.requirementId == choice.requirementId } + choice)
        project = CheminProjector.project(spec, facts, AmbitionProtocols.selections(phrase, facts, configuration))
        question = readQuestion()
    }
    private fun field(key: String) = compose.onNodeWithTag("ambition-configuration-field-$id-$key").performScrollTo()
    private fun condition(key: String, value: String) = compose.onNodeWithTag("ambition-configuration-condition-$id-$key-$value").performScrollTo()

    @Test fun unknownsStayExplicitAndChangingMethodCannotInventAnExistingRunAtLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        AmbitionProtocolQuestion2027(question, ::change, { openedTest = it })
                    }
                }
            }
        }
        compose.onNodeWithTag("ambition-configuration-option-$id-${D38LoadedMethods.WALK_SCOPE}")
            .performScrollTo().performClick()
        for (key in listOf("carried_kg", "duration_minutes", "for_civil_day"))
            assertEquals("", field(key).fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        condition("heat", "NOT_STRONG").assertIsNotSelected()
        condition("heat", "UNKNOWN").assertIsNotSelected()
        compose.onNodeWithTag("ambition-configuration-save-$id").performScrollTo().assertIsNotEnabled()

        condition("terrain", "FLAT").performClick()
        condition("change", "INITIAL").performClick()
        field("for_civil_day").performTextReplacement("2026-10-26")
        condition("heat", "UNKNOWN").performClick()
        compose.onNodeWithTag("ambition-configuration-unknown-$id-carried_kg").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-configuration-unknown-$id-duration_minutes").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-configuration-save-$id").performScrollTo().assertIsEnabled().performClick()
        assertEquals("UNKNOWN", lastChoice?.conditions?.get("heat"))
        assertNull(lastChoice?.conditions?.get("carried_kg"))
        assertNull(lastChoice?.conditions?.get("duration_minutes"))
        assertNull(lastChoice?.protocolId)
        assertTrue(project.sessions.isEmpty())
        assertTrue(facts.journal.tests.isEmpty())
        assertNull(openedTest)

        field("carried_kg").performTextReplacement("4,5")
        field("duration_minutes").performTextReplacement("50,5")
        condition("heat", "NOT_STRONG").performClick()
        compose.onNodeWithTag("ambition-configuration-save-$id").performScrollTo().performClick()
        assertEquals("4,5", lastChoice?.conditions?.get("carried_kg"))
        assertEquals(3030L, D38LoadedMethods.minutesToSeconds(lastChoice?.conditions?.get("duration_minutes")))
        assertEquals("NOT_STRONG", lastChoice?.conditions?.get("heat"))
        assertTrue(project.sessions.isEmpty()) // A draft cannot borrow any canonical Goal.

        compose.onNodeWithTag("ambition-configuration-option-$id-${D38LoadedMethods.KIT_SCOPE}")
            .performScrollTo().performClick()
        assertEquals("", field("carried_kg").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        field("carried_kg").performTextReplacement("2,375")
        field("for_civil_day").performTextReplacement("2026-10-26")
        condition("heat", "NOT_STRONG").performClick()
        compose.onNodeWithTag("ambition-configuration-save-$id").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Aucune sortie facile actuelle à choisir. Relis le chemin et la date d'échéance de cette ambition.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ambition-protocol-unknown-$id").performScrollTo().performClick()
        assertEquals(AmbitionProtocolChoice(id), lastChoice)
        assertTrue(facts.journal.tests.isEmpty())
        assertNull(openedTest)
    }
}
