package com.programmesport.experience.outdoor

import com.programmesport.GeoPoint
import com.programmesport.outing.OutingPersistence
import org.junit.Assert.*
import org.junit.Test

class OutdoorCameraReadAheadStoreTest {
    private class Disk:OutingPersistence {
        val documents=linkedMapOf<String,List<String>>()
        var writes=0
        override fun ids()=documents.keys.toList()
        override fun lines(id:String)=documents.getValue(id)
        override fun append(id:String,line:String) {writes++;documents[id]=documents[id].orEmpty()+line}
        override fun delete(id:String):Boolean {writes++;return documents.remove(id)!=null}
        override fun importAbsent(id:String,lines:List<String>) {writes++;check(id !in documents);documents[id]=lines.toList()}
    }
    private val camera=OutdoorCameraSnapshot(OutdoorCameraPose(GeoPoint(45.0007,6.0014),14.25,37.0),true)
    @Test fun readAheadUsesTheInjectedReaderAndDoesNotRecoverAnyDocument() {
        val disk=Disk();val seed=OutdoorUniverseStore(disk)
        seed.saveCamera(seed.openCamera("route-planner"),camera)
        val id=disk.ids().single();val stage=AtomicOutdoorDocuments.stageId(id)
        disk.documents[stage]=disk.documents.getValue(id)
        disk.documents["xu-s-a-unrelated"]=listOf("unrelated staged document")
        val before=disk.documents.toMap();val writes=disk.writes
        val writer=object:OutingPersistence by disk {
            override fun lines(id:String):List<String> = error("Writer must not decrypt read-ahead")
        }
        val access=OutdoorUniverseStore(writer,disk).prepareCamera("route-planner")
        assertEquals(camera,access.snapshot)
        assertEquals(before,disk.documents);assertEquals(writes,disk.writes)
    }
    @Test fun visibleCameraWinsOverStageAndStageOnlyIsReadWithoutPublication() {
        val disk=Disk();val seed=OutdoorUniverseStore(disk)
        seed.saveCamera(seed.openCamera("route-planner"),camera)
        val id=disk.ids().single();val stage=AtomicOutdoorDocuments.stageId(id)
        disk.documents[stage]=listOf("invalid stage must not replace committed camera")
        assertEquals(camera,OutdoorUniverseStore(disk).prepareCamera("route-planner").snapshot)
        disk.documents[stage]=disk.documents.remove(id)!!
        val before=disk.documents.toMap();val writes=disk.writes
        assertEquals(camera,OutdoorUniverseStore(disk).prepareCamera("route-planner").snapshot)
        assertEquals(before,disk.documents);assertEquals(writes,disk.writes)
    }
    @Test fun failedAuthenticationDoesNotFallBackToAnEmptyOrPublicCamera() {
        val disk=Disk();val seed=OutdoorUniverseStore(disk)
        seed.saveCamera(seed.openCamera("route-planner"),camera)
        val reader=object:OutingPersistence by disk {
            override fun boundedLines(id:String,maxBytes:Int,maxFrames:Int):List<String> = throw java.io.IOException("synthetic authenticated read failure")
        }
        val store=OutdoorUniverseStore(disk,reader)
        assertThrows(java.io.IOException::class.java) {store.prepareCamera("route-planner")}
        assertEquals(1,disk.ids().size)
    }
}
