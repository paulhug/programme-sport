package com.programmesport.adaptive

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.internal.runners.statements.RunAfters
import org.junit.internal.runners.statements.RunBefores
import org.junit.runners.model.FrameworkMethod
import org.junit.runners.model.Statement
import java.nio.file.Files

/** Exercise JUnit's actual before/after statements; no Android database or Repository is substituted. */
class NativeFixtureAdmissionTest {
    class Fixture(val deny: Boolean) {
        internal val admission = NativeFixtureAdmission()
        var checks = 0
        var initialReset = 0
        var cleanupReset = 0
        var body = 0

        @Before fun setup() {
            admission.verify {
                checks++
                check(!deny) { "SYNTHETIC_FIXTURE_IDENTITY_REFUSED" }
            }
            initialReset++
        }
        @After fun cleanup() {
            if (admission.admitted) cleanupReset++
        }
    }

    private fun execute(fixture: Fixture, bodyFails: Boolean = false) {
        val body = object : Statement() {
            override fun evaluate() {
                fixture.body++
                check(!bodyFails) { "SYNTHETIC_TEST_BODY_FAILURE" }
            }
        }
        val before = RunBefores(body, listOf(FrameworkMethod(Fixture::class.java.getMethod("setup"))), fixture)
        RunAfters(before, listOf(FrameworkMethod(Fixture::class.java.getMethod("cleanup"))), fixture).evaluate()
    }

    @Test fun aRejectedBeforeCannotResetAnythingDuringAfter() {
        val fixture = Fixture(deny = true)
        val failure = runCatching { execute(fixture) }.exceptionOrNull()
        assertEquals("SYNTHETIC_FIXTURE_IDENTITY_REFUSED", failure?.message)
        assertEquals(1, fixture.checks)
        assertEquals(0, fixture.initialReset)
        assertEquals(0, fixture.cleanupReset)
        assertEquals(0, fixture.body)
        assertFalse(fixture.admission.admitted)
    }

    @Test fun anAdmittedFixtureStillResetsAndCleansUp() {
        val fixture = Fixture(deny = false)
        execute(fixture)
        assertEquals(1, fixture.initialReset)
        assertEquals(1, fixture.cleanupReset)
        assertEquals(1, fixture.body)
    }

    @Test fun aFailedTestBodyStillCleansAnAdmittedFixture() {
        val fixture = Fixture(deny = false)
        assertEquals("SYNTHETIC_TEST_BODY_FAILURE", runCatching { execute(fixture, bodyFails = true) }.exceptionOrNull()?.message)
        assertEquals(1, fixture.initialReset)
        assertEquals(1, fixture.cleanupReset)
        assertEquals(1, fixture.body)
    }

    @Test fun isolatedAdmissionNamesOnlyTheReviewedMethods() {
        val functional = "com.programmesport.adaptive.NativeFunctionalConvergenceTest"
        val platform = "com.programmesport.adaptive.NativePlatformDurabilityTest"
        assertEquals(D20FixtureScenarios.Kind.BACKUP, D20FixtureScenarios.kind(platform,
            "aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts", true))
        assertEquals(D20FixtureScenarios.Kind.SPORT_SMOKE, D20FixtureScenarios.kind(functional,
            "sessionNavigationNotificationActivityRecreationAndActualFinish", true))
        assertEquals(D20FixtureScenarios.Kind.SPORT_SMOKE, D20FixtureScenarios.kind(functional,
            "weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity", true))
        assertEquals(D20FixtureScenarios.Kind.DOCUMENTS, D20FixtureScenarios.kind(functional,
            "contentResolverTcxPreviewSurvivesActivityRecreationAndFailedReplacementWithoutImplicitImport"))
        assertNull(D20FixtureScenarios.kind(platform, "nativeCipherMillionFinePointsRevisitAndReopenExactly"))
        assertNull(D20FixtureScenarios.kind(platform, "sessionNavigationNotificationActivityRecreationAndActualFinish"))
        assertNull(D20FixtureScenarios.kind(functional, "sessionNavigationNotificationActivityRecreationAndActualFinish[unreviewed]"))
        assertNull(D20FixtureScenarios.kind(platform, "aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts"))
        assertNull(D20FixtureScenarios.kind(functional, "sessionNavigationNotificationActivityRecreationAndActualFinish"))
        assertNull(D20FixtureScenarios.kind(functional, "weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity"))
    }

    @Test fun missingMarkerIsNeverCreatedByAdmission() {
        val root = Files.createTempDirectory("d20-admission-missing").toFile()
        try {
            val marker = root.resolve("marker")
            assertEquals("EXISTING_DISPOSABLE_DEBUG_MARKER_REQUIRED", runCatching {
                requireExistingNativeDebugFixture("com.programmesport.adaptive.debug", true, true, marker)
            }.exceptionOrNull()?.message)
            assertFalse(marker.exists())
        } finally { root.deleteRecursively() }
    }

    @Test fun invalidMarkerIsNeverRepairedByAdmission() {
        val marker = Files.createTempFile("d20-admission-invalid", ".txt").toFile()
        try {
            for (contents in listOf("fixture-only\n", "fixture-evil", "", "fixture-only".repeat(100))) {
                marker.writeText(contents)
                assertEquals("EXISTING_DISPOSABLE_DEBUG_MARKER_REQUIRED", runCatching {
                    requireExistingNativeDebugFixture("com.programmesport.adaptive.debug", true, true, marker)
                }.exceptionOrNull()?.message)
                assertEquals(contents, marker.readText())
            }
        } finally { marker.delete() }
    }

    @Test fun anExactDebugMarkerNeverAdmitsPersonalPhysicalUser0() {
        val marker = Files.createTempFile("d20-admission-personal", ".txt").toFile()
        try {
            marker.writeText("fixture-only")
            assertEquals("PERSONAL_DEBUG_USER0_REFUSED", runCatching {
                requireExistingNativeDebugFixture("com.programmesport.adaptive.debug", false, true, marker)
            }.exceptionOrNull()?.message)
            assertEquals("fixture-only", marker.readText())
        } finally { marker.delete() }
    }

    @Test fun onlyInitializedEmulatorOrSecondaryDebugUserAreAdmitted() {
        val marker = Files.createTempFile("d20-admission-good", ".txt").toFile()
        try {
            marker.writeText("fixture-only")
            requireExistingNativeDebugFixture("com.programmesport.adaptive.debug", true, true, marker)
            requireExistingNativeDebugFixture("com.programmesport.adaptive.debug", false, false, marker)
            assertEquals("DEBUG_FIXTURE_PACKAGE_REQUIRED", runCatching {
                requireExistingNativeDebugFixture("com.programmesport.adaptive", true, false, marker)
            }.exceptionOrNull()?.message)
            assertEquals("fixture-only", marker.readText())
        } finally { marker.delete() }
    }
}
