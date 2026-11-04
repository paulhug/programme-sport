package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import org.junit.Assert.*
import org.junit.Test

class MapTileDeliveryFreshnessTest {
    @Test fun evenASubsecondWaitCannotCreateAFreshIntervalAtPublication() {
        val response=MapTileResponse(200,byteArrayOf(1),cacheControl="max-age=60, must-revalidate",ageSeconds=58)
        assertEquals("max-age=1, must-revalidate",MapTileDeliveryFreshness.afterWait(response,1L).cacheControlForDelivery())
        assertEquals("max-age=0, must-revalidate",MapTileDeliveryFreshness.afterWait(response,1_000_000_001L).cacheControlForDelivery())
    }
    @Test fun aQueuedReassembledBodyKeepsItsActualHttp304AndZeroDownloadedBytes() {
        val response=MapTileResponse(200,byteArrayOf(1),etag="SYNTHETIC-confirmed",cacheControl="max-age=2",httpStatus=304,downloadedBytes=0)
        val aged=MapTileDeliveryFreshness.afterWait(response,2_100_000_000L)
        assertEquals("max-age=0",aged.cacheControlForDelivery());assertEquals(200,aged.status);assertEquals(304,aged.httpStatus)
        assertEquals(0,aged.downloadedBytes);assertArrayEquals(response.body,aged.body);assertEquals(response.etag,aged.etag)
    }
    @Test fun invalidOrOverflowingAgeFailsClosedWithoutChangingTheResponseIdentity() {
        for(response in listOf(MapTileResponse(200,byteArrayOf(1),cacheControl="max-age=60",ageSeconds=-1),
            MapTileResponse(200,byteArrayOf(1),cacheControl="max-age=60",ageSeconds=Long.MAX_VALUE))) {
            assertEquals("no-store",MapTileDeliveryFreshness.afterWait(response,1L).cacheControlForDelivery())
        }
        assertEquals("no-store",MapTileDeliveryFreshness.afterWait(MapTileResponse(200,byteArrayOf(1),cacheControl="max-age=60"),-1L).cacheControlForDelivery())
    }
    @Test fun noWaitPreservesExactProviderMetadataAndNoStoreStaysNoStore() {
        val response=MapTileResponse(200,byteArrayOf(1),cacheControl="no-store",expires="SYNTHETIC-expiry")
        assertSame(response,MapTileDeliveryFreshness.afterWait(response,0L))
        assertEquals("no-store",MapTileDeliveryFreshness.afterWait(response,100_000_000L).cacheControlForDelivery())
    }
}
