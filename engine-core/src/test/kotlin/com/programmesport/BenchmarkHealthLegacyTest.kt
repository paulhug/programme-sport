package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class BenchmarkHealthLegacyTest {
    @Test fun absentEndClockKeepsLegacyPayloadValidInTheActualJournal() {
        val at=1_800_000_000_000L
        val protocol=ContentPack.load().tests.single {it.id=="cooper_720"}
        val course=BenchmarkCourse("track",true,true,360,420)
        val run=BenchmarkRun("legacy-hc",protocol,BenchmarkConditions("Piste",warmupDose=1,course=course),at,
            BenchmarkPlanning.warmup(protocol,1,course),"reference",warmupClock=BenchmarkClock(at,100,"boot"))
        val oldPayload=JsonObject(Codec.json.encodeToJsonElement(run).jsonObject.filterKeys {it!="effortEndClock"}).toString()
        val decoded=Codec.json.decodeFromString<BenchmarkRun>(oldPayload)
        assertNull(decoded.effortEndClock)
        assertTrue(BenchmarkReducer.valid(decoded))
        val entry=Entry("legacy-event",run.id,"benchmark",at,at,"UTC",oldPayload)
        val errors=Journal.validate(listOf(entry))
        assertTrue(errors.toString(),errors.isEmpty())
        assertEquals(oldPayload,Journal.visible(listOf(entry)).single().payload)
        assertFalse(Codec.json.encodeToJsonElement(decoded).jsonObject.containsKey("effortEndClock"))
        assertNull(BenchmarkHealthMeasures.window(decoded))
    }
}
