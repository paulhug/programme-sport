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
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private fun draft() = WorkoutDraft(name = "Force personnelle", steps = listOf(
        Step("squat-personal", "squat", Block.MAIN, 2, reps = 8, rest = 60, rir = 4,
            instruction = "Exécution contrôlée.", purpose = "Choix personnel."),
    ))

    @Test fun modelDraftAndRevisionSurviveDatabaseReopenAndBackupWithoutCreatingAnActivity() = runBlocking {
        val name = "studio-${java.util.UUID.randomUUID()}.db"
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
                val restored = Repository(other)
                restored.restore(backup)
                restored.restore(backup)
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
            assertEquals("Utilisez la préparation guidée pour cette discipline.",
                runCatching { WorkoutStudio.prepare(aquaticOrBike, pack, base, now) }.exceptionOrNull()?.message)
        }
    }
}
