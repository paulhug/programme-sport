package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.*
import java.nio.file.Files
import java.time.Instant
import java.util.UUID
import javax.crypto.KeyGenerator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Real local encrypted source + file-backed Room. Not SQLCipher JNI, real GPS or Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class OutdoorJournalJourneyTest {
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private val dbName="outdoor-journal-${UUID.randomUUID()}"
    private fun open()=Room.databaseBuilder(context,LocalDatabase::class.java,dbName).build()
    private val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
    private val root=Files.createTempDirectory("outdoor-source").toFile()
    private var now=Instant.ofEpochMilli(1_800_000_000_000L)
    private fun runtime()=OutdoorRecordingRuntime(OutingStore(EncryptedOutingPersistence(root){key})){now}
    private suspend fun recorded(partial:Boolean=false,empty:Boolean=false):Pair<OutdoorRecordingRuntime,OutdoorPublication> {
        val r=runtime();r.start(OutdoorKind.RUN,"SYNTHETIC prepared 15 km",15000.0,"planned-15km",true,true)
        if(!empty) {
            r.accept(45.0,6.0,now,4.0,null)
            repeat(6) {i -> now=now.plusSeconds(10);r.accept(45.0+(i+1)*0.0001,6.0,now,4.0,null)}
        }
        if(partial) {r.interrupt("SYNTHETIC process interruption");now=now.plusSeconds(120)}
        r.finish()
        return r to r.publication(r.state.value.metadata!!.id)
    }
    private suspend fun activities(repo:Repository)=repo.current().filter {it.kind=="activity"}.map {Codec.json.decodeFromString<Activity>(it.payload)}

    @Test fun finishedActualMeasurementFlowsToJournalProgressAndHostInputWithoutPlannedDistance()=runBlocking {
        val (r,p)=recorded();val db=open();val repo=Repository(db)
        try {
            assertTrue(repo.reviewOutdoor(p).candidates.isEmpty());assertTrue(activities(repo).isEmpty())
            val receipt=repo.confirmOutdoor(p)
            val a=receipt.activity!!
            assertTrue(a.distanceM!! in 60.0..70.0);assertEquals(60L,a.duration);assertNull(a.rpe);assertTrue(a.sets.isEmpty())
            assertEquals(Origin.MEASURED,a.sources.single().origin);assertEquals(p.raw.id,a.sources.single().recordId)
            val progress=EnduranceProgress.build(activities(repo),"run",now.toEpochMilli())
            assertEquals(a.id,progress.latest!!.activity);assertEquals(a.distanceM,progress.longest!!.distanceM)
            assertFalse(progress.latest!!.reviewRequired)
            val snapshot=Snapshot(repo.current(),true)
            // Input boundary is shared by Coach and on-demand, with the actual Pack supplied by the app.
            val pack=ContentPack.load()
            assertEquals(listOf(a.id),snapshot.input(pack).activities.map {it.id})
            assertEquals(listOf(a.id),SessionOnDemandBridge.input(pack,OnDemandLocalFacts(activities=snapshot.activities)).activities.map {it.id})
            val engine=Engine(pack,java.time.Clock.fixed(now,java.time.ZoneOffset.UTC))
            assertTrue(engine.replay(snapshot.input(pack)).values.any {it.coverage>0})
            val specific=RunSessionsOnDemand.build(pack,snapshot.input(pack),emptyList(),now.toEpochMilli(),RunSessionsOnDemand.Kind.VMA,30)
            assertNull(specific.plan);assertTrue(specific.blockers.isNotEmpty()) // GPS summary never becomes a VMA test.
            assertEquals(15000.0,r.state.value.metadata!!.plannedM!!,.001)
            assertTrue(Journal.validate(repo.backup().entries).isEmpty())
        } finally {db.close()}
    }
    @Test fun repeatedConfirmationAndRepositoryReopenHaveOneStableAssociation()=runBlocking {
        val (_,p)=recorded();var db=open();var repo=Repository(db)
        val first=repo.confirmOutdoor(p)
        repeat(3) {assertEquals(first,repo.confirmOutdoor(p))}
        assertEquals(3,repo.backup().entries.size);db.close()
        db=open();repo=Repository(db)
        try {assertEquals(first,repo.confirmOutdoor(p));assertEquals(1,activities(repo).size)} finally {db.close()}
    }
    @Test fun partialAndAbsentMeasurementsRemainReadableWithoutRecordsOrTrainingReferences()=runBlocking {
        for(empty in listOf(false,true)) {
            val (_,p)=recorded(partial=true,empty=empty);val db=open();val repo=Repository(db)
            try {
                val a=repo.confirmOutdoor(p).activity!!
                assertEquals(ActivityState.PARTIAL,a.state);assertFalse(ActivityFacts.isTrainingInput(a))
                val pack=ContentPack.load()
                val input=Snapshot(repo.current(),true).input(pack)
                assertTrue(input.activities.isEmpty())
                assertTrue(Engine(pack,java.time.Clock.fixed(now,java.time.ZoneOffset.UTC)).replay(input).values.all {it.coverage==0.0 && it.fatigue==0.0})
                assertTrue(SessionOnDemandBridge.input(pack,OnDemandLocalFacts(activities=listOf(a))).activities.isEmpty())
                val progress=EnduranceProgress.build(listOf(a),"run",now.toEpochMilli())
                assertTrue(progress.latest!!.reviewRequired);assertNull(progress.longest);assertNull(progress.fastestHistorical)
                if(empty) {assertNull(a.distanceM);assertEquals(120L,a.duration)}
                repo.deleteWorkout(a.id)
            } finally {db.close()}
            now=now.plusSeconds(1000)
        }
    }
    @Test fun manualCorrectionKeepsRawSourceAndTraceImmutableAndWinsLaterFusion()=runBlocking {
        val (r,p)=recorded();val xml=r.export(p.recordingId);val db=open();val repo=Repository(db)
        try {
            val a=repo.confirmOutdoor(p).activity!!
            val manual=Source(Origin.MANUAL,"Arbitrage utilisateur",at=now.toEpochMilli())
            repo.saveActivity(a.copy(distanceM=80.0,corrected=true,fieldSources=a.fieldSources+("distanceM" to manual)))
            val read=repo.confirmOutdoor(p).activity!!
            assertEquals(80.0,read.distanceM!!,.001);assertTrue(read.corrected)
            val raw=repo.current().single {it.kind=="raw_activity"}.let {Codec.json.decodeFromString<RawActivityObservation>(it.payload)}
            assertEquals(p.raw.activity.distanceM,raw.activity.distanceM);assertEquals(xml,r.export(p.recordingId))
            val merged=ActivityFusion.merge(listOf(RawActivityObservation("canonical:${read.id}",read,receivedAt=read.at),p.raw))
            assertEquals(80.0,merged.distanceM!!,.001)
        } finally {db.close()}
    }
    @Test fun deletionClearsCanonicalProjectionsWithoutDeletingOrResurrectingTheTrace()=runBlocking {
        val (r,p)=recorded();val db=open();val repo=Repository(db)
        try {
            val a=repo.confirmOutdoor(p).activity!!;repo.deleteWorkout(a.id)
            assertTrue(activities(repo).isEmpty());assertNull(EnduranceProgress.build(activities(repo),"run",now.toEpochMilli()).latest)
            assertTrue(repo.confirmOutdoor(p).removed);assertTrue(activities(repo).isEmpty())
            assertNotNull(r.store.metadata(p.recordingId));assertTrue(r.export(p.recordingId).contains("<trkpt"))
        } finally {db.close()}
    }
    @Test fun plausibleHealthObservationRequiresExplicitChoiceAndRetainsBothProvenances()=runBlocking {
        val (_,p)=recorded();val db=open();val repo=Repository(db)
        try {
            val h=HealthImport.activity("record/watch/one","run",p.raw.activity.at,"UTC",60,"Samsung Health",now.toEpochMilli(),"SYNTHETIC")
            val review=HealthImport.review(listOf(h),repo.healthSnapshot())
            repo.importHealth(review,mapOf(h.entity to HealthImportChoice(HealthImportAction.IMPORT)))
            assertEquals(1,repo.reviewOutdoor(p).candidates.size)
            assertTrue(runCatching {repo.confirmOutdoor(p)}.isFailure)
            assertEquals(1,activities(repo).size);assertFalse(repo.current().any {it.kind=="outdoor_activity_link"})
            val a=repo.confirmOutdoor(p,target=h.entity).activity!!
            assertEquals(h.entity,a.id);assertEquals(2,a.sources.size);assertEquals(1,activities(repo).size)
            assertEquals(a.id,repo.confirmOutdoor(p).activity!!.id)
        } finally {db.close()}
    }
    @Test fun healthArrivalAfterOutdoorUsesExistingPossibleDuplicateReview()=runBlocking {
        val (_,p)=recorded();val db=open();val repo=Repository(db)
        try {
            val a=repo.confirmOutdoor(p).activity!!
            val h=HealthImport.activity("record/watch/later","run",a.at,"UTC",60,"Samsung Health",now.toEpochMilli(),"SYNTHETIC")
            val review=HealthImport.review(listOf(h),repo.healthSnapshot())
            assertEquals(HealthImportStatus.POSSIBLE_DUPLICATE,review.items.single().status)
            repo.importHealth(review,mapOf(h.entity to HealthImportChoice(HealthImportAction.LINK,a.id)))
            assertEquals(1,activities(repo).size);assertEquals(2,activities(repo).single().sources.size)
            assertEquals(a.distanceM,activities(repo).single().distanceM)
        } finally {db.close()}
    }
    @Test fun conflictingMeasurementsCannotBeSilentlyLinkedAndSeparateChoiceIsExplicit()=runBlocking {
        val (_,p)=recorded();val db=open();val repo=Repository(db)
        try {
            val other=p.raw.activity.copy(id="other",distanceM=12000.0,sources=listOf(Source(Origin.IMPORTED,"SYNTHETIC watch",at=now.toEpochMilli())),rawObservationIds=emptySet())
            repo.put("activity",other.id,Codec.json.encodeToString(other),other.at)
            assertEquals(1,repo.reviewOutdoor(p).candidates.size)
            assertTrue(runCatching {repo.confirmOutdoor(p,target=other.id)}.isFailure)
            assertEquals(1,activities(repo).size)
            repo.confirmOutdoor(p,keepSeparate=true);assertEquals(2,activities(repo).size)
        } finally {db.close()}
    }
    @Test fun failedThirdWriteRollsBackRawActivityAndAssociationTogether()=runBlocking {
        val (_,p)=recorded();val db=open();val repo=Repository(db)
        try {
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_outdoor_link BEFORE INSERT ON journal WHEN NEW.kind='outdoor_activity_link' BEGIN SELECT RAISE(ABORT,'synthetic failure'); END")
            assertTrue(runCatching {repo.confirmOutdoor(p)}.isFailure);assertTrue(repo.current().isEmpty())
            db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_outdoor_link")
            assertNotNull(repo.confirmOutdoor(p).activity);assertEquals(1,activities(repo).size)
        } finally {db.close()}
    }
    @Test fun laterHealthRevisionPreservesLinkedGpsAndAnExplicitlyClearedManualDuration()=runBlocking {
        val (_,p)=recorded();val db=open();val repo=Repository(db)
        try {
            val h=HealthImport.activity("record/watch/revision","run",p.raw.activity.at,"UTC",60,"Samsung Health",now.toEpochMilli(),"SYNTHETIC v1")
            repo.importHealth(HealthImport.review(listOf(h),repo.healthSnapshot()),mapOf(h.entity to HealthImportChoice(HealthImportAction.IMPORT)))
            val a=repo.confirmOutdoor(p,target=h.entity).activity!!
            val manual=Source(Origin.MANUAL,"Arbitrage utilisateur",at=now.toEpochMilli())
            repo.saveActivity(a.copy(duration=null,distanceM=80.0,corrected=true,
                fieldSources=a.fieldSources+mapOf("duration" to manual,"distanceM" to manual)))
            val changed=HealthImport.activity(h.sourceId,"run",a.at,"UTC",300,"Samsung Health",now.toEpochMilli()+1,"SYNTHETIC v2")
            val review=HealthImport.review(listOf(changed),repo.healthSnapshot())
            assertEquals(HealthImportStatus.LOCAL_CHANGE,review.items.single().status)
            repo.importHealth(review,mapOf(h.entity to HealthImportChoice(HealthImportAction.REPLACE_LOCAL)))
            val result=activities(repo).single()
            assertNull(result.duration);assertEquals(80.0,result.distanceM!!,.001);assertTrue(result.corrected)
            assertTrue(result.sources.any {it.recordId==p.raw.id});assertTrue(result.sources.any {it.recordId==h.sourceId})
            assertEquals(result,repo.confirmOutdoor(p).activity)
        } finally {db.close()}
    }

    @Test fun voluntaryLongPauseIsReadableButNeverInflatesTheCoachTrainingDose()=runBlocking {
        val r=runtime();r.start(OutdoorKind.RUN,"SYNTHETIC long pause",null,null,true,true)
        r.accept(45.0,6.0,now,4.0,null);now=now.plusSeconds(10);r.accept(45.0001,6.0,now,4.0,null)
        r.pause();now=now.plusSeconds(10_800);r.finish()
        val p=r.publication(r.state.value.metadata!!.id);val db=open();val repo=Repository(db)
        try {
            val a=repo.confirmOutdoor(p).activity!!
            assertEquals(ActivityState.COMPLETED,a.state);assertEquals(10_810L,a.duration)
            assertEquals(10L, a.activeDuration)
            assertEquals(EffortContinuity.PAUSES_DECLARED, a.effortContinuity)
            assertEquals(ReviewState.VERIFIED,a.reviewState);assertTrue(ActivityFacts.isTrainingInput(a))
            assertFalse(ActiveDuration.demonstratesContinuousRun(a))
            val pack = ContentPack.load()
            val input=Snapshot(repo.current(),true).input(pack)
            assertEquals(10L, EnduranceProgress.build(listOf(a),"run",now.toEpochMilli()).latest!!.durationSeconds)
            val bounded = a.copy(duration = 10, effortContinuity = EffortContinuity.CONTINUOUS)
            val engine = Engine(pack, java.time.Clock.fixed(now,java.time.ZoneOffset.UTC))
            assertEquals(engine.replay(input.copy(activities = listOf(bounded))), engine.replay(input))
            assertNull(RunSessionsOnDemand.build(pack,input,emptyList(),now.toEpochMilli(),RunSessionsOnDemand.Kind.LONG_RUN,90).plan)
            assertTrue(Journal.validate(repo.backup().entries).isEmpty())
            db.close()
            val reopened = open()
            try {
                val restored = activities(Repository(reopened)).single()
                assertEquals(a, restored)
                assertEquals(10_810L, restored.duration)
                assertEquals(10L, restored.activeDuration)
                assertEquals(EffortContinuity.PAUSES_DECLARED, restored.effortContinuity)
            } finally { reopened.close() }
        } finally {db.close()}
    }

    @Test fun portableRestoreChecksAnExistingCentralFingerprintEvenAfterThePrivateTraceWasDeleted()=runBlocking {
        val (r,p)=recorded();val db=open();val repo=Repository(db)
        val password="SYNTHETIC portable journal passphrase".toCharArray()
        try {
            val a=repo.confirmOutdoor(p).activity!!
            val encrypted=r.backupTrace(p.recordingId,password)
            val original=EncryptedBackup.decrypt(encrypted,password)
            val archive=Codec.json.parseToJsonElement(InputLimits.utf8(original)).jsonObject
            val frames=archive.getValue("frames").jsonArray.toMutableList()
            val frame=Codec.json.parseToJsonElement(frames.first().jsonPrimitive.content).jsonObject
            val meta=frame.getValue("metadata").jsonObject
            frames[0]=JsonPrimitive(JsonObject(frame+("metadata" to JsonObject(meta+("title" to JsonPrimitive("SYNTHETIC another source under same identity"))))).toString())
            val different=JsonObject(archive+("frames" to JsonArray(frames))).toString().toByteArray()
            r.delete(p.recordingId);assertNull(r.store.metadata(p.recordingId))
            val rejected=runCatching {r.restoreTraceResult(EncryptedBackup.encrypt(different,password),password,repo)}.exceptionOrNull()
            assertEquals(OutdoorTraceProblem.IDENTITY_CONFLICT,(rejected as OutdoorTraceFailure).problem)
            assertNull(r.store.metadata(p.recordingId));assertEquals(a,activities(repo).single())
            val before=repo.backup().entries
            val restored=r.restoreTraceResult(encrypted,password,repo)
            assertEquals(OutdoorTraceRestoreResult(p.recordingId,true,RestoredTraceAssociation.LINKED,a.id),restored)
            assertEquals(restored,r.restoredTrace.value)
            assertEquals(p.recordingId,r.state.value.metadata?.id)
            assertEquals(restored.copy(inserted=false),r.restoreTraceResult(encrypted,password,repo))
            assertEquals(before,repo.backup().entries)
            assertEquals(a,repo.confirmOutdoor(p).activity);assertEquals(1,activities(repo).size)
            r.delete(p.recordingId);repo.deleteWorkout(a.id)
            val removedBefore=repo.backup().entries
            assertEquals(OutdoorTraceRestoreResult(p.recordingId,true,RestoredTraceAssociation.REMOVED,a.id),r.restoreTraceResult(encrypted,password,repo))
            assertEquals(removedBefore,repo.backup().entries)
            assertTrue(repo.confirmOutdoor(p).removed)
            assertTrue(activities(repo).isEmpty());original.fill(0)
        } finally {password.fill('\u0000');db.close()}
    }

    @Test fun restoringAnUnlinkedTracePreservesAnOpenRecordingAndCreatesNoJournalEntry()=runBlocking {
        val (r,p)=recorded();val db=open();val repo=Repository(db)
        val password="SYNTHETIC portable unlinked passphrase".toCharArray()
        try {
            val encrypted=r.backupTrace(p.recordingId,password)
            r.delete(p.recordingId)
            now=now.plusSeconds(60)
            r.start(OutdoorKind.WALK,"SYNTHETIC current outing",null,null,true,true)
            r.accept(45.0,6.0,now,4.0,null)
            val current=r.state.value
            val before=repo.backup().entries
            val restored=r.restoreTraceResult(encrypted,password,repo)
            assertEquals(OutdoorTraceRestoreResult(p.recordingId,true,RestoredTraceAssociation.NONE),restored)
            assertEquals(current,r.state.value)
            assertNotNull(r.store.metadata(p.recordingId))
            assertEquals(before,repo.backup().entries)
            assertTrue(activities(repo).isEmpty())
            assertFalse(r.serviceAttached)
        } finally {password.fill('\u0000');db.close()}
    }

    @Test fun confirmedTraceDeletionRefusesChangedJournalAndAReplacementRecording()=runBlocking {
        val (r,p)=recorded();val db=open();val repo=Repository(db)
        try {
            val terminal=r.state.value
            val ticket=requireNotNull(r.commandTicket())
            val linked=repo.confirmOutdoor(p)
            val journal=repo.backup().entries
            val changedJournal=runCatching {r.deleteConfirmed(p.recordingId,terminal,ticket,repo,null)}.exceptionOrNull()
            assertTrue(changedJournal is IllegalStateException)
            assertNotNull(r.store.metadata(p.recordingId))
            assertEquals(terminal,r.state.value)
            assertEquals(journal,repo.backup().entries)

            now=now.plusSeconds(60)
            r.start(OutdoorKind.WALK,"SYNTHETIC replacement B",null,null,true,true)
            val replacement=r.state.value
            val changedRecording=runCatching {r.deleteConfirmed(p.recordingId,terminal,ticket,repo,linked)}.exceptionOrNull()
            assertTrue(changedRecording is IllegalStateException)
            assertEquals(replacement,r.state.value)
            assertNotNull(r.store.metadata(p.recordingId))
            assertNotNull(r.store.metadata(replacement.metadata!!.id))
            assertEquals(ticket,r.commandTicket())
            assertEquals(journal,repo.backup().entries)
        } finally {db.close()}
    }

    @Test fun changedFingerprintDoesNotRewriteAnExistingAssociation()=runBlocking {
        val (_,p)=recorded();val db=open();val repo=Repository(db)
        try {repo.confirmOutdoor(p)
            val before=repo.backup().entries
            val error=runCatching {repo.confirmOutdoor(p.copy(fingerprint="0".repeat(64)))}.exceptionOrNull()
            assertTrue(error is OutdoorPublicationChanged)
            assertEquals(before,repo.backup().entries)
            assertEquals(3,repo.backup().entries.size)
        } finally {db.close()}
    }
}
