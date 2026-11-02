package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.experience.body.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Synthetic presentation only; canonical integration is tested separately with Room and the real C3. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BodyAmbition2027Test {
    @get:Rule val compose = createComposeRule()
    private val taxonomy = AnatomyV2.default.taxonomy
    private val selection = CapacitySelection("mechanics.hip_mobility")
    private val proof = CandidateCapacityState(selection, CapacityDatum("gap", 12.5, "cm"), CapacityNature.MEASUREMENT,
        123L, null, CapacityFreshness.POLICY_UNDECIDED, CapacityComparison.EXACT,
        listOf(SourceRef("test", "SYNTHETIC-test-source", "SYNTHETIC-revision", 123L)), emptyList(), emptyList(), emptyList(), "fixture")
    private val scene = BodyAmbitionScene("SYNTHETIC-heads", 1000, "UTC", listOf(
        BodyAmbitionGoal("a", "SYNTHÉTIQUE · Grand écart", 0, listOf(BodyAmbitionDemand("hip", "Mobilité de hanche", selection, setOf("region:hip"), proof))),
        BodyAmbitionGoal("b", "SYNTHÉTIQUE · Marathon", 1, listOf(BodyAmbitionDemand("run", "Endurance aérobie", CapacitySelection("energy.aerobic_base"), emptySet(), null)))))
    private var state by mutableStateOf<BodyAmbitionState>(BodyAmbitionState.Read(scene))
    private var opened: String? = null
    private var region: String? = null
    private lateinit var navigation: BodyAmbitionNavigation

    private lateinit var restoration: StateRestorationTester
    private fun show(dark: Boolean) {
        restoration = StateRestorationTester(compose)
        restoration.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography) {
                    navigation = rememberBodyAmbitionNavigation()
                    Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        BodyAmbition2027(state, navigation, taxonomy, { region = it }, { opened = it })
                    }
                }
            }
        }
    }

    private fun journey(dark: Boolean) {
        show(dark)
        compose.onNodeWithTag("body-ambition-filter-b").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("body-ambition-proof-b-run").performScrollTo().assertExists()
        compose.onAllNodesWithTag("body-ambition-proof-a-hip").assertCountEquals(0)
        compose.onNodeWithText("Pas de région précise sur le corps.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("body-ambition-open-b").performScrollTo().performClick()
        assertEquals("b", opened)
        compose.runOnIdle {
            assertEquals("b", navigation.goalId)
            navigation.layerName = BodyLayer.DEMANDS.name
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertEquals("b", navigation.goalId)
            assertEquals(BodyLayer.DEMANDS.name, navigation.layerName)
        }
        compose.onNodeWithTag("body-ambition-filter-a").performScrollTo().performClick()
        compose.onNodeWithTag("body-ambition-region-region:hip").performScrollTo().performClick()
        assertEquals("region:hip", region)
        compose.onNodeWithText("Validité non établie.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("body-ambition-legend").performScrollTo().assertTextContains("validité non établie", substring = true)
        compose.onAllNodesWithText(BodyAmbitionLocations.authority).assertCountEquals(0)
        compose.onNodeWithText("Test enregistré · SYNTHETIC-test-source", substring = true).performScrollTo().assertIsDisplayed()
        compose.runOnIdle { state = BodyAmbitionState.Reading }
        compose.onNodeWithTag("body-ambitions-reading").assertExists()
        compose.onAllNodesWithTag("body-ambition-proof-a-hip").assertCountEquals(0)
        compose.runOnIdle { state = BodyAmbitionState.Unavailable }
        compose.onNodeWithTag("body-ambitions-unavailable").assertExists()
    }
    @Test fun filtersRegionProofAndReturnRemainReadableAt200PercentLight() = journey(false)
    @Test fun filtersRegionProofAndReturnRemainReadableAt200PercentDark() = journey(true)
}
