package com.programmesport

import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.nio.file.*
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString

/** Encrypted pages with a manifest committed last. Existing packages survive failed replacement. */
class OfflineMapStore(private val root:File,private val externalBytes:()->Long={0L},
    private val externalPackages:()->Int={0},private val gate:Any=defaultGate,private val key:()->SecretKey) {
    companion object { private val defaultGate=Any() }
    private fun hash(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun folder(routeId:String):File {
        require(routeId.length in 1..200)
        require(!Files.isSymbolicLink(root.toPath()))
        return File(root,hash(routeId.toByteArray())).also { require(!Files.isSymbolicLink(it.toPath())) }
    }
    private fun file(routeId:String,name:String):File {
        require(name=="manifest.omap" || name.matches(Regex("[a-f0-9]{32}\\.omap")))
        return File(folder(routeId),name).also { require(!Files.isSymbolicLink(it.toPath())) }
    }
    private fun aad(routeId:String,name:String)="ProgrammeSport.offline-map.v1|${hash(routeId.toByteArray())}|$name".toByteArray()
    private fun seal(routeId:String,name:String,plain:ByteArray):ByteArray {
        require(plain.size<=OfflineMapLimits.PAGE_BYTES)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());cipher.updateAAD(aad(routeId,name))
        check(cipher.iv.size==12);return cipher.iv+cipher.doFinal(plain)
    }
    private fun read(routeId:String,name:String):ByteArray {
        val f=file(routeId,name)
        require(Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS) && f.length() in 28..OfflineMapLimits.PAGE_BYTES+28L) { "Paquet cartographique illisible" }
        val bytes=f.inputStream().use { it.readNBytes(OfflineMapLimits.PAGE_BYTES+29) }
        require(bytes.size<=OfflineMapLimits.PAGE_BYTES+28)
        return bytes
    }
    private fun open(routeId:String,name:String,bytes:ByteArray):ByteArray {
        val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
        c.updateAAD(aad(routeId,name));return c.doFinal(bytes,12,bytes.size-12)
    }
    private fun usedBytes():Long {
        require(!Files.isSymbolicLink(root.toPath()))
        if(!root.exists())return 0
        val dirs=requireNotNull(root.listFiles());require(dirs.size<=20) { "Vingt paquets maximum ; retirez une ancienne zone" }
        return dirs.sumOf { dir->
            require(dir.name.matches(Regex("[a-f0-9]{64}")) && !Files.isSymbolicLink(dir.toPath()) && dir.isDirectory)
            val pages=requireNotNull(dir.listFiles());require(pages.size<=OfflineMapLimits.MAX_PAGES*2+10)
            pages.sumOf { require(Files.isRegularFile(it.toPath(),LinkOption.NOFOLLOW_LINKS));it.length() }
        }
    }
    private fun write(routeId:String,name:String,encrypted:ByteArray) {
        val dir=folder(routeId)
        require(usedBytes()+externalBytes()+encrypted.size<=OfflineMapLimits.TOTAL_BYTES) { "Stockage hors ligne plein (256 Mio) ; retirez une ancienne zone" }
        require(dir.exists() || (root.listFiles()?.size ?: 0)+externalPackages()<20) { "Vingt paquets maximum ; retirez une ancienne zone" }
        Files.createDirectories(dir.toPath())
        val temp=Files.createTempFile(dir.toPath(),"pending-",".tmp")
        try {
            RandomAccessFile(temp.toFile(),"rw").use { it.write(encrypted);it.fd.sync() }
            Files.move(temp,file(routeId,name).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
            FileChannel.open(dir.toPath(),StandardOpenOption.READ).use { it.force(true) }
        } finally { Files.deleteIfExists(temp) }
    }
    fun writePage(routeId:String,layer:OfflineMapLayer,page:OfflineMapPage):OfflineMapPageRef=synchronized(gate) {
        OfflineMapGeometry.validate(page);require(page.features.isNotEmpty() && page.features.all { it.layer==layer })
        val name=UUID.randomUUID().toString().replace("-","")+".omap"
        val plain=Codec.json.encodeToString(page).toByteArray()
        val encrypted=try { seal(routeId,name,plain) } finally { plain.fill(0) }
        write(routeId,name,encrypted)
        val boxes=page.features.map { it.bounds }
        val bounds=MapBounds(boxes.minOf { it.west },boxes.minOf { it.south },boxes.maxOf { it.east },boxes.maxOf { it.north })
        OfflineMapPageRef(name,hash(encrypted),encrypted.size,bounds,layer,page.features.size)
    }
    private fun validate(m:OfflineMapManifest) {
        require(RouteMath.valid(m.route))
        when(m.schema) {
            1->require(m.coverageAreas.isEmpty() && m.bounds==OfflineMapGeometry.area(m.route,m.marginM))
            2->require(m.coverageAreas==OfflineMapGeometry.corridor(m.route,m.marginM) && m.bounds==OfflineMapGeometry.envelope(m.coverageAreas))
            else->error("Version du paquet cartographique non prise en charge")
        }
        require(m.pages.size in 1..OfflineMapLimits.MAX_PAGES && m.pages.map { it.name }.distinct().size==m.pages.size)
        require(m.layerCounts.keys==OfflineMapLayer.entries.toSet() &&
            m.layerCounts.values.all { it in 0..OfflineMapLimits.MAX_FEATURES } &&
            m.layerCounts.values.sumOf { it.toLong() }<=OfflineMapLimits.MAX_FEATURES)
        require(m.storedBytes==m.pages.sumOf { it.bytes.toLong() } && m.storedBytes<=OfflineMapLimits.PACKAGE_BYTES)
        m.pages.forEach { p->
            require(p.name.matches(Regex("[a-f0-9]{32}\\.omap")) && p.sha256.matches(Regex("[a-f0-9]{64}")) && p.bounds.valid() && p.features in 1..100 && p.bytes in 28..OfflineMapLimits.PAGE_BYTES+28)
        }
    }
    fun manifest(routeId:String):OfflineMapManifest?=synchronized(gate) {
        if(!file(routeId,"manifest.omap").exists())return@synchronized null
        val plain=open(routeId,"manifest.omap",read(routeId,"manifest.omap"))
        try { Codec.json.decodeFromString<OfflineMapManifest>(InputLimits.utf8(plain)).also { validate(it);require(it.route.id==routeId) } } finally { plain.fill(0) }
    }
    fun summaries():List<OfflineMapSummary> = synchronized(gate) {
        usedBytes()
        root.listFiles().orEmpty().mapNotNull { dir->
            val f=File(dir,"manifest.omap");if(!f.exists())return@mapNotNull null
            require(Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS) && f.length() in 28..OfflineMapLimits.PAGE_BYTES+28L)
            val bytes=f.inputStream().use { it.readNBytes(OfflineMapLimits.PAGE_BYTES+29) };require(bytes.size<=OfflineMapLimits.PAGE_BYTES+28)
            val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
            c.updateAAD("ProgrammeSport.offline-map.v1|${dir.name}|manifest.omap".toByteArray())
            val plain=c.doFinal(bytes,12,bytes.size-12)
            try {
                val m=Codec.json.decodeFromString<OfflineMapManifest>(InputLimits.utf8(plain));validate(m);require(hash(m.route.id.toByteArray())==dir.name)
                OfflineMapSummary(m.route.id,m.route.name,m.downloadedAt,m.storedBytes+bytes.size,m.bounds)
            } finally { plain.fill(0) }
        }.sortedByDescending { it.downloadedAt }
    }
    private fun page(routeId:String,ref:OfflineMapPageRef):OfflineMapPage {
        val bytes=read(routeId,ref.name);require(bytes.size==ref.bytes && hash(bytes)==ref.sha256) { "Intégrité du paquet cartographique non vérifiée" }
        val plain=open(routeId,ref.name,bytes)
        return try { Codec.json.decodeFromString<OfflineMapPage>(InputLimits.utf8(plain)).also {
            OfflineMapGeometry.validate(it);require(it.features.size==ref.features && it.features.all { f->f.layer==ref.layer && ref.bounds.contains(f.bounds) })
        } } finally { plain.fill(0) }
    }
    /** Revalidate the committed encrypted pages after reopening, not just their manifest.
     * This verifies the stored vector extract; it does not certify missing base-map tiles,
     * offline routing, or the current accuracy of the source data. */
    fun verify(m:OfflineMapManifest,checkActive:()->Unit={}):Int=synchronized(gate) {
        validate(m)
        require(manifest(m.route.id)==m) { "Le paquet a changé pendant la vérification" }
        var count=0
        for(ref in m.pages) { checkActive();page(m.route.id,ref);count++ }
        count
    }
    /** Verify every page before publishing. No partial map can acquire a ready manifest. */
    fun publish(m:OfflineMapManifest)=synchronized(gate) {
        validate(m);m.pages.forEach { page(m.route.id,it) }
        val plain=Codec.json.encodeToString(m).toByteArray()
        val encrypted=try { seal(m.route.id,"manifest.omap",plain) } finally { plain.fill(0) }
        write(m.route.id,"manifest.omap",encrypted)
        cleanup(m.route.id,m.pages.map { it.name }.toSet())
    }
    /** Discard an interrupted download but retain pages of the last committed manifest. */
    fun discardUncommitted(routeId:String)=synchronized(gate) {
        cleanup(routeId,manifest(routeId)?.pages?.map { it.name }?.toSet().orEmpty())
    }
    private fun cleanup(routeId:String,keep:Set<String>) {
        val dir=folder(routeId)
        dir.listFiles()?.filter { it.name!="manifest.omap" && it.name !in keep }?.forEach {
            require(Files.isRegularFile(it.toPath(),LinkOption.NOFOLLOW_LINKS));check(it.delete()) { "Nettoyage du paquet incomplet" }
        }
        if(dir.listFiles()?.isEmpty()==true)dir.delete()
    }
    fun viewport(m:OfflineMapManifest,box:MapBounds,checkActive:()->Unit={}):OfflineMapViewport=synchronized(gate) {
        require(box.valid());validate(m)
        val found=mutableListOf<OfflineMapFeature>();var points=0;var limited=false
        // Useful places and connected routes stay visible before dense terrain decoration.
        // This ordering only chooses what to draw, never changes stored coverage or geometry.
        val priority=listOf(OfflineMapLayer.HYDRO_POI,OfflineMapLayer.SUMMIT_POI,OfflineMapLayer.PLACES,
            OfflineMapLayer.TRANSPORT,OfflineMapLayer.SETTLEMENTS,OfflineMapLayer.LOCALITIES,OfflineMapLayer.WATER,
            OfflineMapLayer.ROADS,OfflineMapLayer.STREAMS,OfflineMapLayer.CONTOURS,OfflineMapLayer.BUILDINGS,OfflineMapLayer.VEGETATION)
        for(ref in m.pages.filter { it.bounds.intersects(box) }.sortedBy {priority.indexOf(it.layer)}) {
            checkActive()
            for(feature in page(m.route.id,ref).features) {
                val clipped=OfflineMapGeometry.clip(feature,box) ?: continue
                val n=clipped.paths.sumOf { it.size }
                if(points+n>OfflineMapLimits.VIEW_POINTS || found.size>=OfflineMapLimits.VIEW_FEATURES) { limited=true;break }
                points+=n;found+=clipped
            }
            if(limited)break
        }
        OfflineMapViewport(found,limited,OfflineMapGeometry.covers(OfflineMapGeometry.coverage(m),box))
    }
    fun delete(routeId:String)=synchronized(gate) {
        val dir=folder(routeId)
        dir.listFiles()?.forEach { require(Files.isRegularFile(it.toPath(),LinkOption.NOFOLLOW_LINKS));check(it.delete()) }
        check(!dir.exists() || dir.delete())
    }
    fun deleteAll()=synchronized(gate) {
        usedBytes() // validates root contents without following links
        root.listFiles()?.forEach { dir->dir.listFiles()?.forEach { check(it.delete()) };check(dir.delete()) }
        check(!root.exists() || root.delete())
    }
}
