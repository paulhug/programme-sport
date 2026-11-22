package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpResponder

/** Denial paths use real injected transport and finish before any socket can be opened. */
class MapLibreTransportTest {
    @Test fun theSdkCanAdmitMoreThanTwoVisibleOsmRequestsWithoutAnApplicationSemaphore() {
        val owner=GuardedMapResources.openView().also {it.setOnline(true)}
        val entered=CountDownLatch(3)
        val requests=List(3) {GuardedTileRequest(fetch={_,_,_->entered.countDown();awaitCancellation()})}
        val responder=object:HttpResponder {
            override fun onResponse(code:Int,e:String,m:String,c:String,x:String,r:String,rate:String,body:ByteArray) {}
            override fun handleFailure(type:Int,message:String) {}
        }
        try {
            requests.forEachIndexed {index,request->
                request.executeRequest(responder,0,owner.tileUrl(MapLayer.OSM.url(8505+index,5831,14)),"","previous","",false)
            }
            assertTrue("The old two-request house ceiling must be absent",entered.await(5,TimeUnit.SECONDS))
        } finally {requests.forEach {it.cancelRequest()};owner.close()}
    }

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

    @Test fun aRenewedSdkTileIdentityKeepsItsOwnerAndSendsOnlyTheCanonicalUrl() {
        val owner=GuardedMapResources.openView()
        val canonicalUrls=listOf(MapLayer.IGN.url(8505,5831,14),
            "https://tiles.openfreemap.org/planet/latest/4/8/5.pbf")
        val observed=java.util.concurrent.CopyOnWriteArrayList<String>()
        val request=GuardedTileRequest(fetch={url,_,_->
            observed += url
            MapTileResponse(304,ByteArray(0),etag="synthetic",cacheControl="no-store")
        })
        fun response(sdkUrl:String):Int {
            val done=CountDownLatch(1)
            val status=AtomicInteger()
            request.executeRequest(object:HttpResponder {
                override fun onResponse(code:Int,e:String,m:String,c:String,x:String,r:String,rate:String,body:ByteArray) {
                    status.set(code);done.countDown()
                }
                override fun handleFailure(type:Int,message:String) {done.countDown()}
            },0,sdkUrl,"","previous","",false)
            assertTrue("The same owner's SDK resource must finish",done.await(5,TimeUnit.SECONDS))
            return status.get()
        }
        try {
            canonicalUrls.forEachIndexed { index, canonical ->
                owner.setOnline(false)
                val refusedIdentity=owner.tileUrl(canonical)
                assertEquals(0,response(refusedIdentity))
                assertEquals(index,observed.size)
                val ownerBefore=GuardedMapResources.resource(refusedIdentity)?.first
                assertNotNull("The offline resource still belongs to the same live map",ownerBefore)
                owner.setOnline(true)
                val admittedIdentity=owner.tileUrl(canonical)
                assertNotEquals("Consent must invalidate the SDK's refused tileset identity",refusedIdentity,admittedIdentity)
                assertEquals("The map owner must remain the same",ownerBefore,GuardedMapResources.resource(admittedIdentity)?.first)
                assertEquals("The renewed identity must reach canonical transport",304,response(admittedIdentity))
            }
            assertEquals(canonicalUrls,observed)
            assertTrue("No routing metadata may reach HTTP",observed.none { "__ps_" in it })
        } finally {request.cancelRequest();owner.close()}
    }

    @Test fun sdkEpochCannotGrantConsentReopenAnOwnerOrAdmitAnotherResource() {
        val owner=GuardedMapResources.openView()
        val peer=GuardedMapResources.openView().also {it.setOnline(true)}
        val calls=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->
            calls.incrementAndGet()
            MapTileResponse(304,ByteArray(0),cacheControl="no-store")
        })
        fun denied(sdkUrl:String) {
            val done=CountDownLatch(1)
            val responses=AtomicInteger()
            request.executeRequest(object:HttpResponder {
                override fun onResponse(code:Int,e:String,m:String,c:String,x:String,r:String,rate:String,body:ByteArray) {
                    responses.incrementAndGet();done.countDown()
                }
                override fun handleFailure(type:Int,message:String) {
                    assertFalse(message.contains("https://"));done.countDown()
                }
            },0,sdkUrl,"","","",false)
            assertTrue(done.await(5,TimeUnit.SECONDS))
            assertEquals(0,responses.get())
            assertEquals(0,calls.get())
        }
        val canonical=MapLayer.IGN.url(8505,5831,14)
        val routed=owner.tileUrl(canonical).substringBefore("&__ps_map_epoch=")
        val epoch="2".repeat(32)
        try {
            denied("$routed&__ps_map_epoch=$epoch")
            owner.setOnline(true)
            denied(owner.tileUrl("https://example.invalid/tile.png").substringBefore("&__ps_map_epoch=")+"&__ps_map_epoch=$epoch")
            denied(owner.tileUrl("$canonical&tracking=forbidden").substringBefore("&__ps_map_epoch=")+"&__ps_map_epoch=$epoch")
            denied("$routed&__ps_map_epoch=not-an-epoch")
            denied("$routed&__ps_map_epoch=$epoch&extra=forbidden")
            owner.close()
            denied("$routed&__ps_map_epoch=$epoch")
        } finally {request.cancelRequest();owner.close();peer.close()}
    }

}
