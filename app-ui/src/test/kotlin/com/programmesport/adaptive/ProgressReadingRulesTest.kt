package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class ProgressReadingRulesTest {
    @Test fun fasterPaceAndLowerWeightRiseWhileGreaterStrengthRisesUnderItsOwnConvention() {
        assertEquals(0f,ProgressReadingRules.pointY(300.0,300.0,330.0,true)!!,0f)
        assertEquals(1f,ProgressReadingRules.pointY(330.0,300.0,330.0,true)!!,0f)
        assertEquals(0f,ProgressReadingRules.pointY(78.0,78.0,84.0,true)!!,0f)
        assertEquals(0f,ProgressReadingRules.pointY(60.5,60.25,60.5,false)!!,0f)
        assertEquals(1f,ProgressReadingRules.pointY(60.25,60.25,60.5,false)!!,0f)
    }
    @Test fun missingValuesDoNotBecomeZeroAndAConstantSeriesHasNoFabricatedSlope() {
        assertNull(ProgressReadingRules.pointY(Double.NaN,1.0,2.0,false))
        assertNull(ProgressReadingRules.pointY(1.0,Double.NaN,2.0,false))
        assertEquals(.5f,ProgressReadingRules.pointY(60.25,60.25,60.25,false)!!,0f)
    }
    @Test fun followingLatestContinuesWhenNewActualSourceArrives() {
        assertEquals("activity-b",ProgressReadingRules.selectedId(listOf("activity-a","activity-b"),null))
        assertEquals("activity-c",ProgressReadingRules.selectedId(listOf("activity-a","activity-b","activity-c"),null))
    }
    @Test fun backfillAndCorrectionNeverReplaceAnExplicitSelectedSource() {
        val selected="set-session-a:actual-2"
        val ids=listOf("backfill",selected,"newer-source")
        assertEquals(selected,ProgressReadingRules.selectedId(ids,selected))
        assertEquals("backfill",ProgressReadingRules.neighbor(ids,selected,-1))
        assertEquals("newer-source",ProgressReadingRules.neighbor(ids,selected,1))
    }
    @Test fun removingASelectedPointDoesNotFallBackToAnotherAtTheSamePosition() {
        val corrected=listOf("different-source","newer-source")
        assertNull(ProgressReadingRules.selectedId(corrected,"removed-source"))
        assertNull(ProgressReadingRules.neighbor(corrected,"removed-source",-1))
        assertNull(ProgressReadingRules.neighbor(corrected,"removed-source",1))
    }
    @Test fun duplicateIdentityHasNoUnambiguousReadingOrNavigationTarget() {
        val ids=listOf("same","same")
        assertNull(ProgressReadingRules.selectedId(ids,null))
        assertNull(ProgressReadingRules.selectedId(ids,"same"))
        assertNull(ProgressReadingRules.neighbor(ids,"same",1))
    }
}
