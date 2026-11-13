package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c5.D37PracticeDeclaration
import com.programmesport.chemin.c5.D37PracticeMarkers
import com.programmesport.chemin.c6.PathPlacement
import com.programmesport.experience.actions.ActionPhase
import java.time.*
import java.util.UUID
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Actual Main gestures and disk Room. Synthetic fixture only; not physical Android or process-death proof. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class D37MainPracticeJourneyTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val sports = setOf("activity", "raw_activity", "test", "observation", "benchmark", "session", "pain")

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)
    private fun visible(matcher: SemanticsMatcher, body: String? = null): SemanticsNodeInteraction {
        val target = compose.onNode(matcher)
        // Fixed controls above a scroll view have no scroll ancestor; never ask them to scroll.
        if (compose.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty())
            target.performScrollTo()
        if (body != null && has(body)) {
            val container = compose.onNodeWithTag(body)
            val bounds = container.fetchSemanticsNode().boundsInRoot
            if (target.fetchSemanticsNode().boundsInRoot.center.y > bounds.top + bounds.height * .65f)
                container.performTouchInput { swipeUp(startY = height * .65f, endY = height * .35f, durationMillis = 500) }
        }
        return target.assertIsDisplayed()
    }
    private fun tap(tag: String, body: String? = null) = visible(hasTestTag(tag), body).performTouchInput { click() }
    private fun confirm(body: String) = visible(hasTestTag("action-confirm") and hasAnyAncestor(hasTestTag(body)), body)
        .assertIsEnabled().performTouchInput { click() }
    private fun type(tag: String, text: String, body: String) = visible(hasTestTag(tag), body).performTextReplacement(text)

    @Test fun mainChoosesNightConditionsThenExplicitC7AndP4PlaceOneActivityWhichUndoAndReopenKeepConsistent() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        await("Main initialization completed before loading a closed historical fixture") { vm.state.value.loaded && !vm.busy.value }
        val now = System.currentTimeMillis()
        val zone = ZoneId.of("UTC")
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val phrase = "Je veux courir 10 km sur route en moins de 50 minutes et réussir un trail de nuit."
        val fixtureApp = compose.activity.applicationContext
        val seeded = compose.repositoryFixture {
            val app = fixtureApp
            val seedName = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
            val seedDb = Room.databaseBuilder(app, LocalDatabase::class.java, seedName).build()
            try {
                val seed = Repository(seedDb)
                // Ten minutes is the valid daily minimum, insufficient for this whole prescribed easy outing.
                // The actual C4 must choose a future civil day; no forbidden zero budget or date override.
                seed.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = zone.id,
                    weeklyMinutes = (1..7).associateWith { if (it == today.dayOfWeek.value) 10 else 180 },
                    windows = listOf("00:00", "23:59"), assistantHealthAccess = false)), now)
                d37SyntheticRunningReference(seed, vm.pack, now - 2 * 86_400_000L)
                val easy = Activity("SYNTHETIC-main-d37-easy", "run", now - 4 * 86_400_000L, zone.id, duration = 2700,
                    distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = now - 4 * 86_400_000L)))
                seed.put("activity", easy.id, Codec.json.encodeToString(easy), easy.at)
                val project = CheminProjector.project(AmbitionUnderstanding.understand(phrase), seed.ambitionFacts(vm.pack))
                val adoption = seed.prepareAmbition(project, 0, vm.pack)
                val gateway = AssistantGateway()
                val id = seed.confirmAmbition(adoption, gateway, gateway.approveReviewed(adoption.request, false), vm.pack).entity
                val backup = seed.backup()
                assertTrue(Journal.validate(backup.entries).isEmpty())
                id to backup
            } finally { seedDb.close(); app.deleteDatabase(seedName) }
        }
        // Main sees only closed benchmark heads, never historical synthetic live-clock transitions.
        restoreOwner.attach((fixtureApp as AmbitionPlacementJourneyApplication).restoreFixtureDatabase)
        compose.repositoryFixture { vm.repo.reset(); vm.repo.restore(seeded.second) }
        val goalId = seeded.first
        await("Main has the actual adopted ambition") { vm.state.value.loaded && vm.state.value.goals.any { it.id == goalId } && has("nav-today") }
        val sportsBefore = compose.repositoryFixture { vm.repo.currentKinds(sports) }
        val initialGoal = compose.repositoryFixture { vm.repo.readAmbitionPath(goalId, vm.pack).goal }
        assertNotNull(initialGoal.heldPath)
        assertNull(initialGoal.ambitionConfiguration)

        compose.openProductDestination("programs")
        tap("ambition-goal-$goalId")
        await("canonical C6 page") { vm.ambitionPage.value?.goal?.id == goalId && vm.ambitionPage.value?.isCurrent == true && has("ambition-detail") }
        val base = requireNotNull(vm.ambitionPage.value).path.sessions.first {
            it.candidate.plan.id.startsWith("custom-running-easy-")
        }.candidate
        val day = LocalDate.parse(requireNotNull(base.envelope).civilDay)
        assertTrue("The fixture must provide a genuinely future C4 day", day.isAfter(LocalDate.now(zone)))
        val time = LocalTime.of(20, 17)
        val requestedAt = day.atTime(time).atZone(zone).toInstant().toEpochMilli()
        assertTrue(requestedAt > System.currentTimeMillis())
        compose.openAmbitionProgramDetails()
        tap("ambition-detail-place-${base.id}", "ambition-detail")
        await("actual practice entry on the placement sheet") { has("ambition-practice-open") && vm.ambitionPlacement.state.value.candidate?.id == base.id }
        tap("ambition-practice-open")
        await("existing P4 clock reused for practice") { has("ambition-placement") && vm.ambitionPractice.state.value.candidate?.id == base.id }
        tap("ambition-placement-confirm-date", "ambition-placement")
        type("ambition-placement-time", time.toString(), "ambition-placement")
        tap("ambition-placement-prepare", "ambition-placement")
        await("chosen clock accepted without writing") { vm.ambitionPractice.state.value.clockResult is PathPlacement.Result.Ready && has("d37-practice-flow") }
        assertEquals(sportsBefore, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        visible(hasText("Répéter de nuit") and hasClickAction(), "d37-practice-flow").performTouchInput { click() }
        await("night checklist shown") { has("d37-night-checklist") }
        type("d37-night-route", "SYNTHETIC-known-main-loop", "d37-practice-flow")
        tap("d37-night-date-$day", "d37-practice-flow")
        for (index in 0..3) tap("d37-night-check-$index", "d37-practice-flow")
        tap("d37-night-fatigue-unknown", "d37-practice-flow")
        tap("d37-night-choose", "d37-practice-flow")
        await("conditions P4 prepared with no canonical mutation") { vm.ambitionPractice.state.value.action?.phase == ActionPhase.PREPARED && has("d37-practice-review") }
        assertEquals(initialGoal, compose.repositoryFixture { vm.repo.readAmbitionPath(goalId, vm.pack).goal })
        assertEquals(sportsBefore, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        confirm("d37-practice-review")
        await("actual conditions saved and canonical page reopened") {
            vm.ambitionPage.value?.goal?.id == goalId && vm.ambitionPage.value?.goal?.ambitionConfiguration != null &&
                has("ambition-detail") && !has("d37-practice-flow") && !has("ambition-placement")
        }
        val configured = compose.repositoryFixture { vm.repo.readAmbitionPath(goalId, vm.pack).goal }
        val choice = requireNotNull(configured.ambitionConfiguration).choices.single { D37PracticeDeclaration.validChoice(it) }
        assertEquals(requestedAt.toString(), choice.conditions["start_at"])
        assertEquals(initialGoal.heldPath, configured.heldPath) // Saving conditions is not adopting a new path.
        assertEquals(sportsBefore, compose.repositoryFixture { vm.repo.currentKinds(sports) })

        compose.openAmbitionProgramDetails()
        tap("ambition-detail-review-path", "ambition-detail")
        await("explicit C7 comparison") { !vm.ambitionRevision.busy.value && has("ambition-revision") }
        tap("ambition-revision-prepare-adopt", "ambition-revision")
        await("C7 adoption P4 prepared or explicit refusal") {
            vm.ambitionRevision.action.value?.phase == ActionPhase.PREPARED || vm.ambitionRevision.errorFr.value != null
        }
        assertEquals(vm.ambitionRevision.errorFr.value, ActionPhase.PREPARED, vm.ambitionRevision.action.value?.phase)
        assertEquals(configured, compose.repositoryFixture { vm.repo.readAmbitionPath(goalId, vm.pack).goal })
        confirm("ambition-revision")
        await("new night path adopted explicitly") {
            val adopted = vm.ambitionPage.value?.goal?.heldPath
            adopted != null && !has("ambition-revision") && vm.ambitionPage.value?.isCurrent == true &&
                adopted.lastDecision.id != initialGoal.heldPath?.lastDecision?.id
        }
        val held = requireNotNull(vm.ambitionPage.value?.goal?.heldPath)
        val fresh = requireNotNull(vm.ambitionPage.value).path.sessions.single { session -> session.candidate.plan.steps.any {
            D37PracticeMarkers.read(it.id)?.kind == D37PracticeMarkers.Kind.NIGHT_REHEARSAL
        } }.candidate
        assertEquals(day.toString(), fresh.envelope?.civilDay)
        compose.openAmbitionProgramDetails()
        tap("ambition-detail-place-${fresh.id}", "ambition-detail")
        await("fresh night placement sheet") { has("ambition-placement") && vm.ambitionPlacement.state.value.candidate == fresh }
        tap("ambition-placement-preview", "ambition-placement")
        await("practice preview stays documentary before placement") { has("ambition-revision-preview") }
        compose.onNodeWithTag("training-preview").assertDoesNotExist()
        compose.onAllNodesWithText("Commencer", substring = false).assertCountEquals(0)
        assertEquals(sportsBefore, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        tap("ambition-revision-preview-close")
        tap("ambition-placement-confirm-date", "ambition-placement")
        type("ambition-placement-time", time.toString(), "ambition-placement")
        tap("ambition-placement-prepare", "ambition-placement")
        await("fresh placement P4 prepared") { vm.ambitionPlacement.state.value.action?.phase == ActionPhase.PREPARED && vm.ambitionPlacement.state.value.reviewCurrent }
        assertEquals(sportsBefore, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        confirm("ambition-placement-action")
        await("one PLANNED activity after the actual placement gesture") {
            !has("ambition-placement") && vm.state.value.activities.count { it.state == ActivityState.PLANNED } == 1
        }
        val planned = vm.state.value.activities.single { it.state == ActivityState.PLANNED }
        assertEquals(requestedAt, planned.at)
        assertEquals(fresh.plan.steps, planned.targets)
        assertTrue(planned.sets.isEmpty())
        val head = compose.repositoryFixture { vm.repo.currentKinds(setOf("activity")).single { it.entity == planned.id } }
        assertNotNull(vm.journalUndo.value)
        // Exercise the real eight-second receipt immediately; no wait or direct undo callback.
        visible(hasText("Annuler") and hasClickAction()).performTouchInput { click() }
        await("actual Undo removes only that planned occurrence") { vm.state.value.activities.none { it.id == planned.id } }
        assertEquals(sportsBefore, compose.repositoryFixture { vm.repo.currentKinds(sports) })
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val reopened = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val restored = compose.repositoryFixture { Repository(reopened).readAmbitionPath(goalId, vm.pack) }
            assertEquals(held, restored.goal.heldPath)
            assertEquals(configured.ambitionConfiguration, restored.goal.ambitionConfiguration)
            val entries = compose.repositoryFixture { Repository(reopened).backup().entries }
            val tombstone = entries.last { it.kind == "activity" && it.entity == planned.id }
            assertTrue(tombstone.deleted)
            assertEquals(head.id, tombstone.supersedes)
            assertFalse(compose.repositoryFixture { Repository(reopened).currentKinds(setOf("activity")) }.any { it.entity == planned.id })
        } finally { reopened.close() }
    }
}
