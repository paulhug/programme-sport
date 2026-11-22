package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.actions.ActionPhase
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import javax.crypto.KeyGenerator
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Synthetic disk-backed journal and software key; neither hardware encryption nor process death is qualified here. */
class AmbitionPlacementJourneyApplication : TestSportApplication() {
    // The synthetic application lives in an isolated Robolectric directory for each method.
    // A short name also keeps native SQLite WAL/journal paths below Windows MAX_PATH.
    val databaseName = "s.db"
    private val draftKey by lazy { KeyGenerator.getInstance("AES").apply { init(256) }.generateKey() }
    lateinit var restoreFixtureDatabase: LocalDatabase
        private set
    override fun createDatabase(): LocalDatabase = Room.databaseBuilder(this, LocalDatabase::class.java, databaseName).build()
        .also { restoreFixtureDatabase = it }
    internal override fun createAmbitionDraftPersistence(): AmbitionDraftPersistence = EncryptedAmbitionDraftStore(this) { draftKey }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionPlacementApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun realApplicationPlacesOneChosenPrescriptionThroughP4ReopensItAndUndoesIt() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val phrase = "Je veux courir 10 km sur route en moins de 50 minutes."
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            val p = vm.pack.tests.single { it.id == "run_10k" }
            val test = TestResult("SYNTHETIC-run-10k", p.id, 3600.0, now - 2 * 86_400_000L, true, true,
                context = "standardized", version = p.version, attempt = "SYNTHETIC-run-10k",
                conditions = BenchmarkConditions("route mesurée", warmupDose = 1,
                    course = BenchmarkCourse("road", true, true, 300, 390)), seconds = 3600.0,
                distanceM = 10000.0, lowerIsBetter = true)
            vm.repo.put("test", test.id, Codec.json.encodeToString(test), test.at)
            val easy = Activity("SYNTHETIC-easy-run", "run", now - 4 * 86_400_000L, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = now - 4 * 86_400_000L)))
            vm.repo.put("activity", easy.id, Codec.json.encodeToString(easy), easy.at)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
        }
        compose.awaitOrDump("application ready", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("fresh course project", 20_000) { vm.ambitionAtelier.presentation.value.path.canRequestAdoption }
        compose.openAmbitionCreationDetails()
        compose.openAmbitionPathIfPresent()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("goal adoption P4", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("canonical ambition page", 20_000) {
            vm.ambitionPage.value?.isCurrent == true && compose.onAllNodesWithTag("ambition-detail").fetchSemanticsNodes().isNotEmpty()
        }
        val goal = vm.state.value.goals.single()
        assertTrue(AmbitionAdoption.isAmbition(goal))
        assertTrue(vm.state.value.activities.none { it.state == ActivityState.PLANNED })
        val page = requireNotNull(vm.ambitionPage.value)
        assertTrue("The canonical 10K capsule must expose a C4 candidate: ${page.path.reasonsFr}; ${page.path.limitsFr}; ${page.path.unknownsFr}",
            page.path.sessions.isNotEmpty())
        // Make the initial UI choice on a genuine future day, including when this runs after 23:00.
        val selected = requireNotNull(page.path.sessions.firstOrNull { session ->
            session.candidate.envelope?.let { envelope ->
                LocalDate.parse(envelope.civilDay).isAfter(LocalDate.now(ZoneId.of(envelope.zoneId)))
            } == true
        }?.candidate) { "The actual path must expose a proposed future civil day for placement." }
        val envelope = requireNotNull(selected.envelope)
        val chosenTime = LocalTime.of(10, 17)
        val expectedAt = LocalDate.parse(envelope.civilDay).atTime(chosenTime).atZone(ZoneId.of(envelope.zoneId)).toInstant().toEpochMilli()
        assertTrue("The chosen time must be future in the selected proposal's zone", expectedAt > System.currentTimeMillis())
        println("PLACEMENT_JOURNEY selected_future day=${envelope.civilDay} zone=${envelope.zoneId} time=$chosenTime")
        val targets = Codec.json.encodeToString(selected.plan.steps)
        compose.openAmbitionProgramDetails()
        compose.awaitOrDump("proposed session rendered", 20_000) {
            compose.onAllNodesWithTag("ambition-detail-session-${selected.id}").fetchSemanticsNodes().isNotEmpty()
        }
        // The page re-reads its first references once after opening its details; click the settled node.
        compose.waitForIdle()
        compose.awaitOrDump("program values read", 20_000) {
            compose.onAllNodesWithText("Lecture des valeurs actuelles du programme", substring = true).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("ambition-detail-session-${selected.id}").performScrollTo().performClick()
        compose.onNodeWithTag("training-preview").assertExists()
        assertNull(vm.ambitionPlacement.state.value.candidate)
        assertTrue(vm.state.value.activities.none { it.state == ActivityState.PLANNED })
        compose.onNodeWithTag("training-preview-close").performClick()
        compose.openAmbitionProgramDetails()
        compose.onNodeWithTag("ambition-detail-place-${selected.id}").performScrollTo().performClick()
        compose.awaitOrDump("explicit placement sheet", 20_000) {
            vm.ambitionPlacement.state.value.candidate != null && compose.onAllNodesWithTag("ambition-placement").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(selected, vm.ambitionPlacement.state.value.candidate)
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-placement-preview").performScrollTo().performClick()
        compose.onNodeWithTag("training-preview").assertExists()
        assertEquals(selected.plan, vm.ambitionPlacement.state.value.candidate!!.plan)
        compose.onNodeWithTag("training-preview-close").performClick()
        compose.onNodeWithTag("ambition-placement-confirm-date").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().performTextReplacement(chosenTime.toString())
        val beforePlacement = compose.repositoryFixture { vm.repo.current() }
        compose.onNodeWithTag("ambition-placement-prepare").performScrollTo().performClick()
        compose.awaitOrDump("one placement reviewed without write", 20_000) { vm.ambitionPlacement.state.value.reviewCurrent }
        assertEquals(beforePlacement, compose.repositoryFixture { vm.repo.current() })
        assertTrue(vm.state.value.activities.none { it.state == ActivityState.PLANNED })
        compose.onNode(hasText("La séance reste exactement celle proposée.", substring = false) and
            hasAnyAncestor(hasTestTag("ambition-placement-action")), useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("action-confirm").performScrollTo().assertIsEnabled().performClick()
        compose.awaitOrDump("one canonical planned activity and sheet closed", 20_000) {
            vm.state.value.activities.count { it.state == ActivityState.PLANNED } == 1 &&
                compose.onAllNodesWithTag("ambition-placement").fetchSemanticsNodes().isEmpty()
        }
        val planned = vm.state.value.activities.single { it.state == ActivityState.PLANNED }
        assertEquals(expectedAt, planned.at)
        assertEquals(targets, Codec.json.encodeToString(planned.targets))
        assertTrue(planned.sets.isEmpty())
        assertNotNull(vm.journalUndo.value)
        val plannedHead = compose.repositoryFixture { vm.repo.current().single { it.kind == "activity" && it.entity == planned.id } }
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val reopened = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val reloaded = compose.repositoryFixture { Repository(reopened).currentKinds(setOf("activity"))
                .map { Codec.json.decodeFromString<Activity>(it.payload) } }
            assertEquals(planned, reloaded.single { it.state == ActivityState.PLANNED })
        } finally { reopened.close() }
        compose.onNodeWithText("Annuler", substring = false).performClick()
        compose.awaitOrDump("canonical placement undone", 20_000) { vm.state.value.activities.none { it.state == ActivityState.PLANNED } }
        val afterUndo = compose.repositoryFixture { vm.repo.backup().entries }
        val tombstone = afterUndo.last { it.kind == "activity" && it.entity == planned.id }
        assertTrue(tombstone.deleted)
        assertEquals(plannedHead.id, tombstone.supersedes)
        assertEquals(beforePlacement, compose.repositoryFixture { vm.repo.current() })
        assertEquals(goal, vm.state.value.goals.single())
    }
}
