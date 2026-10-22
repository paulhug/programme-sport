package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.experience.health.*
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Le bloc de rattrapage (CV-SANTE-7 à 10) sur des plans de DÉMONSTRATION, à 360 dp et police 200 %. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h1600dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthCatchUp2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.parse("2026-10-18")
    private val actions = mutableListOf<CatchUpAction>()

    private fun plan(cursor: BackfillCursor, horizon: String, historyAuthorized: Boolean = true, floor: String? = null) =
        HealthSync.planBackfill(today, null, LocalDate.parse(horizon), zone, cursor, LocalDate.parse(horizon), historyAuthorized, floor?.let(LocalDate::parse), phase = BackfillPhase.HISTORY)

    private fun show(scene: CatchUpScene) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { HealthCatchUp2027(scene, { actions += it }) }
        }
    }

    @Test fun aLongHistoryOffersOneReadWithOnePreviewAndTheStepByStepButton() {
        val cursor = BackfillCursor(horizon = LocalDate.parse("2024-01-01"), historyAuthorized = true,
            confirmedFrom = LocalDate.parse("2026-08-21"), confirmedUntilExclusive = LocalDate.parse("2026-10-19"))
        show(HealthSync.catchUp(CatchUpFacts(BackfillChannel.SAMSUNG_DIRECT, plan(cursor, "2024-01-01"), today, zone)))
        compose.onNodeWithText("Rattrapage de l’historique · Samsung Health direct").assertExists()
        compose.onNodeWithTag("catchup-fact-remaining").assertExists()
        compose.onNodeWithTag("catchup-primary").assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("catchup-read-all").assertTextEquals("Lire toute la période restante (du 1 janvier 2024 au 20 août 2026)").performClick()
        compose.onNodeWithText(READ_ALL_NOTE_FR).assertExists()
        assertEquals(listOf(CatchUpAction.READ_OLDER, CatchUpAction.READ_ALL_REMAINING), actions)
        compose.onAllNodesWithText("curseur", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("tranche", substring = true).assertCountEquals(0)
    }

    @Test fun healthConnectSaysItsHistoryLimitAndOffersTheAuthorizationWhenItExists() {
        val cursor = BackfillCursor(horizon = LocalDate.parse("2026-07-24"), confirmedFrom = LocalDate.parse("2026-09-18"), confirmedUntilExclusive = LocalDate.parse("2026-10-19"))
        show(HealthSync.catchUp(CatchUpFacts(BackfillChannel.HEALTH_CONNECT, plan(cursor, "2026-07-24", historyAuthorized = false, floor = "2026-09-18"), today, zone,
            historyPermission = HistoryPermission2027.AVAILABLE)))
        compose.onNodeWithTag("catchup-history").assertExists()
        compose.onNodeWithTag("catchup-allow-history").performClick()
        assertTrue(CatchUpAction.ALLOW_HISTORY in actions)
    }
    @Test fun waitingForAnExistingImportDisablesCatchUpCommandsInsteadOfSilentlyIgnoringThem() {
        val cursor = BackfillCursor(horizon = LocalDate.parse("2024-01-01"), historyAuthorized = true)
        val scene = HealthSync.catchUp(CatchUpFacts(BackfillChannel.SAMSUNG_DIRECT, plan(cursor, "2024-01-01"), today, zone))
        var calls = 0
        compose.setContent { MaterialTheme { HealthCatchUp2027(scene, { calls++ }, enabled = false) } }
        compose.onNodeWithTag("catchup-primary").assertIsNotEnabled().performTouchInput { click() }
        assertEquals(0, calls)
    }

}
