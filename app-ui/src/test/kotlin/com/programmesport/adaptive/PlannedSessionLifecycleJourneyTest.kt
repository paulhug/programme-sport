package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.util.ReflectionHelpers

/** Vrai SportApp, aperçu, runtime et Room : le prévu n'est jamais un deuxième réalisé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannedSessionLifecycleJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }
    private fun settled() = compose.awaitOrDump("commande engagée et rendue", 30_000) { !vm().busy.value }

    @Test fun theExactPlannedIdentitySurvivesPreviewPauseRecreationFinishRecapAndWeeklyReading() {
        val model = vm()
        val foundation = model.pack.templates.single { it.id == "foundation" }
        val warm = foundation.steps.first { it.block == Block.WARMUP }.copy(seconds = 10, rest = 0)
        val work = foundation.steps.single { it.exercise == "wall_pushup" }.copy(sets = 2, rest = 30)
        val cool = foundation.steps.last { it.block == Block.COOLDOWN }.copy(seconds = 10, rest = 0)
        val at = System.currentTimeMillis()
        val source = Activity("SYNTHETIC-planned-primary", "strength", at, "Europe/Paris", duration = 1800,
            targets = listOf(warm, work, cool), planned = mapOf(work.exercise to work.sets),
            sources = listOf(Source(Origin.MANUAL, "Programme synthétique de continuité", recordId = "planner:SYNTHETIC-programme", at = at - 1000)),
            notes = "Consigne adoptée synthétique", state = ActivityState.PLANNED)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = source.zone)))
            model.repo.put("activity", source.id, Codec.json.encodeToString(source), source.at,
                source = "manual", sourceId = "week:SYNTHETIC-primary")
        }
        compose.awaitOrDump("programme du jour canonique", 30_000) {
            model.state.value.activities.any { it == source } && has("proactive-daily-coach")
        }
        val before = compose.repositoryFixture { model.repo.backup().entries }
        tap("proactive-coach-review")
        compose.awaitOrDump("source prévue ouverte", 30_000) { has("activity-start-planned") }
        assertEquals(before, compose.repositoryFixture { model.repo.backup().entries })
        tap("activity-start-planned")
        compose.awaitOrDump("aperçu de la prescription adoptée", 30_000) { has("training-preview") }
        assertEquals(before, compose.repositoryFixture { model.repo.backup().entries })
        assertNull(model.state.value.live)
        val adopted = WeekActions.adoptedPlan(source)
        // Même date, même discipline et mêmes cibles : cette autre identité doit rester prévue.
        val sibling = source.copy(id = "SYNTHETIC-planned-sibling")
        compose.repositoryFixture { model.repo.put("activity", sibling.id, Codec.json.encodeToString(sibling), sibling.at) }
        compose.awaitOrDump("la nouvelle identité impose une relecture de l’aperçu", 30_000) { has("training-preview-stale") }
        compose.onNodeWithTag("training-start").assertIsNotEnabled()
        assertNull(model.state.value.live)
        assertEquals(source, model.state.value.activities.single { it.id == source.id })
        tap("training-preview-return")
        // La source prévue est relue explicitement, sans bénir l’ancien aperçu après cette écriture.
        compose.openProductDestination("training")
        tap("training-home-history")
        tap("activity-history-detail-${source.id}")
        tap("activity-start-planned")
        compose.awaitOrDump("aperçu relu avec les deux identités", 30_000) { has("training-preview") && !has("training-preview-stale") }
        tap("training-start")
        compose.awaitOrDump("séance prévue commencée", 30_000) { model.state.value.live?.id == source.id && has("training-live") && !model.busy.value }
        val started = requireNotNull(model.state.value.live)
        assertEquals(adopted, started.plan)
        assertTrue(started.actual.isEmpty())
        assertEquals(source.copy(state = ActivityState.STARTED), model.state.value.activities.single { it.id == source.id })
        assertEquals(sibling, model.state.value.activities.single { it.id == sibling.id })
        assertTrue(model.state.value.input(model.pack).activities.isEmpty())
        assertFalse(ActivityFacts.isIntent(model.state.value.activities.single { it.id == source.id }))
        tap("training-validate") // Seul ce geste déclare les dix secondes d'échauffement.
        compose.awaitOrDump("préparation validée", 30_000) { model.state.value.live?.actual?.size == 1 && !model.busy.value }
        tap("training-ready")
        tap("training-reps-plus")
        tap("training-effort-mode-rpe")
        tap("training-rpe-9")
        tap("training-pause"); settled()
        val paused = requireNotNull(model.state.value.live)
        assertEquals(Stage.PAUSED, paused.stage)
        assertEquals(1, paused.actual.size)
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("même pause reprise après recréation", 30_000) { has("training-resume") }
        assertEquals(paused, vm().state.value.live)
        tap("training-resume"); settled()
        compose.onNodeWithTag("training-reps-value", useUnmergedTree = true).assertTextEquals("7")
        compose.onNodeWithTag("training-validate").assertTextContains("RPE 9", substring = true)
        compose.runOnIdle { ShadowSystemClock.advanceBy(Duration.ofSeconds(2)) }
        tap("training-validate")
        compose.awaitOrDump("première série enregistrée", 30_000) { vm().state.value.live?.actual?.size == 2 && !vm().busy.value }
        val firstWork = vm().state.value.live!!.actual.last()
        assertEquals(7, firstWork.reps)
        assertEquals(work.load, firstWork.load)
        assertEquals(9.0, firstWork.rpe!!, 0.0)
        assertEquals(ActivityState.STARTED, vm().state.value.activities.single { it.id == source.id }.state)
        assertTrue(vm().state.value.input(vm().pack).activities.isEmpty())
        tap("training-ready")
        tap("training-validate")
        compose.awaitOrDump("deuxième série enregistrée", 30_000) { vm().state.value.live?.actual?.size == 3 && !vm().busy.value }
        tap("training-ready")
        tap("training-validate")
        compose.awaitOrDump("retour au calme déclaré", 30_000) { vm().state.value.live?.actual?.size == 4 && !vm().busy.value }
        tap("training-ready")
        tap("training-all-done-finish")
        val unfinished = requireNotNull(vm().state.value.live)
        assertNull(unfinished.finished)
        assertEquals(ActivityState.STARTED, vm().state.value.activities.single { it.id == source.id }.state)
        tap("training-finish-confirm")
        compose.awaitOrDump("bilan canonique", 30_000) { has("training-recap") && vm().state.value.live == null && !vm().busy.value }
        val finalModel = vm()
        val closed = finalModel.state.value.sessions.single { it.id == source.id }
        val performed = finalModel.state.value.activities.single { it.id == source.id }
        assertEquals(Stage.COMPLETE, closed.stage)
        assertEquals(ActivityState.COMPLETED, performed.state)
        assertEquals(closed.actual, performed.sets)
        assertEquals(firstWork, performed.sets.single { it.id == firstWork.id })
        assertEquals(source.targets, closed.initialPlan!!.steps)
        assertEquals(source.targets, performed.targets)
        assertTrue(performed.sources.containsAll(source.sources))
        assertEquals(source.planned, performed.planned)
        assertTrue(performed.notes!!.contains(source.notes!!))
        assertNotEquals(source.duration, performed.duration)
        assertEquals(sibling, finalModel.state.value.activities.single { it.id == sibling.id })
        assertEquals(2, finalModel.state.value.activities.size)
        assertEquals(listOf(performed), finalModel.state.value.input(finalModel.pack).activities)
        compose.onNodeWithTag("training-recap-set-${firstWork.id}").assertExists()
        compose.onNodeWithText("Fermer").performScrollTo().performClick()
        compose.openProductDestination("training")
        tap("training-home-history")
        compose.awaitOrDump("journal des deux identités", 30_000) { has("activity-history-detail-${source.id}") }
        compose.onAllNodesWithTag("activity-history-detail-${source.id}").assertCountEquals(1)
        compose.onAllNodesWithTag("activity-history-detail-${sibling.id}").assertCountEquals(1)
        tap("activity-history-detail-${source.id}")
        compose.onNodeWithTag("activity-start-planned").assertDoesNotExist()
        compose.onNodeWithTag("activity-record-set-${firstWork.id}").assertExists()
        // Une nouvelle lecture du dépôt ne crée ni activité supplémentaire ni nouveau prévu.
        val reopened = compose.repositoryFixture {
            Repository(ReflectionHelpers.getField<LocalDatabase>(finalModel.repo, "db"))
        }
        val journal = compose.repositoryFixture { Snapshot(reopened.current(), true) }
        assertEquals(performed, journal.activities.single { it.id == source.id })
        assertEquals(sibling, journal.activities.single { it.id == sibling.id })
        val zone = ZoneId.of(source.zone)
        val reviewAt = Instant.ofEpochMilli(closed.started).atZone(zone).toLocalDate()
            .with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).plusDays(1).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val review = CapabilityUi.invoke(CapabilityRequest.WeekReview, journal, finalModel.pack, reviewAt)
        assertTrue(review.message, review.succeeded)
        val weekly = (review.value as CapabilityValue.WeekReview).report
        assertEquals(1, weekly.facts.recordedActivities)
        assertEquals(performed.duration?.toDouble(), weekly.facts.knownDurationSeconds)
        assertTrue(closed.started in weekly.facts.periodFrom until weekly.facts.periodUntil)
        assertEquals(1, journal.activities.count { it.id == source.id })
        assertFalse(journal.activities.single { it.id == source.id }.state == ActivityState.PLANNED)
    }
}
