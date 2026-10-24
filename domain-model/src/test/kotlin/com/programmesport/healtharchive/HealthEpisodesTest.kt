package com.programmesport.healtharchive

import java.math.BigDecimal
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC ONLY. Neither the examples nor computed associations are Galaxy readings. */
class HealthEpisodesTest {
    private val t=Instant.parse("2026-10-25T00:00:00Z")
    private fun q(v: Number,unit: String)=buildJsonObject { put("value",v);put("unit",unit) }
    private fun record(id: String,type: String,from: Long=0,to: Long?=null,fields: JsonObject=buildJsonObject {})=
        VersionedHealthRecord(id,RawHealthRecord(RecordKey("samsung_direct",type,"TEST-$id"),
            MeasureTime(t.plusSeconds(from).toString(),to?.let { t.plusSeconds(it).toString() }),
            Provenance("test.app",deviceId="TEST-WATCH",sdkVersion="SYNTHETIC"),t.toString(),fields))
    private fun hr(id: String,at: Long,value: Number=100)=record(id,"HeartRateType",at,fields=buildJsonObject { put("HEART_RATE",q(value,"bpm")) })
    private fun exercise(id: String,from: Long=0,to: Long=3600)=record(id,"ExerciseType",from,to,buildJsonObject { put("EXERCISE_TYPE","RUNNING") })
    private fun sleep(id: String="sleep",fields: JsonObject=buildJsonObject {})=record(id,"SleepType",0,7200,fields)
    private fun build(vararg records: VersionedHealthRecord)=HealthEpisodes.build(records.toList(),zone=ZoneId.of("Europe/Paris"))
    @Test fun poolAndOpenWaterAreKnownSwimmingWithoutInferringTechniqueFromDistance() {
        for (type in listOf("POOL_SWIMMING", "OPEN_WATER_SWIMMING")) {
            val raw = record("swim", "ExerciseType", 0, 600,
                buildJsonObject { put("EXERCISE_TYPE", type) }).raw
            assertEquals("SWIM", EventProjection.activity(raw))
            assertEquals(HealthEpisodeKind.SPORT, EventProjection.kind(raw))
            assertEquals(type, raw.fields.getValue("EXERCISE_TYPE").jsonPrimitive.content)
            assertEquals("SWIM", EventProjection.observation(VersionedHealthRecord("revision", raw))!!.activity)
        }
        assertEquals("UNKNOWN", EventProjection.activity(record("unknown", "ExerciseType", 0, 600,
            buildJsonObject { put("EXERCISE_TYPE", "UNRECOGNIZED_SWIM_VARIANT") }).raw))
    }

    @Test fun observedSportWinsOverSleepAndEndBoundaryIsExclusive() {
        val episodes=build(sleep(),exercise("run"),hr("during",60),hr("end",3600))
        assertEquals(listOf("during"),episodes.single { it.kind==HealthEpisodeKind.RUN }.attachments.map { it.point.revision })
        assertEquals(listOf("end"),episodes.single { it.kind==HealthEpisodeKind.SLEEP }.attachments.map { it.point.revision })
        assertTrue(episodes.all { it.confidence==ContextConfidence.OBSERVED })
    }
    @Test fun ambiguousSportsRemainUnknownRatherThanDuplicatingOrGuessing() {
        val e=build(exercise("a"),exercise("b"),hr("h",60))
        assertTrue(e.filter { it.kind==HealthEpisodeKind.RUN }.all { it.attachments.isEmpty() })
        val unknown=e.single { it.kind==HealthEpisodeKind.UNASSIGNED }.attachments.single()
        assertEquals(2,unknown.candidates.size);assertEquals(ContextConfidence.UNKNOWN,unknown.confidence)
    }
    @Test fun heartRateAloneNeverClaimsEffortOrRest() {
        assertEquals(HealthEpisodeKind.UNASSIGNED,build(hr("high",60,180),hr("low",120,45)).single().kind)
    }
    @Test fun twoMovementFamiliesCreateOnlyProbableDailyActivityAndKeepRawUntouched() {
        val h=hr("h",65,160)
        val steps=record("steps","StepsRecord",60,120,buildJsonObject { put("count",q(35,"count")) })
        val speed=record("speed","SpeedRecord",60,fields=buildJsonObject { put("speed",q(1.5,"m/s")) })
        val rawBefore=listOf(h,steps,speed).map { it.raw.copy() }
        val daily=build(h,steps,speed).single()
        assertEquals(HealthEpisodeKind.DAILY_ACTIVITY,daily.kind);assertEquals(ContextConfidence.PROBABLE,daily.confidence)
        assertEquals(3,daily.attachments.size);assertEquals(rawBefore,listOf(h,steps,speed).map { it.raw })
        assertFalse(daily.explanation.contains("escaliers"))
    }
    @Test fun dailyTotalDoesNotExplainBriefHeartRateRise() {
        val steps=record("steps","StepsRecord",0,86400,buildJsonObject { put("count",q(5000,"count")) })
        val speed=record("speed","SpeedRecord",60,fields=buildJsonObject { put("speed",q(2,"m/s")) })
        assertTrue(build(steps,speed,hr("h",60)).none { it.kind==HealthEpisodeKind.DAILY_ACTIVITY })
    }
    @Test fun evidenceCrossingTheFiveMinuteBoundaryIsNotAssignedToAShorterEpisode() {
        val steps=record("steps","StepsRecord",290,310,buildJsonObject { put("count",q(40,"count")) })
        val speed=record("speed","SpeedRecord",295,fields=buildJsonObject { put("speed",q(2,"m/s")) })
        assertTrue(build(steps,speed,hr("h",299)).none { it.kind==HealthEpisodeKind.DAILY_ACTIVITY })
    }
    @Test fun fullProviderIntervalMustFitEpisodeNoProration() {
        val broad=record("broad","HeartRateType",0,7200,buildJsonObject { put("HEART_RATE",q(100,"bpm")) })
        assertTrue(build(exercise("r",100,300),broad).single { it.kind==HealthEpisodeKind.RUN }.attachments.isEmpty())
    }
    @Test fun fineSeriesKeepNanosecondsMissingAndUnknownDoNotBecomeZero() {
        val raw=record("series","HeartRateType",0,300,buildJsonObject {
            put("HEART_RATE",q(99,"bpm"));putJsonArray("SERIES_DATA") {
                add(buildJsonObject { put("startTime","2026-10-25T00:00:01.123456789Z");put("endTime","2026-10-25T00:00:02Z");put("heartRate",q(101.25,"bpm")) })
                add(buildJsonObject { put("heartRate",JsonNull) })
                add(buildJsonObject { put("heartRate",q(42,"UNVERIFIED")) })
            }
        })
        val point=HealthEpisodes.points(raw).single()
        assertEquals("2026-10-25T00:00:01.123456789Z",point.evidence.timestamp)
        assertEquals(0,point.evidence.normalizedValue!!.compareTo(BigDecimal("101.25")))
    }
    @Test fun embeddedSourceAndExternalProviderAreSeparateSeries() {
        val a=hr("a",60);val b=hr("b",60,101).let { it.copy(raw=it.raw.copy(key=it.raw.key.copy(provider="health_connect"))) }
        val episode=build(exercise("run"),a,b).single()
        assertEquals(2,HealthEpisodes.series(episode).size)
        val query=EpisodeQuery(setOf(HealthEpisodeKind.RUN),setOf("heart_rate"),t.plusSeconds(61),t.plusSeconds(100))
        assertTrue(HealthEpisodes.query(listOf(episode),query).single().second.isEmpty())
    }
    private fun phases(vararg values: Triple<String,Long,Long>)=buildJsonObject {
        putJsonArray("SESSIONS") { add(buildJsonObject { putJsonArray("stages") { values.forEach { (stage,from,to)->add(buildJsonObject {
            put("stage",stage);put("startTime",t.plusSeconds(from).toString());put("endTime",t.plusSeconds(to).toString())
        }) } } }) }
    }
    @Test fun sleepStagesAreExactAcrossDstWithGapsUnknownRatherThanFilled() {
        val episode=build(sleep(fields=phases(Triple("LIGHT",0,1800),Triple("DEEP",1800,3600),Triple("AWAKE",3600,3900),Triple("REM",4200,7200)))).single()
        val s=HealthEpisodes.sleep(episode)
        assertEquals(0,BigDecimal(6900).compareTo(s.coveredSeconds));assertEquals(0,BigDecimal(6600).compareTo(s.asleepSeconds))
        assertEquals(1,s.awakenings);assertTrue(s.warnings.any { it.contains("partielle") })
        assertEquals(Duration.ofHours(2),Duration.between(episode.start,episode.end))
        assertEquals(ZoneOffset.ofHours(2),episode.start.atZone(ZoneId.of("Europe/Paris")).offset)
        assertEquals(ZoneOffset.ofHours(1),episode.end.atZone(ZoneId.of("Europe/Paris")).offset)
    }
    @Test fun overlappingAndUnknownStagesNeverProduceInventedTotals() {
        val overlap=HealthEpisodes.sleep(build(sleep(fields=phases(Triple("LIGHT",0,4000),Triple("DEEP",3600,7200)))).single())
        assertNull(overlap.asleepSeconds);assertNull(overlap.coveredSeconds);assertTrue(overlap.warnings.any { it.contains("superposées") })
        val unknown=HealthEpisodes.sleep(build(sleep(fields=phases(Triple("FUTURE_STAGE",0,7200)))).single())
        assertNull(unknown.asleepSeconds);assertEquals("FUTURE_STAGE",unknown.phases.single().stage)
    }
    @Test fun knownButIncompatibleUnitsAreNotUsedAsPhysiologicalEvidence() {
        val r=record("badunit","HeartRateType",60,fields=buildJsonObject { put("HEART_RATE",q(72,"kg")) })
        assertTrue(HealthEpisodes.points(r).isEmpty())
        assertEquals(listOf("badunit"),build(r).single().sourceRevisions)
    }
    @Test fun structuredAnalysisReportsItsLimitAndNoCausality() {
        val es=build(exercise("a",0,120),exercise("b",180,300),hr("h",60))
        val answer=HealthEpisodes.analyze(es,EpisodeQuery(setOf(HealthEpisodeKind.RUN),setOf("heart_rate"),t,t.plusSeconds(500),1))
        assertTrue(answer.limited);assertEquals("CAUSALITY_NOT_ESTABLISHED",answer.causalConclusion)
        assertEquals(setOf("heart_rate"),answer.availableMetrics)
    }
    @Test fun addingAnExerciseRevisesContextWithoutMutatingSources() {
        val h=hr("h",60)
        assertEquals(HealthEpisodeKind.UNASSIGNED,build(h).single().kind)
        assertEquals(HealthEpisodeKind.RUN,build(h,exercise("new")).single().kind)
        assertEquals(h.raw,hr("h",60).raw)
    }
    @Test fun largeFineSeriesIsPreservedAndAnalyticalQueryIsBounded() {
        val r=record("large","HeartRateType",0,3600,buildJsonObject { putJsonArray("SERIES_DATA") { repeat(10000) { i->add(buildJsonObject {
            put("startTime",t.plusMillis(i.toLong()).toString());put("endTime",t.plusMillis(i.toLong()).toString());put("heartRate",q(100+i%30,"bpm"))
        }) } } })
        val e=build(exercise("run"),r).single();assertEquals(10000,HealthEpisodes.series(e).single().points.size)
        val q=EpisodeQuery(setOf(HealthEpisodeKind.RUN),setOf("heart_rate"),t,t.plusSeconds(1))
        assertEquals(1000,HealthEpisodes.query(listOf(e),q).single().second.single().points.size)
        assertThrows(IllegalArgumentException::class.java) { EpisodeQuery(emptySet(),emptySet(),t,t.plusSeconds(400*86400L)) }
    }
    @Test fun streamedPointDatesKeepIsoSemanticsAcrossMinuteCacheAndUnusualForms() {
        val dates=listOf("2024-02-29T23:59:58Z", "2024-02-29T23:59:59.1Z",
            "2024-02-29T23:59:59.123456789Z", "2024-03-01T00:00:00.000000001Z",
            "2024-02-29T23:59:59.000001Z", "2026-10-25T02:00:00+02:00",
            "2026-10-25T02:00:00+01:00", "2016-12-31T23:59:60Z",
            "2024-02-29T24:00:00Z", "2024-02-29T24:00:01Z", "2024-02-30T10:00:00Z",
            "2024-02-29T23:59:99Z", "2024-02-29T23:59:59.Z", "bad", "+10000-01-01T00:00:00Z")
        val source=record("dates","HeartRateType",0,300,buildJsonObject {
            putJsonArray("SERIES_DATA") { dates.forEach { at->add(buildJsonObject {
                put("time",at);put("heartRate",q(72,"bpm"))
            }) } }
        })
        val points=HealthEpisodes.points(source)
        assertEquals(dates.size,points.size)
        points.zip(dates).forEach { (point,raw)->
            val expected=runCatching {Instant.parse(raw)}.getOrNull()
            assertEquals(raw,expected ?: t,point.start)
            assertEquals(raw,if(expected!=null)expected else t.plusSeconds(300),point.end)
            assertEquals(point.start.toString(),point.evidence.timestamp)
            assertEquals(HealthCorrection.pointId(point),HealthCorrection.pointId(point.copy(start=expected ?: t)))
        }
    }
}
