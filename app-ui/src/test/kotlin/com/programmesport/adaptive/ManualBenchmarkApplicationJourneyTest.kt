package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Real MainActivity → exact C6 protocol callback → manual review → canonical fact → C3/C4/page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = AmbitionPlacementJourneyApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ManualBenchmarkApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun aRealManualMeasurementReturnsToItsAmbitionAndTheCanonicalPageRereadsItsProof() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val phrase = "Je veux réussir le grand écart facial."
        val protocolId = "split_straddle_gap"
        val old = TestResult("SYNTHETIC-unchanged", "hang_max", 40.0, now - 86_400_000L, true, true)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "Europe/Paris", weeklyMinutes = (1..7).associateWith { 180 })), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            vm.repo.put("test", old.id, Codec.json.encodeToString(old), old.at)
        }
        compose.awaitOrDump("application loaded", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("manual protocol offered by the qualified backend", 20_000) {
            vm.ambitionAtelier.clarifications.value.questions.any { q -> q.options.any { it.protocol.id == protocolId } }
        }
        val requirement = vm.ambitionAtelier.clarifications.value.questions.single { q -> q.options.any { it.protocol.id == protocolId } }.requirementId
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-step-known").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-option-$requirement-$protocolId").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-field-$requirement-surface").performScrollTo().performTextReplacement("parquet")
        val before = compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session")) }
        compose.onNodeWithTag("ambition-protocol-measure-$requirement").performScrollTo().performClick()
        compose.awaitOrDump("exact nonguided measurement opened", 20_000) { compose.onAllNodesWithTag("manual-benchmark-value").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session")) })
        val measured = Instant.ofEpochMilli(now - 60_000).atZone(ZoneId.of("Europe/Paris"))
        fun enter(tag: String, value: String) = compose.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)
        compose.onNodeWithTag("manual-benchmark-zone", useUnmergedTree = true).assertTextEquals("Fuseau utilisé pour cette mesure : Europe/Paris")
        enter("manual-benchmark-value", "15")
        enter("manual-benchmark-day", measured.toLocalDate().toString())
        enter("manual-benchmark-time", measured.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")))
        enter("manual-benchmark-surface", "parquet")
        compose.onNodeWithTag("manual-benchmark-warmup").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-respected").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-review").performScrollTo().performClick()
        compose.onNodeWithTag("manual-benchmark-preview").performScrollTo().assertExists()
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "benchmark", "session")) })
        compose.onNodeWithTag("manual-benchmark-confirm").performScrollTo().performClick()
        compose.awaitOrDump("one actual manual result", 20_000) { vm.state.value.tests.count { it.protocol == protocolId } == 1 }
        val recorded = vm.state.value.tests.single { it.protocol == protocolId }
        assertEquals(measured.withSecond(0).withNano(0).toInstant().toEpochMilli(), recorded.at)
        assertEquals(15.0, recorded.value, 0.0); assertNull(recorded.attempt)
        assertEquals(0, recorded.conditions!!.warmupDose)
        assertTrue(vm.state.value.activities.isEmpty()); assertTrue(vm.state.value.benchmarks.isEmpty())
        assertEquals(old, vm.state.value.tests.single { it.id == old.id })
        compose.onNodeWithText("Retour", useUnmergedTree = true).performScrollTo().performClick()
        compose.awaitOrDump("same ambition and fresh measured C3 state", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.phrase == phrase &&
                vm.ambitionAtelier.presentation.value.state.rows.any { it.valueFr == "15 cm" }
        }
        assertNull(vm.ambitionAtelier.action.value)
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("reviewed ambition adoption", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("canonical ambition page with the actual proof", 20_000) {
            vm.ambitionPage.value?.isCurrent == true && compose.onAllNodesWithTag("ambition-detail").fetchSemanticsNodes().isNotEmpty()
        }
        val goal = vm.state.value.goals.single()
        assertTrue(vm.ambitionPage.value!!.proofs.any { it.valueFr == "15 cm" && it.sources.any { s -> s.id == recorded.id } })
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val again = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val reread = compose.repositoryFixture { AmbitionPageBinding.read(Repository(again), vm.pack, goal.id) }
            assertTrue(reread.isCurrent)
            assertTrue(reread.proofs.any { it.valueFr == "15 cm" && it.sources.any { s -> s.id == recorded.id } })
        } finally { again.close() }
        assertEquals(1, vm.state.value.tests.count { it.protocol == protocolId })
    }
}
