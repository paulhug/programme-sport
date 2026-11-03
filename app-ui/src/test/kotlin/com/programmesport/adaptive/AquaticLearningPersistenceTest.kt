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
@Config(sdk=[34], application=TestSportApplication::class)
class AquaticLearningPersistenceTest {
    @get:org.junit.Rule(order=0) val restoreOwner=RestoreBackupOwnerRule()
    @Test fun preparationPracticeCorrectionReopenAndRestoreKeepSourcesWithoutDuplicateActivity() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // The method already owns a private sandbox; preserve its native disk reopen
        // with a filename that fits Windows' SQLite path limit.
        val name = "a.db"
        fun open() = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        var db = open()
        try {
            var repo = Repository(db)
            val lesson = AquaticLesson("lesson", AquaticSkill.FLOATING, 1000, "Flottaison avec appui", teacherPlanned=true)
            repo.saveAquaticLesson(lesson, null)
            assertTrue(Snapshot(repo.current(), true).activities.isEmpty())
            val source = Source(Origin.IMPORTED, "Samsung Health", "source-swim", 2000)
            val swim = Activity("swim", "swim", 2000, "UTC", duration=600, sources=listOf(source))
            repo.put("activity", swim.id, Codec.json.encodeToString(swim), swim.at)
            val first = repo.current().single { it.kind==AquaticLearning.KIND }.id
            val observed = lesson.copy(activityId=swim.id, observations=listOf(
                AquaticObservation(AquaticSkill.FLOATING, AquaticEvidence.TEACHER_OBSERVED, 3000, "Avec appui, à reprendre", "Professeur")))
            repo.saveAquaticLesson(observed, first)
            assertTrue(runCatching { repo.saveAquaticLesson(lesson, first) }.isFailure)
            db.close(); db=open(); repo=Repository(db)
            var snap=Snapshot(repo.current(),true)
            assertEquals(observed,snap.values<AquaticLesson>(AquaticLearning.KIND).single())
            assertEquals(swim,snap.activities.single())
            val corrected=observed.copy(observations=observed.observations.map { it.copy(note="Avec appui au bord") })
            repo.saveAquaticLesson(corrected, snap.entries.single { it.kind==AquaticLearning.KIND }.id)
            val backup=Journal.inspect(Codec.json.encodeToString(repo.backup()))
            restoreOwner.attach(db)
            repo.reset(); repo.restore(backup); repo.restore(backup)
            snap=Snapshot(repo.current(),true)
            assertEquals(corrected,snap.values<AquaticLesson>(AquaticLearning.KIND).single())
            assertEquals(swim,snap.activities.single())
            assertEquals(source,snap.activities.single().sources.single())
            assertTrue(runCatching { repo.saveAquaticLesson(lesson.copy(id="missing",activityId="absent"),null) }.isFailure)
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
