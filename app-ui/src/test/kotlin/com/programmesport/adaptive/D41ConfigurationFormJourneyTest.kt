package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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

/** Actual inline form and catalogue at large text; only synthetic declarations, no database writes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class D41ConfigurationFormJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val phrase = "Finir la Diagonale des Fous"
    private val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val spec = AmbitionUnderstanding.understand(phrase)
    private val facts = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment,
        Settings(timeZoneId = "UTC"))), at, "SYNTHETIC-d41-form", true)
    private var configuration: AmbitionConfiguration? = null
    private var project = CheminProjector.project(spec, facts)
    private var atelier by mutableStateOf(AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, true))
    private var clarification by mutableStateOf(AmbitionProtocolScenes.read(pack, atelier,
        AmbitionProtocols.catalogue(facts, phrase)))
    private var lastChoice: AmbitionProtocolChoice? = null
    private var openedTest: String? = null
    private val id = project.requirements.single { it.selection.capacityId == "energy.ultra_endurance" }.id

    private fun change(choice: AmbitionProtocolChoice) {
        lastChoice = choice
        configuration = AmbitionProtocols.configure(phrase, pack,
            configuration?.choices.orEmpty().filterNot { it.requirementId == choice.requirementId } + choice)
        project = CheminProjector.project(spec, facts, AmbitionProtocols.selections(phrase, facts, configuration))
        atelier = AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, true)
        clarification = AmbitionProtocolScenes.read(pack, atelier, AmbitionProtocols.catalogue(facts, phrase, configuration))
    }

    @Test fun explicitCycleAndBothFatigueAnswersRemainEditableAndUnknownCanBeRestoredAtTwoHundredPercent() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Box(Modifier.size(360.dp, 720.dp)) {
                        AmbitionAtelier2027(atelier, {}, {}, {}, {}, {}, {}, clarification = clarification,
                            onConfigurationChange = ::change, onOpenTest = { openedTest = it })
                    }
                }
            }
        }
        compose.onNodeWithTag("ambition-configuration-option-$id").performScrollTo().performClick()
        assertEquals("", compose.onNodeWithTag("ambition-configuration-field-$id-cycle_start").performScrollTo()
            .fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("ambition-configuration-save-$id").performScrollTo().assertIsNotEnabled()
        for (week in listOf("previous", "current")) {
            compose.onNodeWithTag("ambition-configuration-condition-$id-fatigue_${week}_week-false")
                .performScrollTo().assertIsNotSelected()
            compose.onNodeWithTag("ambition-configuration-condition-$id-fatigue_${week}_week-true")
                .performScrollTo().assertIsNotSelected()
        }
        for ((key, value) in mapOf("cycle_start" to "2026-10-26", "fatigue_week" to "2026-10-26",
            "race_distance_m" to "165000")) {
            compose.onNodeWithTag("ambition-configuration-field-$id-$key").performScrollTo().performTextReplacement(value)
        }
        compose.onNodeWithTag("ambition-configuration-condition-$id-fatigue_previous_week-false").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-configuration-save-$id").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-configuration-condition-$id-fatigue_current_week-false").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-configuration-save-$id").performScrollTo().assertIsEnabled().performClick()

        val declared = requireNotNull(lastChoice)
        assertNull(declared.protocolId)
        assertNull(declared.protocolVersion)
        assertNull(declared.declarationRef)
        assertEquals(UltraRunning.SCOPE, declared.conditions["scope_id"])
        assertNull(declared.conditions["race_duration_hours"])
        assertEquals("false", declared.conditions["fatigue_previous_week"])
        assertEquals("false", declared.conditions["fatigue_current_week"])
        assertTrue(facts.journal.tests.isEmpty())
        assertTrue(project.sessions.isEmpty()) // A draft cannot borrow a canonical Goal head.
        assertNull(openedTest)
        compose.onNodeWithTag("ambition-configuration-selected-$id").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ambition-configuration-edit-$id").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-configuration-field-$id-cycle_start").performScrollTo().assertTextContains("2026-10-26")
        compose.onNodeWithTag("ambition-configuration-condition-$id-fatigue_current_week-false").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("ambition-protocol-unknown-$id").performScrollTo().performClick()
        assertEquals(AmbitionProtocolChoice(id), lastChoice)
        assertTrue(facts.journal.tests.isEmpty())
        assertNull(openedTest)
    }
}
