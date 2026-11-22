package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class BodyC14PhaseClockTest {
    @Test fun firstObservationWinsAndDrawClockNeverUsesActionAnchor() {
        var clock = 1_000L
        val receipt = BodyC14PhaseReceipt("a".repeat(40)) { clock }
        val open=receipt.beginOpen()
        clock = 1_050
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS)
        clock = 1_080
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS)
        receipt.draw(open, 9_000_000, 9_000_007)
        assertEquals(50L, receipt.snapshot()[BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS])
        assertEquals(7L, receipt.snapshot()[BodyC14PhaseReceipt.Phase.OPEN_MINIMAL_DRAW_DURATION])
        assertFalse(receipt.complete())
    }
    @Test fun independentRegionAnchorAndMissingPhasesCannotBecomeCompleteReceipt() {
        var clock = 100L
        val receipt = BodyC14PhaseReceipt("b".repeat(40)) { clock }
        val open=receipt.beginOpen()
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS, 110)
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_MINIMAL_HARDWARE_COMMIT, 120)
        receipt.draw(open,1_000,1_007)
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_INTERACTIVE_DETAILS_SEMANTICS, 150)
        clock = 200
        val region=receipt.beginRegion()
        receipt.observe(region,BodyC14PhaseReceipt.Phase.REGION_HISTORY_SEMANTICS, 230)
        assertEquals(30L, receipt.snapshot()[BodyC14PhaseReceipt.Phase.REGION_HISTORY_SEMANTICS])
        assertFalse(receipt.complete())
        assertThrows(IllegalArgumentException::class.java) {
            receipt.observe(region,BodyC14PhaseReceipt.Phase.REGION_MINIMAL_HARDWARE_COMMIT, 199)
        }
    }
    @Test fun zeroOrUnstampedShaIsRefused() {
        listOf("", "a".repeat(8), "0".repeat(40)).forEach { sha ->
            assertThrows(IllegalArgumentException::class.java) { BodyC14PhaseReceipt(sha) { 1 } }
        }
    }
    @Test fun oldActionOrAnotherReceiptCannotPopulateTheCurrentRegionEvenWithTheSameGenerationNumber() {
        var clock=100L
        val receipt=BodyC14PhaseReceipt("a".repeat(40)) {clock}
        val open=receipt.beginOpen()
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS,110)
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_MINIMAL_HARDWARE_COMMIT,120)
        receipt.draw(open,1_000,1_007)
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_INTERACTIVE_DETAILS_SEMANTICS,130)
        clock=200
        val region=receipt.beginRegion()
        val foreign=BodyC14PhaseReceipt("a".repeat(40)) {clock}.beginOpen()
        assertFalse(receipt.observe(open,BodyC14PhaseReceipt.Phase.REGION_HISTORY_SEMANTICS,210))
        assertFalse(receipt.observe(foreign,BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS,210))
        assertFalse(receipt.draw(open,2_000,2_007))
        assertFalse(receipt.observe(region,BodyC14PhaseReceipt.Phase.OPEN_MINIMAL_HARDWARE_COMMIT,210))
        receipt.draw(region,2_000,2_007)
        receipt.observe(region,BodyC14PhaseReceipt.Phase.REGION_MINIMAL_HARDWARE_COMMIT,220)
        receipt.observe(region,BodyC14PhaseReceipt.Phase.REGION_HISTORY_SEMANTICS,230)
        assertTrue(receipt.complete())
        assertEquals(7,receipt.snapshot().size)
    }
    @Test fun regionCannotStartFromAnIncompleteOrCausallyInvertedOpenPhaseSet() {
        val receipt=BodyC14PhaseReceipt("a".repeat(40)) {100L}
        val open=receipt.beginOpen()
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_INTERACTIVE_DETAILS_SEMANTICS,120)
        assertThrows(IllegalStateException::class.java) {receipt.beginRegion()}
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_KNOWN_FACTS_SEMANTICS,130)
        receipt.observe(open,BodyC14PhaseReceipt.Phase.OPEN_MINIMAL_HARDWARE_COMMIT,110)
        receipt.draw(open,1_000,1_007)
        assertThrows(IllegalStateException::class.java) {receipt.beginRegion()}
        assertFalse(receipt.complete())
    }
}
