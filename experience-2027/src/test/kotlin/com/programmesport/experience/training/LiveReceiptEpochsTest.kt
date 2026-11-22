package com.programmesport.experience.training

import org.junit.Assert.*
import org.junit.Test

class LiveReceiptEpochsTest {
    @Test fun olderObservationOfTheSameVmCannotRollBackOrInvalidateTheRecentEpoch() {
        val epochs = LiveReceiptEpochs()
        epochs.bind(Any())
        assertEquals(LiveReceiptEpochs.Observation.ADVANCED, epochs.observe(1))
        assertEquals(LiveReceiptEpochs.Observation.ADVANCED, epochs.observe(2))
        assertEquals(LiveReceiptEpochs.Observation.STALE, epochs.observe(1))
        assertEquals(LiveReceiptEpochs.Observation.CURRENT, epochs.observe(2))
        assertEquals(LiveReceiptEpochs.Observation.ADVANCED, epochs.observe(3))
        assertEquals(LiveReceiptEpochs.Observation.STALE, epochs.observe(2))
    }

    @Test fun rebindingTheSameFlowPreservesItsMonotoneSequenceRatherThanReadmittingAnOldScreen() {
        val flow = Any()
        val epochs = LiveReceiptEpochs()
        assertTrue(epochs.bind(flow))
        epochs.observe(12)
        assertFalse(epochs.bind(flow))
        assertEquals(LiveReceiptEpochs.Observation.STALE, epochs.observe(0))
        assertEquals(LiveReceiptEpochs.Observation.CURRENT, epochs.observe(12))
    }

    @Test fun anotherVmInvalidatesTheCacheEvenAtTheSameNumberAndCanStartAgainAtZero() {
        val epochs = LiveReceiptEpochs()
        val first = Any()
        val second = Any()
        epochs.bind(first)
        epochs.observe(12)
        assertTrue(epochs.bind(second))
        assertEquals(LiveReceiptEpochs.Observation.ADVANCED, epochs.observe(12))
        assertFalse(epochs.bind(second))
        assertTrue(epochs.bind(Any()))
        assertEquals(LiveReceiptEpochs.Observation.ADVANCED, epochs.observe(0))
        assertEquals(LiveReceiptEpochs.Observation.CURRENT, epochs.observe(0))
    }

    @Test fun initialObservationAndLargeEpochsKeepTheirExactOrderWithoutOverflowArithmetic() {
        val epochs = LiveReceiptEpochs()
        assertEquals(LiveReceiptEpochs.Observation.ADVANCED, epochs.observe(0))
        assertEquals(LiveReceiptEpochs.Observation.CURRENT, epochs.observe(0))
        assertEquals(LiveReceiptEpochs.Observation.ADVANCED, epochs.observe(Long.MAX_VALUE))
        assertEquals(LiveReceiptEpochs.Observation.STALE, epochs.observe(Long.MAX_VALUE - 1))
        assertEquals(LiveReceiptEpochs.Observation.CURRENT, epochs.observe(Long.MAX_VALUE))
    }
}
