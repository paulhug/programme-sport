package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import com.programmesport.regional.RegionalVectorDownloadPlan
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class RegionVectorSdkDownloadTransportTest {
    private val tile=RegionalVectorDownloadPlan.Tile(12,2124,1479)
    private val mvt=byteArrayOf(0x1a,2,8,1)
    @Test fun explicitTransportPreservesTheRemainingBudgetAndReturnsEncodedBodyCount()=runBlocking {
        var calls=0
        val transport=RegionVectorSdkDownloadTransport({url,maximum->
            calls++;assertEquals(128,maximum);assertTrue(url.endsWith("/12/2124/1479.pbf"))
            MapTileResponse(200,mvt,downloadedBytes=24)
        })
        val response=transport.fetch(tile,128)
        assertArrayEquals(mvt,response.mvt);assertEquals(24,response.transferredBytes);assertEquals(1,calls)
    }
    @Test fun invalidZoomOrPayloadOrOverspentCountCannotBePublished()=runBlocking {
        var calls=0
        val invalidZoom=RegionVectorSdkDownloadTransport({_,_->calls++;MapTileResponse(200,mvt)})
        assertTrue(runCatching {invalidZoom.fetch(tile.copy(z=15),128)}.isFailure);assertEquals(0,calls)
        for(response in listOf(MapTileResponse(302,mvt),MapTileResponse(200,mvt,downloadedBytes=129),
            MapTileResponse(200,"<html>".toByteArray(),downloadedBytes=6))) {
            val transport=RegionVectorSdkDownloadTransport({_,_->calls++;response})
            assertTrue(runCatching {transport.fetch(tile,128)}.isFailure)
        }
        assertEquals(3,calls)
    }
}
