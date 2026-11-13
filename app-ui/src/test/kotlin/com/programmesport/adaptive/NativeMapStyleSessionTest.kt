package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapStyleSessionTest {
    @Test fun completionRetainedWhilePausedNeedsNoSecondInstallOnResumeAndAdmitsOnlyItsActualStyle() {
        val session = NativeMapStyleSession<Any>()
        val request = session.begin(listOf("day", "epoch-a"))!!
        val style = Any()
        assertFalse(session.admits(style))
        assertTrue(session.receive(request,style))
        assertNull(session.begin(listOf("day", "epoch-a")))
        assertTrue(session.admits(style))
        assertTrue(session.admits(style,listOf("day","epoch-a")))
        assertFalse(session.admits(style,listOf("day","epoch-b")))
        assertFalse(session.admits(Any()))
    }

    @Test fun retryRotationAndIdenticalNeighbourRequestCannotReceiveAnOlderOwnersCompletion() {
        val session = NativeMapStyleSession<Any>()
        val first = session.begin("same-style:retry-0")!!
        val retry = session.begin("same-style:retry-1")!!
        assertFalse(session.receive(first,Any()))
        val current = Any()
        assertTrue(session.receive(retry,current))
        val neighbour = NativeMapStyleSession<Any>()
        val neighbourTicket = neighbour.begin("same-style:retry-1")!!
        assertFalse(neighbour.receive(retry,current))
        session.retire()
        assertFalse(session.admits(current))
        assertFalse(session.receive(retry,current))
        assertNull(session.begin("same-style:retry-2"))
        val neighbourStyle = Any()
        assertTrue(neighbour.receive(neighbourTicket,neighbourStyle))
        assertTrue(neighbour.admits(neighbourStyle))
    }
    @Test fun duplicateCompletionCannotReplayCameraOrReplaceTheAdmittedStyle() {
        val session=NativeMapStyleSession<Any>()
        val ticket=session.begin("offline-cached")!!
        val original=Any()
        assertTrue(session.receive(ticket,original))
        val revision=session.revision
        assertFalse(session.receive(ticket,original))
        assertEquals(revision,session.revision)
        val later=Any()
        assertFalse(session.receive(ticket,later))
        assertEquals(revision,session.revision)
        assertTrue(session.admits(original))
        assertFalse(session.admits(later))
        val retry=session.begin("offline-cached:retry")!!
        assertTrue(session.receive(retry,later))
        assertFalse(session.admits(original))
        assertTrue(session.admits(later))
    }

    @Test fun equalStyleValuesStillHaveDifferentNativeOwners() {
        data class Port(val palette:String)
        val first=Port("IGN-day");val replacement=Port("IGN-day")
        assertEquals(first,replacement)
        assertNotEquals(NativeMapIdentityKey(first),NativeMapIdentityKey(replacement))
        assertEquals(NativeMapIdentityKey(first),NativeMapIdentityKey(first))
        val a=NativeMapStyleSession<Port>();val b=NativeMapStyleSession<Port>()
        assertTrue(a.receive(a.begin("identical-request")!!,first))
        assertTrue(b.receive(b.begin("identical-request")!!,replacement))
        assertFalse(a.admits(replacement));assertFalse(b.admits(first))
    }
}
