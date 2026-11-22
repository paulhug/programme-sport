package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class WorkoutStudioPersistenceTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private fun draft() = WorkoutDraft(name = "Force personnelle", steps = listOf(
        Step("squat-personal", "squat", Block.MAIN, 2, reps = 8, rest = 60, rir = 4,
            instruction = "Exécution contrôlée.", purpose = "Choix personnel."),
    ))

    @Test fun modelDraftAndRevisionSurviveDatabaseReopenAndBackupWithoutCreatingAnActivity() = runBlocking {
        val name = ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        fun open() = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        var db = open()
        try {
            val repo = Repository(db)
            val saved = repo.saveWorkoutTemplate(draft())
            assertNotNull(saved.templateRevision)
            val changed = saved.copy(name = "Force modifiée", reps = "12", editing = saved.steps.first().id)
            repo.put(WorkoutStudio.DRAFT, WorkoutStudio.CURRENT, Codec.json.encodeToString(changed))
            db.close()
            db = open()
            val reopened = Repository(db)
            val snapshot = Snapshot(reopened.current(), true)
            assertEquals(changed, snapshot.values<WorkoutDraft>(WorkoutStudio.DRAFT).single())
            assertEquals("Force personnelle", snapshot.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single().name)
            assertTrue(snapshot.sessions.isEmpty())
            assertTrue(snapshot.activities.isEmpty())
            val backup = Journal.inspect(Codec.json.encodeToString(reopened.backup()))
            val other = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
            try {
                restoreOwner.attach(other)
                val restored = Repository(other)
                val first=restored.restore(backup)
                val second=restored.restore(backup)
                assertEquals(0,first.automaticBackup.entryCount)
                assertEquals(backup.entries.size,second.automaticBackup.entryCount)
                restoreOwner.assertPrivateArchive(other,first.automaticBackup)
                restoreOwner.assertPrivateArchive(other,second.automaticBackup)
                assertEquals(setOf(first.automaticBackup,second.automaticBackup),restored.automaticJournalBackups().toSet())
                assertEquals(backup.entries,restored.backup().entries)
                assertEquals(snapshot.values<WorkoutDraft>(WorkoutStudio.DRAFT),
                    Snapshot(restored.current(), true).values<WorkoutDraft>(WorkoutStudio.DRAFT))
                assertEquals(1, Snapshot(restored.current(), true).values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size)
            } finally { other.close() }
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun staleModelEditCannotOverwriteNewRevisionAndCopyRemainsIndependent() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val first = repo.saveWorkoutTemplate(draft())
            val second = repo.saveWorkoutTemplate(first.copy(name = "Nouvelle révision"))
            assertTrue(runCatching { repo.saveWorkoutTemplate(first.copy(name = "Écrasement périmé")) }.isFailure)
            val copy = repo.saveWorkoutTemplate(first.copy(templateId = null, templateRevision = null, name = "Copie"))
            assertNotEquals(second.templateId, copy.templateId)
            val saved = Snapshot(repo.current(), true)
            assertEquals(setOf("Nouvelle révision", "Copie"), saved.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).map { it.name }.toSet())
            assertEquals(copy, saved.values<WorkoutDraft>(WorkoutStudio.DRAFT).single())
        } finally { db.close() }
    }

    @Test fun currentRestrictionsAndUnavailableGearStillBlockSavedModels() {
        val pack = ContentPack.load()
        val now = System.currentTimeMillis()
        val base = Snapshot(loaded = true).input(pack)
        val model = WorkoutStudio.template(draft(), "personal")
        val plan = WorkoutStudio.prepare(model, pack, base, now)
        assertEquals("Force personnelle", plan.name)
        assertTrue(plan.steps.any { it.block == Block.WARMUP })
        assertTrue(plan.steps.any { it.block == Block.COOLDOWN })
        assertTrue(runCatching { WorkoutStudio.prepare(model, pack, base.copy(live = true), now) }.isFailure)
        assertTrue(runCatching { WorkoutStudio.prepare(model, pack, base.copy(
            settings = base.settings.copy(availability = mapOf("strength" to "paused"))), now) }.isFailure)
        assertTrue(runCatching { WorkoutStudio.prepare(model.copy(steps = model.steps.map {
            it.copy(load = Load(LoadKind.BAR_TOTAL, 80.0, "unavailable", 20.0))
        }), pack, base, now) }.isFailure)
        for (id in listOf("swim_freestyle", "bike_easy")) {
            val exercise = pack.exercises.single { it.id == id }
            assertEquals("cardio", exercise.type)
            assertFalse(WorkoutStudio.editable(exercise))
            val aquaticOrBike = model.copy(steps = model.steps.map { it.copy(exercise = id, reps = null, seconds = 60) })
            assertEquals("Utilise la préparation guidée pour cette discipline.",
                runCatching { WorkoutStudio.prepare(aquaticOrBike, pack, base, now) }.exceptionOrNull()?.message)
        }
    }

    @Test fun hundredsOfModelsDeletionUndoAndStaleEditsNeverRemovePerformedActivities() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        val restoredDb = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            val drafts = (1..200).map { repo.saveWorkoutTemplate(draft().copy(name = "Force ${it % 10}")) }
            val chosen = drafts.last()
            val before = Snapshot(repo.current(), true)
            val template = before.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).single { it.id == chosen.templateId }
            val activity = Activity("done", "strength", 1000, "UTC", sources = listOf(Source(Origin.MANUAL, "test", "done", 1000)),
                sets = listOf(SetResult("actual", template.steps.first().id, "squat", Block.MAIN, 1, 1000,
                    Load(LoadKind.BODYWEIGHT), reps = 8)), targets = template.steps)
            repo.put("activity", activity.id, Codec.json.encodeToString(activity))
            assertTrue(runCatching { repo.deleteWorkoutTemplate(template.id, "stale") }.isFailure)
            val deletion = repo.deleteWorkoutTemplate(template.id, chosen.templateRevision!!)
            val after = Snapshot(repo.current(), true)
            assertEquals(199,after.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size)
            assertEquals(activity,after.activities.single())
            assertNull(after.values<WorkoutDraft>(WorkoutStudio.DRAFT).single().templateId)
            assertEquals(chosen.steps,after.values<WorkoutDraft>(WorkoutStudio.DRAFT).single().steps)
            assertTrue(runCatching { repo.saveWorkoutTemplate(chosen) }.isFailure)
            val copy = repo.saveWorkoutTemplate(after.values<WorkoutDraft>(WorkoutStudio.DRAFT).single())
            assertNotEquals(template.id,copy.templateId)
            repo.restoreWorkoutTemplate(template,deletion)
            assertTrue(runCatching { repo.restoreWorkoutTemplate(template,deletion) }.isFailure)
            val restored = Repository(restoredDb)
            val backup = Journal.inspect(Codec.json.encodeToString(repo.backup()))
            restoreOwner.attach(restoredDb)
            val first=restored.restore(backup);val second=restored.restore(backup)
            assertEquals(0,first.automaticBackup.entryCount)
            assertEquals(backup.entries.size,second.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(restoredDb,first.automaticBackup)
            restoreOwner.assertPrivateArchive(restoredDb,second.automaticBackup)
            assertEquals(setOf(first.automaticBackup,second.automaticBackup),restored.automaticJournalBackups().toSet())
            assertEquals(backup.entries,restored.backup().entries)
            val result = Snapshot(restored.current(),true)
            assertEquals(201,result.values<WorkoutTemplate>(WorkoutStudio.TEMPLATE).size)
            assertEquals(listOf(activity),result.activities)
        } finally { restoredDb.close(); db.close() }
    }

    @Test fun guidedPartsRebuildCurrentPrescriptionsRequireFreshConfirmationsAndRejectMissingPace() {
        val pack=ContentPack.load()
        val now=System.currentTimeMillis()
        val base=Snapshot(loaded=true).input(pack)
        val run=WorkoutGuidedPart("run-part",WorkoutGuidedSport.RUN,30)
        val model=WorkoutTemplate("multi","Course personnelle",steps=listOf(WorkoutStudio.anchor(run)),guided=listOf(run))
        assertTrue(runCatching { WorkoutStudio.prepare(model,pack,base,now) }.isFailure)
        val input=base.copy(settings=base.settings.copy(easyPace=420))
        val short=run.copy(minutes=20)
        assertTrue("Le budget ne tronque pas la préparation canonique", runCatching {
            WorkoutStudio.prepare(model.copy(steps=listOf(WorkoutStudio.anchor(short)),guided=listOf(short)),pack,input,now)
        }.exceptionOrNull()?.message?.contains("insuffisant")==true)
        val plan=WorkoutStudio.prepare(model,pack,input,now)
        assertTrue(plan.steps.none { it.exercise==WorkoutStudio.GUIDED_ANCHOR })
        assertEquals("run",plan.sport)
        assertTrue(plan.steps.filter { pack.exercises.single { e->e.id==it.exercise }.type=="run" }.all { it.paceLow!=null && it.paceHigh!=null })
        assertEquals(plan.steps,WorkoutStudio.prepare(model,pack,input,now+1000).steps)
        assertTrue(runCatching { WorkoutStudio.prepare(model,pack,input.copy(
            settings=input.settings.copy(availability=mapOf("run" to "paused"))),now) }.isFailure)
        for (sport in listOf(WorkoutGuidedSport.SWIM,WorkoutGuidedSport.BIKE)) {
            val part=run.copy(sport=sport)
            val t=model.copy(steps=listOf(WorkoutStudio.anchor(part)),guided=listOf(part))
            val message=runCatching { WorkoutStudio.prepare(t,pack,input,now) }.exceptionOrNull()!!.message!!
            assertTrue(message.contains("Confirme"))
            // Per-session consent does not invent unavailable equipment.
            assertTrue(runCatching { WorkoutStudio.prepare(t,pack,input,now,
                confirmation=WorkoutStudio.Confirmation(supervisedPool=true,indoorBike=true)) }.isFailure)
        }
        val many=(1..3).map { run.copy(stepId="r$it",minutes=40) }
        val repeated=model.copy(steps=many.map(WorkoutStudio::anchor),guided=many)
        assertTrue(runCatching { WorkoutStudio.prepare(repeated,pack,input,now) }.isFailure)
    }
    @Test fun compatibleRunBikeAndPoolPhasesUseCanonicalDosesAndARealizedPhaseIsNeverInvented() {
        val pack=ContentPack.load()
        val now=System.currentTimeMillis()
        val base=Snapshot(loaded=true).input(pack)
        val input=base.copy(equipment=pack.equipment.map { it.copy(confirmed=true) },
            settings=base.settings.copy(easyPace=420,coachMaxMinutes=null))
        val consent=WorkoutStudio.Confirmation(supervisedPool=true,indoorBike=true)
        for(sport in listOf(WorkoutGuidedSport.SWIM,WorkoutGuidedSport.BIKE)) {
            val part=WorkoutGuidedPart("phase",sport,30)
            val t=WorkoutTemplate("single",sport.label,steps=listOf(WorkoutStudio.anchor(part)),guided=listOf(part))
            val p=WorkoutStudio.prepare(t,pack,input,now,confirmation=consent)
            assertEquals(sport.sport,p.sport)
            assertTrue(p.steps.none { it.exercise==WorkoutStudio.GUIDED_ANCHOR })
        }
        val parts=listOf(WorkoutGuidedPart("run",WorkoutGuidedSport.RUN,30),WorkoutGuidedPart("bike",WorkoutGuidedSport.BIKE,30))
        val t=WorkoutTemplate("chain","Course et vélo",steps=parts.map(WorkoutStudio::anchor),guided=parts)
        val p=WorkoutStudio.prepare(t,pack,input,now,confirmation=consent)
        assertEquals("multisport",p.sport)
        val run=p.steps.first { it.block==Block.MAIN && MultisportJournal.disciplineOf(pack,it)=="run" }
        val a=Activity("partial","multisport",now,"UTC",sources=emptyList(),targets=p.steps,
            sets=listOf(SetResult("real",run.id,run.exercise,run.block,1,now,run.load,seconds=60,distanceM=100.0)))
        val actual=MultisportJournal.realized(pack,a)
        assertEquals(listOf("run"),actual.phases.map { it.discipline })
        assertTrue(p.steps.filter { it.exercise=="bike_easy" }.all { it.id in actual.notRealized })
    }
}
