package com.programmesport.experience.training

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

class SetResultPhraseTest {
    private fun draft(kind: LoadKind = LoadKind.BAR_TOTAL) = SetDraft.seed(
        Step("phrase-step", "bench", Block.MAIN, 3, reps=10,
            load=Load(kind,40.0,equipment="SYNTHETIC-bar",tare=20.0), rest=90,instruction="",purpose=""),1,null)

    @Test fun recognizedTextOnlyPreparesAReviewAndKeepsThePrescriptionAndUnitConvention() {
        val before=draft();val after=requireNotNull(SetResultPhrase.preview(before,"8 à 60"))
        assertEquals(10,before.reps);assertEquals(40.0,before.load.kg!!,0.0)
        assertEquals(8,after.reps);assertEquals(before.copy(reps=8,load=before.load.copy(kg=60.0)),after)
        assertEquals(before.targetLoad,after.targetLoad)
        assertEquals(before.targetReps,after.targetReps)
    }
    @Test fun pairLoadsArePerHandAndCorrectionsKeepTheirIdentityAndDate() {
        val before=draft(LoadKind.PAIR).copy(originId="recorded-set",originAt=1234,perSide=true)
        val after=requireNotNull(SetResultPhrase.preview(before,"8 répétitions à 12,5 kg"))
        assertEquals(12.5,after.load.kg!!,0.0);assertEquals(LoadKind.PAIR,after.load.kind)
        assertEquals("recorded-set",after.originId);assertEquals(1234L,after.originAt);assertTrue(after.perSide)
    }
    @Test fun ambiguousTextUnknownUnitsAndAnUnloadedExerciseAreRefusedWithoutChangingADraft() {
        val before=draft()
        for (text in listOf("8 60","8 à -60","0 à 60","8 à NaN","8 à 60 puis 9 à 70","8 à 60 livres"))
            assertNull(text,SetResultPhrase.preview(before,text))
        for (kind in listOf(LoadKind.BODYWEIGHT,LoadKind.BAND,LoadKind.EQUIPMENT_UNKNOWN))
            assertNull(SetResultPhrase.preview(draft(kind),"8 à 60"))
        assertNull(SetResultPhrase.preview(before.copy(reps=null,seconds=60),"8 à 60"))
        assertEquals(10,before.reps)
    }
}
