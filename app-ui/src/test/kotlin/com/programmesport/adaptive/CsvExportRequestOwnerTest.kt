package com.programmesport.adaptive

import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

/** SDK module tests written, not locally executed. No provider or filesystem writes. */
class CsvExportRequestOwnerTest {
    @Test fun twoCapturedClicksAndDuplicateAuthenticationAdmitOneWrite() {
        val source=Any();val owner=CsvExportRequestOwner({1},{source},{it===source})
        val gesture=owner.capture();val ticket=owner.begin(gesture)!!
        assertNull(owner.begin(gesture));assertTrue(owner.launch(ticket));assertFalse(owner.launch(ticket))
        assertTrue(owner.returned(ticket));assertFalse(owner.returned(ticket))
        assertTrue(owner.authenticate(ticket));assertFalse(owner.authenticate(ticket))
        assertTrue(owner.admit(ticket));assertFalse(owner.admit(ticket))
    }
    @Test fun replacementWithSameIdentifiersCannotUseOlderGestureOrTicket() {
        var epoch=1L;var source=Any()
        val owner=CsvExportRequestOwner({epoch},{source},{it===source})
        val gesture=owner.capture();val ticket=owner.begin(gesture)!!;owner.launch(ticket)
        epoch++;source=Any()
        assertFalse(owner.current(ticket));assertFalse(owner.returned(ticket));owner.finish(ticket)
        assertNull(owner.begin(gesture));assertNotNull(owner.begin(owner.capture()))
    }
    @Test fun oldPickerResultCannotRetireNewRequestAfterCancel() {
        val source=Any();val owner=CsvExportRequestOwner({1},{source},{it===source})
        val old=owner.begin(owner.capture())!!;owner.launch(old);owner.returned(old);owner.finish(old)
        val fresh=owner.begin(owner.capture())!!;owner.launch(fresh)
        assertFalse(owner.returned(old));assertFalse(owner.finish(old));assertTrue(owner.current(fresh))
    }
    @Test fun pauseRetiresOldConfirmButPreservesAlreadyLaunchedPicker() {
        val source=Any();val owner=CsvExportRequestOwner({1},{source},{it===source})
        val oldGesture=owner.capture();val ticket=owner.begin(oldGesture)!!
        assertSame(ticket,owner.pause());assertNull(owner.begin(oldGesture))
        val fresh=owner.begin(owner.capture())!!;owner.launch(fresh)
        assertNull(owner.pause());assertTrue(owner.current(fresh))
    }
    @Test fun disposedOrHiddenOwnerCannotAdmitADeferredAuthenticationCallback() {
        var allowed=true;val source=Any();val owner=CsvExportRequestOwner({1},{source},{it===source},{allowed})
        val ticket=owner.begin(owner.capture())!!;owner.launch(ticket);owner.returned(ticket)
        allowed=false;assertFalse(owner.admit(ticket))
        owner.close();allowed=true;assertFalse(owner.admit(ticket))
    }
    @Test fun retirementPreventsBufferedWriterCloseFromSendingAStoredSuffix() {
        var current=true;val sent=ByteArrayOutputStream()
        val checked=SourceCheckedCsvOutput(sent) {if(!current)throw CsvExportRetired()}
        val writer=checked.bufferedWriter();writer.write("SYNTHETIC private suffix")
        current=false
        assertThrows(CsvExportRetired::class.java) {writer.close()}
        assertEquals(0,sent.size())
    }
}
