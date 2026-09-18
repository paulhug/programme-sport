package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class HealthSourcePriorityTest {
    private val now = Instant.parse("2026-09-16T10:00:00Z").toEpochMilli()

    private fun run(id: String, origin: String, at: Long = now, duration: Long = 1800) =
        HealthImport.activity("record/$id", "run", at, "UTC", duration, origin, now, "elapsed")

    private fun head(
        r: IncomingHealthRecord,
        source: String = HealthImport.SOURCE,
        deleted: Boolean = false,
    ) =
        Entry(
            "e-${r.entity}",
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

    private val samsung
        get() = run("samsung", HealthSourcePriority.SAMSUNG)

    private val strava
        get() = run("strava", "com.strava")

    @Test
    fun preferenceIsOrderIndependentAndOtherSourcesRemainWhenSamsungHasNoMatch() {
        val unique = run("unique", "com.strava", now - 86400000)
        val a = HealthImport.review(listOf(strava, unique, samsung), emptyList())
        val b = HealthImport.review(listOf(samsung, unique, strava), emptyList())
        assertEquals(HealthImport.defaults(a), HealthImport.defaults(b))
        assertEquals(
            HealthImportAction.PREFER_SAMSUNG,
            HealthImport.defaults(a)[samsung.entity]!!.action,
        )
        assertEquals(HealthImportAction.SKIP, HealthImport.defaults(a)[strava.entity]!!.action)
        assertEquals(HealthImportAction.IMPORT, HealthImport.defaults(a)[unique.entity]!!.action)
        assertEquals(
            listOf(strava.entity),
            a.items.single { it.record.entity == samsung.entity }.duplicateEntities,
        )
    }

    @Test
    fun eitherArrivalOrderReconcilesAlreadyImportedCopies() {
        val laterSamsung = HealthImport.review(listOf(samsung), listOf(head(strava)))
        assertEquals(
            HealthImportAction.PREFER_SAMSUNG,
            HealthImport.defaults(laterSamsung)[samsung.entity]!!.action,
        )
        val laterStrava = HealthImport.review(listOf(strava), listOf(head(samsung)))
        assertEquals(
            HealthImportAction.PREFER_SAMSUNG,
            HealthImport.defaults(laterStrava)[strava.entity]!!.action,
        )
        assertEquals(samsung.entity, laterStrava.items.single().preferredEntity)
        val alreadyBoth = HealthImport.review(listOf(samsung), listOf(head(strava), head(samsung)))
        assertEquals(HealthImportStatus.SAMSUNG_PREFERRED, alreadyBoth.items.single().status)
    }

    @Test
    fun manualCorrectionsExplicitSeparateChoicesAndDeletionsCannotBeOverruled() {
        for (source in listOf("manual", HealthSourcePriority.SEPARATE)) {
            val review = HealthImport.review(listOf(samsung), listOf(head(strava, source)))
            assertEquals(
                HealthImportAction.SKIP,
                HealthImport.defaults(review)[samsung.entity]!!.action,
            )
        }
        val deleted =
            HealthImport.review(
                listOf(samsung),
                listOf(head(samsung, deleted = true), head(strava)),
            )
        assertEquals(HealthImportStatus.DELETED, deleted.items.single().status)
        val different = HealthImport.review(listOf(strava), listOf(head(samsung, deleted = true)))
        assertEquals(
            HealthImportAction.IMPORT,
            HealthImport.defaults(different)[strava.entity]!!.action,
        )
    }

    @Test
    fun shortSequentialSessionsUnclearActivitiesAndMultipleSamsungCandidatesStayAmbiguous() {
        val short = run("s", HealthSourcePriority.SAMSUNG, duration = 60)
        val after = run("a", "com.strava", now + 60000, 60)
        val secondSamsung = run("s2", HealthSourcePriority.SAMSUNG)
        for (records in listOf(listOf(short, after), listOf(samsung, secondSamsung, strava))) {
            val review = HealthImport.review(records, emptyList())
            assertTrue(
                HealthImport.defaults(review).values.all { it.action == HealthImportAction.SKIP }
            )
        }
    }

    @Test
    fun weightIsNotAssignedSamsungPriorityAndOnlyExactCardiacTimesAreMatched() {
        fun measure(
            id: String,
            category: HealthCategory,
            metric: String,
            unit: String,
            source: String,
            at: Long = now,
            value: Double = 60.0,
        ) =
            HealthImport.observation(
                category,
                "record/$id",
                metric,
                value,
                unit,
                at,
                "UTC",
                source,
                now,
            )
        val w =
            measure("weight-s", HealthCategory.WEIGHT, "weight", "kg", HealthSourcePriority.SAMSUNG)
        val balance = measure("weight-b", HealthCategory.WEIGHT, "weight", "kg", "com.balance")
        assertTrue(
            HealthImport.defaults(HealthImport.review(listOf(w, balance), emptyList())).values.all {
                it.action == HealthImportAction.SKIP
            }
        )
        assertEquals(
            HealthImportAction.IMPORT,
            HealthImport.defaults(HealthImport.review(listOf(balance), emptyList()))[
                    balance.entity]!!
                .action,
        )
        val s =
            measure(
                "rhr-s",
                HealthCategory.RESTING_HEART_RATE,
                "rhr",
                "bpm",
                HealthSourcePriority.SAMSUNG,
                value = 55.0,
            )
        val c =
            measure(
                "rhr-c",
                HealthCategory.RESTING_HEART_RATE,
                "rhr",
                "bpm",
                "com.other",
                value = 58.0,
            )
        assertEquals(
            HealthImportAction.PREFER_SAMSUNG,
            HealthImport.defaults(HealthImport.review(listOf(s, c), emptyList()))[s.entity]!!.action,
        )
        val later =
            measure(
                "later",
                HealthCategory.RESTING_HEART_RATE,
                "rhr",
                "bpm",
                "com.other",
                now + 1000,
            )
        assertTrue(
            HealthImport.defaults(HealthImport.review(listOf(s, later), emptyList())).values.all {
                it.action == HealthImportAction.SKIP
            }
        )
    }

    @Test
    fun labelsAndPackagePrefixesCannotPretendToBeSamsungAndUpdatedDatesAreNotStale() {
        for (label in
            listOf(
                "Samsung",
                "Samsung Health",
                "com.sec.android.app.shealth.fake",
                "com.sec.android.app.shealth, com.strava",
            )) {
            val fake = run("fake", label)
            assertTrue(
                HealthImport.defaults(HealthImport.review(listOf(fake, strava), emptyList()))
                    .values
                    .all { it.action == HealthImportAction.SKIP }
            )
        }
        val moved = run("strava", "com.strava", now + 86400000)
        val preview = HealthImport.review(listOf(samsung, moved), listOf(head(strava)))
        assertFalse(preview.items.any { it.status == HealthImportStatus.SAMSUNG_PREFERRED })
    }
}
