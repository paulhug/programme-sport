package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.http.HttpResponder
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class MapNavigationAdmissionTest {
    @Test fun anticipationSharesOwnerAdmissionAndDoesNotTurnItsFailureIntoAVisibleMapFailure() {
        GuardedMapResources.revokeAll();SeenTiles.clear();MapLoadCenter.resetForTest()
        val calls=AtomicInteger();val url="https://tiles.openfreemap.org/planet/latest/4/8/5.pbf"
        fun request(resource:String) {
            val done=CountDownLatch(1)
            val request=GuardedTileRequest(fetch={_,_,_->calls.incrementAndGet();MapTileResponse(503,ByteArray(0))},visibleLoad=false)
            try {
                request.executeRequest(object:HttpResponder {
                    override fun onResponse(code:Int,e:String,m:String,c:String,x:String,retry:String,rate:String,body:ByteArray) {done.countDown()}
                    override fun handleFailure(type:Int,message:String) {done.countDown()}
                },0,resource,"","","",false)
                assertTrue(done.await(5,TimeUnit.SECONDS))
            } finally {request.cancelRequest()}
        }
        val state=MapLoadCenter.state.value;val failures=GuardedMapResources.failures.value
        try {
            GuardedMapResources.openView().use {owner->
                owner.setOnline(true);request(owner.tileUrl(url))
                assertEquals(1,calls.get())
                owner.setOnline(false);request(owner.tileUrl(url))
                assertEquals(1,calls.get())
            }
            assertEquals(state,MapLoadCenter.state.value)
            assertEquals(failures,GuardedMapResources.failures.value)
        } finally {GuardedMapResources.revokeAll();SeenTiles.clear();MapLoadCenter.resetForTest()}
    }
}
