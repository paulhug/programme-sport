package com.programmesport

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class RouteWaypointEditsTest {
    private val a=RouteWaypoint("a","Départ d’étape",GeoPoint(44.6,6.7))
    private val b=RouteWaypoint("b","Arrivée",GeoPoint(44.7,6.8))
    @Test fun operationsPreserveIdentityAndInputUntilAtomicCommit() {
        val original=listOf(a,b)
        val edit=RouteWaypointEdits.replace(original,"a","Autre lieu",b.point)
        assertEquals("a",edit.after.first().id);assertEquals(listOf(a,b),original)
        assertEquals(listOf(b,a),RouteWaypointEdits.move(original,"b",0).after)
        assertEquals(listOf(a),RouteWaypointEdits.remove(original,"b").after)
        assertEquals(listOf(b,a),RouteWaypointEdits.insert(listOf(a),0,b).after)
        assertTrue(RouteWaypointEdits.remove(listOf(a),"a").after.isEmpty())
    }
    @Test fun serializedMementoRestoresAndStaleUndoIsRejected() {
        val change=RouteWaypointEdits.move(listOf(a,b),"b",0)
        val restored=Codec.json.decodeFromString<RouteWaypointChange>(Codec.json.encodeToString(change))
        assertEquals(listOf(a,b),restored.undo(restored.after))
        assertThrows(IllegalArgumentException::class.java) { restored.undo(listOf(a)) }
        val corrupt=restored.copy(before=listOf(a,a))
        assertThrows(IllegalArgumentException::class.java) { corrupt.undo(restored.after) }
    }
    @Test fun invalidEditsNeverPartiallyModifyTheOriginal() {
        val original=listOf(a,b)
        assertThrows(IllegalArgumentException::class.java) { RouteWaypointEdits.insert(original,1,a) }
        assertThrows(IllegalArgumentException::class.java) { RouteWaypointEdits.replace(original,"missing","x",a.point) }
        assertThrows(IllegalArgumentException::class.java) { RouteWaypointEdits.replace(original,"a","x",GeoPoint(Double.NaN,6.0)) }
        assertThrows(IllegalArgumentException::class.java) { RouteWaypointEdits.change(original,(0..16).map { a.copy(id="$it") }) }
        assertEquals(listOf(a,b),original)
    }
}
