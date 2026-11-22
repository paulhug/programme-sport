package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapFailureStacksTest {
    private fun frame() = StackTraceElement("org.maplibre.android.maps.MapView", "getMapAsync", "MapView.java", 123)
    @Test fun mainAndRenderCodeLocationsNeverExportThreadNamesFilesOrOtherThreadPayloads() {
        val main = Thread("SYNTHETIC private name")
        val render = Thread("TextureViewRenderThread SYNTHETIC private name")
        val other = Thread("SYNTHETIC unrelated")
        val summary = NativeMapFailureStacks.summarize(mapOf(main to arrayOf(frame()), render to arrayOf(frame()),
            other to arrayOf(frame())), main)
        assertTrue(summary.mainCaptured)
        assertEquals(listOf("MAIN", "RENDER"), summary.stacks.map { it.role })
        assertEquals("getMapAsync", summary.stacks.first().frames.single().method)
        assertFalse(summary.toString().contains("SYNTHETIC"))
        assertFalse(summary.toString().contains("MapView.java"))
    }
    @Test fun terminalOutputHasStrictThreadAndFrameBoundsAndNoInventedMainStack() {
        val main = Thread("main")
        val renderers = (1..20).associate { Thread("GLThread $it") to Array(100) { frame() } }
        val summary = NativeMapFailureStacks.summarize(renderers, main)
        assertFalse(summary.mainCaptured)
        assertEquals(NativeMapFailureStacks.MAX_THREADS, summary.stacks.size)
        assertTrue(summary.rendererThreadsTruncated)
        assertEquals(20, summary.rendererThreadsObserved)
        assertTrue(summary.stacks.all { it.truncated && it.frames.size == NativeMapFailureStacks.MAX_FRAMES })
    }
    @Test fun malformedOrDynamicStackSymbolsAreOmittedRatherThanPrinted() {
        val main = Thread("main")
        val unsafe = StackTraceElement("https://synthetic.invalid/private", "callback(value)", "SYNTHETIC FILE", 1)
        val native = StackTraceElement("java.lang.Object", "wait", null, -2)
        val summary = NativeMapFailureStacks.summarize(mapOf(main to arrayOf(unsafe, native)), main)
        assertEquals(1, summary.stacks.single().frames.size)
        assertTrue(summary.stacks.single().frames.single().native)
        assertNull(summary.stacks.single().frames.single().line)
        assertFalse(summary.toString().contains("private"))
    }
}
