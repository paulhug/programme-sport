package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.outing.OutingPersistence
import com.programmesport.experience.outdoor.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class OutdoorCameraReadAheadOwnerTest {
    private class Disk:OutingPersistence {
        val documents=linkedMapOf<String,List<String>>()
        val reads=AtomicInteger()
        @Volatile var entered:CountDownLatch?=null
        @Volatile var release:CountDownLatch?=null
        override fun ids():List<String> {
            reads.incrementAndGet();entered?.countDown()
            check(release?.await(5,TimeUnit.SECONDS)!=false)
            return documents.keys.toList()
        }
        override fun lines(id:String)=documents.getValue(id)
        override fun append(id:String,line:String) {documents[id]=documents[id].orEmpty()+line}
        override fun delete(id:String)=documents.remove(id)!=null
        override fun importAbsent(id:String,lines:List<String>) {check(id !in documents);documents[id]=lines}
    }
    private val camera=OutdoorCameraSnapshot(OutdoorCameraPose(GeoPoint(45.0007,6.0014),14.25,37.0),true)
    private suspend fun awaitReads(scope:CoroutineScope) = withTimeout(5000) {scope.coroutineContext[Job]!!.children.toList().joinAll()}

    @Test fun hostPreparationIsNonBlockingAndTheUiConsumesOneSharedRead()=runBlocking {
        val disk=Disk();val store=OutdoorUniverseStore(disk)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val release=CountDownLatch(1);disk.entered=CountDownLatch(1);disk.release=release
        try {
            val owner=OutdoorCameraOwner({store},scope)
            owner.prepare("route-planner")
            assertTrue(disk.entered!!.await(5,TimeUnit.SECONDS))
            owner.prepare("route-planner")
            val waiter=async {owner.open("route-planner")}
            yield();assertFalse(waiter.isCompleted)
            release.countDown()
            val access=withTimeout(5000) {waiter.await()}
            assertNull(access.snapshot);assertEquals(1,disk.reads.get())
            owner.prepare("route-planner");awaitReads(scope)
            assertEquals(1,disk.reads.get())
        } finally {release.countDown();scope.cancel()}
    }
    @Test fun cancellingTheUiWaiterDoesNotDiscardOrRepeatTheOwnerRead()=runBlocking {
        val disk=Disk();val store=OutdoorUniverseStore(disk)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val release=CountDownLatch(1);disk.entered=CountDownLatch(1);disk.release=release
        try {
            val owner=OutdoorCameraOwner({store},scope);owner.prepare("route-planner")
            assertTrue(disk.entered!!.await(5,TimeUnit.SECONDS))
            val waiter=launch {owner.open("route-planner")};yield();waiter.cancelAndJoin()
            release.countDown();awaitReads(scope)
            assertNull(owner.open("route-planner").snapshot)
            assertEquals(1,disk.reads.get())
        } finally {release.countDown();scope.cancel()}
    }
    @Test fun uiOpeningBeforeTheUnlockEffectPreventsADuplicatePreparation()=runBlocking {
        val disk=Disk();val store=OutdoorUniverseStore(disk)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val release=CountDownLatch(1);disk.entered=CountDownLatch(1);disk.release=release
        try {
            val owner=OutdoorCameraOwner({store},scope)
            val waiter=async(Dispatchers.Default) {owner.open("route-planner")}
            assertTrue(disk.entered!!.await(5,TimeUnit.SECONDS))
            owner.prepare("route-planner");release.countDown()
            val current=withTimeout(5000) {waiter.await()};awaitReads(scope)
            assertTrue(store.isCurrentCamera(current))
            // Explicit open uses recovery ids plus camera ids, but no second open or prepared owner.
            assertEquals(2,disk.reads.get())
        } finally {release.countDown();scope.cancel()}
    }
    @Test fun anotherContextOwnerInvalidatesThePreparedPoseBeforeItCanBeUsed()=runBlocking {
        val disk=Disk();val store=OutdoorUniverseStore(disk)
        store.saveCamera(store.openCamera("route-planner"),camera)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        try {
            val owner=OutdoorCameraOwner({store},scope);owner.prepare("route-planner");awaitReads(scope)
            val latest=camera.copy(pose=camera.pose.copy(zoom=15.875,bearing=89.0))
            store.saveCamera(store.openCamera("route-planner"),latest)
            assertEquals(latest,owner.open("route-planner").snapshot)
        } finally {scope.cancel()}
    }
    @Test fun canonicalPurgeInvalidatesAnAlreadyPreparedPrivateSnapshot()=runBlocking {
        val disk=Disk();val store=OutdoorUniverseStore(disk)
        store.saveCamera(store.openCamera("route-planner"),camera)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        try {
            val owner=OutdoorCameraOwner({store},scope);owner.prepare("route-planner");awaitReads(scope)
            store.purgeLocalData()
            val current=owner.open("route-planner")
            assertNull(current.snapshot);assertTrue(store.isCurrentCamera(current));assertTrue(disk.documents.isEmpty())
        } finally {scope.cancel()}
    }
    @Test fun closingTheOwnerPreventsAnySubsequentRead()=runBlocking {
        val disk=Disk();val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val owner=OutdoorCameraOwner({OutdoorUniverseStore(disk)},scope)
        scope.cancel();owner.prepare("route-planner")
        try {owner.open("route-planner");fail("Cancelled owner must not read")}
        catch(expected:CancellationException) {assertEquals(0,disk.reads.get())}
    }
}
