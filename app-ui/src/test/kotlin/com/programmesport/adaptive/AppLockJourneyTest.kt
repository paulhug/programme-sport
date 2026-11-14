package com.programmesport.adaptive

import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34, 35, 36],
    qualifiers = "fr-rFR-w411dp-h891dp",
    application = TestSportApplication::class,
)
class AppLockJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    /**
     * Ce test active le verrou de l'appareil : c'est son sujet. La préférence qui le porte
     * survit d'un test à l'autre dans une même JVM, et `AppLockController` verrouille au
     * moindre doute — bonne politique pour un verrou, désastreuse pour les tests voisins, qui
     * démarraient alors sur « Programme Sport verrouillé ». Voir [releaseDeviceLock].
     */
    @Before fun unlockedAtStart() = releaseDeviceLock()

    @After fun unlockedAtEnd() = releaseDeviceLock()

    @Test
    fun BackgroundHidesAllSessionUiAndUnlockRestoresUnvalidatedDraft() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.waitUntil(15000) {
            compose.todaySurfaceNodes().fetchSemanticsNodes().isNotEmpty()
        }
        val plan = vm.pack.templates.first()
        val first = plan.steps.first { it.block == Block.MAIN }
        val session =
            SessionReducer.start("lock", plan, System.currentTimeMillis())
                .copy(
                    current = first.id,
                    stage = Stage.WORK,
                    done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet(),
                )
        compose.repositoryFixture { vm.repo.start(session, Decision("d", session.started, plan.id, emptyList())) }
        // Entraînement 2027 : la série se règle par − / + ; le brouillon non validé doit survivre au verrou.
        fun reps() = compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString("") { it.text }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("training-reps-value", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        val target = reps().toInt()
        compose.onNodeWithTag("training-reps-plus").performScrollTo().performClick()
        val draft = reps()
        assertEquals((target + 1).toString(), draft)
        val controller = ViewModelProvider(compose.activity)[AppLockModel::class.java].controller
        compose.runOnIdle { controller.success(controller.begin(LockAction.ENABLE)!!) }
        compose.waitForIdle()
        assertTrue(
            compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        )
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("Programme Sport verrouillé").assertExists()
        compose.onAllNodesWithTag("training-reps-value", useUnmergedTree = true).assertCountEquals(0)
        compose.runOnIdle { controller.success(controller.begin(LockAction.UNLOCK)!!) }
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("training-reps-value", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(draft, reps())
        assertEquals(session, compose.repositoryFixture { Snapshot(vm.repo.current(), true).live })
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Programme Sport verrouillé").assertExists()
    }
}
