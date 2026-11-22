package com.programmesport.experience.outdoor

import com.programmesport.*
import com.programmesport.outing.OutingPersistence
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class OutdoorCameraStoreTest {
    private class Disk:OutingPersistence {
        val data=linkedMapOf<String,List<String>>()
        var fail:String?=null
        override fun ids()=data.keys.toList()
        override fun lines(id:String)=data[id].orEmpty()
        override fun append(id:String,line:String) {data[id]=lines(id)+line}
        override fun delete(id:String)=data.remove(id)!=null
        override fun importAbsent(id:String,lines:List<String>) {
            if(id==fail)throw java.io.IOException("synthetic publication failure")
            check(id !in data);data[id]=lines.toList()
        }
    }
    private val pose=OutdoorCameraPose(GeoPoint(45.0007,6.0014),14.25,37.0,12.0)
    private val snapshot=OutdoorCameraSnapshot(pose,true)
    @Test fun exactCameraAndPrivateClassificationSurviveReopeningTheRealDocumentStore() {
        val disk=Disk();val store=OutdoorUniverseStore(disk)
        val access=store.openCamera("route-planner")
        assertNull(access.snapshot)
        assertTrue(store.saveCamera(access,snapshot))
        assertEquals(snapshot,OutdoorUniverseStore(disk).openCamera("route-planner").snapshot)
        assertTrue(disk.ids().single().startsWith("oc-camera-"))
        assertFalse(disk.ids().single().contains("route-planner"))
    }
    @Test fun separateContextNeverBorrowsAnotherCameraAndReplacingOwnerInvalidatesOldCallbacks() {
        val disk=Disk();val store=OutdoorUniverseStore(disk)
        val old=store.openCamera("route-planner");store.saveCamera(old,snapshot)
        assertNull(store.openCamera("d20-public-camera").snapshot)
        val current=store.openCamera("route-planner")
        assertFalse(store.saveCamera(old,snapshot.copy(pose=pose.copy(zoom=16.0))))
        assertTrue(store.saveCamera(current,snapshot))
        assertFalse(OutdoorUniverseStore(disk).saveCamera(current,snapshot))
    }
    @Test fun lateIoCannotOverwriteTheMostRecentlyReservedSnapshot() {
        val store=OutdoorUniverseStore(Disk());val access=store.openCamera("route-planner")
        val older=access.reserveWrite();val newer=access.reserveWrite()
        val latest=snapshot.copy(pose=pose.copy(zoom=16.375,bearing=82.5))
        assertTrue(store.saveCamera(access,latest,newer))
        assertFalse(store.saveCamera(access,snapshot,older))
        assertEquals(latest,store.openCamera("route-planner").snapshot)
    }
    @Test fun canonicalPurgeInvalidatesAlreadyQueuedWritesAndLeavesNoCoordinateDocumentOrUndo() {
        val disk=Disk();val store=OutdoorUniverseStore(disk);val access=store.openCamera("route-planner")
        store.saveCamera(access,snapshot);val queued=access.reserveWrite()
        store.purgeLocalData()
        assertFalse(store.saveCamera(access,snapshot,queued))
        assertTrue(disk.ids().isEmpty())
        assertNull(store.openCamera("route-planner").snapshot)
    }
    @Test fun cameraIsNotAddedToPortableBackupOrRestoredAsAnAdventure() {
        val disk=Disk();val store=OutdoorUniverseStore(disk);store.saveCamera(store.openCamera("route-planner"),snapshot)
        // Generated test-only passphrase; no credential literal or application key is supplied.
        val password=CharArray(24) { ('a'.code+it%26).toChar() }
        val encrypted=store.exportEncrypted(password)
        val plain=EncryptedBackup.decrypt(encrypted,password)
        try {assertTrue(Json.parseToJsonElement(plain.decodeToString()).jsonObject.getValue("documents").jsonArray.isEmpty())}
        finally {plain.fill(0);password.fill('\u0000')}
        assertEquals(0,store.index().unreadable)
    }
    @Test fun interruptedAtomicPublicationReopensTheActualStagedCamera() {
        val disk=Disk();val store=OutdoorUniverseStore(disk);val access=store.openCamera("route-planner")
        store.saveCamera(access,snapshot)
        val id=disk.ids().single();disk.fail=id
        val newer=snapshot.copy(pose=pose.copy(zoom=15.75,bearing=91.0))
        assertTrue(runCatching {store.saveCamera(access,newer)}.isFailure)
        assertFalse(id in disk.ids());assertTrue(AtomicOutdoorDocuments.stageId(id) in disk.ids())
        disk.fail=null
        assertEquals(newer,OutdoorUniverseStore(disk).openCamera("route-planner").snapshot)
        assertEquals(listOf(id),disk.ids())
    }
    @Test fun invalidOrUnreadableCameraNeverBecomesAnInventedDefaultPose() {
        val disk=Disk();val store=OutdoorUniverseStore(disk);val access=store.openCamera("route-planner")
        for(p in listOf(pose.copy(zoom=Double.NaN),pose.copy(center=GeoPoint(90.0,6.0)),pose.copy(bearing=Double.POSITIVE_INFINITY),pose.copy(tilt=61.0)))
            assertTrue(runCatching {store.saveCamera(access,snapshot.copy(pose=p))}.isFailure)
        assertTrue(disk.ids().isEmpty());assertTrue(runCatching {store.openCamera(" ")}.isFailure)
        store.saveCamera(access,snapshot);val id=disk.ids().single();disk.data[id]=listOf("1|camera|1","not json")
        assertTrue(runCatching {store.openCamera("route-planner")}.isFailure)
        assertFalse(store.saveCamera(access,snapshot))
        assertEquals(listOf("1|camera|1","not json"),disk.lines(id))
    }
    @Test fun scopedCleanupLeavesTheOtherContextIntactAndCannotBeUndoneByALateWrite() {
        val disk=Disk();val store=OutdoorUniverseStore(disk)
        val planner=store.openCamera("route-planner");store.saveCamera(planner,snapshot)
        val bench=store.openCamera("d20-public-camera");store.saveCamera(bench,snapshot.copy(privateViewport=false))
        val late=bench.reserveWrite()
        assertTrue(store.forgetCamera(bench))
        assertFalse(store.saveCamera(bench,snapshot,late))
        assertNull(store.openCamera("d20-public-camera").snapshot)
        assertEquals(snapshot,store.openCamera("route-planner").snapshot)
        assertEquals(1,disk.ids().size)
    }

}
