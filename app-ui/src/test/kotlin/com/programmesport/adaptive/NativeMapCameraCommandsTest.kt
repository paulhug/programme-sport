package com.programmesport.adaptive

import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class NativeMapCameraCommandsTest {
    @Test fun lateCancellationCannotRetireANewerSearchAndGestureDropsItsDestinationImmediately() {
        val commands = NativeMapCameraCommands()
        val first = commands.begin(GeoPoint(48.85,2.35), 15.0)
        val secondPoint = GeoPoint(49.25,4.03)
        val second = commands.begin(secondPoint, 16.0)
        assertFalse(commands.finish(first))
        assertEquals(secondPoint, commands.pending!!.point)
        commands.retire()
        assertNull(commands.pending)
        commands.finish(second)
        assertNull(commands.pending)
        val third = commands.begin(secondPoint, 13.0)
        commands.finish(second)
        assertEquals(13.0, commands.pending!!.zoom, 0.0)
        assertTrue(commands.finish(third))
        assertNull(commands.pending)
    }
}
