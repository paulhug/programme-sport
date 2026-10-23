package com.programmesport.adaptive

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpResponder

/** Denial paths use real injected transport and finish before any socket can be opened. */
class MapLibreTransportTest {
    @Test fun missingConsentAndBulkOfflineRequestsAreDeniedWithoutExposingUrls() {
        fun denied(consent:Boolean,offline:Boolean) {
            val owner=GuardedMapResources.openView()
            val peer=GuardedMapResources.openView().also {it.setOnline(true)}
            owner.setOnline(consent)
            val done=CountDownLatch(1)
            val responses=AtomicInteger(0)
            var error:String?=null
            val responder=object:HttpResponder {
                override fun onResponse(code:Int,etag:String,lastModified:String,cacheControl:String,expires:String,
                    retryAfter:String,rateLimit:String,body:ByteArray) {responses.incrementAndGet();done.countDown()}
                override fun handleFailure(type:Int,message:String) {error=message;done.countDown()}
            }
            val request=GuardedTileRequest()
            try {
                request.executeRequest(responder,0,owner.tileUrl(MapLayer.IGN.url(8505,5831,14)),"","","",offline)
                assertTrue("Denial must complete",done.await(5,TimeUnit.SECONDS))
                assertEquals(0,responses.get())
                assertNotNull(error)
                assertFalse(error!!.contains("https://"));assertFalse(error!!.contains("8505"))
            } finally {request.cancelRequest();owner.close();peer.close()}
        }
        denied(false,false)
        denied(true,true)
    }

    @Test fun theInstalledTransportCountsBeforeConsentAndDoesNotKeepTheUrl() {
        val seen = AtomicInteger()
        GuardedMapResources.httpAttempt = { seen.incrementAndGet() }
        val owner=GuardedMapResources.openView()
        owner.setOnline(false)
        val done = CountDownLatch(1)
        var error: String? = null
        val responder = object : HttpResponder {
            override fun onResponse(code: Int, etag: String, lastModified: String, cacheControl: String, expires: String,
                retryAfter: String, rateLimit: String, body: ByteArray) { done.countDown() }
            override fun handleFailure(type: Int, message: String) { error = message; done.countDown() }
        }
        val request = GuardedTileRequest()
        try {
            request.executeRequest(responder, 0, owner.tileUrl("pmtiles://file:///probe"), "", "", "", false)
            assertTrue(done.await(5, TimeUnit.SECONDS))
            assertEquals(1, seen.get())
            assertNotNull(error)
            assertFalse(error!!.contains("pmtiles"))
            assertFalse(error!!.contains("probe"))
        } finally {
            request.cancelRequest()
            GuardedMapResources.httpAttempt = null
            owner.close()
        }
    }

    @Test fun consentDoesNotAllowARemoteStyleOrAnotherHost() {
        val owner=GuardedMapResources.openView()
        owner.setOnline(true)
        val done=CountDownLatch(1)
        var success=false
        val request=GuardedTileRequest()
        try {
            request.executeRequest(object:HttpResponder {
                override fun onResponse(code:Int,etag:String,lastModified:String,cacheControl:String,expires:String,
                    retryAfter:String,rateLimit:String,body:ByteArray) {success=true;done.countDown()}
                override fun handleFailure(type:Int,message:String) {done.countDown()}
            },0,owner.tileUrl("https://data.geopf.fr/private-style.json"),"","","",false)
            assertTrue(done.await(5,TimeUnit.SECONDS))
            assertFalse(success)
        } finally {request.cancelRequest();owner.close()}
    }
}
