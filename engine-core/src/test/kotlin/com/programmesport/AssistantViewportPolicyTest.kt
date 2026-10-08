package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantViewportPolicyTest {
    private val saved=AssistantViewport("test-turn",34,60,false,1000)
    @Test fun shortAbsenceKeepsHistoricalPosition() { assertEquals(saved,AssistantViewportPolicy.restore(saved,2000)) }
    @Test fun SeveralDaysResumeRecentWithoutDeletingHistory() {
        assertNull(AssistantViewportPolicy.restore(saved,1000+3*86400000L))
        assertEquals(saved,AssistantViewportPolicy.restore(saved,2000,10000))
    }
    @Test fun corruptOrFutureMarkersAreNotApplied() {
        assertNull(AssistantViewportPolicy.restore(saved,999))
        assertNull(AssistantViewportPolicy.restore(saved.copy(offset=-1),2000))
        assertNull(AssistantViewportPolicy.restore(saved.copy(loadedCount=2001),2000))
    }
    @Test fun corruptNestedAnchorAndTimestampCannotWrapTheResumeWindow() {
        assertNull(AssistantViewportPolicy.restore(saved.copy(lastSeen=Long.MIN_VALUE),2000))
        assertNull(AssistantViewportPolicy.restore(saved.copy(historical=AssistantHistoryAnchor("",0,20)),2000))
        assertNull(AssistantViewportPolicy.restore(saved.copy(historical=AssistantHistoryAnchor("old",-2,20)),2000))
    }
}
