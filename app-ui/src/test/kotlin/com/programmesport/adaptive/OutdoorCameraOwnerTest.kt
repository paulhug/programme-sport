package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.OutingPersistence
import com.programmesport.experience.outdoor.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class OutdoorCameraOwnerTest {
    @Test fun ownerReadsAndWritesOffCallerThreadAndKeepsTheNewestAcceptedPose()=runBlocking {
        val caller=Thread.currentThread().id
        val threads=java.util.concurrent.ConcurrentLinkedQueue<Long>()
        val documents=linkedMapOf<String,List<String>>()
        val disk=object:OutingPersistence {
            override fun ids():List<String> {threads+=Thread.currentThread().id;return documents.keys.toList()}
            override fun lines(id:String):List<String> {threads+=Thread.currentThread().id;return documents[id].orEmpty()}
            override fun append(id:String,line:String) {threads+=Thread.currentThread().id;documents[id]=lines(id)+line}
            override fun delete(id:String):Boolean {threads+=Thread.currentThread().id;return documents.remove(id)!=null}
            override fun importAbsent(id:String,lines:List<String>) {threads+=Thread.currentThread().id;check(id !in documents);documents[id]=lines}
        }
        val store=OutdoorUniverseStore(disk)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        try {
            val owner=OutdoorCameraOwner({store},scope)
            val access=owner.open("route-planner")
            val first=OutdoorCameraSnapshot(OutdoorCameraPose(GeoPoint(45.0007,6.0014),14.25,37.0),true)
            val latest=first.copy(pose=first.pose.copy(zoom=15.875,bearing=89.0))
            owner.save(access,first);owner.save(access,latest)
            withTimeout(5000) {scope.coroutineContext[Job]!!.children.toList().joinAll()}
            assertEquals(latest,owner.open("route-planner").snapshot)
            assertTrue(threads.isNotEmpty());assertTrue(threads.all {it!=caller})
            assertNull(owner.problem.value)
        } finally {scope.cancel()}
    }
}
