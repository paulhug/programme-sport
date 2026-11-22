package com.programmesport.adaptive

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.internal.runners.statements.RunAfters
import org.junit.internal.runners.statements.RunBefores
import org.junit.runners.model.FrameworkMethod
import org.junit.runners.model.Statement

/** Actual JUnit before/after ordering and production pure guards; no Android or database proof is claimed. */
class NativeFiveContinuityAdmissionTest {
    private val source = "f8dbd0e20afd862a32ef957ca11b4e3e6a050526"
    private fun identity() = D20FixturePolicy.Identity(
        appPackage = D20FixturePolicy.APP, appBuildType = "d20", appIsolated = true,
        appSource = source, installedSource = source, installedKind = D20FixturePolicy.KIND,
        testPackage = D20FixturePolicy.TEST_APP, testSource = source, testIsolated = true,
        instrumentationTarget = D20FixturePolicy.APP, signaturesMatch = true,
        runningUid = 10_321, targetUid = 10_321,
    )

    internal class Fixture(
        val identity: D20FixturePolicy.Identity,
        val request: D20FixturePolicy.Request,
        val marker: String?,
        val read: Boolean,
        val optIn: Boolean = true,
        val rootExists: Boolean = read,
        val readyExists: Boolean = read,
        val receiptExists: Boolean = false,
        val sameProcess: Boolean = false,
    ) {
        val admission = NativeFixtureAdmission()
        var phase: NativeFiveContinuityPolicy.Phase? = null
        var writerInitialization = 0
        var readerInitialReset = 0
        var restoreOriginal = 0
        var body = 0

        @Before fun setup() {
            val policy = NativeFiveContinuityPolicy
            val run = "SYNTHETIC_five_20261103"
            admission.verify {
                phase = checkNotNull(policy.admit(policy.SUITE, if (read) policy.READ else policy.WRITE,
                    if (read) "read" else "write", optIn, run))
                // The Android caller uses requireNativeD20Fixture(), which delegates to this exact guard.
                check(D20FixturePolicy.refusal(identity, request, marker) == null)
                check(policy.acceptsRunState(checkNotNull(phase), rootExists, readyExists, receiptExists))
                if (read) {
                    val writer = NativeFiveContinuityPolicy.ProcessIdentity(101, 1_000L)
                    val checkpoint = NativeFiveContinuityPolicy.Checkpoint(request.source, run, policy.SUITE,
                        policy.WRITE, policy.READ, "write", true, true, writer, 1_500L)
                    val reader = if (sameProcess) writer else NativeFiveContinuityPolicy.ProcessIdentity(202, 2_000L)
                    check(policy.admitsReader(checkpoint, run, request.source, reader))
                }
            }
            if (phase == NativeFiveContinuityPolicy.Phase.WRITE) writerInitialization++
            // Reader admission and assertions intentionally have no reset path.
        }

        @After fun cleanup() {
            if (admission.admitted && phase == NativeFiveContinuityPolicy.Phase.READ) restoreOriginal++
        }
    }

    private fun fixture(read: Boolean, identity: D20FixturePolicy.Identity = identity(), marker: String? = D20FixturePolicy.marker(source),
        request: D20FixturePolicy.Request = D20FixturePolicy.Request(true, true, source)) =
        Fixture(identity, request, marker, read)

    private fun execute(fixture: Fixture, failBody: Boolean = false) {
        val body = object : Statement() {
            override fun evaluate() {
                fixture.body++
                check(!failBody) { "SYNTHETIC_READER_ASSERTION_FAILED" }
            }
        }
        val setup = RunBefores(body, listOf(FrameworkMethod(Fixture::class.java.getMethod("setup"))), fixture)
        RunAfters(setup, listOf(FrameworkMethod(Fixture::class.java.getMethod("cleanup"))), fixture).evaluate()
    }

    private fun assertRefusedWithoutMutation(fixture: Fixture) {
        assertNotNull(runCatching { execute(fixture) }.exceptionOrNull())
        assertFalse(fixture.admission.admitted)
        assertEquals(0, fixture.writerInitialization)
        assertEquals(0, fixture.readerInitialReset)
        assertEquals(0, fixture.restoreOriginal)
        assertEquals(0, fixture.body)
    }

    @Test fun allInstalledD20ActorsAndUidMustAgreeBeforeEitherPhaseCanMutate() {
        val good = identity()
        val invalid = listOf(good.copy(appPackage = "com.programmesport.adaptive.debug"),
            good.copy(appBuildType = "debug"), good.copy(appIsolated = false), good.copy(installedKind = "other"),
            good.copy(testPackage = "com.programmesport.adaptive.debug.test"), good.copy(testIsolated = false),
            good.copy(instrumentationTarget = "com.programmesport.adaptive.debug"), good.copy(signaturesMatch = false),
            good.copy(runningUid = 10_322), good.copy(targetUid = 9999, runningUid = 9999),
            good.copy(appSource = "a".repeat(40)), good.copy(installedSource = "a".repeat(40)),
            good.copy(testSource = "a".repeat(40)))
        for (read in listOf(false, true)) for (actor in invalid) assertRefusedWithoutMutation(fixture(read, actor))
    }

    @Test fun absentWrongAndUnboundedMarkersCannotAuthorizeCleanupFromAFailedBefore() {
        for (read in listOf(false, true)) for (marker in listOf(null, "", "fixture-only", D20FixturePolicy.marker(source) + "\n",
            D20FixturePolicy.marker("a".repeat(40)), "x".repeat(129))) {
            assertRefusedWithoutMutation(fixture(read, marker = marker))
        }
    }

    @Test fun bothExistingD20OptInsAndTheSpecificContinuityOptInRemainRequired() {
        for (read in listOf(false, true)) {
            assertRefusedWithoutMutation(fixture(read, request = D20FixturePolicy.Request(false, true, source)))
            assertRefusedWithoutMutation(fixture(read, request = D20FixturePolicy.Request(true, false, source)))
            assertRefusedWithoutMutation(Fixture(identity(), D20FixturePolicy.Request(true, true, source),
                D20FixturePolicy.marker(source), read, optIn = false))
        }
    }

    @Test fun aReusedWriterAndUncommittedOrSameProcessReaderNeverReachResetOrRestore() {
        val request = D20FixturePolicy.Request(true, true, source)
        val marker = D20FixturePolicy.marker(source)
        assertRefusedWithoutMutation(Fixture(identity(), request, marker, false, rootExists = true))
        assertRefusedWithoutMutation(Fixture(identity(), request, marker, false, receiptExists = true))
        assertRefusedWithoutMutation(Fixture(identity(), request, marker, true, readyExists = false))
        assertRefusedWithoutMutation(Fixture(identity(), request, marker, true, receiptExists = true))
        assertRefusedWithoutMutation(Fixture(identity(), request, marker, true, sameProcess = true))
    }

    @Test fun anAdmittedWriterOnlyInitializesWhileAnAdmittedReaderNeverResets() {
        val write = fixture(false)
        execute(write)
        assertEquals(1, write.writerInitialization)
        assertEquals(0, write.readerInitialReset)
        assertEquals(0, write.restoreOriginal)
        val read = fixture(true)
        execute(read)
        assertEquals(0, read.writerInitialization)
        assertEquals(0, read.readerInitialReset)
        assertEquals(1, read.body)
        assertEquals(1, read.restoreOriginal)
    }

    @Test fun aReaderAssertionFailureStillRestoresOnlyItsAlreadyAdmittedInitialFixture() {
        val read = fixture(true)
        assertEquals("SYNTHETIC_READER_ASSERTION_FAILED", runCatching { execute(read, true) }.exceptionOrNull()?.message)
        assertEquals(0, read.readerInitialReset)
        assertEquals(0, read.writerInitialization)
        assertEquals(1, read.body)
        assertEquals(1, read.restoreOriginal)
    }
}
