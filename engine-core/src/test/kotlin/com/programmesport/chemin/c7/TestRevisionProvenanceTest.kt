package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class TestRevisionProvenanceTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val protocol = pack.tests.single { it.id == "hang_max" }
    private val test = TestResult("synthetic-exact-test", protocol.id, 40.0, now - 10000,
        true, true, context = "standardized", version = protocol.version, attempt = "synthetic-exact-test",
        conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
    private fun head(result: TestResult, revision: String = "real-test-head", recorded: Long = now - 1000) =
        Entry(revision, result.id, "test", result.at, recorded, "UTC", Codec.json.encodeToString(result))
    private fun facts(before: List<Entry>, after: List<Entry>) = RevisionFactsReader.read(pack,
        AmbitionAdoption.facts(pack, before, now).journal, AmbitionAdoption.facts(pack, after, now).journal,
        emptyList(), emptyList(), now)

    @Test fun aNewResultUsesItsOwnCanonicalEventAndRecordedTime() {
        val actual = head(test)
        val neighbour = head(test.copy(id = "synthetic-neighbour", attempt = "synthetic-neighbour"), "newer-neighbour", now)
        val change = facts(emptyList(), listOf(actual, neighbour)).changes.single { it.cause == test.id }
        assertEquals(actual.recorded, change.at)
        assertEquals(SourceRef("test", test.id, actual.id, actual.recorded), change.references.single())
        assertNotEquals(test.version, change.references.single().revision)
    }

    @Test fun aCorrectionUsesTheAmendmentRatherThanTheOldMeasurementDate() {
        val old = head(test)
        val revised = head(test.copy(value = 44.0, seconds = 44.0), "real-corrected-head", now)
            .copy(supersedes = old.id)
        val change = facts(listOf(old), listOf(revised)).changes.single { it.kind == RevisionChangeKind.RESULT_CORRECTED }
        assertEquals(now, change.at)
        assertEquals(SourceRef("test", test.id, revised.id, now), change.references.single())
    }

    @Test fun removalUsesItsExactTombstoneAndAnAbsentTombstoneKeepsOnlyTheRealArchive() {
        val old = head(test)
        val tombstone = old.copy(id = "real-deleted-head", deleted = true, payload = "null", recorded = now, supersedes = old.id)
        val removed = facts(listOf(old), listOf(tombstone)).changes.single { it.kind == RevisionChangeKind.RESULT_WITHDRAWN }
        assertEquals(SourceRef("test", test.id, tombstone.id, now), removed.references.single())
        val missing = facts(listOf(old), emptyList()).changes.single { it.kind == RevisionChangeKind.RESULT_WITHDRAWN }
        assertEquals(SourceRef("test", test.id, old.id, old.recorded), missing.references.single())
    }
}
