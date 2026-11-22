package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

/** SDK module state tests written only; no local JVM execution. */
class PrivateImageShareOwnerTest {
    @Test fun twoQueuedTapsBeforeRecompositionAdmitExactlyOnePreparation() {
        val owner=PrivateImageShareOwner();val gesture=owner.capture()
        val first=owner.begin(gesture)!!
        assertNull(owner.begin(gesture));assertTrue(owner.current(first))
    }
    @Test fun pausingBeforeChooserRetiresPreparationAndOldTapButFreshTapWorks() {
        val owner=PrivateImageShareOwner();val gesture=owner.capture();val old=owner.begin(gesture)!!
        owner.prepared(old,"owned")
        assertEquals("owned",owner.pause()!!.file);assertFalse(owner.current(old));assertNull(owner.begin(gesture))
        assertNotNull(owner.begin(owner.capture()))
    }
    @Test fun chooserPauseKeepsOnlyItsAlreadyAuthorizedFileAndReturnsItOnce() {
        val owner=PrivateImageShareOwner();val ticket=owner.begin(owner.capture())!!
        owner.prepared(ticket,"owned");assertTrue(owner.launch(ticket));assertFalse(owner.launch(ticket))
        assertNull(owner.pause());assertTrue(owner.current(ticket))
        assertEquals("owned",owner.finish(ticket));assertNull(owner.finish(ticket))
    }
    @Test fun closingBeforeNativePreparationReturnsPreventsLateFileAdoption() {
        val owner=PrivateImageShareOwner();val old=owner.begin(owner.capture())!!
        assertNull(owner.close());assertFalse(owner.prepared(old,"late"));assertFalse(owner.current(old))
    }
    @Test fun sourceDisposalReturnsOnlyItsOwnFileAndLateResultCannotReleaseReplacement() {
        val old=PrivateImageShareOwner();val first=old.begin(old.capture())!!;old.prepared(first,"first")
        assertEquals("first",old.close())
        val next=PrivateImageShareOwner();val second=next.begin(next.capture())!!;next.prepared(second,"second")
        assertNull(next.finish(first));assertTrue(next.current(second));assertEquals("second",next.close())
    }
    @Test fun staleOldFinishCannotClearANewerPreparationInTheSameSheet() {
        val owner=PrivateImageShareOwner();val first=owner.begin(owner.capture())!!
        owner.prepared(first,"first");owner.finish(first)
        val second=owner.begin(owner.capture())!!;owner.prepared(second,"second")
        assertNull(owner.finish(first));assertTrue(owner.current(second));assertEquals("second",owner.finish(second))
    }
}
