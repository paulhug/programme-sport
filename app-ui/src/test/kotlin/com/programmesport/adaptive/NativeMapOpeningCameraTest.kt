package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapOpeningCameraTest {
    @Test fun anExplicitNondefaultLastCameraRequiresEveryRecordedPoseComponent() {
        val pose=NativeMapOpeningCamera.PUBLIC_LAST_CAMERA
        assertTrue(pose.valid())
        assertTrue(pose.matches(45.0007,6.0014,14.25,37.0,0.0,true))
        assertFalse(pose.matches(45.0,6.0014,14.25,37.0,0.0,true))
        assertFalse(pose.matches(45.0007,6.0,14.25,37.0,0.0,true))
        assertFalse(pose.matches(45.0007,6.0014,14.0,37.0,0.0,true))
        assertFalse(pose.matches(45.0007,6.0014,14.25,0.0,0.0,true))
        assertFalse(pose.matches(45.0007,6.0014,14.25,37.0,1.0,true))
        assertFalse(pose.matches(45.0007,6.0014,14.25,37.0,0.0,false))
    }

    @Test fun theHistoricalDefaultOracleIsNotLoweredFromFifteenToFourteen() {
        assertTrue(NativeOpeningRasterPixels.matchesOpeningViewport(45.0,6.0,15.0,0.0,0.0,true))
        assertFalse(NativeOpeningRasterPixels.matchesOpeningViewport(45.0,6.0,14.0,0.0,0.0,true))
        assertFalse(NativeMapOpeningCamera.PUBLIC_LAST_CAMERA.matches(45.0,6.0,14.0,0.0,0.0,true))
    }

    @Test fun nonfiniteOrUnavailableNativeCameraCannotBecomeAReopenWitness() {
        val pose=NativeMapOpeningCamera.PUBLIC_LAST_CAMERA
        assertFalse(pose.copy(zoom=Double.NaN).valid())
        assertFalse(pose.copy(latitude=90.0).valid())
        assertFalse(pose.matches(null,6.0014,14.25,37.0,0.0,true))
        assertFalse(pose.matches(45.0007,6.0014,Double.NaN,37.0,0.0,true))
        assertFalse(pose.matches(45.0007,6.0014,14.25,Double.POSITIVE_INFINITY,0.0,true))
    }

    @Test fun nativeRoundoffAndEquivalentNorthDoNotInventADifferentCamera() {
        val north=NativeMapOpeningCamera(45.0,6.0,15.0,360.0)
        assertTrue(north.matches(44.99999999999999,6.000000000000028,15.0,-0.0,0.0,true))
        assertFalse(north.matches(45.0,6.0,15.0,0.001,0.0,true))
        assertFalse(north.matches(45.000001,6.0,15.0,0.0,0.0,true))
    }
    @Test fun encryptedSnapshotEqualityCannotHideAChangedValueBehindNativeCameraEpsilon() {
        val pose=NativeMapOpeningCamera.PUBLIC_LAST_CAMERA
        assertTrue(pose.exactNumbers(pose.copy()))
        val changed=pose.copy(latitude=pose.latitude+0.00000001)
        assertTrue(pose.matches(changed.latitude,changed.longitude,changed.zoom,changed.bearing,changed.tilt,true))
        assertFalse(pose.exactNumbers(changed))
    }

}
