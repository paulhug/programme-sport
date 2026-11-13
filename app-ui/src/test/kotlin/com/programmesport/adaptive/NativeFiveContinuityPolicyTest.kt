package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeFiveContinuityPolicyTest {
    private val policy = NativeFiveContinuityPolicy
    private val run = "SYNTHETIC_five_20261103"
    private val source = "f8dbd0e20afd862a32ef957ca11b4e3e6a050526"
    private val writer = NativeFiveContinuityPolicy.ProcessIdentity(101, 1_000L)
    private val reader = NativeFiveContinuityPolicy.ProcessIdentity(202, 2_000L)
    private val checkpoint = NativeFiveContinuityPolicy.Checkpoint(
        source, run, policy.SUITE, policy.WRITE, policy.READ, "write", true, true, writer, 1_500L,
    )

    @Test fun onlyTheTwoExactMethodAndPhasePairsCanEnter() {
        assertEquals(NativeFiveContinuityPolicy.Phase.WRITE, policy.admit(policy.SUITE, policy.WRITE, "write", true, run))
        assertEquals(NativeFiveContinuityPolicy.Phase.READ, policy.admit(policy.SUITE, policy.READ, "read", true, run))
        for (method in listOf(policy.WRITE, policy.READ)) {
            for (phase in listOf(null, "", "WRITE", "READ", "recreate", "resume", "write,read", " write", "read\n")) {
                assertNull("$method / $phase", policy.admit(policy.SUITE, method, phase, true, run))
            }
        }
        assertNull(policy.admit(policy.SUITE, policy.WRITE, "read", true, run))
        assertNull(policy.admit(policy.SUITE, policy.READ, "write", true, run))
    }

    @Test fun anotherSuiteOrAnExpandedMethodCannotBorrowTheFiveOptIn() {
        for (suite in listOf("", "com.programmesport.adaptive.NativeFiveAmbitionsDeviceTest", policy.SUITE + "Extra")) {
            assertNull(policy.admit(suite, policy.WRITE, "write", true, run))
        }
        for (method in listOf("", "unknown", policy.WRITE + "[0]", policy.WRITE + "," + policy.READ)) {
            assertNull(policy.admit(policy.SUITE, method, "write", true, run))
        }
        assertNull(policy.admit(policy.SUITE, policy.WRITE, "write", false, run))
        assertNull(policy.admit(policy.SUITE, policy.READ, "read", false, run))
    }

    @Test fun pathTraversalAndUnboundedRunIdsAreRefusedAtBothPhases() {
        for (bad in listOf("", "seven77", "a".repeat(65), "../run12345", "run12345/other", "run12345\\other",
            "run12345\n", "run12345\u0000", " run12345", "run12345.", "r\u00e9sum\u00e912345")) {
            assertNull(bad, policy.admit(policy.SUITE, policy.WRITE, "write", true, bad))
            assertNull(bad, policy.admit(policy.SUITE, policy.READ, "read", true, bad))
        }
        for (good in listOf("a".repeat(8), "a".repeat(64), "Ab_09-xy")) {
            assertNotNull(policy.admit(policy.SUITE, policy.WRITE, "write", true, good))
        }
    }

    @Test fun aRepeatedWriterCannotOverwriteAnIncompleteOrCompletedRun() {
        val phase = NativeFiveContinuityPolicy.Phase.WRITE
        assertTrue(policy.acceptsRunState(phase, false, false, false))
        for (root in listOf(false, true)) for (ready in listOf(false, true)) for (receipt in listOf(false, true)) {
            if (root || ready || receipt) assertFalse(policy.acceptsRunState(phase, root, ready, receipt))
        }
    }

    @Test fun aReaderRequiresItsCommittedRootAndCannotReplayACompletedReceipt() {
        val phase = NativeFiveContinuityPolicy.Phase.READ
        assertTrue(policy.acceptsRunState(phase, true, true, false))
        for (root in listOf(false, true)) for (ready in listOf(false, true)) for (receipt in listOf(false, true)) {
            if (!root || !ready || receipt) assertFalse(policy.acceptsRunState(phase, root, ready, receipt))
        }
    }

    @Test fun anIndependentReaderMustHaveBothANewPidAndANewerBirthAfterCommit() {
        assertTrue(policy.admitsReader(checkpoint, run, source, reader))
        assertTrue(policy.admitsReader(checkpoint, run, source, reader.copy(startElapsedMs = 1_500L)))
        for (bad in listOf(reader.copy(pid = writer.pid), reader.copy(pid = 0), reader.copy(pid = -1),
            reader.copy(startElapsedMs = writer.startElapsedMs), reader.copy(startElapsedMs = 999),
            reader.copy(startElapsedMs = 1_499), reader.copy(startElapsedMs = -1))) {
            assertFalse("$bad", policy.admitsReader(checkpoint, run, source, bad))
        }
    }

    @Test fun anInvalidWriterOrImpossibleCheckpointClockCannotQualifyDeath() {
        for (bad in listOf(checkpoint.copy(writer = writer.copy(pid = 0)),
            checkpoint.copy(writer = writer.copy(pid = -1)),
            checkpoint.copy(writer = writer.copy(startElapsedMs = 0)),
            checkpoint.copy(writer = writer.copy(startElapsedMs = -1)),
            checkpoint.copy(checkpointElapsedMs = 999), checkpoint.copy(checkpointElapsedMs = Long.MAX_VALUE))) {
            assertFalse("$bad", policy.admitsReader(bad, run, source, reader))
        }
    }

    @Test fun readyDataFromAnotherRunSourceOrPhaseCannotBeResumed() {
        val bad = listOf(checkpoint.copy(run = run + "other"), checkpoint.copy(source = "a".repeat(40)),
            checkpoint.copy(suite = "com.programmesport.adaptive.NativeFiveAmbitionsDeviceTest"),
            checkpoint.copy(writerMethod = policy.READ), checkpoint.copy(writerMethod = policy.WRITE + "[0]"),
            checkpoint.copy(readerMethod = policy.WRITE), checkpoint.copy(phase = "read"),
            checkpoint.copy(phase = "WRITE"), checkpoint.copy(synthetic = false), checkpoint.copy(committed = false))
        for (item in bad) assertFalse("$item", policy.admitsReader(item, run, source, reader))
        assertFalse(policy.admitsReader(checkpoint, run + "other", source, reader))
        assertFalse(policy.admitsReader(checkpoint, run, "a".repeat(40), reader))
    }

    @Test fun evenASelfConsistentCheckpointNeedsABoundedRunAndRealSourceSha() {
        for (badSource in listOf("", "0".repeat(40), "A".repeat(40), "a".repeat(39), "a".repeat(41), "../" + "a".repeat(37))) {
            assertFalse(policy.admitsReader(checkpoint.copy(source = badSource), run, badSource, reader))
        }
        for (badRun in listOf("short", "../run12345", "a".repeat(65))) {
            assertFalse(policy.admitsReader(checkpoint.copy(run = badRun), badRun, source, reader))
        }
    }
}
