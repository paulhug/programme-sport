package com.programmesport

import java.nio.file.Files
import java.io.File
import javax.crypto.KeyGenerator
import org.junit.Assert.*
import org.junit.Test

class OfflineMapStoreTest {
    private val a=GeoPoint(44.66,6.77,1500.0);private val b=RouteMath.destination(a,400.0,90.0).copy(elevation=1520.0)
    private val route=RunningRoute("SYNTHETIC-ROUTE","SYNTHETIC Ceillac",a,listOf(a,b),400.0,null,null,mode=RunMode.TRAIL,
        computedAt=1,closed=false,shape=RouteShape.ORDERED,elevationProfile=listOf(a,b))
    private fun feature(id:String="SYNTHETIC-road",paths:List<List<GeoPoint>> = listOf(listOf(a,b)))=OfflineMapFeature(id,OfflineMapLayer.ROADS,"LineString",paths,
        OfflineMapGeometry.bounds(paths.flatten()),name="SYNTHETIC chemin",nature="Sentier")
    private fun manifest(ref:OfflineMapPageRef)=OfflineMapManifest(route=route,bounds=OfflineMapGeometry.area(route,500),marginM=500,pages=listOf(ref),
        layerCounts=OfflineMapLayer.entries.associateWith { if(it==OfflineMapLayer.ROADS)ref.features else 0 },downloadedAt=1,storedBytes=ref.bytes.toLong())
    private fun withStore(test:(File,OfflineMapStore,()->OfflineMapStore)->Unit) {
        val dir=Files.createTempDirectory("SYNTHETIC-offline-test").toFile()
        val key=KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        try { test(dir,OfflineMapStore(dir) { key },{ OfflineMapStore(dir) { key } }) } finally { dir.deleteRecursively() }
    }
    @Test fun corridorReopensEncryptedWithoutClaimingItsInteriorAndPreservesOldPackageOnFailure()=withStore { _,store,reopen->
        val old=manifest(store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature()))));store.publish(old)
        val r=route.copy(points=listOf(a,GeoPoint(a.lat,a.lon+.5),GeoPoint(a.lat+.5,a.lon+.5)),distanceM=100000.0,imported=true)
        val areas=OfflineMapGeometry.corridor(r,500)
        val ref=store.writePage(r.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature())))
        val m=old.copy(schema=2,route=r,bounds=OfflineMapGeometry.envelope(areas),coverageAreas=areas,pages=listOf(ref),storedBytes=ref.bytes.toLong())
        assertThrows(IllegalArgumentException::class.java) {store.publish(m.copy(coverageAreas=areas.drop(1)))}
        assertEquals(old,reopen().manifest(route.id))
        store.publish(m)
        val restored=reopen().manifest(r.id)!!;assertEquals(m,restored);assertEquals(1,reopen().verify(restored))
        assertFalse(reopen().viewport(restored,MapBounds(a.lon+.1,a.lat+.2,a.lon+.2,a.lat+.3)).insideCoverage)
        assertTrue(reopen().viewport(restored,MapBounds(a.lon,a.lat,a.lon+.001,a.lat+.001)).insideCoverage)
    }
    @Test fun downloadCloseAirplaneReopenKeepsEveryDetailedPointAndAltitudeWithoutAnyNetworkPort()=withStore { root,store,reopen->
        val points=(0..1000).map { i->GeoPoint(a.lat+(b.lat-a.lat)*i/1000,a.lon+(b.lon-a.lon)*i/1000,1500.0+i/50.0) }
        val ref=store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature(paths=listOf(points)))))
        val m=manifest(ref);store.publish(m)
        assertTrue(root.walkTopDown().filter { it.isFile }.all { !it.readText(Charsets.ISO_8859_1).contains("SYNTHETIC") })
        // A new store has no HTTP client at all: reopening cannot silently refill a cache.
        val offline=reopen();val reopened=offline.manifest(route.id)!!
        assertEquals(m,reopened);assertEquals(m.pages.size,offline.verify(reopened));assertEquals(points,offline.viewport(reopened,reopened.bounds).features.single().paths.single())
        val narrow=MapBounds(a.lon+(b.lon-a.lon)*.49,a.lat-.0001,a.lon+(b.lon-a.lon)*.51,a.lat+.0001)
        val zoomed=offline.viewport(reopened,narrow)
        assertFalse(zoomed.limited);assertTrue(zoomed.features.single().paths.single().size>=20)
        assertTrue(zoomed.features.single().paths.single().all { it.elevation!=null })
    }
    @Test fun uncommittedOrMissingPageNeverReplacesReadyPackage()=withStore { root,store,reopen->
        val old=manifest(store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature()))));store.publish(old)
        val pending=store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature("SYNTHETIC-new"))))
        root.walkTopDown().single { it.name==pending.name }.delete()
        try { store.publish(manifest(pending));fail("Incomplete replacement") } catch(_:IllegalArgumentException){}
        assertEquals(old,reopen().manifest(route.id));assertEquals("SYNTHETIC-road",reopen().viewport(old,old.bounds).features.single().id)
        store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature("SYNTHETIC-abandoned"))))
        store.discardUncommitted(route.id)
        assertEquals(2,root.walkTopDown().count { it.isFile })
    }
    @Test fun corruptionAndWrongKeyFailClosedWithoutDeletingOriginal()=withStore { root,store,_ ->
        val m=manifest(store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature()))));store.publish(m)
        val badKey=KeyGenerator.getInstance("AES").generateKey()
        try { OfflineMapStore(root) { badKey }.manifest(route.id);fail("Wrong key") } catch(_:java.security.GeneralSecurityException){}
        assertNotNull(store.manifest(route.id))
        val file=root.walkTopDown().single { it.name==m.pages.single().name };val bytes=file.readBytes();bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte();file.writeBytes(bytes)
        assertThrows(IllegalArgumentException::class.java) { store.verify(m) }
        try { store.viewport(m,m.bounds);fail("Corrupt page") } catch(_:IllegalArgumentException){}
        assertTrue(file.exists())
    }
    @Test fun denseViewportIsExplicitAndZoomedWindowRemainsNavigable()=withStore { _,store,_ ->
        val started=System.nanoTime()
        val points=(0..80000).map { i->GeoPoint(a.lat+(b.lat-a.lat)*i/80000,a.lon+(b.lon-a.lon)*i/80000) }
        // Several bounded pages, matching the real storage path rather than one unbounded blob.
        val pages=points.chunked(20000).filter { it.size>1 }.mapIndexed { i,p->
            store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature("SYNTHETIC-$i",listOf(p)))))
        }
        val m=manifest(pages.first()).copy(pages=pages,storedBytes=pages.sumOf { it.bytes.toLong() },
            layerCounts=OfflineMapLayer.entries.associateWith { if(it==OfflineMapLayer.ROADS)pages.size else 0 })
        store.publish(m)
        assertTrue(store.viewport(m,m.bounds).limited)
        val narrow=MapBounds(a.lon+(b.lon-a.lon)*.49,a.lat-.0001,a.lon+(b.lon-a.lon)*.51,a.lat+.0001)
        val view=store.viewport(m,narrow);assertFalse(view.limited);assertTrue(view.features.isNotEmpty())
        println("OUTDOOR_CASE offline-dense points=80000 bytes=${m.storedBytes} pages=${pages.size} elapsed_ms=${(System.nanoTime()-started)/1_000_000.0}")
    }
    @Test fun pageNamesCannotEscapeAndDeleteRemovesOnlyRequestedPackage()=withStore { root,store,_ ->
        val m=manifest(store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature()))));store.publish(m)
        try { store.publish(m.copy(pages=listOf(m.pages.single().copy(name="../outside"))));fail("Traversal") } catch(_:IllegalArgumentException){}
        store.delete(route.id);assertNull(store.manifest(route.id));assertEquals(0,root.walkTopDown().count { it.isFile })
    }
    @Test fun overflowingLayerCountsCannotReplaceTheCommittedPackage()=withStore { _,store,reopen ->
        val old=manifest(store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature()))))
        store.publish(old)
        val invalid=old.copy(layerCounts=OfflineMapLayer.entries.associateWith { Int.MAX_VALUE })
        assertThrows(IllegalArgumentException::class.java) { store.publish(invalid) }
        assertEquals(old,reopen().manifest(route.id))
        assertEquals("SYNTHETIC-road",reopen().viewport(old,old.bounds).features.single().id)
    }
    @Test fun unsupportedSchemaAndOversizedIndividualCountLeaveOtherZonesReadable()=withStore { _,store,reopen ->
        val old=manifest(store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature()))))
        store.publish(old)
        assertThrows(IllegalArgumentException::class.java) { store.publish(old.copy(schema=2)) }
        val counts=old.layerCounts.toMutableMap().apply { this[OfflineMapLayer.ROADS]=OfflineMapLimits.MAX_FEATURES+1 }
        assertThrows(IllegalArgumentException::class.java) { store.publish(old.copy(layerCounts=counts)) }
        assertEquals(listOf(route.id),reopen().summaries().map { it.routeId })
    }
    @Test fun fullLogicalStorageBudgetRejectsReplacementWithoutLosingTheCommittedPages()=withStore { root,store,reopen ->
        val old=manifest(store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature()))));store.publish(old)
        // Sparse synthetic reservation exercises the product budget, not an OS ENOSPC proof.
        val reservation=File(root.listFiles()!!.single(),"pending-SYNTHETIC-budget.tmp")
        java.io.RandomAccessFile(reservation,"rw").use { it.setLength(OfflineMapLimits.TOTAL_BYTES) }
        assertThrows(IllegalArgumentException::class.java) { store.writePage(route.id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature()))) }
        assertEquals(old,reopen().manifest(route.id));assertTrue(reopen().viewport(old,old.bounds).features.isNotEmpty())
        reservation.delete();store.discardUncommitted(route.id)
    }
    @Test fun twentyZonesStayIndependentAndDeletionFreesAPlaceForAnotherZone()=withStore { _,store,reopen ->
        fun put(id:String) {
            val ref=store.writePage(id,OfflineMapLayer.ROADS,OfflineMapPage(listOf(feature())))
            store.publish(manifest(ref).copy(route=route.copy(id=id)))
        }
        repeat(20) { put("SYNTHETIC-zone-$it") }
        assertThrows(IllegalArgumentException::class.java) { put("SYNTHETIC-zone-20") }
        assertEquals(20,reopen().summaries().size)
        store.delete("SYNTHETIC-zone-0");put("SYNTHETIC-zone-20")
        assertNull(reopen().manifest("SYNTHETIC-zone-0"));assertNotNull(reopen().manifest("SYNTHETIC-zone-20"))
        assertNotNull(reopen().manifest("SYNTHETIC-zone-19"))
    }
    @Test fun thousandsOfPoiKeepTheViewportBoundExplicitInsteadOfAllocatingAnUnboundedList()=withStore { _,store,_ ->
        val started=System.nanoTime()
        val features=List(3000) { i->OfflineMapFeature("SYNTHETIC-poi-$i",OfflineMapLayer.HYDRO_POI,"Point",listOf(listOf(a)),
            OfflineMapGeometry.bounds(listOf(a)),name="SYNTHETIC-$i") }
        val refs=features.chunked(100).map { store.writePage(route.id,OfflineMapLayer.HYDRO_POI,OfflineMapPage(it)) }
        val m=manifest(refs.first()).copy(pages=refs,storedBytes=refs.sumOf { it.bytes.toLong() },
            layerCounts=OfflineMapLayer.entries.associateWith { if(it==OfflineMapLayer.HYDRO_POI)3000 else 0 })
        store.publish(m)
        val view=store.viewport(m,m.bounds)
        assertTrue(view.limited);assertEquals(OfflineMapLimits.VIEW_FEATURES,view.features.size)
        assertEquals(3000,m.layerCounts[OfflineMapLayer.HYDRO_POI])
        println("OUTDOOR_CASE offline-poi input=3000 displayed=${view.features.size} bytes=${m.storedBytes} elapsed_ms=${(System.nanoTime()-started)/1_000_000.0}")
    }
    @Test fun packageRootSymlinkCannotReadOrDeleteAnOutsideFolder() {
        val dir=Files.createTempDirectory("SYNTHETIC-map-links").toFile()
        try {
            val outside=File(dir,"outside").apply {mkdir()};val keep=File(outside,"keep.txt").apply {writeText("SYNTHETIC keep")}
            val link=File(dir,"maps");Files.createSymbolicLink(link.toPath(),outside.toPath())
            val store=OfflineMapStore(link) {error("Must not open key")}
            assertThrows(IllegalArgumentException::class.java) {store.deleteAll()}
            assertThrows(IllegalArgumentException::class.java) {store.summaries()}
            assertEquals("SYNTHETIC keep",keep.readText())
            Files.delete(link.toPath())
        } finally {dir.deleteRecursively()}
    }

}
