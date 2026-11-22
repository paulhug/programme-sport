package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class EnduranceReviewV2JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val now = System.currentTimeMillis()
    private val day = 86_400_000L
    private val pack = ContentPack.load()

    private fun snapshot(activities: List<Activity>) = Snapshot(activities.map { activity ->
        Entry("event-${activity.id}", activity.id, "activity", activity.at, now, activity.zone,
            Codec.json.encodeToString(Activity.serializer(), activity))
    }, true)

    @Test fun unresolvedLatestIsVisibleWithoutInventedBenchmarksAndStillOpensItsOriginalSources() {
        val at = now - day
        fun raw(id: String, distance: Double) = RawActivityObservation(id,
            Activity("run-$id", "run", at, "UTC", duration = 1500, distanceM = distance,
                sources = listOf(Source(Origin.IMPORTED, "Montre $id", "same-record", at))), receivedAt = now)
        val canonical = ActivityFusion.reconcile(listOf(raw("one", 5000.0), raw("two", 5800.0))).canonical.single()
        val previous = (6 downTo 2 step 2).map { ago -> Activity("previous-$ago", "run", now - ago * day,
            "UTC", duration = 1500, distanceM = 5000.0,
            sources = listOf(Source(Origin.MANUAL, "Journal", at = now - ago * day))) }
        val state = snapshot(previous + canonical)
        val before = state.entries.toList()
        compose.setContent { MaterialTheme { Surface { EnduranceProgressScreen(state, {}) } } }

        compose.onNodeWithTag("endurance-latest").performScrollTo()
            .assertTextEquals("Activité à relire · valeurs non comparées")
        compose.onNodeWithTag("endurance-latest-review").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("endurance-comparison").performScrollTo().assertTextEquals("Comparaison indisponible")
        compose.onNodeWithTag("endurance-volume").performScrollTo()
            .assertTextEquals("Distance connue : 15 km · durée connue : 1 h 15 min")
        compose.onNodeWithTag("endurance-volume-review").performScrollTo()
            .assertTextEquals("1 activité à relire : valeurs exclues des volumes et repères.")
        compose.onNodeWithTag("endurance-activity-review-${canonical.id}").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Voir cette activité et ses sources").onFirst().performScrollTo().performClick()
        compose.onNodeWithText("5 km · 5000 m").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Distance · Montre one").performScrollTo().assertExists()
        compose.onNodeWithTag("activity-record-diagnostic").performScrollTo().performClick()
        compose.onNodeWithText("Valeurs en conflit pour distanceM : 5000, 5800").performScrollTo().assertExists()
        compose.onNodeWithText("Fermer").performClick()
        assertEquals(before, state.entries)
        assertEquals(canonical, state.activities.single { it.id == canonical.id })
    }

    @Test fun dateOnlyRemainsUnknownAcrossSummaryEnduranceCalendarAndCapacityFacts() {
        val activity = Activity("declared-day", "run", Instant.parse("2026-10-07T00:00:00Z").toEpochMilli(),
            "UTC", distanceM = 5000.0, context = "Date déclarée ; heure inconnue",
            sources = listOf(Source(Origin.ASSISTANT, "Assistant", at = Instant.parse("2026-10-07T12:34:00Z").toEpochMilli())))
        val state = snapshot(listOf(activity))
        val screen = mutableStateOf("progress")
        compose.setContent {
            MaterialTheme { Surface {
                when (screen.value) {
                    "progress" -> Progress2027Host(pack, state, {}, {}, {}, {})
                    "endurance" -> EnduranceProgressScreen(state, {})
                    "calendar" -> Page("Calendrier") {
                        ProductActivityCalendar(state.activities, LocalDate.parse("2026-10-07"), LocalDate.parse("2026-10-07"))
                    }
                    else -> Page("Aujourd’hui") { TodayContext(state, {}, {}) }
                }
            } }
        }
        // Progrès 2027 calcule son accueil hors du fil principal : on attend la ligne de course.
        compose.waitUntil(15000) { compose.onAllNodesWithTag("progress-latest-activity-time", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("progress-latest-activity-time", useUnmergedTree = true).performScrollTo()
            .assertTextEquals("7 oct. 2026 · heure inconnue")
        compose.runOnIdle { screen.value = "endurance" }
        compose.onNodeWithTag("endurance-latest-time").performScrollTo()
            .assertTextEquals("7 oct. 2026 · heure inconnue")
        compose.onNodeWithTag("endurance-activity-time-${activity.id}").performScrollTo()
            .assertTextEquals("7 oct. 2026 · heure inconnue")
        compose.runOnIdle { screen.value = "calendar" }
        compose.onNodeWithTag("calendar-day-details").performScrollTo().performClick()
        compose.onNodeWithTag("calendar-activity-time-${activity.id}", useUnmergedTree = true).performScrollTo()
            .assertTextEquals("7 oct. 2026 · heure inconnue")
        compose.onNodeWithText("Fermer").performClick()
        compose.runOnIdle { screen.value = "today" }
        compose.onNode(hasText("7 oct. 2026 · heure inconnue", substring = true)).performScrollTo().assertExists()
        compose.onAllNodes(hasText("00:00", substring = true)).assertCountEquals(0)
        val facts = capacityFacts(state, pack, maxOf(now, activity.at))
        assertEquals("7 oct. 2026 · heure inconnue", facts.endurance.single().timeLabel)
        assertEquals(activity, state.activities.single())
    }

    @Test fun overviewAndSportDistributionCountAllActivitiesButSeparateReviewedDurationFromMissingDuration() {
        val verified = Activity("verified", "run", now - 3 * day, "UTC", duration = 1800,
            sources = listOf(Source(Origin.MANUAL, "Journal", at = now - 3 * day)))
        val review = verified.copy(id = "review", at = now - 2 * day, duration = 9000,
            reviewState = ReviewState.TO_REVIEW, conflicts = mapOf("duration" to listOf(9000.0, 1800.0)))
        val missing = verified.copy(id = "missing", at = now - day, duration = null)
        val state = snapshot(listOf(verified, review, missing))
        val before = state.entries.toList()
        val distribution = mutableStateOf(false)
        val today = mutableStateOf(false)
        val distributionActivities = mutableStateOf(state.activities)
        compose.setContent { MaterialTheme { Surface {
            if (today.value) Page("Aujourd’hui") {
                TodayContext(snapshot(listOf(review)), {}, {})
                ActivityWeekSummary(state.activities) {}
            }
            else if (distribution.value) Page("Répartition") { ProductSportDistribution(distributionActivities.value) }
            else Progress2027Host(pack, state, {}, {}, {}, {})
        } } }
        compose.waitUntil(15000) { compose.onAllNodesWithText("3 activités réalisées").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("3 activités réalisées").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("30 min").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1 activité sans durée renseignée.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("progress-volume-review").performScrollTo()
            .assertTextEquals("1 activité à relire · durées exclues du volume.")
        compose.runOnIdle { distribution.value = true }
        compose.onNodeWithText("Course").performClick()
        compose.onNodeWithText("3 activités").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("30 min renseignées").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("1 activité sans durée").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("sport-distribution-review-run", useUnmergedTree = true).performScrollTo()
            .assertTextEquals("1 activité à relire · durées exclues du volume")
        compose.onNodeWithText("180 min renseignées").assertDoesNotExist()
        compose.runOnIdle { distributionActivities.value = listOf(review) }
        compose.onNodeWithText("Volume indisponible · durées à relire").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Durée non renseignée").assertDoesNotExist()
        compose.runOnIdle { today.value = true }
        compose.onNode(hasText("données à relire", substring = true)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("3 activités réalisées").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("30 min").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("leurs durées sont exclues du volume", substring = true)).performScrollTo()
            .assertTextContains("1 ", substring = true)
        compose.onNode(hasText("activités sans durée ; elles restent dans le journal.", substring = true)).performScrollTo()
            .assertTextContains("1 ", substring = true)
        compose.onAllNodes(hasText("150 min", substring = true)).assertCountEquals(0)
        assertEquals(before, state.entries)
        assertEquals(9000L, state.activities.single { it.id == "review" }.duration)
    }
}
