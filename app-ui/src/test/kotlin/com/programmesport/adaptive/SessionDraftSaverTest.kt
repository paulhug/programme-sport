package com.programmesport.adaptive

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import com.programmesport.*
import com.programmesport.experience.training.SetDraft
import org.junit.Assert.*
import org.junit.Test

class SessionDraftSaverTest {
    private val scope = object : SaverScope { override fun canBeSaved(value: Any) = true }
    private val step = Step("step", "lift", Block.MAIN, 3, reps = 8,
        load = Load(LoadKind.OBJECT, 60.0, "same-equipment"), rest = 60, instruction = "", purpose = "")
    private fun saved(saver: Saver<MutableState<SetDraft?>, Any>, draft: SetDraft): Any =
        requireNotNull(with(saver) { scope.save(mutableStateOf<SetDraft?>(draft)) })

    @Test fun thePhysicalConventionAndManualLoadSourceAreRestoredExactly() {
        val previous = SetResult("previous", step.id, step.exercise, step.block, 1, 1_000,
            step.load.copy(kg = 50.0), reps = 8)
        val seed = SetDraft.seed(step, 2, previous)
        assertTrue(seed.loadFromPrevious)
        val entered = seed.withLoad(55.0).withRpe(9.0)
        val state = saved(draftSaver(seed, "session:step:2"), entered)
        // A settings refresh must not reinterpret an entered object weight as a weight per hand.
        val changedSeed = seed.copy(load = seed.load.copy(kind = LoadKind.PAIR))
        val restored = draftSaver(changedSeed, "session:step:2").restore(state)!!.value!!
        assertEquals(entered, restored)
        assertEquals(LoadKind.OBJECT, restored.load.kind)
        assertFalse(restored.loadFromPrevious)
        assertEquals(9.0, restored.rpe!!, 0.0)
        assertNull(restored.rir)
    }

    @Test fun incompleteInputIsNotReplacedByAValidInventedValue() {
        val seed = SetDraft.seed(step, 1, null)
        val incomplete = seed.copy(distanceM = 0.0, load = seed.load.copy(kg = null))
        val state = saved(draftSaver(seed, "session:step:1"), incomplete)
        val restored = draftSaver(seed, "session:step:1").restore(state)!!.value!!
        assertEquals(incomplete, restored)
        assertEquals(0.0, restored.distanceM!!, 0.0)
        assertNull(restored.load.kg)
        assertNotNull(restored.blockerFr)
        assertNull(restored.build("never-written", 2_000))
    }

    @Test fun neitherAnotherSessionNorANewerCorrectionSourceCanReceiveTheOldDraft() {
        val seed = SetDraft.seed(step, 1, null)
        val oldState = saved(draftSaver(seed, "session-one:step:1"), seed.withReps(12))
        assertEquals(seed, draftSaver(seed, "session-two:step:1").restore(oldState)!!.value)
        val correction = saved(draftSaver(seed, "record", "original-source"), seed.withReps(12))
        val newer = seed.withReps(6)
        assertEquals(newer, draftSaver(newer, "record", "newer-source").restore(correction)!!.value)
    }

    @Test fun rawChargeAndQuickPhraseCannotAttachToANewerRenderedStepAfterRestoration() {
        val loadSaver = ownedSetInputSaver("session:old-step:1", "60")
        val rawLoad = requireNotNull(with(loadSaver) { scope.save(mutableStateOf("55,")) })
        assertEquals("55,", loadSaver.restore(rawLoad)!!.value)
        assertEquals("90", ownedSetInputSaver("session:new-step:1", "90").restore(rawLoad)!!.value)
        val phraseSaver = ownedSetInputSaver("session:old-step:1", "")
        val rawPhrase = requireNotNull(with(phraseSaver) { scope.save(mutableStateOf("12 à 55")) })
        assertEquals("", ownedSetInputSaver("session:new-step:1", "").restore(rawPhrase)!!.value)
    }
}
