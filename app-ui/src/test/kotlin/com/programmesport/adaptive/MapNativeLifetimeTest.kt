package com.programmesport.adaptive

import androidx.lifecycle.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.maplibre.android.http.HttpResponder
import java.util.concurrent.atomic.AtomicInteger

/** Actual Android LifecycleRegistry and real request coroutine boundary, NOT MapLibre JNI/GPU. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class MapNativeLifetimeTest {
    @Test fun currentLifecycleReplaysOnceAndReplacedOwnerCannotResumeDestroyedNativeCalls() {
        val events=mutableListOf<String>()
        val life=NativeMapLifecycle()
        life.bind({events+="start"},{events+="resume"},{events+="pause"},{events+="stop"},{events+="destroy"},{events+="memory"})
        val owner=object:LifecycleOwner {val registry=LifecycleRegistry.createUnsafe(this);override val lifecycle=registry}
        owner.registry.currentState=Lifecycle.State.RESUMED
        val observer=LifecycleEventObserver {_,event->life.event(event)}
        owner.registry.addObserver(observer)
        assertEquals(listOf("start","resume"),events)
        life.lowMemory();owner.registry.currentState=Lifecycle.State.CREATED
        owner.registry.currentState=Lifecycle.State.RESUMED
        owner.registry.removeObserver(observer);life.destroy();life.destroy()
        val expected=events.toList()
        life.lowMemory();life.event(Lifecycle.Event.ON_RESUME)
        assertEquals(expected,events);assertFalse(life.alive)
        assertEquals(1,events.count {it=="destroy"});assertEquals(2,events.count {it=="pause"})
        val next=NativeMapLifecycle();var newResumes=0
        next.bind({},{newResumes++},{},{},{},{})
        val nextObserver=LifecycleEventObserver {_,e->next.event(e)}
        owner.registry.addObserver(nextObserver);assertEquals(1,newResumes)
        owner.registry.currentState=Lifecycle.State.DESTROYED
        assertFalse(next.alive);assertEquals(expected,events)
    }

    @Test fun cancelledOldRequestCannotHideItsReplacementFromConsentRevocation()=runBlocking {
        val firstStarted=CompletableDeferred<Unit>();val secondStarted=CompletableDeferred<Unit>()
        val letOldFinish=CompletableDeferred<Unit>();val oldBodyFinished=CompletableDeferred<Unit>()
        val oldJob=CompletableDeferred<Job>()
        val secondCancelled=CompletableDeferred<Unit>();val calls=AtomicInteger()
        val successes=AtomicInteger();val denials=AtomicInteger()
        val request=GuardedTileRequest(fetch={_,_,_->
            if(calls.incrementAndGet()==1) {
                firstStarted.complete(Unit)
                oldJob.complete(currentCoroutineContext()[Job]!!)
                try {awaitCancellation()} finally {withContext(NonCancellable) {letOldFinish.await();oldBodyFinished.complete(Unit)}}
            } else {
                secondStarted.complete(Unit)
                try {awaitCancellation()} finally {secondCancelled.complete(Unit)}
            }
        })
        val responder=object:HttpResponder {
            override fun onResponse(code:Int,etag:String,lastModified:String,cacheControl:String,expires:String,retryAfter:String,rateLimit:String,body:ByteArray) {successes.incrementAndGet()}
            override fun handleFailure(type:Int,message:String) {denials.incrementAndGet()}
        }
        val owner=GuardedMapResources.openView()
        try {
            owner.setOnline(true)
            request.executeRequest(responder,0,owner.tileUrl(MapLayer.OSM.url(8505,5831,14)),"","","",false)
            withTimeout(5000){firstStarted.await()}
            request.executeRequest(responder,0,owner.tileUrl(MapLayer.OSM.url(8506,5831,14)),"","","",false)
            withTimeout(5000){secondStarted.await()}
            letOldFinish.complete(Unit);withTimeout(5000){oldBodyFinished.await()}
            // Wait for the old finally, not a timer race; replacement must remain registered.
            withTimeout(5000) {oldJob.await().join()}
            assertEquals(1,GuardedMapResources.activeRequests)
            GuardedMapResources.openView().use { sibling ->
                sibling.setOnline(true)
                sibling.setOnline(false)
            }
            assertTrue(GuardedMapResources.online.get())
            assertEquals(1,GuardedMapResources.activeRequests)
            owner.setOnline(false)
            withTimeout(5000){secondCancelled.await()}
            // Revocation must find the replacement: the active set drops to zero.
            // The SDK still owns that resource, so the product denies it once. A tile must not arrive.
            assertEquals(0,GuardedMapResources.activeRequests)
            assertEquals(1,denials.get())
            assertEquals(0,successes.get())
        } finally {letOldFinish.complete(Unit);request.cancelRequest();owner.close()}
    }
}
