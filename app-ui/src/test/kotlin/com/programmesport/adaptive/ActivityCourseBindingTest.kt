package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.planning.*
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ActivityCourseBindingTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val zone = ZoneId.of("Europe/Paris")
    private val day = LocalDate.of(2026, 10, 21)
    private val now = day.atStartOfDay(zone).toInstant().toEpochMilli()
    private val pack = ContentPack.load()
    private fun course(id: String) = SportEngagement(id, "Club $id", "swim", SportEngagement.Recurrence.RECURRENT,
        dayIso = 3, startMinute = 1110, minutes = 60, zoneId = zone.id)

    @Test fun twoSimultaneousCoursesRemainUnconfirmedWithoutAVoluntaryAssociation() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id)), now)
            repo.replaceSportEngagements(emptyList(), listOf(course("a"), course("b")), zone.id)
            repo.saveActivity(Activity("imported", "swim", now + 18 * 3600_000 + 35 * 60_000, zone.id, duration = 3300,
                sources = listOf(Source(Origin.IMPORTED, "Fixture", at = now))))
            val scene = PlanningAgenda.scene(SportPlanningBinding.input(pack, repo.sportSnapshot(pack), now, zone.id).first)
            val today = scene.days.single { it.date == day }
            assertEquals("Neither course may consume an unlinked imported activity", 2, today.rows.filterIsInstance<PlannedRow>().size)
            assertNull(today.rows.filterIsInstance<DoneRow>().single().engagementId)
        } finally { db.close() }
    }

    private fun activity(id: String, ref: ActivityCourseRef? = null) = Activity(id, "swim", now + 18 * 3600_000 + 35 * 60_000,
        zone.id, duration = 3300, course = ref, sources = listOf(Source(Origin.MANUAL, "Fixture", at = now)),
        fieldSources = if (ref == null) emptyMap() else mapOf("course" to Source(Origin.MANUAL, "Choix explicite", at = now)))

    @Test fun explicitAssociationSurvivesDiskReopenCorrectionEncryptedBackupAndDeletion() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // The method's private Robolectric directory is already unique; keep the native
        // SQLite filename short while reopening the same real file throughout this case.
        val name = "c.db"
        fun open() = Room.databaseBuilder(context, LocalDatabase::class.java, name).build()
        var db = open()
        try {
            var repo = Repository(db)
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id)), now)
            repo.replaceSportEngagements(emptyList(), listOf(course("a"), course("b")), zone.id)
            val first = activity("voluntary", ActivityCourseRef("b", now))
            repo.saveActivity(first, pack)
            val originalBackup = repo.backup()
            db.close(); db = open(); repo = Repository(db)
            assertEquals(first.course, repo.sportSnapshot(pack).input.activities.single().course)
            var scene = PlanningAgenda.scene(SportPlanningBinding.input(pack, repo.sportSnapshot(pack), now, zone.id).first)
            assertEquals("b", scene.days.single { it.date == day }.rows.filterIsInstance<DoneRow>().single().engagementId)
            assertTrue(scene.days.single { it.date == day }.rows.filterIsInstance<PlannedRow>().any { it.engagementId == "a" })
            assertEquals(2, scene.days.single { it.date == day.plusWeeks(1) }.rows.filterIsInstance<PlannedRow>().size)

            // A correction changes the chosen occurrence on the same canonical activity, never a second realization.
            val corrected = first.copy(course = ActivityCourseRef("a", now), corrected = true)
            repo.saveActivity(corrected, pack)
            assertEquals(1, repo.sportSnapshot(pack).input.activities.size)
            scene = PlanningAgenda.scene(SportPlanningBinding.input(pack, repo.sportSnapshot(pack), now, zone.id).first)
            assertEquals("a", scene.days.single { it.date == day }.rows.filterIsInstance<DoneRow>().single().engagementId)
            assertTrue(scene.days.single { it.date == day }.rows.filterIsInstance<PlannedRow>().any { it.engagementId == "b" })
            val revised = repo.backup().entries.filter { it.kind == "activity" }
            assertEquals(2, revised.size)
            assertEquals(revised.first().id, revised.last().supersedes)

            repo.deleteWorkout(first.id)
            val deletedBackup = repo.backup()
            assertTrue(repo.sportSnapshot(pack).input.activities.isEmpty())
            db.close(); db = open(); repo = Repository(db)
            assertTrue(repo.sportSnapshot(pack).input.activities.isEmpty())
            assertTrue(repo.backup().entries.filter { it.kind == "activity" }.last().deleted)
            restoreOwner.attach(db)
            try { repo.restore(originalBackup); fail("A restore cannot revive a locally deleted realization") }
            catch (refused: IllegalArgumentException) { assertEquals("RESTORE_DELETED_ENTITY_CONFLICT",refused.message) }

            val restoredDb = Room.inMemoryDatabaseBuilder(context, LocalDatabase::class.java).build()
            try {
                restoreOwner.attach(restoredDb)
                val restored = Repository(restoredDb)
                val backupPassphrase = CharArray(24) { ('a'.code + it % 26).toChar() }
                val encrypted = EncryptedBackup.encrypt(Codec.json.encodeToString(originalBackup).toByteArray(), backupPassphrase)
                val decoded = Codec.json.decodeFromString<Backup>(EncryptedBackup.decrypt(encrypted, backupPassphrase).toString(Charsets.UTF_8))
                val firstRestore=restored.restore(decoded); restored.restore(decoded)
                assertEquals(0,firstRestore.automaticBackup.entryCount)
                restoreOwner.assertPrivateArchive(restoredDb,firstRestore.automaticBackup)
                assertEquals(2,restored.automaticJournalBackups().size)
                assertEquals(first.course, restored.sportSnapshot(pack).input.activities.single().course)
                assertEquals(decoded.entries.map { it.id }.toSet(), restored.backup().entries.map { it.id }.toSet())
                restored.reset(); restored.restore(deletedBackup)
                assertTrue(restored.sportSnapshot(pack).input.activities.isEmpty())
                val after = PlanningAgenda.scene(SportPlanningBinding.input(pack, restored.sportSnapshot(pack), now, zone.id).first)
                assertEquals(2, after.days.single { it.date == day }.rows.filterIsInstance<PlannedRow>().size)
            } finally { restoredDb.close() }
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun historicalActivityWithoutTheFieldStaysReadableAndUnconfirmed() = runBlocking {
        val legacy = """{"id":"historical","sport":"swim","at":${now + 18 * 3600_000 + 35 * 60_000},"zone":"Europe/Paris","duration":3300,"sources":[]}"""
        val decoded = Codec.json.decodeFromString<Activity>(legacy)
        assertNull(decoded.course)
        assertFalse(Codec.json.encodeToString(decoded).contains("\"course\""))
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db)
            repo.saveSportEngagement(course("a")); repo.put("activity", decoded.id, legacy, decoded.at)
            val scene = PlanningAgenda.scene(SportPlanningBinding.input(pack, repo.sportSnapshot(pack), now, zone.id).first)
            val rows = scene.days.single { it.date == day }.rows
            assertEquals(1, rows.filterIsInstance<PlannedRow>().size)
            assertNull(rows.filterIsInstance<DoneRow>().single().engagementId)
        } finally { db.close() }
    }

    @Test fun aDuplicateRealizationOrAStaleCourseIsRefusedAtomically() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db); repo.saveSportEngagement(course("a"))
            repo.saveActivity(activity("first", ActivityCourseRef("a", now)), pack)
            val before = repo.backup().entries
            try { repo.saveActivity(activity("second", ActivityCourseRef("a", now)), pack); fail() } catch (_: IllegalArgumentException) { }
            try { repo.saveActivity(activity("third", ActivityCourseRef("gone", now)), pack); fail() } catch (_: IllegalArgumentException) { }
            assertEquals(before, repo.backup().entries)
        } finally { db.close() }
    }

    @Test fun recordingAnImportedActivityAsACourseKeepsOneCanonicalIdentity() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db); repo.saveSportEngagement(course("a")); repo.saveSportEngagement(course("b"))
            val imported = activity("canonical-imported").copy(sources = listOf(Source(Origin.IMPORTED, "Fichier", at = now)))
            repo.put("activity", imported.id, Codec.json.encodeToString(imported), imported.at)
            repo.saveActivity(activity("new-manual-observation", ActivityCourseRef("b", now)), pack)
            val saved = repo.sportSnapshot(pack).input.activities.single()
            assertEquals(imported.id, saved.id); assertEquals(ActivityCourseRef("b", now), saved.course)
            val before = repo.backup().entries
            try { repo.saveActivity(activity("another-copy", ActivityCourseRef("a", now)), pack); fail() } catch (_: IllegalArgumentException) { }
            assertEquals(before, repo.backup().entries)
        } finally { db.close() }
    }

    @Test fun aMovedCourseKeepsItsOriginalOccurrenceIdentity() = runBlocking {
        val movedDate = day.plusDays(8)
        val movedDay = movedDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val at = movedDate.atTime(20, 5).atZone(zone).toInstant().toEpochMilli()
        val declared = course("moved").copy(exceptions = listOf(EngagementException("move", now,
            EngagementException.Kind.MOVED, movedStartMinute = 1200, movedDay = movedDay)))
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db); repo.saveSportEngagement(declared)
            val snapshot = repo.sportSnapshot(pack)
            val option = ActivityCourses.choices(pack, snapshot.input, snapshot.engagements, "swim", at).single()
            assertEquals(ActivityCourseRef(declared.id, now), option.ref)
            repo.saveActivity(activity("moved-realization", option.ref).copy(at = at), pack)
            val scene = PlanningAgenda.scene(SportPlanningBinding.input(pack, repo.sportSnapshot(pack),
                day.plusDays(5).atStartOfDay(zone).toInstant().toEpochMilli(), zone.id).first)
            assertEquals(declared.id, scene.days.single { it.date == movedDate }.rows.filterIsInstance<DoneRow>().single().engagementId)
            assertTrue(scene.days.single { it.date == day.plusWeeks(1) }.rows.filterIsInstance<PlannedRow>().any { it.engagementId == declared.id })
        } finally { db.close() }
    }
}
