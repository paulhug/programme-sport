package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.experience.training.TrainingRecapActions
import kotlinx.serialization.encodeToString
import kotlinx.coroutines.sync.Mutex
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/** Main/Room/reducer: return to an aborted recap is not a resume or a destructive approval. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingRecapInterruptionJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Before fun before() = releaseDeviceLock()
    @After fun after() = releaseDeviceLock()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 45_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }
    private fun confirm() = compose.onNodeWithText("Supprimer", substring = false)
    private fun shownConfirmation() = compose.onAllNodesWithText("Supprimer cet entraînement ?", substring = false).fetchSemanticsNodes().isNotEmpty()
    private fun seed(): Session {
        val model = vm()
        val clock = BenchmarkClock(System.currentTimeMillis() - 120_000, 1000, "SYNTHETIC-previous-boot")
        val step = Step("work", "wall_pushup", Block.MAIN, 2, reps = 8, rest = 60, instruction = "", purpose = "")
        val start = SessionReducer.start("SYNTHETIC-aborted", Plan("SYNTHETIC-plan", "Séance interrompue", "strength", listOf(step)), clock.wall, clock)
        val result = SetResult("SYNTHETIC-result", step.id, step.exercise, step.block, 1, clock.wall + 1000, step.load, reps = 7, rir = 3)
        val rest = SessionReducer.apply(start, Action("validate", start.id, ActionKind.VALIDATE, clock.wall + 1000, clock.mono + 1000, clock.boot, result))
        val source = SessionReducer.apply(rest, Action("abort", start.id, ActionKind.ABORT, clock.wall + 2000, clock.mono + 2000, clock.boot))
        val activity = SessionReducer.activity(source, "Europe/Paris")
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("session", source.id, Codec.json.encodeToString(source))
            model.repo.put("activity", source.id, Codec.json.encodeToString(activity))
        }
        compose.awaitOrDump("séance arrêtée canonique", 30_000) { model.state.value.sessions.any { it == source } && !model.busy.value }
        return source
    }
    private fun open(source: Session) {
        compose.openProductDestination("training")
        tap("training-home-recent-${source.id}")
        compose.awaitOrDump("bilan interrompu", 45_000) { has("training-recap") }
    }
    private fun entries() = compose.repositoryFixture { vm().repo.backup().entries }

    @Test fun pauseReturnRetiresTheOldDeletionConfirmationAndANewExplicitReviewCanDelete() {
        val source = seed()
        open(source)
        tap("training-recap-delete")
        val oldDelete = confirm().capturedClick()
        val before = entries()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.runOnIdle { oldDelete() }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.awaitOrDump("ancienne confirmation retirée", 30_000) { !shownConfirmation() }
        compose.runOnIdle { oldDelete() }
        assertEquals(before, entries())
        assertEquals(source, vm().state.value.sessions.single { it.id == source.id })
        assertNull(vm().state.value.live)
        tap("training-recap-delete")
        confirm().performClick()
        compose.awaitOrDump("suppression confirmée une fois", 30_000) { vm().state.value.sessions.none { it.id == source.id } && !vm().busy.value }
        assertNull(vm().state.value.live)
    }

    @Test fun correctedSourceRefusesOldHeadsAndEpochLossRollsBackTheWholeDeleteWhileUnrelatedSyncIsAllowed() {
        val source = seed()
        val model = vm()
        val shown = compose.repositoryFixture { requireNotNull(TrainingRecapActions.heads(source.id, model.repo.current())) }
        val now = model.activeSession.runtime.clock.now()
        compose.repositoryFixture {
            assertEquals(SessionCommit.APPLIED, model.repo.act(Action("correction", source.id, ActionKind.EDIT_RESULT,
                now.wall, now.mono, now.boot, source.actual.single().copy(reps = 5), source.actual.single().id),
                expectedSessionRevision = SessionRevision.of(source)))
        }
        val corrected = compose.repositoryFixture { Snapshot(model.repo.current(), true).sessions.single { it.id == source.id } }
        val before = entries()
        assertTrue(compose.repositoryFixture { runCatching { model.repo.deleteWorkout(source.id, shown) }.isFailure })
        assertEquals(before, entries())
        val fresh = compose.repositoryFixture { requireNotNull(TrainingRecapActions.heads(source.id, model.repo.current())) }
        var checks = 0
        assertTrue(compose.repositoryFixture {
            runCatching { model.repo.deleteWorkout(source.id, fresh, verifySource = { ++checks < 2 }) }.isFailure
        })
        assertEquals(before, entries())
        compose.repositoryFixture { model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(coachMaxMinutes = 30))) }
        val receipt = compose.repositoryFixture { model.repo.deleteWorkout(source.id, fresh) }
        assertTrue(compose.repositoryFixture { Snapshot(model.repo.current(), true).sessions.none { it.id == source.id } })
        compose.repositoryFixture { model.repo.undoJournalChange(receipt) }
        val restored = compose.repositoryFixture { Snapshot(model.repo.current(), true) }
        assertEquals(corrected, restored.sessions.single { it.id == source.id })
        assertEquals(corrected.actual, restored.activities.single { it.id == source.id }.sets)
        assertEquals(Stage.ABORTED, restored.sessions.single { it.id == source.id }.stage)
        assertNull(restored.live)
        assertEquals(1, restored.activities.count { it.id == source.id })
    }

    @Test fun busyRefusalShowsAnErrorAndLeavesAFreshReviewAvailableWithoutAnyImplicitWrite() {
        val source = seed()
        open(source)
        tap("training-recap-delete")
        val oldDelete = confirm().capturedClick()
        val before = entries()
        compose.runOnIdle { vm().busy.value = true; oldDelete(); vm().busy.value = false }
        compose.awaitOrDump("refus visible et formulaire libéré", 30_000) { has("training-recap-delete-error") && !vm().busy.value }
        assertEquals(before, entries())
        assertNull(vm().state.value.live)
        tap("training-recap-delete")
        confirm().assertIsEnabled()
        compose.onNodeWithText("Annuler", substring = false).performClick()
        assertEquals(before, entries())
        assertEquals(source.actual, vm().state.value.sessions.single { it.id == source.id }.actual)
    }

    @Test fun anAcceptedDeleteMayFinishAfterNavigationWithoutClosingAnotherRecapOrResumingAnything() {
        val source = seed()
        val model = vm()
        val clock = BenchmarkClock(source.started + 500, 1000, "SYNTHETIC-other-boot")
        val otherStart = SessionReducer.start("SYNTHETIC-other", source.plan.copy(name = "Autre séance arrêtée"), clock.wall, clock)
        val other = SessionReducer.apply(otherStart, Action("other-abort", otherStart.id, ActionKind.ABORT,
            clock.wall + 100, clock.mono + 100, clock.boot))
        compose.repositoryFixture {
            model.repo.put("session", other.id, Codec.json.encodeToString(other))
            model.repo.put("activity", other.id, Codec.json.encodeToString(SessionReducer.activity(other, "Europe/Paris")))
        }
        compose.awaitOrDump("les deux bilans sont canoniques", 30_000) { model.state.value.sessions.any { it == other } }
        open(source)
        val gate = ReflectionHelpers.getField<Mutex>(model.repo, "mutex")
        compose.repositoryFixture { gate.lock() }
        try {
            tap("training-recap-delete")
            confirm().performClick()
            compose.awaitOrDump("geste accepté avant la transaction", 30_000) { model.busy.value }
            compose.onNodeWithText("Fermer", substring = false).performScrollTo().performClick()
            tap("training-home-recent-${other.id}")
            // The other recap is open; its name is also on the home card behind it.
            compose.onAllNodes(hasText(other.plan.name) and hasAnyAncestor(hasTestTag("training-recap"))).onFirst().assertExists()
        } finally { gate.unlock() }
        compose.awaitOrDump("ancienne suppression terminée", 30_000) { !model.busy.value && model.state.value.sessions.none { it.id == source.id } }
        compose.onNodeWithTag("training-recap").assertExists()
        compose.onAllNodes(hasText(other.plan.name) and hasAnyAncestor(hasTestTag("training-recap"))).onFirst().assertExists()
        assertEquals(other, model.state.value.sessions.single { it.id == other.id })
        assertTrue(other.actual.isEmpty())
        assertNull(model.state.value.live)
    }
}
