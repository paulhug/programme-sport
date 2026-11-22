package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class ActivityTimestampJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val midnight = Instant.parse("2026-10-07T00:00:00Z").toEpochMilli()
    private val sourceAt = Instant.parse("2026-10-07T12:34:00Z").toEpochMilli()
    private val dateOnly = Activity("declared-day", "run", midnight, "UTC", distanceM = 5000.0,
        context = "Date déclarée ; heure inconnue",
        sources = listOf(Source(Origin.ASSISTANT, "Assistant", at = sourceAt)))
    private val exactMidnight = dateOnly.copy(id = "timed-midnight", context = "normal")

    @Test fun dateOnlyContextPreservesItsSourceDayAndAnActualMidnightRemainsKnown() {
        assertEquals("7 oct. 2026 · heure inconnue", activityDateLabel(dateOnly))
        assertEquals("7 oct. 2026 · 00:00", activityDateLabel(exactMidnight))
        val paris = dateOnly.copy(at = Instant.parse("2026-10-06T22:00:00Z").toEpochMilli(), zone = "Europe/Paris")
        assertEquals("7 oct. 2026 · heure inconnue", activityDateLabel(paris))
        assertEquals(midnight, dateOnly.at)
        assertEquals(sourceAt, dateOnly.sources.single().at)
        assertEquals(Origin.ASSISTANT, dateOnly.sources.single().origin)
    }

    @Test fun journalShowsUnknownHourOnlyWhenDeclaredUnknownAndKeepsExactMidnight() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val activities = listOf(dateOnly, exactMidnight)
        val entries = activities.map { item -> Entry("event-${item.id}", item.id, "activity", item.at, sourceAt,
            "UTC", Codec.json.encodeToString(Activity.serializer(), item)) }
        val state = Snapshot(entries, true)
        compose.activity.setContent { MaterialTheme { Surface { HistoryScreen(state, vm, {}, {}, {}) } } }
        compose.onNodeWithTag("activity-history-time-declared-day", useUnmergedTree = true).performScrollTo()
            .assertTextEquals("7 oct. 2026 · heure inconnue")
        compose.onNodeWithTag("activity-history-time-timed-midnight", useUnmergedTree = true).performScrollTo()
            .assertTextEquals("7 oct. 2026 · 00:00")
        assertEquals(entries, state.entries)
        assertEquals(midnight, state.activities.single { it.id == dateOnly.id }.at)
    }

    @Test fun activityDetailSeparatesUnknownActivityHourFromKnownSourceTimestamp() {
        compose.activity.setContent { MaterialTheme { ActivityRecordDetails(dateOnly, ContentPack.load()) {} } }
        compose.onNodeWithTag("activity-record-time").assertTextEquals("7 oct. 2026 · heure inconnue")
        compose.onAllNodes(hasText("00:00", substring = true)).assertCountEquals(0)
        compose.onNodeWithText("Déclaré via l’Assistant").performScrollTo().assertExists()
        val sourceHour = Instant.ofEpochMilli(sourceAt).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT))
        compose.onNode(hasText("Datation de la source :", substring = true)).performScrollTo()
            .assertTextContains(sourceHour, substring = true)
        assertEquals(midnight, dateOnly.at)
        assertEquals(sourceAt, dateOnly.sources.single().at)
        assertEquals(Instant.parse("2026-10-07T12:34:00Z"), Instant.ofEpochMilli(dateOnly.sources.single().at))
        assertEquals("UTC", dateOnly.zone)
    }

    @Test fun conflictedJournalActivityOpensItsReadOnlyCanonicalSourcesAndKeepsAllFacts() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val supplier = Source(Origin.IMPORTED, "Montre", "provider-record", sourceAt)
        val activity = dateOnly.copy(reviewState = ReviewState.TO_REVIEW,
            fieldSources = mapOf("distanceM" to supplier), conflicts = mapOf("distanceM" to listOf(5000.0, 5200.0)))
        val entry = Entry("event-conflict", activity.id, "activity", activity.at, sourceAt, "UTC",
            Codec.json.encodeToString(Activity.serializer(), activity))
        val state = Snapshot(listOf(entry), true)
        compose.activity.setContent { MaterialTheme { Surface { HistoryScreen(state, vm, {}, {}, {}) } } }
        compose.onNodeWithTag("activity-history-review-${activity.id}").performScrollTo()
            .assertTextEquals("Valeurs en désaccord entre tes sources · à relire")
        compose.onNodeWithTag("activity-history-detail-${activity.id}").performScrollTo().performClick()
        compose.onNodeWithTag("activity-record-time").assertTextEquals("7 oct. 2026 · heure inconnue")
        compose.onNodeWithText("Activité à relire : certaines données demandent une vérification.").performScrollTo().assertExists()
        compose.onNodeWithText("Distance · Montre").performScrollTo().assertExists()
        compose.onNodeWithTag("activity-record-diagnostic").performScrollTo().performClick()
        compose.onNodeWithText("Valeurs en conflit pour distanceM : 5000, 5200").performScrollTo().assertExists()
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithTag("activity-history-review-${activity.id}").assertExists()
        assertEquals(listOf(entry), state.entries)
        assertEquals(activity, state.activities.single())
    }
}
