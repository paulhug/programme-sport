package com.programmesport.experience.chapters

import com.programmesport.TestResult
import com.programmesport.experience.copilot.SelfNode
import com.programmesport.experience.copilot.SelfWorld
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ChaptersTestRecordComparabilityTest {
    private val zone = ZoneId.of("UTC")
    private fun at(day: Int) = LocalDate.of(2026, 5, day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun result(id: String, value: Double, day: Int, version: String = "1.0.0", lower: Boolean = false) =
        TestResult(id, "synthetic-protocol", value, at(day), true, true, version = version, lowerIsBetter = lower)
    private fun world(vararg tests: TestResult) = SelfWorld(tests=tests.toList(), now=at(20), zone=zone)
    private fun records(w: SelfWorld) = Chapters.moments(w).filter { it.kind == MomentKind.RECORD_TEST }

    @Test fun aNewProtocolVersionCannotBeARecordAgainstThePreviousVersion() {
        val w = world(result("old", 10.0, 1), result("new-first", 100.0, 2, "2.0.0"),
            result("new-better", 110.0, 3, "2.0.0"), result("old-better", 11.0, 4))
        val actual=records(w)
        assertEquals(listOf("test-new-better", "test-old-better"), actual.map { it.id })
        assertEquals(listOf(SelfNode.Test("new-better"), SelfNode.Test("old-better")), actual.map { it.node })
        assertTrue(actual[0].detailFr.contains("100"))
        assertTrue(actual[1].detailFr.contains("10"))
    }

    @Test fun reversingTheDirectionDoesNotCompareIncompatibleMeasurements() {
        val w=world(result("higher-first", 100.0, 1), result("lower-first", 10.0, 2, lower=true),
            result("lower-better", 9.0, 3, lower=true), result("higher-better", 101.0, 4))
        assertEquals(listOf("test-lower-better", "test-higher-better"),records(w).map { it.id })
    }

    @Test fun aVersionCorrectionAndReturnRefreshTheCachedChapterFromTheExactSnapshot() {
        val original=world(result("first", 10.0, 1), result("second", 20.0, 2, "2.0.0"))
        val projection=Chapters.Projection()
        val first=projection.update(original)
        assertTrue(first.month("m-2026-05")!!.moments.none { it.kind==MomentKind.RECORD_TEST })
        val corrected=original.copy(tests=original.tests.map { it.copy(version="1.0.0") })
        val next=projection.update(corrected)
        assertEquals(listOf("test-second"),next.month("m-2026-05")!!.moments.filter { it.kind==MomentKind.RECORD_TEST }.map { it.id })
        assertEquals(Chapters.book(corrected),next)
        assertEquals(first,projection.update(original))
        assertEquals(original.tests.map { it.id },corrected.tests.map { it.id })
    }
}
