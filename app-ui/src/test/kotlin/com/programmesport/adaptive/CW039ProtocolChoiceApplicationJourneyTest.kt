package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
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
class CW039ProtocolChoiceApplicationJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    @Test fun explicitPushupAndDipsChoicesKeepTheirOwnRealProofThenOnlyTheConfirmedDipsDraftIsAdopted() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val description = "SYNTHETIC · amplitude complète contrôlée"
        val kinds = setOf("test", "activity", "session", "observation", "benchmark")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(easyPace = 390,
                coachMaxMinutes = 60, timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 },
                windows = listOf("00:00", "23:59"))), now)
            vm.pack.equipment.forEach { vm.repo.put("equipment", it.id, Codec.json.encodeToString(it.copy(confirmed = true)), now) }
            for ((id, value) in listOf("pushup_max" to 12.0, "dips_max" to 8.0)) {
                val p = vm.pack.tests.single { it.id == id }
                val test = TestResult("SYNTHETIC-$id", id, value, now - 86_400_000L, true, true,
                    context = "standardized", version = p.version, attempt = "SYNTHETIC-$id",
                    conditions = BenchmarkConditions(description, warmupDose = 2))
                vm.repo.put("test", test.id, Codec.json.encodeToString(test), test.at)
            }
            val at = now - 4 * 86_400_000L
            val work = listOf("pushup", "dips").map { exercise -> Step("SYNTHETIC-work-$exercise", exercise,
                Block.MAIN, 2, reps = 6, rest = 90, rir = 3, instruction = "SYNTHETIC · séries réalisées", purpose = "SYNTHETIC · historique") }
            val base = vm.pack.templates.first { it.id == "foundation" }
            val plan = base.copy(id = "SYNTHETIC-repetition-session", sport = "strength", steps = base.steps.filter { it.block != Block.MAIN } + work)
            val sets = work.flatMap { step -> (1..2).map { set -> SetResult("SYNTHETIC-${step.exercise}-$set", step.id,
                step.exercise, Block.MAIN, set, at + set * 1000, step.load, reps = 6, rir = 3, rpe = 4.0, techniqueOk = true) } }
            vm.repo.saveActivity(Activity(plan.id, "strength", at, "UTC", duration = 1200,
                sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · réalisé", at = at)), targets = plan.steps, sets = sets))
            vm.repo.put("session", plan.id, Codec.json.encodeToString(Session(plan.id, plan, at, null,
                stage = Stage.COMPLETE, actual = sets, done = plan.steps.map { it.id }.toSet(), finished = at + 1_200_000)), at)
        }
        val before = compose.repositoryFixture { vm.repo.currentKinds(kinds) }
        compose.awaitOrDump("actual product ready", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()

        fun phrase(text: String): String {
            compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
            compose.onNodeWithTag("ambition-step-understood").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(text)
            compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
            compose.awaitOrDump("CW039 offers without a default", 20_000) {
                !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.phrase == text &&
                    vm.ambitionAtelier.clarifications.value.questions.any { q -> q.options.any { it.protocol.id == "dips_max" } }
            }
            val q = vm.ambitionAtelier.clarifications.value.questions.single { q -> q.options.any { it.protocol.id == "dips_max" } }
            assertNull(q.selected); assertNull(vm.ambitionAtelier.configuration.value)
            assertTrue(q.options.none { it.protocol.id == "pullup_max" })
            compose.openAmbitionCreationDetails()
            compose.onNodeWithTag("ambition-step-known").performScrollTo().performClick()
            return q.requirementId
        }
        fun choose(id: String, protocol: String, expectedProof: String?) {
            if (compose.onAllNodesWithTag("ambition-protocol-option-$id-$protocol").fetchSemanticsNodes().isEmpty())
                compose.onNodeWithTag("ambition-protocol-edit-$id").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-protocol-option-$id-$protocol").performScrollTo().performClick()
            compose.onNodeWithTag("ambition-protocol-field-$id-description").performScrollTo().performTextReplacement(description)
            compose.onNodeWithTag("ambition-protocol-save-$id").performScrollTo().performClick()
            compose.awaitOrDump("fresh protocol-specific proof", 20_000) {
                !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.configuration.value?.choices?.singleOrNull()?.protocolId == protocol
            }
            val row = vm.ambitionAtelier.presentation.value.state.rows.single { it.id == id }
            if (expectedProof == null) assertNull(row.valueFr) else {
                assertEquals(CapacityNature.MEASUREMENT, row.nature)
                val actual = if (expectedProof == "SYNTHETIC-dips_max") "8" else "12"
                assertTrue(row.valueFr.orEmpty(), Regex("(?<![0-9])" + actual + "(?![0-9])").containsMatchIn(row.valueFr.orEmpty()))
                assertTrue(row.sources.any { it.id == expectedProof })
                assertTrue(row.sources.none { it.kind == "test" && it.id != expectedProof })
            }
            assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        }
        val pushup = phrase("Je veux faire 20 pompes.")
        choose(pushup, "pushup_max", "SYNTHETIC-pushup_max")
        choose(pushup, "pushup_120", null) // Max-reps evidence never becomes a two-minute test.
        val dips = phrase("Je veux faire 12 dips.")
        choose(dips, "dips_max", "SYNTHETIC-dips_max")
        assertTrue(vm.ambitionAtelier.presentation.value.path.let { it.reasonsFr + it.unknownsFr + it.limitsFr }.toString(),
            vm.ambitionAtelier.presentation.value.path.sessions.any { it.candidate.methodId == "d35-dips_max" })
        val expected = vm.ambitionAtelier.configuration.value
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("P4 preview without a goal write", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("only the confirmed named draft is adopted", 20_000) { vm.ambitionPage.value?.isCurrent == true && vm.state.value.goals.size == 1 }
        val goal = vm.state.value.goals.single()
        assertEquals("Je veux faire 12 dips.", goal.name)
        assertEquals(expected, goal.ambitionConfiguration)
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val reopened = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val read = compose.repositoryFixture { Repository(reopened).readAmbitionPath(goal.id, vm.pack) }
            assertEquals(expected, read.goal.ambitionConfiguration)
            assertEquals("12", read.current!!.ambitions.single().target!!.value)
            assertEquals("reps", read.current!!.ambitions.single().target!!.unit)
            assertTrue(read.current!!.sessions.all { it.methodId != "d35-pushup_max" && it.methodId != "d35-pushup_120" })
        } finally { reopened.close() }
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(kinds) })
    }
    @Test fun anExplicitMeasuredManualSquatIsSummarizedWithoutInventingAPrescriptionAndSurvivesAdoption() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        val now = System.currentTimeMillis()
        val p = vm.pack.tests.single { it.id == "squat_bodyweight_max" }
        val test = TestResult("SYNTHETIC-manual-squat", p.id, 24.0, now - 86_400_000L, true, true,
            context = "standardized", version = p.version, attempt = null,
            conditions = com.programmesport.chemin.c5.D35ManualProtocols.benchmarkConditions(ManualProtocolConditions(p.id)))
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = "UTC", coachMaxMinutes = 60)), now)
            vm.repo.put("test", test.id, Codec.json.encodeToString(test), test.at)
        }
        compose.awaitOrDump("loaded actual application", 20_000) { vm.state.value.loaded && compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() }
        val before = compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "session", "observation", "benchmark")) }
        compose.openProductDestination("programs")
        compose.onNodeWithTag("ambition-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement("Je veux faire 20 pompes.")
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.awaitOrDump("manual and Legacy options", 20_000) { !vm.ambitionAtelier.busy.value &&
            vm.ambitionAtelier.clarifications.value.questions.any { it.options.any { o -> o.protocol.id == p.id } } }
        val question = vm.ambitionAtelier.clarifications.value.questions.single { it.options.any { o -> o.protocol.id == p.id } }
        assertNull(question.selected)
        compose.openAmbitionCreationDetails()
        compose.onNodeWithTag("ambition-step-known").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-option-${question.requirementId}-${p.id}").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-protocol-save-${question.requirementId}").performScrollTo().performClick()
        compose.awaitOrDump("comparable squat is a known editable choice", 20_000) {
            !vm.ambitionAtelier.busy.value && vm.ambitionAtelier.clarifications.value.selections.any {
                it.requirementId == question.requirementId && it.selected?.protocolId == p.id }
        }
        compose.onNodeWithTag("ambition-protocol-selected-${question.requirementId}").performScrollTo().assertExists()
        val row = vm.ambitionAtelier.presentation.value.state.rows.single { it.id == question.requirementId }
        assertEquals(CapacityNature.MEASUREMENT, row.nature)
        assertTrue(row.sources.any { it.id == test.id })
        assertTrue(vm.ambitionAtelier.presentation.value.path.sessions.isEmpty())
        val config = vm.ambitionAtelier.configuration.value
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-path").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        compose.awaitOrDump("P4 prepared without write", 20_000) { vm.ambitionAtelier.action.value?.phase == ActionPhase.PREPARED }
        assertTrue(vm.state.value.goals.isEmpty())
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        compose.awaitOrDump("one goal adopted without invented session", 20_000) { vm.state.value.goals.size == 1 && vm.ambitionPage.value != null }
        val goal = vm.state.value.goals.single()
        assertEquals(config, goal.ambitionConfiguration)
        assertEquals(before, compose.repositoryFixture { vm.repo.currentKinds(setOf("test", "activity", "session", "observation", "benchmark")) })
        val app = ApplicationProvider.getApplicationContext<AmbitionPlacementJourneyApplication>()
        val reopened = Room.databaseBuilder(app, LocalDatabase::class.java, app.databaseName).build()
        try {
            val read = compose.repositoryFixture { Repository(reopened).readAmbitionPath(goal.id, vm.pack) }
            assertEquals(config, read.goal.ambitionConfiguration)
            assertTrue(read.current!!.sessions.isEmpty())
        } finally { reopened.close() }
    }

}
