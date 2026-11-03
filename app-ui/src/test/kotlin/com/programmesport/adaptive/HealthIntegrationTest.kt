package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestSportApplication::class)
class HealthIntegrationTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val clock = Clock.fixed(Instant.parse("2026-09-16T12:00:00Z"), ZoneOffset.UTC)
    private val now = clock.millis()

    private fun weight(value: Double = 80.0) =
        HealthImport.observation(
            HealthCategory.WEIGHT,
            "record/weight",
            "weight",
            value,
            "kg",
            now,
            "UTC",
            "watch",
            now,
        )

    private fun session(id: String = "run") =
        HealthImport.activity("record/$id", "run", now, "UTC", 1200, "watch", now, "elapsed")

    private fun database() =
        Room.inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext<Context>(),
                LocalDatabase::class.java,
            )
            .build().also(restoreOwner::attach)

    private suspend fun review(repo: Repository, vararg records: IncomingHealthRecord) =
        HealthImport.review(records.toList(), repo.healthSnapshot())

    @Test
    fun samsungWinsInEitherImportOrderWithAnIntactRawAuditAndRepeatRestoreIsIdempotent() =
        runBlocking {
            val samsung =
                HealthImport.activity(
                    "record/samsung-real",
                    "run",
                    now,
                    "UTC",
                    1800,
                    HealthSourcePriority.SAMSUNG,
                    now,
                    "Samsung duration",
                )
            val other =
                HealthImport.activity(
                    "record/strava-real",
                    "run",
                    now,
                    "UTC",
                    1790,
                    "com.strava",
                    now,
                    "Strava duration",
                )
            for (first in listOf(samsung, other, null)) {
                val db = database()
                val repo = Repository(db, clock)
                try {
                    if (first != null) {
                        val initial = review(repo, first)
                        repo.importHealth(initial, HealthImport.defaults(initial))
                    }
                    val batch =
                        if (first == null) review(repo, other, samsung)
                        else review(repo, if (first == samsung) other else samsung)
                    repo.importHealth(batch, HealthImport.defaults(batch))
                    assertEquals(listOf(samsung.entity), repo.current().map { it.entity })
                    assertEquals(samsung.payload, repo.current().single().payload)
                    val audit = repo.backup()
                    assertTrue(
                        audit.entries.any {
                            it.entity == other.entity && !it.deleted && it.payload == other.payload
                        }
                    )
                    assertTrue(
                        audit.entries.any {
                            it.entity == other.entity &&
                                it.deleted &&
                                it.source == HealthSourcePriority.RETIRED + samsung.entity
                        }
                    )
                    assertTrue(Journal.validate(audit.entries).isEmpty())
                    repo.reset()
                    repo.restore(Journal.inspect(Codec.json.encodeToString(audit)))
                    val repeated = review(repo, samsung, other)
                    assertEquals(0, repo.importHealth(repeated, HealthImport.defaults(repeated)))
                    assertEquals(audit, repo.backup())
                } finally {
                    db.close()
                }
            }
        }

    @Test
    fun aSourceCorrectionReconcilesWithSamsungButExplicitSeparateAndManualChangesAreProtected() =
        runBlocking {
            val db = database()
            val repo = Repository(db, clock)
            try {
                val samsung =
                    HealthImport.activity(
                        "record/samsung-real",
                        "run",
                        now,
                        "UTC",
                        1800,
                        HealthSourcePriority.SAMSUNG,
                        now,
                        "Samsung",
                    )
                val old =
                    HealthImport.activity(
                        "record/strava-real",
                        "run",
                        now - 86400000,
                        "UTC",
                        1800,
                        "com.strava",
                        now,
                        "previous date",
                    )
                val updated =
                    HealthImport.activity(
                        "record/strava-real",
                        "run",
                        now,
                        "UTC",
                        1800,
                        "com.strava",
                        now + 1,
                        "corrected date",
                    )
                val initial = review(repo, old, samsung)
                repo.importHealth(initial, HealthImport.defaults(initial))
                val batch = review(repo, updated)
                repo.importHealth(batch, HealthImport.defaults(batch))
                assertEquals(listOf(samsung.entity), repo.current().map { it.entity })
                assertEquals(4, repo.backup().entries.size)
                val second =
                    HealthImport.activity(
                        "record/distinct",
                        "run",
                        now,
                        "UTC",
                        1800,
                        "com.other",
                        now,
                        "distinct",
                    )
                val separate = review(repo, second)
                repo.importHealth(
                    separate,
                    mapOf(second.entity to HealthImportChoice(HealthImportAction.KEEP_SEPARATE)),
                )
                assertEquals(2, repo.current().size)
                val saved = repo.backup()
                val retry = review(repo, samsung, second)
                assertEquals(0, repo.importHealth(retry, HealthImport.defaults(retry)))
                assertEquals(saved, repo.backup())
                repo.put(samsung.kind, samsung.entity, samsung.payload)
                val corrected = repo.backup()
                val another =
                    HealthImport.activity(
                        "record/new-copy",
                        "run",
                        now,
                        "UTC",
                        1800,
                        "com.strava",
                        now,
                        "new copy",
                    )
                val preview = review(repo, another)
                assertEquals(0, repo.importHealth(preview, HealthImport.defaults(preview)))
                assertEquals(corrected, repo.backup())
            } finally {
                db.close()
            }
        }

    @Test
    fun contradictoryPreferenceAndForgedTargetsRollbackBeforeAnyFactChanges() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            val samsung =
                HealthImport.activity(
                    "record/s",
                    "run",
                    now,
                    "UTC",
                    1800,
                    HealthSourcePriority.SAMSUNG,
                    now,
                    "Samsung",
                )
            val other =
                HealthImport.activity(
                    "record/o",
                    "run",
                    now,
                    "UTC",
                    1800,
                    "com.strava",
                    now,
                    "Strava",
                )
            val batch = review(repo, samsung, other, weight())
            val before = repo.backup()
            try {
                repo.importHealth(
                    batch,
                    HealthImport.defaults(batch) +
                        (other.entity to HealthImportChoice(HealthImportAction.KEEP_SEPARATE)),
                )
                fail("Contradictory choices accepted")
            } catch (_: IllegalArgumentException) {}
            assertEquals(before, repo.backup())
            val forged =
                batch.copy(
                    items =
                        batch.items.map {
                            if (it.record == weight())
                                it.copy(
                                    status = HealthImportStatus.SAMSUNG_PREFERRED,
                                    preferredEntity = weight().entity,
                                    duplicateEntities = listOf(samsung.entity),
                                )
                            else it
                        }
                )
            try {
                repo.importHealth(
                    forged,
                    mapOf(weight().entity to HealthImportChoice(HealthImportAction.PREFER_SAMSUNG)),
                )
                fail("Forged UI status trusted")
            } catch (_: IllegalArgumentException) {}
            assertEquals(before, repo.backup())
        } finally {
            db.close()
        }
    }

    @Test
    fun samsungUpdateCollisionIsNotAppliedUntilChosenAndRestoresWithoutAnotherCurrentCopy() =
        runBlocking {
            val db = database()
            val repo = Repository(db, clock)
            try {
                val old =
                    HealthImport.observation(
                        HealthCategory.WEIGHT,
                        "record/samsung",
                        "weight",
                        80.0,
                        "kg",
                        now - 3600000,
                        "UTC",
                        "Samsung",
                        now,
                    )
                val start = review(repo, old, weight())
                repo.importHealth(start, HealthImport.defaults(start))
                val changed =
                    HealthImport.observation(
                        HealthCategory.WEIGHT,
                        "record/samsung",
                        "weight",
                        81.0,
                        "kg",
                        now,
                        "UTC",
                        "Samsung",
                        now,
                    )
                val conflict = review(repo, changed)
                assertEquals(
                    HealthImportStatus.UPDATE_POSSIBLE_DUPLICATE,
                    conflict.items.single().status,
                )
                val before = repo.backup()
                assertEquals(0, repo.importHealth(conflict, HealthImport.defaults(conflict)))
                assertEquals(before, repo.backup())
                repo.importHealth(
                    conflict,
                    mapOf(changed.entity to HealthImportChoice(HealthImportAction.KEEP_SEPARATE)),
                )
                assertEquals(2, repo.current().size)
                assertEquals(3, repo.backup().entries.size)
                val saved = repo.backup()
                repo.reset()
                repo.restore(Journal.inspect(Codec.json.encodeToString(saved)))
                assertEquals(
                    HealthImportStatus.UNCHANGED,
                    review(repo, changed).items.single().status,
                )
                assertEquals(saved, repo.backup())
            } finally {
                db.close()
            }
        }

    @Test
    fun repeatImportUpdateAndBackupRestorePreserveOneCurrentValueAndFullAudit() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            val initial = review(repo, weight())
            assertEquals(1, repo.importHealth(initial, HealthImport.defaults(initial)))
            val repeat = review(repo, weight())
            assertEquals(HealthImportStatus.UNCHANGED, repeat.items.single().status)
            assertEquals(0, repo.importHealth(repeat, HealthImport.defaults(repeat)))
            val changed = review(repo, weight(81.0))
            repo.importHealth(changed, HealthImport.defaults(changed))
            assertEquals(1, repo.current().size)
            assertEquals(2, repo.backup().entries.size)
            assertEquals(
                81.0,
                Codec.json.decodeFromString<Observation>(repo.current().single().payload).value,
                0.0,
            )
            val saved = repo.backup()
            val checked = Journal.inspect(Codec.json.encodeToString(saved))
            repo.reset()
            val restoreReceipt=repo.restore(checked)
            assertAuthenticatedRestore(repo,restoreReceipt,checked.entries,emptyList())
            assertEquals(saved, repo.backup())
            assertEquals(
                HealthImportStatus.UNCHANGED,
                review(repo, weight(81.0)).items.single().status,
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun localChangeRequiresExplicitReplacementAndDeletionSurvivesImportAndRestore() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            val r = weight()
            val initial = review(repo, r)
            repo.importHealth(initial, HealthImport.defaults(initial))
            val o = Codec.json.decodeFromString<Observation>(r.payload).copy(value = 79.0)
            repo.put("observation", r.entity, Codec.json.encodeToString(o))
            val local = review(repo, weight(81.0))
            assertEquals(HealthImportStatus.LOCAL_CHANGE, local.items.single().status)
            assertEquals(0, repo.importHealth(local, HealthImport.defaults(local)))
            assertEquals(
                1,
                repo.importHealth(
                    local,
                    mapOf(r.entity to HealthImportChoice(HealthImportAction.REPLACE_LOCAL)),
                ),
            )
            repo.delete(r.kind, r.entity)
            val backup = repo.backup()
            repo.reset()
            repo.restore(Journal.inspect(Codec.json.encodeToString(backup)))
            val deleted = review(repo, r)
            assertEquals(HealthImportStatus.DELETED, deleted.items.single().status)
            assertEquals(0, repo.importHealth(deleted, HealthImport.defaults(deleted)))
            assertTrue(repo.current().isEmpty())
            assertEquals(backup, repo.backup())
        } finally {
            db.close()
        }
    }

    @Test
    fun linkingRetainsActualSetsAndDeletionDoesNotResurrectTheLinkedSource() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            val r = session()
            val set =
                SetResult(
                    "set",
                    "step",
                    "wall_pushup",
                    Block.MAIN,
                    1,
                    now,
                    Load(LoadKind.BODYWEIGHT),
                    reps = 6,
                    rir = 4,
                    techniqueOk = true,
                )
            val manual =
                Activity(
                    "manual",
                    "strength",
                    now,
                    "UTC",
                    1200,
                    rpe = 5.0,
                    sources = listOf(Source(Origin.MANUAL, "Moi", at = now)),
                    sets = listOf(set),
                )
            repo.put("activity", manual.id, Codec.json.encodeToString(manual))
            val preview = review(repo, r, session("second-source"))
            assertTrue(preview.items.all { it.status == HealthImportStatus.POSSIBLE_DUPLICATE })
            repo.importHealth(
                preview,
                preview.records.associate {
                    it.entity to HealthImportChoice(HealthImportAction.LINK, "manual")
                },
            )
            val linked = Codec.json.decodeFromString<Activity>(repo.current().single {it.kind=="activity"}.payload)
            assertEquals(manual.duration,linked.duration)
            assertEquals(manual.rpe,linked.rpe)
            assertEquals(manual.sets,linked.sets)
            assertEquals(2,linked.rawObservationIds.size)
            assertEquals(ReviewState.VERIFIED,linked.reviewState)
            assertEquals(3, linked.sources.size)
            assertEquals(HealthImportStatus.LINKED, review(repo, r).items.single().status)
            repo.delete("activity", "manual")
            repo.delete("activity", "manual")
            val saved = repo.backup()
            repo.reset()
            repo.restore(Journal.inspect(Codec.json.encodeToString(saved)))
            val deleted = review(repo, r)
            assertEquals(HealthImportStatus.DELETED, deleted.items.single().status)
            repo.importHealth(deleted, HealthImport.defaults(deleted))
            assertTrue(repo.current().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun anArchivedAssociationPreventsReimportAfterTheActivityIsRecreated() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            val r = session()
            val manual =
                Activity(
                    "manual",
                    "run",
                    now,
                    "UTC",
                    1200,
                    sources = listOf(Source(Origin.MANUAL, "Moi", at = now)),
                )
            repo.put("activity", manual.id, Codec.json.encodeToString(manual))
            val preview = review(repo, r)
            repo.importHealth(
                preview,
                mapOf(r.entity to HealthImportChoice(HealthImportAction.LINK, manual.id)),
            )
            // A recreated activity has a new identity; deleted journal identities stay tombstoned.
            repo.delete("activity", manual.id)
            repo.put(
                "activity",
                "manual-recreated",
                Codec.json.encodeToString(manual.copy(id = "manual-recreated", at = now + 3600000)),
                now + 3600000,
            )
            val saved = repo.backup()
            val current = review(repo, r)
            assertEquals(HealthImportAction.SKIP, HealthImport.defaults(current)[r.entity]!!.action)
            assertEquals(0, repo.importHealth(current, HealthImport.defaults(current)))
            try {
                repo.importHealth(
                    current,
                    mapOf(r.entity to HealthImportChoice(HealthImportAction.IMPORT)),
                )
                fail("Archived source resurrected")
            } catch (_: IllegalArgumentException) {}
            assertEquals(saved, repo.backup())
            repo.reset()
            repo.restore(Journal.inspect(Codec.json.encodeToString(saved)))
            assertEquals(
                HealthImportAction.SKIP,
                HealthImport.defaults(review(repo, r))[r.entity]!!.action,
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun stalePreviewAndInvalidChoiceCannotPartiallyCommitABatch() = runBlocking {
        val db = database()
        val repo = Repository(db, clock)
        try {
            val first = review(repo, weight(), session())
            repo.put(
                "observation",
                "manual",
                Codec.json.encodeToString(
                    Codec.json.decodeFromString<Observation>(weight().payload).copy(id = "manual")
                ),
            )
            val before = repo.backup()
            try {
                repo.importHealth(first, HealthImport.defaults(first))
                fail("Stale preview accepted")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!.contains("journal a changé"))
            }
            assertEquals(before, repo.backup())
            val new = review(repo, weight(), session())
            val choices =
                new.records.associate { it.entity to HealthImportChoice(HealthImportAction.IMPORT) }
            try {
                repo.importHealth(new, choices)
                fail("Ambiguous element auto-imported")
            } catch (_: IllegalArgumentException) {}
            assertEquals(before, repo.backup())
        } finally {
            db.close()
        }
    }
}
