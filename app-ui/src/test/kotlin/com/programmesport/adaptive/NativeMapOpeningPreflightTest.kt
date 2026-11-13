package com.programmesport.adaptive

import java.io.File
import java.nio.file.Files
import org.junit.Test
import org.junit.Assert.*

class NativeMapOpeningPreflightTest {
    private val source="a".repeat(40)
    private val run="cw082-test-run"
    private val scenario="reopen-after-process-death"
    private fun withRoot(block:(File)->Unit) {
        val root=Files.createTempDirectory("cw082-opening-preflight-").toFile()
        try {block(root)} finally {root.deleteRecursively()}
    }
    private fun refused(block:()->Unit) {
        try {block();fail("Expected refusal")} catch(_:IllegalStateException) {}
    }
    @Test fun fixtureRefusalCannotCreateAnEvidenceDestination()=withRoot {root ->
        refused {NativeMapOpeningPreflight.prepare(root,source,run,scenario) {error("D20_FIXTURE_REFUSED")}}
        assertTrue(root.listFiles()!!.isEmpty())
    }
    @Test fun validationPrecedesDestinationCreationAndClaimDoesNotValidateAgain()=withRoot {root ->
        var validations=0
        val prepared=NativeMapOpeningPreflight.prepare(root,source,run,scenario) {
            validations++;assertTrue(root.listFiles()!!.isEmpty())
        }
        val owner=Any()
        prepared.requireUnclaimed(source,run)
        val folder=prepared.claim(owner,source,run,scenario)
        assertTrue(folder.isDirectory)
        prepared.begin(owner)
        assertEquals(1,validations)
    }
    @Test fun wrongSourceRunOrScenarioCannotClaimAnAdmittedDestination()=withRoot {root ->
        val p=NativeMapOpeningPreflight.prepare(root,source,run,scenario) {}
        refused {p.claim(Any(),"b".repeat(40),run,scenario)}
        refused {p.claim(Any(),source,"cw082-other-run",scenario)}
        refused {p.claim(Any(),source,run,"reopen-baseline")}
        val owner=Any();p.claim(owner,source,run,scenario);p.begin(owner)
    }
    @Test fun aClaimedDestinationCannotBeReusedEvenByTheSameOwner()=withRoot {root ->
        val p=NativeMapOpeningPreflight.prepare(root,source,run,scenario) {}
        val owner=Any();p.claim(owner,source,run,scenario)
        refused {p.claim(owner,source,run,scenario)}
        refused {p.claim(Any(),source,run,scenario)}
        refused {p.requireUnclaimed(source,run)}
    }
    @Test fun onlyTheClaimedOwnerCanBeginExactlyOneOpening()=withRoot {root ->
        val p=NativeMapOpeningPreflight.prepare(root,source,run,scenario) {}
        val owner=Any()
        refused {p.begin(owner)}
        p.claim(owner,source,run,scenario)
        refused {p.begin(Any())}
        p.begin(owner)
        refused {p.begin(owner)}
    }
    @Test fun anExistingEvidenceDestinationNeverGetsOverwritten()=withRoot {root ->
        val p=NativeMapOpeningPreflight.prepare(root,source,run,scenario) {}
        val marker=File(p.claim(Any(),source,run,scenario),"existing-proof")
        marker.writeText("preserve")
        refused {NativeMapOpeningPreflight.prepare(root,source,run,scenario) {}}
        assertEquals("preserve",marker.readText())
    }
}
