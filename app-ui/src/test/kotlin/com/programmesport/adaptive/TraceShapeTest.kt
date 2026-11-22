package com.programmesport.adaptive

import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Test

/** La mini-carte d'une sortie : un dessin fidèle au tracé mesuré, cadré, sans point inventé. */
class TraceShapeTest {
    private val a = GeoPoint(45.90, 6.86); private val b = GeoPoint(45.92, 6.88); private val c = GeoPoint(45.93, 6.90)

    @Test fun theTraceFitsTheUnitSquareKeepsItsEndsAndItsGaps() {
        val shape = TraceShape.of(listOf(listOf(a, b), listOf(b, c)))!!
        assertEquals("deux segments restent deux traits", 2, shape.segments.size)
        shape.segments.flatten().forEach { (x, y) -> assertTrue(x in 0f..1f && y in 0f..1f) }
        // Le nord est en haut : l'arrivée, plus au nord, est plus haute que le départ.
        assertTrue(shape.end.second < shape.start.second)
        assertTrue(shape.end.first > shape.start.first)
    }

    @Test fun aSinglePointOrAFlatTraceDrawsNothing() {
        assertNull(TraceShape.of(listOf(listOf(a))))
        assertNull(TraceShape.of(listOf(listOf(a, a))))
        assertNull(TraceShape.of(emptyList()))
    }

    @Test fun thumbnailsAreReducedButKeepEveryEnd() {
        val long = (0 until 1000).map { GeoPoint(45.9 + it * 1e-5, 6.86 + it * 1e-5) }
        val reduced = TraceThumbCache.reduce(listOf(long))
        assertTrue(reduced.single().size <= 201)
        assertEquals(long.first(), reduced.single().first())
        assertEquals(long.last(), reduced.single().last())
    }
}
