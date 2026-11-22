package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import org.junit.Assert.*
import org.junit.Test

class MapHttpFreshnessTest {
    private val date = 1_700_000_000_000L
    private fun policy(cc: String = "public, must-revalidate", expiry: Long? = date + 60_000L,
        serverDate: Long? = date, ages: List<String> = emptyList(), sent: Long = date,
        received: Long = date, now: Long = received) =
        MapHttpFreshness.deliveryPolicy(cc, expiry, serverDate, ages, sent, received, now)

    private fun response(code: Int = 200) = okhttp3.Response.Builder()
        .request(okhttp3.Request.Builder().url("https://example.invalid/synthetic").build())
        .protocol(okhttp3.Protocol.HTTP_1_1).code(code).message("synthetic")
        .sentRequestAtMillis(date).receivedResponseAtMillis(date)

    @Test fun actualOkHttpHeadersPreserveAllRestrictionsAcrossMultipleHeaderLines() {
        val restrictive = response().addHeader("Cache-Control", "no-store")
            .addHeader("Cache-Control", "public, max-age=60")
            .addHeader("Date", "Tue, 14 Nov 2023 22:13:20 GMT")
            .addHeader("Expires", "Tue, 14 Nov 2023 22:14:20 GMT").build()
        val normalized = MapHttpFreshness.deliveryPolicy(restrictive, date)
        assertEquals("no-store,public, max-age=60", normalized)
        assertNull(MapTileResponse(200, byteArrayOf(1), cacheControl=normalized).freshTileSeconds())
    }

    @Test fun actual304MetadataConsumesAgeBeforeSdkDeliveryWithoutLosingValidators() {
        val validated = response(304).addHeader("Date", "Tue, 14 Nov 2023 22:13:20 GMT")
            .addHeader("Expires", "Tue, 14 Nov 2023 22:14:20 GMT")
            .addHeader("Age", "50").addHeader("ETag", "synthetic-tag").build()
        assertEquals("max-age=10", MapHttpFreshness.deliveryPolicy(validated, date))
        assertEquals(304, validated.code)
        assertEquals("synthetic-tag", validated.header("ETag"))
    }

    @Test fun slowBodyAndCallbackNeverResetTheAlreadyReducedLifetime() {
        assertEquals("max-age=7", MapHttpFreshness.completedDeliveryPolicy("max-age=10", 0L, 2_000_000_001L))
        val expired = MapHttpFreshness.completedDeliveryPolicy("max-age=2, must-revalidate", 0L, 3_000_000_000L)
        assertEquals("max-age=0, must-revalidate", expired)
        assertNull(MapTileResponse(200, byteArrayOf(1), cacheControl=expired).freshTileSeconds())
        assertEquals("", MapHttpFreshness.completedDeliveryPolicy("", 0L, 3_000_000_000L))
        assertEquals("no-store", MapHttpFreshness.completedDeliveryPolicy("no-store", 0L, 3_000_000_000L))
        assertEquals("max-age=0", MapHttpFreshness.completedDeliveryPolicy("max-age=2", 10L, 9L))
    }

    @Test fun malformedOrDuplicateDateHeadersAreUnknownAgeNeverAnAbsentDateFallback() {
        for (name in listOf("Date", "Expires")) {
            val invalid = response().header("Cache-Control", "max-age=60").header(name, "invalid-date").build()
            val duplicated = response().header("Cache-Control", "max-age=60")
                .addHeader(name, "Tue, 14 Nov 2023 22:11:20 GMT")
                .addHeader(name, "Tue, 14 Nov 2023 22:11:20 GMT").build()
            for (untrusted in listOf(invalid, duplicated)) {
                val normalized = MapHttpFreshness.deliveryPolicy(untrusted, date)
                assertTrue(normalized, normalized.contains("no-cache"))
                assertNull(MapTileResponse(200, byteArrayOf(1), cacheControl=normalized).freshTileSeconds())
            }
        }
    }

    @Test fun oversizedPoliciesNeverLoseASuffixRestrictionThroughTruncation() {
        for (suffix in listOf("no-store", "no-cache", "must-revalidate")) {
            val oversized = "max-age=60, extension=\"" + "a".repeat(1100) + "\", $suffix"
            assertEquals("no-store", MapHttpFreshness.completedDeliveryPolicy(oversized, 0L, 0L))
        }
        assertEquals("no-store", MapHttpFreshness.completedDeliveryPolicy("max-age=60\r\nno-store", 0L, 0L))
        assertEquals("", MapHttpFreshness.completedDeliveryPolicy(null, 0L, 0L))
    }

    @Test fun opaqueValidatorsArePreservedWholeOrClearedNeverInventedPrefixes() {
        for (valid in listOf<String?>(null, "", "\"opaque\"", "W/\"weak\"", "Tue, 14 Nov 2023 22:13:20 GMT")) {
            assertFalse(MapHttpFreshness.unsafeValidator(valid))
            assertEquals(valid.orEmpty(), MapHttpFreshness.validator(valid))
        }
        for (invalid in listOf("\"" + "a".repeat(8190) + "\"", "tag\r\nno-store", "date\nother")) {
            assertTrue(MapHttpFreshness.unsafeValidator(invalid))
            assertEquals("", MapHttpFreshness.validator(invalid))
        }
    }

    @Test fun expiresOnlyBecomesExplicitRemainingFreshnessThroughTheActualMemoryCache() {
        val normalized = policy()
        assertEquals("public, must-revalidate, max-age=60", normalized)
        var monotonic = 0L
        val memory = MapTileMemory { monotonic }
        memory.keep("synthetic", MapTileResponse(200, byteArrayOf(1), cacheControl = normalized))
        assertNotNull(memory.read("synthetic"))
        monotonic = 60_000_000_000L
        assertNull(memory.read("synthetic")) // must-revalidate never grants stale offline delivery
    }

    @Test fun expiresConsumesServerAgeNetworkDelayAndResidenceOnlyOnce() {
        assertEquals("public, must-revalidate, max-age=27", policy(ages=listOf("30"),
            sent=date+9_000L, received=date+10_000L, now=date+12_000L))
        assertEquals("public, must-revalidate, max-age=9", policy(ages=listOf("1"),
            sent=date+49_000L, received=date+50_000L, now=date+50_001L))
    }

    @Test fun maxAgeOverridesExpiresAndNeverGainsAgeOnSdkRedelivery() {
        assertEquals("max-age=17, must-revalidate", policy(cc="max-age=20, must-revalidate",
            ages=listOf("1"), received=date+1_000L, now=date+2_000L))
        assertEquals("max-age=0", policy(cc="max-age=0", expiry=date+900_000L))
        assertEquals("max-age=0", policy(cc="max-age=10", ages=listOf("20")))
    }

    @Test fun absentDateUsesReceiptAndNoExplicitFreshnessStaysUnknown() {
        assertEquals("max-age=60", policy(cc="", serverDate=null))
        assertEquals("private", policy(cc="private", expiry=null, serverDate=null))
        assertEquals("public, must-revalidate, max-age=0", policy(expiry=date-1L))
    }

    @Test fun prohibitionsAndValidatorsAreNeverTurnedIntoOfflinePermission() {
        for (cc in listOf("no-store", "private, NO-CACHE", "max-age=60, no-store", "no-cache=\"Set-Cookie\""))
            assertEquals(cc, policy(cc=cc))
        assertNull(MapTileResponse(200, byteArrayOf(1), cacheControl=policy(cc="no-store")).freshTileSeconds())
        assertNull(MapTileResponse(200, byteArrayOf(1), cacheControl=policy(cc="no-cache")).freshTileSeconds())
    }

    @Test fun malformedAgesPoliciesAndDiscontinuousClocksRequireRevalidation() {
        for (cc in listOf("max-age=60, max-age=120", "max-age=-1", "max-age=garbage", "max-age=9223372036854775808"))
            assertTrue(policy(cc=cc).contains("no-cache"))
        for (ages in listOf(listOf("-1"), listOf("1", "2"), listOf("bad"), listOf("9223372036854775808")))
            assertTrue(policy(ages=ages).contains("no-cache"))
        assertTrue(policy(sent=date+1).contains("no-cache"))
        assertTrue(policy(now=date-1).contains("no-cache"))
        assertEquals("public, must-revalidate, max-age=0", policy(ages=listOf(Long.MAX_VALUE.toString())))
    }
}
