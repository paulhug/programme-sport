package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.programme.ProgramSheet
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real welcome/Create/P4/Day hosts and Room. Fixture equipment is explicit, no performance fixture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 1.3f, application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class FreeCompositeCreationToDayJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val phrase = "Développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 180 s ; améliorer mon grip ; perdre du gras ; améliorer mon cardio."
    private val sportKinds = setOf("activity", "session", "test", "observation", "benchmark")
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 30_000, predicate)
    private fun tap(tag: String) {
        ready(tag) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun openDaySession() {
        ready("Day has a real proposed session") { has("today-open-session") }
        // The session is inside a horizontal pager: scroll the actual vertical page, rather
        // than asking its nearest semantic scroller to reveal a child vertically.
        repeat(25) {
            if (!compose.onNodeWithTag("today-open-session").isDisplayed()) {
                compose.onNode(hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
                    .performTouchInput { swipeUp(startY = height * .7f, endY = height * .4f, durationMillis = 500) }
            }
        }
        // The session now opens the Day page; a pager page edge can sit under the swipe, so use the button's own action.
        compose.onNodeWithTag("today-open-session").performSemanticsAction(SemanticsActions.OnClick)
    }
    private fun initialize(): AppModel {
        val model = vm()
        ready("loaded welcome") { model.state.value.loaded && has("creation-welcome") }
        compose.repositoryFixture {
            model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"),
                localAssistantEnabled = false, assistantHealthAccess = false)))
            model.pack.equipment.forEach { model.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true))) }
        }
        ready("explicit equipment loaded") { model.state.value.equipment.isNotEmpty() && model.state.value.equipment.all { it.confirmed } }
        return model
    }

    @Test fun laterOnSecondWelcomeScreenReachesDayAndCreateKeepsTheSamePrivatePhraseAcrossReturn() {
        val model = initialize()
        val before = compose.repositoryFixture { model.repo.currentKinds(sportKinds + setOf("goal", "goal_program")) }
        tap("creation-welcome-next")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("2 / 2").assertExists()
        tap("creation-welcome-later")
        ready("Day reached by actual Later action") { has("today-2027") && !has("creation-welcome") }
        tap("nav-training")
        tap("training-home-create")
        ready("one creator ready") { vm().ambitionAtelier.creationInputReady.value && has("ambition-phrase") }
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        tap("ambition-close")
        compose.activityRule.scenario.recreate()
        tap("training-home-create")
        ready("same private phrase") { vm().ambitionAtelier.presentation.value.phrase == phrase && has("ambition-phrase") }
        compose.onNodeWithTag("ambition-phrase").assertTextContains(phrase)
        assertEquals(before, compose.repositoryFixture { vm().repo.currentKinds(sportKinds + setOf("goal", "goal_program")) })
    }

    @Test fun sixAxesRemainDistinctThroughRotationAndOneExplicitAdoptionThenDayPreviewRecordsNoResult() {
        var model = initialize()
        tap("creation-welcome-next")
        tap("creation-welcome-next")
        ready("free phrase ready") { model.ambitionAtelier.creationInputReady.value && has("ambition-phrase") }
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        val beforeSport = compose.repositoryFixture { model.repo.currentKinds(sportKinds) }
        tap("ambition-confirm-understanding")
        ready("six-axis actual proposal") { !model.ambitionAtelier.busy.value && model.ambitionAtelier.presentation.value.path.canRequestAdoption }
        assertTrue(model.ambitionAtelier.clarifications.value.questions.size <= 3)
        fun assertAxes() {
            compose.onNodeWithTag("creation-program-axis-count").performScrollTo().assertTextEquals("6 axes · un seul programme proposé")
            compose.onNodeWithTag("creation-program-departure-0").performScrollTo().assertTextEquals("Départ déclaré : 60 kg")
            compose.onNodeWithTag("creation-program-target-0").performScrollTo().assertTextEquals("Cible : 140 kg")
            compose.onNodeWithTag("creation-program-departure-1").performScrollTo().assertTextEquals("Départ déclaré : 6 répétitions")
            compose.onNodeWithTag("creation-program-target-1").performScrollTo().assertTextEquals("Cible : 25 répétitions")
            compose.onNodeWithTag("creation-program-target-2").performScrollTo().assertTextEquals("Cible : 100 répétitions en 180 s")
            (3..5).forEach { index ->
                compose.onNodeWithTag("creation-program-departure-$index").performScrollTo().assertTextEquals("Départ déclaré : non renseigné")
                compose.onNodeWithTag("creation-program-target-$index").performScrollTo().assertTextEquals("Cible : améliorer cette capacité, sans valeur chiffrée")
            }
        }
        assertAxes()
        compose.activityRule.scenario.recreate()
        model = vm()
        ready("current proposal after rotation") { has("creation-program-axes") && model.ambitionAtelier.presentation.value.path.canRequestAdoption }
        assertAxes()
        assertTrue(model.state.value.goals.isEmpty())
        tap("ambition-prepare-adoption")
        ready("one P4 without writes") { model.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(model.state.value.goals.isEmpty())
        assertEquals(beforeSport, compose.repositoryFixture { model.repo.currentKinds(sportKinds) })
        val confirm = compose.onNodeWithTag("action-confirm").performScrollTo().capturedClick()
        compose.runOnIdle { confirm(); confirm() }
        ready("one adopted programme") { model.state.value.goals.size == 1 && has("ambition-detail") }
        val original = model.state.value.goals.single()
        assertEquals(phrase, original.name)
        assertNotNull(original.heldPath)
        assertTrue(model.state.value.goalPrograms.isEmpty()) // Six axes are not six duplicated journal Goals.
        val axes = ProgramSheet.read(original, LocalDate.now(ZoneOffset.UTC), model.pack.exercises, ZoneOffset.UTC).goals
        assertEquals(6, axes.size)
        assertEquals(60.0, axes.single { it.exercise == "bench" }.start!!, 0.0)
        assertEquals(listOf(140.0), axes.single { it.exercise == "bench" }.targets)
        assertEquals(6.0, axes.single { it.exercise == "pullup" }.start!!, 0.0)
        assertEquals(listOf(25.0), axes.single { it.exercise == "pullup" }.targets)
        tap("ambition-detail-back")
        tap("nav-today")
        ready("all six axes in the actual Day card") { has("today-program") }
        val inProgramme = hasAnyAncestor(hasTestTag("today-program"))
        compose.onAllNodes(hasText("• ", substring = true) and inProgramme, useUnmergedTree = true).assertCountEquals(6)
        listOf("Développé couché", "Tractions", "Pompes", "Grip (préhension)", "Composition corporelle", "Cardio").forEach { label ->
            compose.onNode(hasText("• $label", substring = true) and inProgramme, useUnmergedTree = true).assertExists()
        }
        fun dayLine(label: String) = compose.onNode(hasText("• $label", substring = true) and inProgramme,
            useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString(" ") { it.text }
        assertTrue(dayLine("Développé couché").contains("60"))
        assertFalse(dayLine("Développé couché").contains("140"))
        assertTrue(dayLine("Tractions").contains("6"))
        assertFalse(dayLine("Tractions").contains("25"))
        openDaySession()
        ready("actual Day prescription preview") { has("training-preview") }
        assertEquals(listOf(original), model.state.value.goals)
        assertEquals(beforeSport, compose.repositoryFixture { model.repo.currentKinds(sportKinds) })
        tap("training-preview-close")
        ready("return to Day") { has("today-2027") && !has("training-preview") }
        compose.activityRule.scenario.recreate()
        assertEquals(listOf(original), vm().state.value.goals)
        assertEquals(beforeSport, compose.repositoryFixture { vm().repo.currentKinds(sportKinds) })
        openDaySession()
        ready("current preview permits explicit departure") { has("training-start") }
        compose.onNodeWithTag("training-start").assertIsEnabled().performClick()
        ready("one genuine live session after explicit Start") { has("training-live") && vm().state.value.live != null }
        val started = requireNotNull(vm().state.value.live)
        assertTrue(started.actual.isEmpty())
        assertNull(started.finished)
        assertEquals(1, vm().state.value.sessions.size)
        assertEquals(listOf(original), vm().state.value.goals)
        assertEquals(beforeSport.filter { it.kind != "session" },
            compose.repositoryFixture { vm().repo.currentKinds(sportKinds - "session") })
        tap("training-minimize")
        ready("minimized on Day") { has("today-2027") }
        openDaySession()
        ready("same live session resumed") { has("training-live") }
        assertEquals(started.id, vm().state.value.live?.id)
        assertEquals(1, vm().state.value.sessions.size)
        assertTrue(vm().state.value.live!!.actual.isEmpty())
    }
}
