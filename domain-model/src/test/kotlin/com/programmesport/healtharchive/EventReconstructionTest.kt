package com.programmesport.healtharchive

import java.math.BigDecimal
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC raw projections of SDK/HC payloads; never presented as Galaxy observations. */
class EventReconstructionTest {
    @Test fun samsungIsPrimaryOnlyAfterResolutionAndOriginalSourcesSurvive() {
        val samsung=exercise("PRIMARY-SAMSUNG","com.sec.android.app.shealth")
        val garmin=exercise("SECONDARY-GARMIN","com.garmin.android.apps.connectmobile",start=5,end=1805)
        val event=episodes(garmin,samsung).single()
        assertEquals(samsung,event.seeds.first())
        assertEquals(setOf(samsung,garmin),event.seeds.toSet())
        assertEquals(setOf(samsung.revision,garmin.revision),event.sourceRevisions.toSet())
        assertTrue(event.explanation.contains("Samsung Health"))
        assertEquals(2,episodes(samsung,garmin.copy(raw=garmin.raw.copy(time=garmin.raw.time.copy(start=t.plusSeconds(1900).toString(),end=t.plusSeconds(3700).toString())))).size)
    }
    @Test fun producerPreferenceDoesNotReplaceIdentityOrMetricRules() {
        val phone=exercise("PHONE","phone")
        val garmin=exercise("GARMIN","com.garmin.android.apps.connectmobile")
        val wear=exercise("WEAR","com.samsung.android.wear.shealth")
        assertEquals(garmin,episodes(phone,garmin).single().seeds.first())
        assertEquals(wear,episodes(garmin,wear).single().seeds.first())
        assertEquals(2,episodes(phone,phone.copy(revision="other",raw=phone.raw.copy(key=phone.raw.key.copy(externalId="another")))).size)
    }
    private val t=Instant.parse("2026-09-27T17:58:42Z")
    private fun q(value:Number,unit:String)=buildJsonObject { put("value",value);put("unit",unit) }
    private fun raw(id:String,type:String,producer:String?,start:Long,end:Long,fields:JsonObject,channel:String="health_connect",device:Int?=null,client:String?=null)=
        VersionedHealthRecord("SYNTHETIC-revision-$id",RawHealthRecord(RecordKey(channel,type,id),MeasureTime(t.plusSeconds(start).toString(),t.plusSeconds(end).toString(),7200,7200),
            Provenance(producer,deviceType=device,clientRecordId=client,sdkVersion="SYNTHETIC"),t.toString(),fields))
    private fun exercise(id:String,producer:String?,start:Long=0,end:Long=1800,distance:Int=5000,samsung:Boolean=false,client:String?=null)=
        raw(id,if(samsung)"ExerciseType" else "ExerciseSessionRecord",producer,start,end,buildJsonObject {
            if(samsung) { put("EXERCISE_TYPE","TREADMILL");putJsonArray("SESSIONS") { add(buildJsonObject {
                put("startTime",t.plusSeconds(start).toString());put("endTime",t.plusSeconds(end).toString())
                put("distance",q(distance,"m"));put("meanSpeed",q(3,"m/s"));put("meanHeartRate",q(150,"bpm"))
                put("duration",buildJsonObject { put("unit","duration");put("iso8601","PT30M") })
            }) } } else put("exerciseType",57)
        },if(samsung)"samsung_direct" else "health_connect",client=client)
    private fun episodes(vararg r:VersionedHealthRecord)=HealthEpisodes.build(r.toList(),zone=ZoneOffset.UTC)
    @Test fun actualProjectionTransportCopyKeepsOneEventAndTwoOriginalRecords() {
        val a=exercise("SDK","com.sec.android.app.shealth",samsung=true)
        val b=exercise("HC","com.sec.android.app.shealth",client="SDK")
        val before=a.raw.fields.toString();val event=episodes(a,b).single()
        assertEquals(2,event.seeds.size);assertEquals(EventIdentityKind.SAME_SOURCE_DUPLICATE,event.identity.single().kind)
        assertEquals(before,a.raw.fields.toString());assertEquals(BigDecimal("5000"),event.canonicalMetrics.single { it.metric=="distance" }.canonical!!.evidence.normalizedValue)
    }
    @Test fun machineDistanceEnrichesWatchActivityWithoutCreatingAnotherSession() {
        val a=exercise("WATCH","samsung",distance=4820,samsung=true)
        val b=exercise("MACHINE","technogym",start=5,end=1805)
        val d=raw("DISTANCE","DistanceRecord","technogym",5,1800,buildJsonObject { put("distance",q(5000,"m")) },device=12)
        val e=episodes(a,b,d).single();val metric=e.canonicalMetrics.single { it.metric=="distance" }
        assertEquals(BigDecimal("5000"),metric.canonical!!.evidence.normalizedValue)
        assertEquals("technogym",metric.canonical.evidence.provenance.application)
        assertEquals(BigDecimal("4820"),metric.alternatives.single().evidence.normalizedValue)
        assertEquals(3,e.sourceRevisions.size)
    }
    @Test fun equipmentIsNotAutomaticallyATreadmillAndImpossibleValuesAreNotCanonical() {
        val a=exercise("WATCH","samsung",distance=4820,samsung=true)
        val b=exercise("EQUIPMENT","technogym",start=5,end=1805)
        val d=raw("DISTANCE","DistanceRecord","technogym",5,1800,buildJsonObject { put("distance",q(5000,"m")) },device=13)
        val e=episodes(a,b,d).single();val metric=e.canonicalMetrics.single { it.metric=="distance" }
        assertNotEquals(MetricConfidence.PREFERRED_FOR_CONTEXT,metric.confidence)
        val bad=exercise("NEGATIVE","samsung",distance=-5,samsung=true)
        val invalid=episodes(bad).single().canonicalMetrics.single { it.metric=="distance" }
        assertNull(invalid.canonical);assertEquals(BigDecimal("-5"),invalid.alternatives.single().evidence.normalizedValue)
    }
    @Test fun adjacentIntervalsAndConflictingSportDoNotCollapse() {
        assertEquals(2,episodes(exercise("A","samsung",samsung=true),exercise("B","machine",start=1920,end=3720)).size)
        val bike=exercise("BIKE","machine").let { it.copy(raw=it.raw.copy(fields=buildJsonObject { put("exerciseType",9) })) }
        assertEquals(2,episodes(exercise("RUN","samsung",samsung=true),bike).size)
    }
    @Test fun lateComplementAndReconstructionAreDeterministicFromRawSources() {
        val a=exercise("A","samsung",samsung=true);val b=exercise("B","machine",start=5,end=1805)
        assertEquals(1,episodes(a).size)
        val rebuilt=episodes(a,b)
        repeat(10) { assertEquals(rebuilt,episodes(b,a)) }
        assertEquals(2,rebuilt.single().seeds.size)
        // Removing the current head (a tombstone upstream) regenerates the remaining evidence only.
        assertEquals(listOf(b.revision),episodes(b).single().sourceRevisions)
    }
    @Test fun sameNightFromTwoChannelsNeverDoublesSleepAndAssociatedPhysiologySurvives() {
        fun sleep(id:String,app:String)=raw(id,"SleepSessionRecord",app,0,28800,buildJsonObject {
            putJsonArray("stages") { listOf(4,5,6,1).forEachIndexed { i,stage->add(buildJsonObject {
                put("startTime",t.plusSeconds(i*7200L).toString());put("endTime",t.plusSeconds((i+1)*7200L).toString());put("stage",stage)
            }) } }
        })
        val spo=raw("OXYGEN","OxygenSaturationRecord","samsung",100,100,buildJsonObject { put("percentage",q(98,"%")) })
        val temp=raw("TEMP","SkinTemperatureRecord","samsung",0,28800,buildJsonObject { putJsonArray("deltas") { add(buildJsonObject {
            put("time",t.plusSeconds(100).toString());put("delta",q(0.3,"degC_delta"))
        }) } })
        val e=episodes(sleep("A","samsung"),sleep("B","other"),spo,temp).single()
        assertEquals(BigDecimal("21600.000000000"),HealthEpisodes.sleep(e).asleepSeconds)
        assertEquals(4,HealthEpisodes.sleep(e).phases.size)
        assertEquals(setOf("spo2","skin_temperature_delta"),HealthEpisodes.series(e).map { it.metric }.toSet())
    }
    @Test fun heartRateAloneIsUnknownButCoincidentStepsAndCardioChangeSupportCautiousMovement() {
        val hr=raw("HR","HeartRateRecord","samsung",78,200,buildJsonObject { putJsonArray("samples") {
            listOf(100,160).forEachIndexed { i,v->add(buildJsonObject { put("time",t.plusSeconds(78+i*60L).toString());put("beatsPerMinute",q(v,"bpm")) }) }
        } })
        assertTrue(episodes(hr).all { it.kind==HealthEpisodeKind.UNASSIGNED })
        val steps=raw("STEPS","StepsRecord","samsung",78,160,buildJsonObject { put("count",q(80,"count")) })
        val movement=episodes(hr,steps).single { it.kind==HealthEpisodeKind.DAILY_ACTIVITY }
        assertEquals(ContextConfidence.PROBABLE,movement.confidence)
        assertFalse(movement.explanation.contains("escalier"));assertFalse(movement.explanation.contains("anormal"))
    }
    @Test fun richEvidenceQueryDoesNotTreatPartialNightOrUnknownPaceAsComparable() {
        val a=exercise("A","samsung",samsung=true)
        val points=EpisodeEvidenceQuery.points(episodes(a))
        assertEquals("heart_rate",points.single().metric);assertTrue(points.single().comparison.startsWith("TREADMILL:"))
        val unknown=exercise("B","other")
        assertTrue(EpisodeEvidenceQuery.points(episodes(unknown)).isEmpty())
        val sleep=raw("SLEEP","SleepSessionRecord","test",0,28800,buildJsonObject {})
        assertTrue(EpisodeEvidenceQuery.points(episodes(sleep)).isEmpty())
    }
    @Test fun nestedSessionWithoutSourceDatesCannotBecomeAComparableEffort() {
        val dated=exercise("MISSING-SESSION-DATES","samsung",samsung=true)
        val fields=dated.raw.fields.toMutableMap()
        fields["SESSIONS"]=JsonArray((fields.getValue("SESSIONS") as JsonArray).map { session ->
            JsonObject(session.jsonObject.filterKeys { it !in setOf("startTime","endTime") })
        })
        val undated=dated.copy(raw=dated.raw.copy(fields=JsonObject(fields)))
        val event=episodes(undated).single()
        assertEquals(setOf("SESSION_TIME_INVALID"),event.sourceTimeIssues)
        assertTrue(EpisodeEvidenceQuery.points(listOf(event)).isEmpty())
        assertEquals(undated.raw,event.seeds.single().raw)
        assertEquals(Instant.parse(dated.raw.time.start),event.start)
    }
    @Test fun aSensorChangeCannotManufactureAHeartRateTrendButRepeatedSameMethodCan() {
        fun activity(day:Int,model:String,heart:Int):HealthEpisode {
            val r=exercise("DAY-$day","test",start=day*86400L,end=day*86400L+1800,samsung=true)
            return episodes(r.copy(raw=r.raw.copy(provenance=r.raw.provenance.copy(model=model),fields=buildJsonObject {
                put("EXERCISE_TYPE","TREADMILL");putJsonArray("SESSIONS") { add(buildJsonObject {
                    put("startTime",r.raw.time.start);put("endTime",r.raw.time.end)
                    put("meanSpeed",q(3,"m/s"));put("meanHeartRate",q(heart,"bpm"))
                }) }
            }))).single()
        }
        val old=(1..4).map { activity(it,"SYNTHETIC-watch",150) }
        val changed=old+(8..11).map { activity(it,"SYNTHETIC-strap",130) }
        val consistent=old+(8..11).map { activity(it,"SYNTHETIC-watch",130) }
        assertFalse(EpisodeEvidenceQuery.analyze(changed,t,t.plusSeconds(15*86400L)).findings.any { it.nature==HealthFindingNature.TREND })
        assertTrue(EpisodeEvidenceQuery.analyze(consistent,t,t.plusSeconds(15*86400L)).findings.any { it.nature==HealthFindingNature.TREND })
    }
    @Test fun declaredMethodsSeparateSeriesEvenWhenHcProvidesNoDeviceId() {
        fun hr(id:String,model:String,method:Int)=raw(id,"HeartRateRecord","same-app",0,1800,buildJsonObject {
            putJsonArray("samples") { add(buildJsonObject { put("time",t.plusSeconds(60).toString());put("beatsPerMinute",q(140,"bpm")) }) }
        }).let { it.copy(raw=it.raw.copy(provenance=it.raw.provenance.copy(model=model,recordingMethod=method))) }
        val event=episodes(exercise("RUN","test",samsung=true),hr("A","watch",1),hr("B","strap",1),hr("C","watch",3)).single()
        assertEquals(3,HealthEpisodes.series(event).count { it.metric=="heart_rate" })
    }
    @Test fun comparisonMethodSurvivesReimportButSeparatesKnownDeviceAndMapperChanges() {
        val key=RecordKey("health_connect","HeartRateRecord","old-record")
        val p=Provenance("same-app",model="watch",recordingMethod=1,sdkVersion="SYNTHETIC")
        val expected=MeasurementComparability.key(key,p,"mapper-1","mean-1")
        assertEquals(expected,MeasurementComparability.key(key.copy(externalId="new-record"),p.copy(clientRecordId="copy",modifiedAt=t.toString()),"mapper-1","mean-1"))
        assertNotEquals(expected,MeasurementComparability.key(key,p.copy(deviceType=7),"mapper-1","mean-1"))
        assertNotEquals(expected,MeasurementComparability.key(key,p,"mapper-2","mean-1"))
    }
    @Test fun completeNightsFromDifferentDeclaredSensorsUseSeparateReferences() {
        fun night(id:String,model:String)=raw(id,"SleepSessionRecord","same-app",0,28800,buildJsonObject {
            putJsonArray("stages") { add(buildJsonObject { put("startTime",t.toString());put("endTime",t.plusSeconds(28800).toString());put("stage",4) }) }
        }).let { it.copy(raw=it.raw.copy(provenance=it.raw.provenance.copy(model=model))) }
        val first=EpisodeEvidenceQuery.points(episodes(night("A","watch"))).single()
        val other=EpisodeEvidenceQuery.points(episodes(night("B","ring"))).single()
        assertNotEquals(first.comparison,other.comparison)
        assertEquals(first.value,other.value)
    }
    @Test fun personalActivityClassIsExplicitInComparabilityAndConflictStopsComparison() {
        val a=exercise("SYNTHETIC-personal","samsung",samsung=true)
        val choice=HealthCorrection(kind=HealthCorrectionKind.ACTIVITY_TYPE,
            anchors=listOf(HealthEpisodes.stableId(a.raw.key)),activity=HealthEpisodeKind.TRAIL)
        val e=HealthEpisodes.build(listOf(a),corrections=HealthCorrections(listOf(choice))).single()
        assertTrue(EpisodeEvidenceQuery.points(listOf(e)).single().comparison.startsWith("PERSONAL:TRAIL:"))
        assertTrue(EpisodeEvidenceQuery.points(listOf(e.copy(activityCorrectionConflict=true))).isEmpty())
        assertEquals(a.raw,e.seeds.single().raw)
    }

}
