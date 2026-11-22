package com.programmesport

import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class HealthImportTest {
    private val now = Instant.parse("2026-09-16T12:00:00Z").toEpochMilli()

    private fun weight(id: String = "weight", value: Double = 80.0, at: Long = now) =
        HealthImport.observation(
            HealthCategory.WEIGHT,
            "record/$id",
            "weight",
            value,
            "kg",
            at,
            "UTC",
            "test.source",
            now,
        )

    private fun entry(
        r: IncomingHealthRecord,
        source: String = HealthImport.SOURCE,
        deleted: Boolean = false,
    ) =
        Entry(
            "head",
            r.entity,
            r.kind,
            r.at,
            now,
            "UTC",
            r.payload,
            null,
            deleted,
            source,
            r.sourceId,
        )

    private fun status(r: IncomingHealthRecord, heads: List<Entry>) =
        HealthImport.review(listOf(r), heads).items.single().status

    @Test
    fun updatedSourceWithAnotherNearbyRecordRequiresExplicitReview() {
        val old = weight("samsung", at = now - 3600000)
        val changed = weight("samsung", value = 81.0)
        val other = weight("watch")
        for (review in
            listOf(
                HealthImport.review(listOf(changed), listOf(entry(old), entry(other))),
                HealthImport.review(listOf(changed, other), listOf(entry(old))),
            )) {
            val item = review.items.first { it.record.entity == changed.entity }
            assertEquals(HealthImportStatus.UPDATE_POSSIBLE_DUPLICATE, item.status)
            assertEquals(
                HealthImportAction.SKIP,
                HealthImport.defaults(review)[changed.entity]!!.action,
            )
            assertThrows(IllegalArgumentException::class.java) {
                HealthImport.validateChoice(
                    item,
                    HealthImportChoice(HealthImportAction.IMPORT),
                    emptyList(),
                )
            }
            HealthImport.validateChoice(
                item,
                HealthImportChoice(HealthImportAction.KEEP_SEPARATE),
                emptyList(),
            )
        }
    }

    @Test
    fun overlappingLongActivitiesWithShiftedStartAreFlaggedButSequentialOnesRemainDistinct() {
        val a =
            HealthImport.activity(
                "record/samsung",
                "run",
                now,
                "UTC",
                7200,
                "Samsung",
                now,
                "elapsed",
            )
        val b =
            HealthImport.activity(
                "record/watch",
                "run",
                now + 6 * 60000,
                "UTC",
                7200,
                "watch",
                now,
                "elapsed",
            )
        val review = HealthImport.review(listOf(a, b), emptyList())
        assertTrue(review.items.all { it.status == HealthImportStatus.POSSIBLE_DUPLICATE })
        assertEquals(
            review.items.map { it.record.entity to it.status }.toMap(),
            HealthImport.review(listOf(b, a), emptyList())
                .items
                .map { it.record.entity to it.status }
                .toMap(),
        )
        val next =
            HealthImport.activity(
                "record/next",
                "run",
                now + 7200000,
                "UTC",
                7200,
                "Samsung",
                now,
                "elapsed",
            )
        assertTrue(
            HealthImport.review(listOf(a, next), emptyList()).items.all {
                it.status == HealthImportStatus.NEW
            }
        )
    }

    @Test
    fun incompatibleObservationUnitsDoNotBecomeADuplicateAndAnUpdateCannotLinkOverAnExistingCopy() {
        val r = weight()
        val other =
            Codec.json
                .decodeFromString<Observation>(r.payload)
                .copy(id = "pounds", value = 176.0, unit = "lb")
        val head =
            entry(r, "manual").copy(entity = other.id, payload = Codec.json.encodeToString(other))
        assertEquals(HealthImportStatus.NEW, status(r, listOf(head)))
        val a = HealthImport.activity("record/a", "run", now, "UTC", 1200, "watch", now, "elapsed")
        val changed =
            HealthImport.activity("record/a", "run", now + 1, "UTC", 1201, "watch", now, "elapsed")
        val b =
            HealthImport.activity("record/b", "run", now, "UTC", 1200, "Samsung", now, "elapsed")
        val heads = listOf(entry(a), entry(b))
        val item = HealthImport.review(listOf(changed), heads).items.single()
        assertThrows(IllegalArgumentException::class.java) {
            HealthImport.validateChoice(
                item,
                HealthImportChoice(HealthImportAction.LINK, b.entity),
                heads,
            )
        }
    }

    @Test
    fun repeatedReadsUpdatesLocalChangesAndTombstonesHaveDifferentOutcomes() {
        val old = weight()
        assertEquals(HealthImportStatus.NEW, status(old, emptyList()))
        assertEquals(HealthImportStatus.UNCHANGED, status(old, listOf(entry(old))))
        val changed = weight(value = 81.0)
        assertEquals(old.entity, changed.entity)
        assertEquals(HealthImportStatus.UPDATE, status(changed, listOf(entry(old))))
        assertEquals(HealthImportStatus.LOCAL_CHANGE, status(changed, listOf(entry(old, "manual"))))
        assertEquals(
            HealthImportStatus.DELETED,
            status(changed, listOf(entry(old, deleted = true))),
        )
    }

    @Test
    fun ambiguousMeasurementsAndActivitiesAreNotSelectedByDefault() {
        val a = weight("provider-a")
        val b = weight("provider-b", at = now + 1000)
        val review = HealthImport.review(listOf(a, b), emptyList())
        assertTrue(review.items.all { it.status == HealthImportStatus.POSSIBLE_DUPLICATE })
        assertTrue(
            HealthImport.defaults(review).values.all { it.action == HealthImportAction.SKIP }
        )
        val activity =
            HealthImport.activity("record/run", "run", now, "UTC", 1200, "watch", now, "elapsed")
        val manual =
            Codec.json
                .decodeFromString<Activity>(activity.payload)
                .copy(
                    id = "manual",
                    rpe = 6.0,
                    sources = listOf(Source(Origin.MANUAL, "Moi", at = now)),
                )
        val e =
            entry(activity, "manual")
                .copy(entity = "manual", payload = Codec.json.encodeToString(manual))
        val item = HealthImport.review(listOf(activity), listOf(e)).items.single()
        assertEquals(HealthImportStatus.POSSIBLE_DUPLICATE, item.status)
        HealthImport.validateChoice(
            item,
            HealthImportChoice(HealthImportAction.LINK, "manual"),
            listOf(e),
        )
        assertThrows(IllegalArgumentException::class.java) {
            HealthImport.validateChoice(
                item,
                HealthImportChoice(HealthImportAction.IMPORT),
                listOf(e),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            HealthImport.validateChoice(
                item,
                HealthImportChoice(HealthImportAction.LINK, "missing"),
                listOf(e),
            )
        }
    }

    @Test
    fun dailyAggregationFlagsManualTotalsWithinTheSameLocalDay() {
        val a =
            HealthImport.observation(
                HealthCategory.STEPS,
                "aggregate/STEPS/Europe/Paris/2026-09-16",
                "steps",
                2000.0,
                "pas",
                now - 14 * 3600000,
                "Europe/Paris",
                "watch",
                now,
            )
        val b =
            a.copy(
                entity = "manual",
                payload =
                    Codec.json.encodeToString(
                        Codec.json
                            .decodeFromString<Observation>(a.payload)
                            .copy(id = "manual", at = now)
                    ),
            )
        assertEquals(HealthImportStatus.POSSIBLE_DUPLICATE, status(a, listOf(entry(b, "manual"))))
    }

    @Test
    fun linkedSourcesAndTheirDeletedProjectionNeverCreateAnotherActivity() {
        val r =
            HealthImport.activity("record/run", "run", now, "UTC", 1200, "watch", now, "elapsed")
        val linked = Codec.json.decodeFromString<Activity>(r.payload).copy(id = "manual")
        val head =
            entry(r, "manual").copy(entity = "manual", payload = Codec.json.encodeToString(linked))
        assertEquals(HealthImportStatus.LINKED, status(r, listOf(head)))
        assertEquals(HealthImportStatus.DELETED, status(r, listOf(head.copy(deleted = true))))
    }

    @Test
    fun untrustedBatchCannotInventEffortOrUseAnInvalidZoneOrMismatchedCategory() {
        val r =
            HealthImport.activity("record/run", "run", now, "UTC", 1200, "watch", now, "elapsed")
        val a = Codec.json.decodeFromString<Activity>(r.payload)
        assertNull(a.rpe)
        assertNull(a.distanceM)
        assertTrue(a.sets.isEmpty())
        assertFalse(
            HealthImport.validate(r.copy(payload = Codec.json.encodeToString(a.copy(rpe = 5.0))))
        )
        assertFalse(
            HealthImport.validate(
                r.copy(payload = Codec.json.encodeToString(a.copy(zone = "invalid")))
            )
        )
        assertFalse(HealthImport.validate(weight().copy(category = HealthCategory.SLEEP)))
        assertThrows(IllegalArgumentException::class.java) {
            HealthImport.review(listOf(weight(), weight()), emptyList())
        }
    }

    @Test
    fun periodUsesLocalCalendarDaysAcrossDaylightSavingWithoutRequestingExtendedHistory() {
        val end = Instant.parse("2026-03-30T10:00:00Z").toEpochMilli()
        val w = HealthWindow.recent(7, end, "Europe/Paris")
        assertEquals(Instant.parse("2026-03-23T23:00:00Z").toEpochMilli(), w.from)
        assertEquals(end, w.until)
        assertThrows(IllegalArgumentException::class.java) { HealthWindow.recent(30, end, "UTC") }
    }

    @Test
    fun aWatchSessionAutoStartedTenMinutesLateIsAPossibleDuplicateOfTheAppOuting() {
        // L'appli enregistre 28 min ; Samsung Health démarre seul 10 min plus tard et s'arrête 7 min après l'appli.
        val app = HealthImport.activity("record/app", "walk", now, "UTC", 28 * 60, "app", now, "elapsed")
        val watch = HealthImport.activity("record/watch", "walk", now + 10 * 60000, "UTC", 25 * 60, "watch", now, "elapsed")
        assertEquals(HealthImportStatus.POSSIBLE_DUPLICATE, status(watch, listOf(entry(app, "manual"))))
        // Un autre sport, ou deux séances qui ne font que se toucher, restent distincts.
        val ride = HealthImport.activity("record/ride", "bike", now + 10 * 60000, "UTC", 25 * 60, "watch", now, "elapsed")
        assertEquals(HealthImportStatus.NEW, status(ride, listOf(entry(app, "manual"))))
        val later = HealthImport.activity("record/later", "walk", now + 25 * 60000, "UTC", 30 * 60, "watch", now, "elapsed")
        assertEquals(HealthImportStatus.NEW, status(later, listOf(entry(app, "manual"))))
    }

    @Test
    fun aLongAppOutingSplitByTheWatchIntoSeveralAutoSessionsFlagsEachPieceAndImportsNoneByDefault() {
        // Propriétaire, 21/11 : 90 min enregistrées par l'appli ; Samsung Health, lancé seul, s'arrête après 3 min d'arrêt
        // et redémarre : trois morceaux. Aucun ne doit devenir une deuxième, troisième ou quatrième sortie.
        val app = HealthImport.activity("record/app90", "run", now, "UTC", 90 * 60, "app", now, "elapsed")
        val pieces = listOf(0 to 30, 34 to 25, 63 to 27).mapIndexed { i, (start, minutes) ->
            HealthImport.activity("record/piece$i", "run", now + start * 60000L, "UTC", minutes * 60L, "watch", now, "elapsed")
        }
        val review = HealthImport.review(pieces, listOf(entry(app, "manual")))
        assertTrue(review.items.joinToString { it.status.name }, review.items.all { it.status == HealthImportStatus.POSSIBLE_DUPLICATE })
        val defaults = HealthImport.defaults(review)
        assertTrue(defaults.toString(), pieces.all { defaults[it.entity]?.action != HealthImportAction.IMPORT })
    }
}
