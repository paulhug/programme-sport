package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

/** Camera intent/source acknowledgements, with no claim of native building visibility. */
class NativeMapPerspectiveContinuityTest {
    @Test fun returningToFlatBeforeTheFirstInclinedFrameIsANewCommand() {
        assertFalse(NativeMapPerspectiveCamera(2.0).satisfied(false, 2.0))
        val camera = NativeMapPerspectiveCamera(0.0)
        camera.request(true)
        assertFalse(camera.satisfied(false, 0.0))
        val first = camera.revision
        camera.request(false)
        assertTrue(camera.revision > first)
        assertTrue(camera.idle(0.0))
        assertTrue(camera.satisfied(false, 0.0))
    }

    @Test fun cancelledAnglesAreNeverCommittedAndAutomaticRetryIsBounded() {
        val camera = NativeMapPerspectiveCamera(0.0)
        camera.request(true)
        val first = camera.revision
        assertFalse(camera.idle(17.0))
        assertEquals(50.0, camera.tilt, 0.0)
        assertEquals(17.0, camera.actualTilt, 0.0)
        assertEquals(first + 1, camera.revision)
        repeat(30) { camera.interrupted(17.0) }
        assertEquals(first + 1, camera.revision)
        assertTrue(camera.pending)
        assertTrue(camera.idle(50.0))
        assertFalse(camera.pending)
    }

    @Test fun styleReplacementAndHiddenResumePreserveAngleUntilTheExactStyleIsAdmitted() {
        val camera = NativeMapPerspectiveCamera(50.0)
        val styles = NativeMapStyleSession<Any>()
        val oldStyle = Any(); val newStyle = Any()
        val oldRequest = styles.begin("OSM")!!
        styles.receive(oldRequest, oldStyle); camera.styleReady(oldStyle); camera.idle(50.0)
        camera.hold()
        val replacement = styles.begin("IGN")!!
        assertFalse(camera.idle(0.0))
        assertEquals(50.0, camera.tilt, 0.0)
        assertFalse(styles.receive(oldRequest, oldStyle))
        assertFalse(styles.admits(oldStyle, "IGN"))
        styles.receive(replacement, newStyle)
        assertTrue(styles.admits(newStyle, "IGN"))
        camera.styleReady(newStyle)
        val revision = camera.revision
        camera.styleReady(newStyle)
        assertEquals(revision, camera.revision)
        assertFalse(camera.idle(17.0))
        assertTrue(camera.idle(50.0))
        camera.hold() // lock/unlock can retain the very same native style object
        assertFalse(camera.idle(0.0))
        camera.styleReady(newStyle)
        assertTrue(camera.pending)
        assertTrue(camera.idle(50.0))
    }

    @Test fun gestureRetiresTheRequestedAngleAndAnOldHostCannotActOnNewControls() {
        val camera = NativeMapPerspectiveCamera(0.0)
        camera.request(true); camera.hold()
        camera.gesture(22.0)
        assertTrue(camera.idle(24.0))
        assertEquals(24.0, camera.tilt, 0.0)
        val control = NativeMapPerspectiveControl()
        val old = Any(); val current = Any()
        control.bind(old, true, false, false) { error("old host must be retired") }
        val stale = control.select
        var selected: Boolean? = null
        control.bind(current, true, true, false) { selected = it }
        stale(false)
        assertNull(selected)
        control.select(false)
        assertEquals(false, selected)
        val nowDisabled = control.select
        control.bind(current, false, true, false) { error("inactive host") }
        nowDisabled(true)
        assertEquals(false, selected)
    }
    @Test fun styleReceivedDuringGestureCannotRejectTheManualCentreAndAngle() {
        val camera=NativeMapPerspectiveCamera(50.0)
        val first=Any();camera.styleReady(first);assertTrue(camera.idle(50.0))
        camera.gesture(50.0)
        val next=Any()
        camera.holdForStyle(true)
        camera.styleReady(next,true)
        assertFalse(camera.pending)
        assertTrue("Manual pose must remain eligible for publication",camera.idle(22.0))
        assertEquals(22.0,camera.tilt,0.0)
        camera.styleReady(next,false)
        assertEquals("Reconcile the received style using the manual angle",22.0,camera.tilt,0.0)
        assertTrue(camera.idle(22.0))
        assertFalse(camera.pending)
    }

    @Test fun gestureAfterStyleRequestRetiresTheOldAngleBeforeItsLateCompletion() {
        val camera=NativeMapPerspectiveCamera(50.0)
        camera.holdForStyle(false)
        camera.gesture(35.0)
        val late=Any();camera.styleReady(late,true)
        assertTrue(camera.idle(18.0))
        camera.styleReady(late,false)
        assertTrue(camera.idle(18.0))
        assertEquals(18.0,camera.tilt,0.0)
        // A subsequent explicit 3D action remains fully effective.
        camera.request(true)
        assertEquals(50.0,camera.tilt,0.0)
        assertTrue(camera.pending)
        assertTrue(camera.idle(50.0))
    }
}
