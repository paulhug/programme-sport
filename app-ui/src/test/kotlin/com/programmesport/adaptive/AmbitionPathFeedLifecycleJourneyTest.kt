package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionPathFeedLifecycleJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun aRestrictionExpiresInTheForegroundAndIsRereadOnResumeWithoutAnyJournalWrite() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        // Today commits its daily/weekly references asynchronously. Its rendered title
        // acknowledges both commits; dashboard.loaded alone excludes those metadata heads.
        compose.awaitTodayAfterOptionalWelcome() // the optional first-visit welcome precedes Today on an empty journal
        compose.awaitOrDump("Main loaded and editorial references committed", 20_000) {
            vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithTag("today-week-title").fetchSemanticsNodes().isNotEmpty()
        }
        val goal = compose.repositoryFixture {
            val now = System.currentTimeMillis()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390, timeZoneId = "UTC",
                weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("00:00", "23:59"))), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            val p = vm.pack.tests.single { it.id == "run_10k" }
            val t = TestResult("SYNTHETIC-lifecycle-test", p.id, 3600.0, now - 2 * 86_400_000L, true, true,
                context = "standardized", version = p.version, attempt = "SYNTHETIC-lifecycle-test",
                conditions = BenchmarkConditions("route mesurée", warmupDose = 1, course = BenchmarkCourse("road", true, true, 300, 390)),
                seconds = 3600.0, distanceM = 10000.0, lowerIsBetter = true)
            vm.repo.put("test", t.id, Codec.json.encodeToString(t), t.at)
            vm.repo.saveActivity(Activity("SYNTHETIC-lifecycle-run", "run", now - 4 * 86_400_000L, "UTC", duration = 2700,
                distanceM = 6000.0, rpe = 4.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · réalisé", at = now - 4 * 86_400_000L))))
            val project = CheminProjector.project(AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes."), vm.repo.ambitionFacts(vm.pack))
            val review = vm.repo.prepareAmbition(project, 0, vm.pack)
            val gateway = AssistantGateway()
            val receipt = vm.repo.confirmAmbition(review, gateway, gateway.approveReviewed(review.request, false), vm.pack)
            vm.repo.readAmbitionPath(receipt.entity, vm.pack).goal
        }
        compose.onNodeWithTag("nav-today").performClick()
        compose.onNodeWithTag("space-tab-today").performClick()
        fun suspended() = vm.ambitionPathFeedRead.value.let { !it.loading && it.scene.notices.any { notice -> notice.goalId == goal.id && notice.safetyHold } }
        fun expired() = vm.ambitionPathFeedRead.value.let { !it.loading && it.scene.notices.none { notice -> notice.goalId == goal.id && notice.safetyHold } }
        fun pain(id: String, milliseconds: Long): Pain {
            val now = System.currentTimeMillis()
            return Pain(id, "knee", "left", 4, now, "SYNTHETIC · déclaré", setOf("no_run"), until = now + milliseconds)
        }
        val active = pain("SYNTHETIC-foreground-expiry", 7000)
        compose.repositoryFixture { vm.repo.put("pain", active.id, Codec.json.encodeToString(active), active.at) }
        compose.awaitOrDump("actual suspension visible", 5000) { suspended() && compose.onAllNodesWithTag("path-notice-${goal.id}").fetchSemanticsNodes().isNotEmpty() }
        val beforeExpiry = compose.repositoryFixture { vm.repo.backup().entries }
        val events = vm.ambitionPathFeedRead.value.scene.events
        compose.awaitOrDump("real until refresh without journal emission", 15_000) { System.currentTimeMillis() >= active.until!! && expired() }
        compose.onNodeWithTag("path-notice-${goal.id}").assertDoesNotExist()
        assertEquals(beforeExpiry, compose.repositoryFixture { vm.repo.backup().entries })
        assertEquals(events, vm.ambitionPathFeedRead.value.scene.events)

        val background = pain("SYNTHETIC-resume-expiry", 7000)
        compose.repositoryFixture { vm.repo.put("pain", background.id, Codec.json.encodeToString(background), background.at) }
        compose.awaitOrDump("second suspension before leaving", 5000) { suspended() }
        val beforeBackground = compose.repositoryFixture { vm.repo.backup().entries }
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        // A real wall-clock restriction expires while the activity is stopped; there is no write or fake tick.
        Thread.sleep((background.until!! - System.currentTimeMillis() + 200).coerceAtLeast(1))
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.awaitOrDump("foreground rereads unchanged canonical heads", 15_000) { expired() }
        assertEquals(beforeBackground, compose.repositoryFixture { vm.repo.backup().entries })
        assertEquals(events, vm.ambitionPathFeedRead.value.scene.events)
        assertEquals("active", compose.repositoryFixture { Codec.json.decodeFromString<Pain>(vm.repo.current().single { it.kind == "pain" && it.entity == background.id }.payload).status })
    }
}
