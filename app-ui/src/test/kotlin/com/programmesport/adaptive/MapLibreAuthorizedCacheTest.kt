package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.http.HttpResponder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Protocol/cached-content boundary only: no socket, native SDK/GPU or geographic fixture claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapLibreAuthorizedCacheTest {
    private val url=MapLayer.OSM.url(8505,5831,14)
    private val image=Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aY1cAAAAASUVORK5CYII=")
    @Before @After fun clean() {GuardedMapResources.revokeAll();SeenTiles.clear();MapLoadCenter.resetForTest()}

    private data class Result(val response:MapTileResponse?,val error:String?,val fetches:Int)
    private fun request(resource:String,offline:Boolean=false,etag:String=""):Result {
        val done=CountDownLatch(1);val response=AtomicReference<MapTileResponse?>();val error=AtomicReference<String?>()
        val calls=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();MapTileResponse(304,ByteArray(0),etag="SYNTHETIC",cacheControl="max-age=60")})
        try {
            request.executeRequest(object:HttpResponder {
                override fun onResponse(code:Int,e:String,m:String,c:String,x:String,retry:String,rate:String,body:ByteArray) {
                    response.set(MapTileResponse(code,body,e,m,c,x,retry,rate));done.countDown()
                }
                override fun handleFailure(type:Int,message:String) {error.set(message);done.countDown()}
            },0,resource,"",etag,"",offline)
            assertTrue("Request must complete without a socket",done.await(5,TimeUnit.SECONDS))
            return Result(response.get(),error.get(),calls.get())
        } finally {request.cancelRequest()}
    }

    @Test fun aCurrentOfflineViewCanReadAlreadyAuthorizedFreshContentWithoutNewHttp() {
        assertTrue(SafeTileImages.acceptable(image))
        SeenTiles.keep(url,MapTileResponse(200,image,cacheControl="max-age=60",ageSeconds=0))
        GuardedMapResources.openView().use {old->
            val previous=old.tileUrl(url)
            old.close()
            GuardedMapResources.openView().use {current->
                assertNotEquals(previous,current.tileUrl(url))
                val result=request(current.tileUrl(url))
                assertEquals(0,result.fetches)
                assertNull(result.error)
                assertEquals(200,result.response?.status)
                assertArrayEquals(image,result.response?.body)
            }
        }
    }

    @Test fun aClosedOwnerCannotReadTheCacheOrBorrowTheOnlinePeersConsent() {
        SeenTiles.keep(url,MapTileResponse(200,image,cacheControl="max-age=60"))
        val old=GuardedMapResources.openView();val retired=old.tileUrl(url);old.close()
        GuardedMapResources.openView().use {peer->
            peer.setOnline(true)
            val result=request(retired)
            assertEquals(0,result.fetches);assertNull(result.response);assertNotNull(result.error)
        }
    }

    @Test fun aCacheMissWithoutThisViewsConsentDoesNotBorrowAnOnlinePeerOrOpenHttp() {
        GuardedMapResources.openView().use {owner->
            GuardedMapResources.openView().use {peer->
                peer.setOnline(true)
                val result=request(owner.tileUrl(url))
                assertEquals(0,result.fetches);assertNull(result.response);assertNotNull(result.error)
            }
        }
    }

    @Test fun theOfflinePackFlagDoesNotBecomePermissionToReadOrDownloadBulkResources() {
        SeenTiles.keep(url,MapTileResponse(200,image,cacheControl="max-age=60"))
        GuardedMapResources.openView().use {owner->
            owner.setOnline(true)
            val result=request(owner.tileUrl(url),offline=true)
            assertEquals(0,result.fetches);assertNull(result.response);assertNotNull(result.error)
        }
    }

    @Test fun aRetriedResourceCanUseOnlyTheSameCurrentOwnersNewConsent() {
        GuardedMapResources.openView().use {owner->
            assertNotNull(request(owner.tileUrl(url),etag="previous").error)
            owner.setOnline(true)
            val result=request(owner.tileUrl(url),etag="previous")
            assertEquals(1,result.fetches);assertNull(result.error);assertEquals(304,result.response?.status)
        }
    }
}
