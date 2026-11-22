package com.programmesport.adaptive

import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class OutdoorMeasuredFramingTest {
    @Test fun aSearchBeforeMapReadinessRetiresOnlyTheAlreadyConsultedSource() {
        val memory=RoutePlannerMapState()
        assertTrue(memory.measuredFraming.canFrame(true,"A"))
        memory.requestCenter(GeoPoint(49.2583,4.0317),16.5)
        repeat(3) {assertFalse(memory.measuredFraming.canFrame(true,"A"))}
        assertTrue(memory.measuredFraming.canFrame(true,"B"))
        memory.measuredFraming.explicitViewport(true,"B")
        assertFalse(memory.measuredFraming.canFrame(true,"B"))
        memory.measuredFraming.consult("B")
        assertTrue(memory.measuredFraming.canFrame(true,"B"))
    }
    @Test fun aGestureOrGpsRecenterDoesNotTurnLateGeometryIntoANewConsult() {
        val authority=OutdoorMeasuredFraming()
        assertTrue(authority.canFrame(true,"A"))
        authority.explicitViewport(true,"A")
        val retired=authority.revision
        repeat(3) {
            authority.explicitViewport(true,"A")
            assertFalse(authority.canFrame(true,"A"))
        }
        assertEquals(retired,authority.revision)
        assertFalse(authority.canFrame(false,null))
        assertTrue(authority.canFrame(true,"A")) // actual exit/re-entry, not another data chunk
    }
    @Test fun privateDraftResetDoesNotRetainAFormerViewportAuthority() {
        val draft=RoutePlannerPrivateDraft()
        draft.current.map.measuredFraming.explicitViewport(true,"A")
        assertFalse(draft.current.map.measuredFraming.canFrame(true,"A"))
        draft.clear()
        assertTrue(draft.current.map.measuredFraming.canFrame(true,"A"))
    }
}
