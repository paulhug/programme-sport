package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.android.http.HttpResponder

/** Real coroutine transport, synthetic responders only; no socket, JNI or image needed. */
class MapLibreCancellationBoundaryTest {
    @Test fun productRevocationCompletesTheSdkResourceOnceAndAllowsAReplacementRequest() {
        val owner=GuardedMapResources.openView()
        owner.setOnline(true)
        val entered=CountDownLatch(1);val denied=CountDownLatch(1);val resumed=CountDownLatch(1)
        val calls=AtomicInteger();val failures=AtomicInteger();val responses=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->
            if(calls.incrementAndGet()==1) { entered.countDown(); awaitCancellation() }
            MapTileResponse(304,ByteArray(0),etag="synthetic",cacheControl="max-age=60")
        })
        fun responder(done:CountDownLatch)=object:HttpResponder {
            override fun onResponse(code:Int,e:String,m:String,c:String,x:String,r:String,rate:String,body:ByteArray) {
                assertEquals(304,code);responses.incrementAndGet();done.countDown()
            }
            override fun handleFailure(type:Int,message:String) {
                assertFalse(message.contains("https://"));failures.incrementAndGet();done.countDown()
            }
        }
        try {
            val url=MapLayer.IGN.url(8505,5831,14)
            request.executeRequest(responder(denied),0,owner.tileUrl(url),"","previous","",false)
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            val peer=GuardedMapResources.openView().also {it.setOnline(true)}
            owner.setOnline(false)
            assertTrue(GuardedMapResources.online.get())
            peer.close()
            assertTrue("The native resource must not remain pending",denied.await(5,TimeUnit.SECONDS))
            request.revokeConsent();request.cancelRequest()
            assertEquals(1,failures.get());assertEquals(0,responses.get())
            owner.setOnline(true)
            request.executeRequest(responder(resumed),0,owner.tileUrl(url),"","previous","",false)
            assertTrue(resumed.await(5,TimeUnit.SECONDS))
            assertEquals(2,calls.get());assertEquals(1,responses.get());assertEquals(1,failures.get())
        } finally {request.cancelRequest();owner.close()}
    }

    @Test fun sdkCancellationNeverAnswersAResourceBeingDestroyed() {
        val owner=GuardedMapResources.openView()
        owner.setOnline(true)
        val entered=CountDownLatch(1);val callbacks=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->entered.countDown();awaitCancellation()})
        try {
            request.executeRequest(object:HttpResponder {
                override fun onResponse(code:Int,e:String,m:String,c:String,x:String,r:String,rate:String,body:ByteArray) {callbacks.incrementAndGet()}
                override fun handleFailure(type:Int,message:String) {callbacks.incrementAndGet()}
            },0,owner.tileUrl(MapLayer.IGN.url(8505,5831,14)),"","","",false)
            assertTrue(entered.await(5,TimeUnit.SECONDS))
            request.cancelRequest();owner.setOnline(false);request.revokeConsent()
            assertEquals(0,callbacks.get())
        } finally {request.cancelRequest();owner.close()}
    }
}
