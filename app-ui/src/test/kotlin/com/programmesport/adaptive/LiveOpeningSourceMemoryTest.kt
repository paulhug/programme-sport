package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SDK module tests, written for grouped CI: no local app/data compilation or execution. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class LiveOpeningSourceMemoryTest {
    private val at = BenchmarkClock(1800000000000, 1000, "boot")
    private val first = Step("first", "wall_pushup", Block.MAIN, 3, reps = 8, rest = 60, instruction = "", purpose = "")
    private val second = first.copy(id = "second", exercise = "squat")
    private val source = SessionReducer.start("source", Plan("plan", "Source", "strength", listOf(first, second)), at.wall, at)

    @Test fun anOpeningCapturedBeforeMountKeepsTheOldStepAfterCanonicalSkipAndOpaqueKeyLookupNeverRebases() {
        val memory = LiveSheetReceiptMemory()
        val opening = memory.record("opaque", source, "adaptation:TOO_HARD", 1)
        val moved = SessionReducer.apply(source, Action("skip", source.id, ActionKind.SKIP, at.wall, at.mono, at.boot))
        assertEquals(second.id, moved.current)
        val restored = requireNotNull(memory.find("opaque", 1))
        assertSame(opening, restored)
        assertEquals(first.id, restored.source.current)
        assertEquals(source, restored.source)
        assertNotEquals(moved, restored.source)
        assertNull(memory.find("unknown-key", 1))
        assertTrue(source.actual.isEmpty()); assertTrue(moved.actual.isEmpty())
    }

    @Test fun lookupAfterErasureDoesNotReconstructPrivateSourceAndLateRetirementCannotRemoveAnotherOpening() {
        val memory = LiveSheetReceiptMemory()
        val old = memory.record("old", source, "editor:REPLACE:first", 1)
        assertNull(memory.find("old", 2))
        val fresh = memory.record("fresh", source, "budget", 2)
        memory.retire(old)
        assertSame(fresh, memory.find("fresh", 2))
        assertNull(memory.find("old", 2))
    }

    @Test fun aBoundCommandCannotBecomeTheNewStepByPassingThroughAnotherRenderingScope() {
        val moved = SessionReducer.apply(source, Action("skip", source.id, ActionKind.SKIP, at.wall, at.mono, at.boot))
        val actual = SetResult("actual", first.id, first.exercise, first.block, 1, at.wall, first.load, reps = 7, rpe = 8.0)
        val commands = listOf<TrainingCommand>(TrainingCommand.Act(ActionKind.SKIP), TrainingCommand.Validate(actual),
            TrainingCommand.Correct(actual), TrainingCommand.UndoEdit)
        for (command in commands) {
            val original = scopeTrainingCommand(command, source)
            val forwarded = scopeTrainingCommand(original, moved)
            assertEquals(source, expectedTrainingSource(forwarded))
            assertNotEquals(moved, expectedTrainingSource(forwarded))
        }
        assertTrue(moved.actual.isEmpty())
        assertEquals(second.id, moved.current)
    }
}
