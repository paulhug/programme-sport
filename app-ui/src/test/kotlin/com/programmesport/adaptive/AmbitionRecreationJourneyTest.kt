package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption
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

/** Actual Main/P4 gestures and synthetic disk Room; no personal database or process-death claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionRecreationJourneyTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val businessKinds = setOf("goal", "activity", "raw_activity", "test", "observation", "benchmark", "session", "pain")

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)
    private fun visible(matcher: SemanticsMatcher, body: String? = null): SemanticsNodeInteraction {
        val node = compose.onNode(matcher)
        if (compose.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty())
            node.performScrollTo()
        if (body != null && has(body)) {
            val container = compose.onNodeWithTag(body)
            val bounds = container.fetchSemanticsNode().boundsInRoot
            if (node.fetchSemanticsNode().boundsInRoot.center.y > bounds.top + bounds.height * .65f)
                container.performTouchInput { swipeUp(startY = height * .65f, endY = height * .35f, durationMillis = 500) }
        }
        return node.performScrollTo().assertIsDisplayed()
    }
    private fun tap(tag: String, body: String? = null) = visible(hasTestTag(tag), body).performTouchInput { click() }

    @Test fun explicitReturnAfterRealP4AdoptionSurvivesMainRecreationAndTheAmbitionStillOpensVoluntarily() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        await("Main initialized before restoring a closed historical fixture") { vm.state.value.loaded && !vm.busy.value }
        val now = System.currentTimeMillis()
        val app = compose.activity.applicationContext
        val fixture = compose.repositoryFixture {
            // This closed historical fixture already lives in the method's private sandbox.
            // Keep its native SQLite filename short, distinct from Main's s.db.
            val name = "r.db"
            val db = Room.databaseBuilder(app, LocalDatabase::class.java, name).build()
            try {
                val seed = Repository(db)
                seed.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390,
                    timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 },
                    windows = listOf("00:00", "23:59"), assistantHealthAccess = false)), now)
                d37SyntheticRunningReference(seed, vm.pack, now - 2 * 86_400_000L)
                val easy = Activity("SYNTHETIC-recreation-easy", "run", now - 4 * 86_400_000L, "UTC", duration = 2700,
                    distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = now - 4 * 86_400_000L)))
                seed.put("activity", easy.id, Codec.json.encodeToString(easy), easy.at)
                seed.backup().also { assertTrue(Journal.validate(it.entries).isEmpty()) }
            } finally { db.close(); app.deleteDatabase(name) }
        }
        restoreOwner.attach((app as AmbitionPlacementJourneyApplication).restoreFixtureDatabase)
        compose.repositoryFixture { vm.repo.reset(); vm.repo.restore(fixture) }
        await("closed fixture loaded without an adopted goal") {
            vm.state.value.loaded && vm.state.value.activities.any { it.id == "SYNTHETIC-recreation-easy" } && has("nav-today")
        }
        val before = compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind in businessKinds } }
        assertTrue(vm.state.value.goals.isEmpty())
        val phrase = "Je veux courir 10 km sur route en moins de 50 minutes."
        compose.openProductDestination("programs")
        tap("ambition-new")
        visible(hasTestTag("ambition-phrase"), "ambition-atelier").performTextReplacement(phrase)
        tap("ambition-confirm-understanding", "ambition-atelier")
        await("fresh C4 project from the actual Atelier phrase") { vm.ambitionAtelier.presentation.value.path.canRequestAdoption }
        if (has("ambition-step-path")) tap("ambition-step-path", "ambition-atelier")
        tap("ambition-prepare-adoption", "ambition-atelier")
        await("real C6 P4 prepared without writing") { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind in businessKinds } })
        visible(hasTestTag("action-confirm") and hasAnyAncestor(hasTestTag("ambition-atelier")), "ambition-atelier")
            .assertIsEnabled().performTouchInput { click() }
        await("real P4 adopts one canonical goal and opens its current page") {
            vm.state.value.goals.size == 1 && vm.ambitionPage.value?.isCurrent == true && has("ambition-detail") && !has("ambition-atelier")
        }
        val goal = vm.state.value.goals.single()
        assertTrue(AmbitionAdoption.isAmbition(goal))
        assertEquals(phrase, goal.name)
        assertNotNull(goal.heldPath)
        val adopted = compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind in businessKinds } }
        // The atomic initial adoption records its real first event, then the held path referencing it.
        val revisions = adopted.filter { it.kind == "goal" }
        assertEquals("One ambition with its initial reference and held path", 2, revisions.size)
        assertEquals(listOf(goal.id), revisions.map { it.entity }.distinct())
        assertEquals(revisions.first().id, revisions.last().supersedes)
        assertNull(Codec.json.decodeFromString<Goal>(revisions.first().payload).heldPath)
        assertEquals(goal, Codec.json.decodeFromString<Goal>(revisions.last().payload))
        assertEquals(before, adopted.filterNot { it.kind == "goal" })

        tap("ambition-detail-back", "ambition-detail")
        await("explicit return reaches the Ambitions product destination") { has("ambition-goal-${goal.id}") && !has("ambition-detail") }
        compose.activityRule.scenario.recreate()
        assertSame("Configuration recreation retains the actual controller with its adoption event", vm,
            ViewModelProvider(compose.activity)[AppModel::class.java])
        // Idle alone does not await Main's restored destination read. Accept either outcome here,
        // then assert the user's explicit destination; waiting only for the hub would hide replay.
        await("restored Main renders either the product destination or a replayed ambition") {
            !vm.ambitionPageReading.value && (has("ambition-detail") || has("ambition-goal-${goal.id}"))
        }
        compose.waitForIdle()
        assertEquals(adopted, compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind in businessKinds } })
        assertEquals(listOf(goal), vm.state.value.goals)
        compose.onNodeWithTag("ambition-detail").assertDoesNotExist()
        compose.onNodeWithTag("ambition-goal-${goal.id}").assertExists()
        compose.onNodeWithTag("ambition-resume-draft").assertDoesNotExist()

        tap("ambition-goal-${goal.id}")
        await("voluntary reopening still reads the same canonical ambition") {
            has("ambition-detail") && vm.ambitionPage.value?.isCurrent == true && vm.ambitionPage.value?.goal == goal
        }
        assertEquals(adopted, compose.repositoryFixture { vm.repo.backup().entries.filter { it.kind in businessKinds } })
    }
}
