package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.healtharchive.*
import com.programmesport.experience.health.SeriesKey
import java.time.*
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Health's real family/source/day selector and persisted Assistant pipeline, with opposing sport/device dates. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AssistantHealthCivilZoneJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val device = ZoneId.of("Europe/Paris")
    private val sport = ZoneId.of("America/Los_Angeles")
    private val now = Instant.parse("2026-11-13T12:00:00Z")
    private fun present(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { present(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    @Test fun familyMetricSourceAndDayKeepTheExactDeviceWindowWhenSentToTheAssistant() {
        val previousZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(device))
        try { HealthFactDatabase().use { fixture ->
            val samples = listOf("2026-11-12T22:30:00Z", "2026-11-12T23:30:00Z", "2026-11-13T00:30:00Z")
            val a = samples.mapIndexed { index, time -> HealthFactFixture.record("SYNTHETIC-zone-A-$index",
                Instant.parse(time), null, 70 + index * 2, type = "WeightRecord", producer = "SYNTHETIC.zone.A") }
            val b = samples.mapIndexed { index, time -> HealthFactFixture.record("SYNTHETIC-zone-B-$index",
                Instant.parse(time), null, 170 + index * 2, type = "WeightRecord", producer = "SYNTHETIC.zone.B") }
            HealthFactFixture.put(fixture.data, a + b)
            val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
            val settings = Settings(timeZoneId = sport.id, assistantHealthAccess = true)
            val state = compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), settings))
                Snapshot(vm.repo.current(), true)
            }
            var selected by mutableStateOf<AssistantContextSelection?>(null)
            var prompt by mutableStateOf("")
            compose.setContent { MaterialTheme {
                if (selected == null) Health2027({}, {}, { question, context -> prompt = question; selected = context },
                    dataOverride = fixture.data, clock = { now })
                else AssistantScreen(vm, state, { selected = null }, prompt, selected, 1)
            } }
            tap("health-family-BODY")
            compose.awaitOrDump("mesure poids de la famille", 30_000) { present("health-section-weight") }
            compose.onAllNodes(hasClickAction() and hasText("Détail ›") and hasAnyAncestor(hasTestTag("health-section-weight")))
                .onFirst().performScrollTo().performClick()
            tap("health-other-source")
            tap("health-period-DAY")
            compose.awaitOrDump("mesure relue dans le jour appareil", 30_000) { present("health-metric-chart") }
            tap("health-explain")
            compose.onNodeWithTag("assistant-selected-context").assertExists()
            val context = requireNotNull(selected?.healthMetric)
            assertEquals(LocalDate.of(2026, 11, 13).atStartOfDay(device).toInstant().toEpochMilli(), context.from)
            assertEquals(LocalDate.of(2026, 11, 14).atStartOfDay(device).toInstant().toEpochMilli(), context.until)
            assertTrue(context.sourceKey in setOf(HealthMetricExplorer.sourceKey(a.first()), HealthMetricExplorer.sourceKey(b.first())))
            var received: AssistantHealthScope? = null
            val archive = AssistantHealthArchive { fixture.data }
            val result = compose.repositoryFixture {
                interpretAssistant(vm.repo, state, vm.pack, null, prompt, vm.assistantConversation.value,
                    health = AssistantHealthPort { scope -> received = scope; archive.read(scope) }, selectedContext = selected)
            }
            val scope = requireNotNull(received)
            assertEquals(device, scope.zone)
            assertEquals(context.from, scope.from.toEpochMilli())
            assertEquals(context.until, scope.until.toEpochMilli())
            assertEquals(context.sourceKey, scope.metric!!.sourceKey)
            assertTrue(result.turn.answer, result.turn.answer.contains("1 jours observés sur 1"))
            assertTrue(result.turn.answer, result.turn.answer.contains("2026-11-13"))
            val lower = if (context.sourceKey == HealthMetricExplorer.sourceKey(a.first())) 72 else 172
            assertTrue(result.turn.answer, Regex("(?<![0-9.,])$lower\\s+kg\\b").containsMatchIn(result.turn.answer))
            assertFalse(result.turn.answer, Regex("(?<![0-9.,])${if (lower == 72) 172 else 72}\\s+kg\\b").containsMatchIn(result.turn.answer))
            val world = assistantWorld(state, vm.pack, now.toEpochMilli())
            assertEquals(sport, world.zone)
            assertEquals(LocalDate.of(2026, 11, 12), scope.from.atZone(sport).toLocalDate())
            assertEquals(LocalDate.of(2026, 11, 13), scope.from.atZone(device).toLocalDate())
            val saved = compose.repositoryFixture { vm.repo.conversation(vm.assistantConversation.value).single() }
            assertEquals(context, saved.selectedContext!!.healthMetric)
            assertEquals(result.turn.answer, saved.answer)
        } } finally { TimeZone.setDefault(previousZone) }
    }

    @Test fun aFreeHealthQuestionUsesTheCurrentDeviceZoneWhileSportWorldRetainsItsConfiguredZone() {
        val previousZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
        try {
            val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
            compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(),
                    Settings(timeZoneId = sport.id, assistantHealthAccess = true)))
                val state = Snapshot(vm.repo.current(), true)
                var received: AssistantHealthScope? = null
                interpretAssistant(vm.repo, state, vm.pack, null, "Combien ai-je couru ce mois ?", "SYNTHETIC-device-relative",
                    health = AssistantHealthPort { scope -> received = scope; AssistantHealthAnalysis.unavailable("Archive synthétique vide.") })
                val scope = requireNotNull(received)
                assertEquals(ZoneId.of("Pacific/Kiritimati"), scope.zone)
                assertEquals(LocalTime.MIDNIGHT, scope.from.atZone(scope.zone).toLocalTime())
                assertEquals(1, scope.from.atZone(scope.zone).dayOfMonth)
                assertEquals(sport, assistantWorld(state, vm.pack, System.currentTimeMillis()).zone)
            }
        } finally { TimeZone.setDefault(previousZone) }
    }
    @Test fun travellingChangesOnlyHealthGroupingZoneAndNeverReinterpretsTheSelectedHistoricalInstants() {
        val previousZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(device))
        try {
            val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
            compose.repositoryFixture {
                vm.repo.reset()
                vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(),
                    Settings(timeZoneId = sport.id, assistantHealthAccess = true)))
                val state = Snapshot(vm.repo.current(), true)
                val raw = HealthFactFixture.record("SYNTHETIC-travel-source", type = "WeightRecord")
                val day = LocalDate.of(2026, 10, 25) // Paris fall-back day: 25 real hours.
                val selected = healthHistoryAssistantSelection(SeriesKey("weight", "kg", HealthMetricExplorer.sourceKey(raw)), day, day, device)
                val context = requireNotNull(selected.healthMetric)
                val scopes = mutableListOf<AssistantHealthScope>()
                val port = AssistantHealthPort { scope -> scopes += scope; AssistantHealthAnalysis.unavailable("Archive synthétique vide.") }
                interpretAssistant(vm.repo, state, vm.pack, null, "Explique ces données.", "SYNTHETIC-travel", health = port, selectedContext = selected)
                TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
                interpretAssistant(vm.repo, state, vm.pack, null, "Explique encore ces données.", "SYNTHETIC-travel", health = port, selectedContext = selected)
                assertEquals(listOf(device, ZoneId.of("America/New_York")), scopes.map { it.zone })
                assertTrue(scopes.all { it.from.toEpochMilli() == context.from && it.until.toEpochMilli() == context.until })
                assertEquals(Duration.ofHours(25), Duration.between(scopes.first().from, scopes.first().until))
                assertTrue(vm.repo.conversation("SYNTHETIC-travel").all { it.selectedContext == selected })
                assertEquals(sport, assistantWorld(state, vm.pack, System.currentTimeMillis()).zone)
            }
        } finally { TimeZone.setDefault(previousZone) }
    }

}
