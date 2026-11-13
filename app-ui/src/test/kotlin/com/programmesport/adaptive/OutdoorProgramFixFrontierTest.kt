package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class OutdoorProgramFixFrontierTest {
    @Test fun anotherRecordingCanOnlyReplaceTheTimeScopeThroughExplicitBinding() {
        val frontier=OutdoorProgramFixFrontier()
        frontier.bind("old")
        assertTrue(frontier.admit("old",100000))
        frontier.bind("current")
        assertTrue(frontier.admit("current",1000))
        assertFalse(frontier.admit("old",200000))
        assertTrue(frontier.admit("current",2000))
        assertFalse(frontier.admit("current",1000))
    }
    @Test fun pauseAndRepeatedBindRetainReceiptsWhileExplicitResetStartsANewAcquisition() {
        val frontier=OutdoorProgramFixFrontier()
        frontier.bind("same")
        assertTrue(frontier.admit("same",10000))
        frontier.bind("same")
        assertFalse(frontier.admit("same",5000))
        assertFalse(frontier.admit("same",10000))
        frontier.reset()
        assertTrue(frontier.admit("new",1000))
        assertFalse(frontier.admit("same",11000))
    }
}
