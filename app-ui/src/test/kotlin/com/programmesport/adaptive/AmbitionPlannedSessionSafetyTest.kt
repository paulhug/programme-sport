package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Canonical synthetic PLANNED activity; actual application starter and actual current pain heads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AmbitionPlannedSessionSafetyTest {
    @get:Rule val compose = createComposeRule()
    private val models = ViewModelStore()
    @After fun clear() { compose.runOnIdle { models.clear() } }

    @Test fun amendingAnActivePainBlocksTheOldPlannedActivityWithoutEditingItOrStartingASession() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        models.put("SYNTHETIC-planned-safety", vm)
        compose.setContent { MaterialTheme { Text("SYNTHETIC · sécurité d'une séance déjà planifiée") } }
        val now = System.currentTimeMillis()
        val exercise = vm.pack.exercises.first { it.type == "run" }
        val step = Step("SYNTHETIC-held-run-step", exercise.id, Block.MAIN, 1, seconds = 300,
            rest = 0, instruction = "SYNTHETIC · prescription canonique déjà placée", purpose = "fixture")
        val planned = Activity("SYNTHETIC-already-placed", "run", now + 3_600_000L, "UTC", duration = 300,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC · placement déjà confirmé", at = now - 86_400_000L)),
            targets = listOf(step), state = ActivityState.PLANNED)
        val originalPain = Pain("SYNTHETIC-same-pain", exercise.zones.first(), "gauche", 3,
            now - 2 * 86_400_000L, "SYNTHETIC · déclaration active", emptySet())
        val oldHead = compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.saveActivity(planned)
            vm.repo.put("pain", originalPain.id, Codec.json.encodeToString(originalPain), originalPain.at)
            vm.repo.currentKinds(setOf("pain")).single().id
        }
        val persistedPlanned = compose.repositoryFixture { requireNotNull(vm.repo.activity(planned.id)) }
        val approved = WeekActions.adoptedPlan(persistedPlanned)
        assertEquals(planned.targets, approved.steps)
        assertTrue(approved.steps.all { it.load.valid() && AdjustmentValidation.valid(it) })
        // Same exercise/plan is admissible to the very same safety gate before the rule amendment.
        approved.steps.forEach { candidate ->
            SessionActionSafety.check(Session(planned.id, approved, now, candidate.id),
                Action("SYNTHETIC-before", planned.id, ActionKind.VALIDATE, now, 0, "SYNTHETIC-boot"),
                listOf(originalPain), vm.pack)
        }
        val amended = originalPain.copy(rules = setOf("no_run"))
        val beforeStart = compose.repositoryFixture {
            vm.repo.put("pain", amended.id, Codec.json.encodeToString(amended), amended.at)
            val head = vm.repo.currentKinds(setOf("pain")).single()
            assertNotEquals(oldHead, head.id)
            assertEquals(amended, Codec.json.decodeFromString<Pain>(head.payload))
            vm.repo.currentKinds(setOf("activity", "pain", "session", "decision"))
        }
        var refused: String? = null
        var started = false
        compose.awaitOrDump("application starter available") { !vm.busy.value }
        compose.runOnIdle { vm.startAdoptedActivity(planned.id, approved,
            onError = { refused = it }, onSaved = { started = true }) }
        compose.awaitOrDump("current restriction refuses the old planned prescription") { refused != null && !vm.busy.value }
        assertTrue(refused, refused!!.contains("Restriction active"))
        assertFalse(started)
        assertEquals(beforeStart, compose.repositoryFixture { vm.repo.currentKinds(setOf("activity", "pain", "session", "decision")) })
        assertEquals(persistedPlanned, compose.repositoryFixture { vm.repo.activity(planned.id) })
        assertTrue(compose.repositoryFixture { vm.repo.currentKinds(setOf("session", "decision")).isEmpty() })
    }
    @Test fun onlyTypedSafetyRefusalsExposeTheirFixedPublicSentence() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        models.put("SYNTHETIC-public-safety", vm)
        compose.setContent { MaterialTheme { Text("SYNTHETIC · refus public sportif") } }
        val generic = "L'opération n'a pas pu être terminée. Relis l'état actuel avant de réessayer."
        val failures = SessionActionSafety.Reason.entries.map { SessionActionSafety.Refusal(it) to it.publicSentence } +
            listOf(IllegalArgumentException("SYNTHETIC-private-detail") to generic)
        failures.forEach { (failure, expected) ->
            var refused: String? = null
            compose.awaitOrDump("operation available") { !vm.busy.value }
            compose.runOnIdle { vm.run(onError = { refused = it }) { throw failure } }
            compose.awaitOrDump("public refusal received") { refused != null && !vm.busy.value }
            assertEquals(expected, refused)
            assertEquals(expected, vm.message.value)
        }
    }

}
