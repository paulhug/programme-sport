package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpResponder

class MapLibreCacheProtocolTest {
    private fun request(response:MapTileResponse,etag:String="",modified:String=""):MapTileResponse? {
        val owner=GuardedMapResources.openView()
        owner.setOnline(true)
        val completed=CountDownLatch(1);var received:MapTileResponse?=null
        val request=GuardedTileRequest(fetch={url,e,m->assertEquals(MapLayer.IGN.url(8505,5831,14),url);assertEquals(etag,e);assertEquals(modified,m);response})
        try {
            request.executeRequest(object:HttpResponder {
                override fun onResponse(code:Int,e:String,m:String,c:String,x:String,r:String,rate:String,body:ByteArray) {
                    received=MapTileResponse(code,body,e,m,c,x,r,rate);completed.countDown()
                }
                override fun handleFailure(type:Int,message:String) {assertFalse(message.contains("https://"));completed.countDown()}
            },0,owner.tileUrl(MapLayer.IGN.url(8505,5831,14)),"",etag,modified,false)
            assertTrue(completed.await(5,TimeUnit.SECONDS));return received
        } finally {request.cancelRequest();owner.close()}
    }
    @Test fun revalidationKeepsServerPolicyAndDoesNotRequireAnImageBody() {
        val response=MapTileResponse(304,ByteArray(0),etag="current",cacheControl="max-age=60, must-revalidate")
        val received=request(response,etag="previous")!!
        assertEquals(304,received.status);assertEquals("current",received.etag)
        val delivered=received.cacheControl.split(',').map {it.trim()}
        assertEquals(listOf("must-revalidate"),delivered.filterNot {it.startsWith("max-age=")})
        // The existing five-second callback deadline bounds this fake transport's residence.
        // Metadata must remain positive here and may consume that wait; it cannot exceed the original 60.
        val maximum=delivered.single {it.startsWith("max-age=")}.substringAfter('=').toLong()
        assertTrue("Remaining provider lifetime after the bounded callback wait",maximum in 55L..60L)
        assertNull(request(response)) // unsolicited 304 never becomes a cached image
    }
    @Test fun aBare304NeverInventsFreshnessMetadata() {
        val received=request(MapTileResponse(304,ByteArray(0),etag="current"),etag="previous")!!
        assertEquals(304,received.status);assertEquals("current",received.etag)
        assertEquals("",received.cacheControl);assertEquals("",received.expires)
    }
    @Test fun nativeSdkReceives429AndRetryAfterWithoutClientRetryStorm() {
        val received=request(MapTileResponse(429,ByteArray(0),retryAfter="120"))!!
        assertEquals(429,received.status);assertEquals("120",received.retryAfter)
        assertFalse(NativeTileDiagnostics.summary().contains("8505"));assertFalse(NativeTileDiagnostics.summary().contains("http"))
    }
}
