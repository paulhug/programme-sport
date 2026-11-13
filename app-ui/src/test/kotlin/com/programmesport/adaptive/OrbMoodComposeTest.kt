package com.programmesport.adaptive

import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.copilot.*
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineEvent
import com.programmesport.experience.timeline.TimelineRef
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** L'orbe-humeur et la séance de demain, rendus par les vrais composants de la coque et du brief. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class OrbMoodComposeTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val pack = ContentPack.load()
    private val ex = pack.exercises.first { it.equipment.isNotEmpty() }
    private val plan = Plan("tp", "Force", "strength", listOf(Step("a", ex.id, Block.MAIN, 3, 8, rest = 90, instruction = "", purpose = "")))
    private fun event(d: LocalDate, nature: Nature = Nature.PROPOSED) = TimelineEvent("e-$d", nature, d.atTime(18, 0).atZone(zone).toInstant().toEpochMilli(), d, null,
        "Force · haut du corps", "45 min", "Coach · proposition", TimelineRef.ProposalRef("tp", true))
    private fun world(hour: Int, future: List<TimelineEvent>) = SelfWorld(pack = pack, future = future, plans = mapOf("tp" to plan),
        now = today.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli(), zone = zone)
    private fun dock(intent: OrbIntent) = compose.setContent {
        MaterialTheme {
            Dock2027(listOf(Space2027(0, "Jour", SportIcons.Today, Universe.TODAY, "today"), Space2027(6, "Corps", SportIcons.Body, Universe.HEALTH, "health")),
                0, {}, OrbState.Start, {}, intent = intent)
        }
    }
    private fun capture(name: String) {
        if (System.getenv("CHAPTERS_TOUR") != "1") return
        compose.waitForIdle()
        val out = java.io.File(System.getenv("CHAPTERS_OUT") ?: "build/screenshots/chapitres").apply { mkdirs() }
        val bitmap = compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap()
        java.io.File(out, "orbe-$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun orbState() = compose.onNodeWithTag("dock-orb").fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    @Test fun restDayOrbIsCalmTealAndSaysWhatTomorrowHolds() {
        Settings.Global.putFloat(ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val w = world(20, listOf(event(today.plusDays(1))))
        val intent = OrbIntents.of(null, MorningBrief.compose(w), false, w)
        dock(intent)
        assertEquals("Jour de repos", orbState())
        compose.onNodeWithTag("dock-orb-rest", useUnmergedTree = true).assertExists()
        val description = compose.onNodeWithTag("dock-orb").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(description, description.contains("Voir la séance de demain") && description.contains("Demain 18 h"))
        capture("repos")
    }

    @Test fun aSessionPlannedTodayIsEmberNotRest() {
        val w = world(10, listOf(event(today, Nature.PLANNED)))
        dock(OrbIntents.of(null, MorningBrief.compose(w), false, w))
        assertEquals("Une séance est prête", orbState())
        compose.onAllNodesWithTag("dock-orb-rest", useUnmergedTree = true).assertCountEquals(0)
        capture("seance-prevue")
    }

    @Test fun briefShowsTomorrowOnlyTheEveningBeforeWithEquipmentAndOpensThePlan() {
        var opened: AskAction? = null
        var w by androidx.compose.runtime.mutableStateOf(world(11, listOf(event(today.plusDays(1)))))
        compose.setContent {
            MaterialTheme { CompositionLocalProvider(LocalSelfWorld provides w, LocalAskAct provides { a: AskAction -> opened = a }) { MorningBrief2027(false) } }
        }
        compose.onAllNodesWithTag("brief-tomorrow").assertCountEquals(0)
        compose.onNodeWithTag("brief-rest").assertExists()
        w = world(20, listOf(event(today.plusDays(1))))
        compose.waitForIdle()
        val card = compose.onNodeWithTag("brief-tomorrow").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(card, card.startsWith("Demain, 18 h : Force · haut du corps") && card.contains(ex.fr) && card.contains(pack.equipment.first { it.id == ex.equipment.first() }.name))
        capture("brief-demain")
        compose.onNodeWithTag("brief-tomorrow-open").performClick()
        assertEquals(AskAction.PreviewPlan("tp"), opened)
    }
    @Test fun weatherKeepsItsCachedDetailAndSourceBehindTheCompactLine() {
        val full="Météo ici aujourd'hui : bruine, 3 à 8 °C, risque de pluie 20 %, vent jusqu'à 9 km/h"
        val state=kotlinx.coroutines.flow.MutableStateFlow(DayWeatherUi(true, full))
        var refreshes=0
        val host=DayWeatherHost(state, {}, {}, { refreshes++ })
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalSelfWorld provides world(11, emptyList()), LocalDayWeather provides host) {
                    MorningBrief2027(false)
                }
            }
        }
        compose.waitForIdle()
        val before=refreshes
        compose.onNodeWithText("Bruine · 3 à 8 °C · vent 9 km/h").assertExists()
        compose.onNodeWithText(DayWeather.SOURCE_FR).assertDoesNotExist()
        compose.onNodeWithTag("brief-weather").performClick()
        compose.onNodeWithText(full).assertExists()
        compose.onNodeWithText(DayWeather.SOURCE_FR).assertExists()
        assertEquals(before,refreshes)
        assertEquals(full,state.value.lineFr)
    }

}
