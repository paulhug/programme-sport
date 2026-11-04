package com.programmesport.adaptive

import com.programmesport.GeoPoint
import com.programmesport.map.VectorBasemapSource
import kotlin.math.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** A small navigation working set, not a downloaded region. No location or URL is persisted here. */
internal object MapNavigationPrefetch {
    const val MAX_REQUESTS=64
    const val MAX_BYTES=32L*1024*1024
    const val MAX_RESOURCE_BYTES=2*1024*1024
    private const val MAX_ROUTE_POINTS=256
    data class Tile(val z:Int,val x:Int,val y:Int) {
        val url get()="https://${VectorBasemapSource.HOST}/planet/latest/$z/$x/$y.pbf"
    }
    data class Plan(val tiles:List<Tile>,val inspectedRoutePoints:Int)
    private fun tile(point:GeoPoint,z:Int):Tile {
        val n=1 shl z
        val latitude=point.lat.coerceIn(-85.05112878,85.05112878)*PI/180
        return Tile(z,floor((point.lon+180)/360*n).toInt().coerceIn(0,n-1),
            floor((1-asinh(tan(latitude))/PI)/2*n).toInt().coerceIn(0,n-1))
    }
    fun plan(position:GeoPoint?,zoom:Double,segments:List<List<GeoPoint>>):Plan {
        val chosen=linkedSetOf<Tile>()
        fun add(t:Tile) {if(chosen.size<MAX_REQUESTS && t.x in 0 until (1 shl t.z) && t.y in 0 until (1 shl t.z))chosen+=t}
        fun neighbours(point:GeoPoint,z:Int,radius:Int) {
            val at=tile(point,z)
            for(distance in 0..radius) for(dx in -distance..distance) for(dy in -distance..distance)
                if(max(abs(dx),abs(dy))==distance)add(Tile(z,at.x+dx,at.y+dy))
        }
        // At z13 a 3x3 working set is several kilometres; z14 detail remains bounded too.
        val z=if(zoom.isFinite())floor(zoom).toInt().coerceIn(1,13) else 12
        position?.takeIf {it.valid()}?.let {point->
            neighbours(point,z,1);neighbours(point,z-1,1);neighbours(point,z+1,1)
        }
        var inspected=0
        var samples=0
        fun corridor(point:GeoPoint) {
            val latitudeDelta=500.0/111_320
            val longitudeDelta=latitudeDelta/max(.087,cos(point.lat*PI/180))
            val northWest=tile(GeoPoint((point.lat+latitudeDelta).coerceAtMost(85.05112878),(point.lon-longitudeDelta).coerceAtLeast(-180.0)),12)
            val southEast=tile(GeoPoint((point.lat-latitudeDelta).coerceAtLeast(-85.05112878),(point.lon+longitudeDelta).coerceAtMost(180.0)),12)
            for(x in northWest.x..southEast.x)for(y in northWest.y..southEast.y)add(Tile(12,x,y))
        }
        // This is a bounded working set, not a complete long-route offline download.
        // Sampling each section every <=500m includes the space between sparse waypoints.
        for(segment in segments.take(MAX_ROUTE_POINTS)) {
            var previous:GeoPoint?=null
            for(point in segment) {
                if(inspected>=MAX_ROUTE_POINTS || samples>=MAX_ROUTE_POINTS || chosen.size>=MAX_REQUESTS)break
                inspected++
                if(!point.valid()) {previous=null;continue}
                val from=previous
                if(from==null) {corridor(point);samples++}
                else {
                    var longitude=point.lon-from.lon
                    if(longitude>180)longitude-=360
                    if(longitude< -180)longitude+=360
                    val north=(point.lat-from.lat)*111_320
                    val east=longitude*111_320*cos((from.lat+point.lat)*PI/360)
                    val steps=max(1,ceil(hypot(north,east)/500).toInt())
                    for(step in 1..steps) {
                        if(samples>=MAX_ROUTE_POINTS || chosen.size>=MAX_REQUESTS)break
                        val fraction=step.toDouble()/steps
                        val lon=((from.lon+longitude*fraction+540)%360)-180
                        corridor(GeoPoint(from.lat+(point.lat-from.lat)*fraction,lon));samples++
                    }
                }
                previous=point
            }
            if(inspected>=MAX_ROUTE_POINTS || samples>=MAX_ROUTE_POINTS || chosen.size>=MAX_REQUESTS)break
        }
        return Plan(chosen.toList(),inspected)
    }
    /** A budget belongs to the visible renderer lifetime, so GPS/style changes cannot reset it.
     * Reserve the maximum response before I/O; a failed response keeps that conservative charge. */
    class Budget(private val limitBytes:Long=MAX_BYTES,private val limitRequests:Int=MAX_REQUESTS) {
        var chargedBytes=0L;private set
        var requests=0;private set
        private val attempted=mutableSetOf<Tile>()
        init {require(limitBytes>=0 && limitRequests in 0..MAX_REQUESTS)}
        fun reserve(tile:Tile):Boolean {
            if(tile in attempted || requests>=limitRequests || limitBytes-chargedBytes<MAX_RESOURCE_BYTES)return false
            attempted+=tile;requests++;chargedBytes+=MAX_RESOURCE_BYTES;return true
        }
        fun completed(bytes:Int) {require(bytes in 0..MAX_RESOURCE_BYTES);chargedBytes-=MAX_RESOURCE_BYTES-bytes}
    }
    suspend fun run(plan:Plan,budget:Budget,allowed:()->Boolean,fetch:suspend (Tile)->Int) {
        for(tile in plan.tiles) {
            currentCoroutineContext().ensureActive()
            if(!allowed())return
            if(!budget.reserve(tile))continue
            try {
                val bytes=fetch(tile)
                currentCoroutineContext().ensureActive()
                budget.completed(bytes)
            } catch(cancel:kotlinx.coroutines.CancellationException) {throw cancel}
            catch(_:Exception) { /* Conservatively retain the reservation, do not retry a failed prefetch. */ }
        }
    }
}
