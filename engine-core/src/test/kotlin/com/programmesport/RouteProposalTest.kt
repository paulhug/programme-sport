package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class RouteProposalTest {
    @Test fun reduceKeepsEndsAndCapsAt200Points() {
        val pts = List(1234) { GeoPoint(45.0 + it * 1e-4, 6.0) }
        val r = RouteProposal.reduce(pts)
        assertEquals(RouteProposal.MAX_POINTS, r.size)
        assertEquals(pts.first(), r.first()); assertEquals(pts.last(), r.last())
        val short = pts.take(50)
        assertEquals(short, RouteProposal.reduce(short))
    }
}
