package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.training.Prescriptions
import com.programmesport.media.TempoSpec
import com.programmesport.visual.explorer.RepTimeline
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w411dp-h891dp", application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TempoConvergence2027Test {
    @get:Rule val compose = createComposeRule()

    @Test fun editorJournalExplorerAndTheActiveRuntimeUseTheSamePhasesWithoutRewritingStorage() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        compose.repositoryFixture { vm.repo.reset() }
        var raw by mutableStateOf("Contrôlé")
        var page by mutableIntStateOf(0)
        var session by mutableStateOf<Session?>(null)
        var snapshot by mutableStateOf<Snapshot?>(null)
        val exercise = vm.pack.exercises.first { it.id == "bench" }
        compose.setContent {
            MaterialTheme {
                when (page) {
                    0 -> Column(Modifier.verticalScroll(rememberScrollState())) { TempoFields("bench", raw) { raw=it } }
                    1 -> ExerciseDetailScreen(exercise, "Retour", raw) { page=0 }
                    else -> TrainingLiveHost(vm, snapshot!!, session!!, false, {}, {}, {}, {})
                }
            }
        }
        try {
            listOf("3111", "3-1-1-1", "3 / 1 / 1 / 1", "3 / 1 / 1", "20X1").forEachIndexed { index, notation ->
                compose.runOnIdle { page=0;raw="Contrôlé" }
                compose.onNode(hasSetTextAction() and hasText("Consigne de rythme")).performScrollTo().performTextReplacement(notation)
                compose.runOnIdle { assertEquals(notation, raw);assertTrue(TempoInput.valid(raw)) }
                compose.onNodeWithTag("tempo-phase-2").assertExists()
                val template = vm.pack.templates.first()
                val step = Step("tempo-step", "bench", Block.MAIN, 1, reps=8,
                    load=Load(LoadKind.BODYWEIGHT), rest=60, tempo=notation, instruction="SYNTHETIC fixture", purpose="SYNTHETIC test")
                val started = SessionReducer.start("tempo-fixture-$index", template.copy(steps=listOf(step)), System.currentTimeMillis())
                val stored = compose.repositoryFixture {
                    vm.repo.start(started, Decision("tempo-fixture", started.started, started.plan.id, emptyList()))
                    Snapshot(vm.repo.current(), true)
                }
                val restored = stored.sessions.first { it.id == started.id }
                assertEquals(notation, restored.plan.steps.single().tempo)
                assertTrue(restored.actual.isEmpty())
                val timeline = RepTimeline.parseTempo(notation)!!
                val media = TempoSpec.parse(notation)!!
                assertEquals(timeline.eccentricS.toInt(), media.eccentricS)
                assertEquals(timeline.bottomS.toInt(), media.bottomPauseS)
                assertEquals(timeline.concentricS?.toInt(), media.concentricS)
                assertEquals(timeline.topS.toInt(), media.topPauseS)
                assertEquals(notation, Prescriptions.tempo(notation)!!.raw)
                compose.runOnIdle { page=1 }
                compose.waitUntil(15_000) { compose.onAllNodesWithTag("exercise-explorer-tempo").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag("exercise-explorer-tempo").performScrollTo().assertTextContains(timeline.textFr, substring=true)
                compose.runOnIdle { snapshot=stored;session=restored;page=2 }
                compose.waitUntil(15_000) { compose.onAllNodesWithText(Prescriptions.tempo(notation)!!.textFr).fetchSemanticsNodes().isNotEmpty() }
                assertEquals(notation, compose.repositoryFixture { Snapshot(vm.repo.current(),true).sessions.first { it.id==started.id } }.plan.steps.single().tempo)
                // Each fixture has one active session, just like production. End it explicitly
                // before starting the next notation; never manufacture completed sets.
                assertEquals(RuntimeCommandStatus.APPLIED, compose.repositoryFixture {
                    val current=vm.repo.activeSession()!!
                    vm.activeSession.runtime.command(vm.activeSession.runtime.action(current,ActionKind.ABORT,id="tempo-end-$index"))
                })
            }
        } finally { vm.activeSession.runtime.release() }
    }

    @Test fun invalidNumericNotationsStayInvalid() {
        listOf("311", "31111", "0111", "3101", "3100", "31X11", "X111", "2 / / 1", "2 / -1 / 2", "0 / 0 / 0", "2 / NaN / 2", "2 / X / 2").forEach {
            assertFalse(it, TempoInput.valid(it))
            assertNull(it, RepTimeline.parseTempo(it))
        }
    }
}
