package com.programmesport

import com.programmesport.chemin.c5.D37PersonalDescent
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class PersonalBenchmarkRecordSafetyTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private fun personal(id: String, protocol: String = D37PersonalDescent.ID, seconds: Double = 180.0, segment: String = "SYNTHETIC A") =
        TestResult(id, protocol, seconds, now - if (id.endsWith("1")) 2000 else 1000, true, true,
            context = "standardized", version = D37PersonalDescent.VERSION, seconds = seconds,
            conditions = BenchmarkConditions("SYNTHETIC declared segment", warmupDose = 0,
                manual = ManualProtocolConditions(protocol, segmentId = segment, weather = "dry", segmentDirection = "forward", poles = false)))
    private fun ordinary() = TestResult("SYNTHETIC-hang", "hang_max", 40.0, now - 500, true, true)

    @Test fun automaticRecordsExcludeBothPersonalProtocolsInsteadOfRewardingMoreSecondsOrMixingSegments() {
        val times = listOf(personal("SYNTHETIC-1"), personal("SYNTHETIC-2", seconds = 190.0),
            personal("SYNTHETIC-3", segment = "SYNTHETIC other segment"),
            personal("SYNTHETIC-4", "loaded_walk_personal_v1"), personal("SYNTHETIC-5").copy(version = "unknown"))
        val wall = JournalNovelties.recordsWall(emptyList(), emptyList(), times + ordinary(), ZoneOffset.UTC)
        assertEquals(listOf(ordinary().id), wall.rows.map { it.sourceId })
        assertEquals(RecordStatus.FIRST_MARK, wall.rows.single().status)
        assertFalse(wall.writes)
    }

    @Test fun actualAssistantRecordReadNeverPresentsPersonalTimingAsABestOrLeaksItThroughRecordLookup() {
        val times = listOf(personal("SYNTHETIC-1"), personal("SYNTHETIC-2", seconds = 190.0),
            personal("SYNTHETIC-3", "loaded_walk_personal_v1"))
        val world = AssistantWorld(pack, Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings()), emptyList(), tests = times + ordinary(), now = now, zone = ZoneOffset.UTC)
        for (question in listOf("Mes records ?", "Mon record aux tests ?")) {
        val read = requireNotNull(AssistantJournalReads.read(question, world, AssistantProposal(question, emptyList(), emptyList())))
        val output = read.fallback + read.facts.joinToString()
        assertFalse(output, output.contains(pack.tests.single { it.id == D37PersonalDescent.ID }.name))
        assertFalse(output, output.contains("loaded_walk_personal_v1"))
        assertTrue(output, output.contains("40"))
        assertTrue(read.proposal.intents.isEmpty())
        }
    }

    @Test fun genericBenchmarkReviewCannotPromotePersonalTimingEvenWithUnrelatedCourseMetadata() {
        val course = BenchmarkCourse("track", true, true, 300, 400)
        val a = personal("SYNTHETIC-1").let { it.copy(conditions = it.conditions!!.copy(course = course)) }
        val b = personal("SYNTHETIC-2", seconds = 190.0).let { it.copy(conditions = it.conditions!!.copy(course = course)) }
        for (protocol in listOf(D37PersonalDescent.ID, "loaded_walk_personal_v1")) {
            val history = listOf(a.copy(protocol = protocol), b.copy(protocol = protocol))
            val comparison = BenchmarkReview.compare(history, b.id, now)
            assertNull(comparison.best); assertNull(comparison.median); assertEquals(0, comparison.count)
            assertTrue(BenchmarkReview.comparable(history, history.last()).isEmpty())
        }
        val history = listOf(a.copy(protocol = "run_5k", lowerIsBetter = true), b.copy(protocol = "run_5k", lowerIsBetter = true))
        assertEquals(a.id, BenchmarkReview.compare(history, b.id, now).best!!.id)
    }
    @Test fun personallyQualifiedTimingWithAddedMeasuredCourseMetadataNeverBecomesRunningPaceEvidence() {
        val course = BenchmarkCourse("track", true, true, 300, 400)
        val personal = listOf(D37PersonalDescent.ID, "loaded_walk_personal_v1").mapIndexed { index, protocol ->
            personal("SYNTHETIC-personal-$index", protocol).let {
                it.copy(distanceM = 1000.0, conditions = it.conditions!!.copy(course = course))
            }
        }
        // The legacy manual admission actually accepts this payload; the reader must preserve its personal nature.
        assertTrue(D37PersonalDescent.qualified(pack, personal.first(), now))
        val run = personal.first().copy(id = "SYNTHETIC-run", protocol = "run_5k",
            version = pack.tests.single { it.id == "run_5k" }.version)
        val journal = SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(timeZoneId = "UTC")), tests = personal + run)
        val findings = SelfCompute.findings(SelfCompute.prepare(pack, journal, now, coach = false))
        assertTrue(findings.any { it.subject == "run:test:run_5k" })
        assertEquals(emptyList<String>(), findings.filter { f -> f.subject.startsWith("run:test:") &&
            f.sources.any { source -> personal.any { it.id == source.id } } }.map { it.subject })
    }

}
