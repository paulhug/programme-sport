package com.programmesport

import kotlin.math.*
import kotlinx.serialization.json.*

/** Cartographic clipping only: these polygons/lines never form a routing graph.
 * `MapBounds` ne se referme pas sur ±180° (`west < east`). Un parcours ou une marge qui franchit
 * l'antiméridien se découpe en plusieurs emprises : jamais une boîte mondiale.
 * Porté depuis le laboratoire `070a9a0` (L-GK-12, verdict `05a4076`). Le manifeste produit
 * v1 conserve sa seule emprise ; v2 utilise [corridor] et ses sections réelles.
 * [area] et [areas] restent les contrats géométriques historiques.
 */
object OfflineMapGeometry {
    private const val MAX_PACK_M2 = 500_000_000.0

    fun bounds(points:List<GeoPoint>):MapBounds {
        require(points.isNotEmpty() && points.all { it.valid() })
        val w=points.minOf { it.lon };val e=points.maxOf { it.lon };val s=points.minOf { it.lat };val n=points.maxOf { it.lat }
        return MapBounds((w-1e-8).coerceAtLeast(-180.0),(s-1e-8).coerceAtLeast(-85.0),(e+1e-8).coerceAtMost(180.0),(n+1e-8).coerceAtMost(85.0))
    }

    /** Une seule emprise. Identique à l'ancienne formule quand la marge reste dans ±180°. Sinon, refus explicite : utiliser [areas]. */
    fun area(route:RunningRoute,marginM:Int):MapBounds {
        val boxes = areas(route, marginM)
        if (boxes.size == 1) return boxes.single()
        throw IllegalArgumentException("Parcours à cheval sur ±180° : une seule emprise serait fausse ou mondiale. Utiliser areas().")
    }

    /**
     * Emprises hors ligne du parcours. Même marge et même plafond de 500 km² que [area].
     * Les sommets du parcours ne sont pas modifiés : un point posé sur ±180° ne sert qu'à couper l'emprise.
     */
    fun areas(route:RunningRoute, marginM:Int):List<MapBounds> {
        require(RouteMath.valid(route)); require(marginM in 250..5000) { "Marge : 250 m à 5 km" }
        val out = ArrayList<MapBounds>()
        for (chain in splitChains(route.points)) {
            val box = padded(bounds(chain), marginM)
            val lonOverflow = box.west < -180.0 || box.east > 180.0
            if (!lonOverflow) {
                require(box.valid() && packM2(box) <= MAX_PACK_M2) { "Zone trop étendue pour un paquet ; réduisez la marge ou préparez plusieurs sorties" }
                out += box
            } else {
                val pieces = spill(box)
                require(pieces.isNotEmpty() && pieces.all { it.valid() && packM2(it) <= MAX_PACK_M2 }) {
                    "Zone trop étendue pour un paquet ; réduisez la marge ou préparez plusieurs sorties"
                }
                out += pieces
            }
        }
        val kept = ArrayList<MapBounds>(out.size)
        for (b in out) {
            if (kept.any { it.contains(b) }) continue
            kept.removeAll { b.contains(it) }
            kept += b
        }
        return kept
    }
    /** Bounded cartographic corridor. Sampling never changes the planned or measured route. */
    fun corridor(route:RunningRoute,marginM:Int):List<MapBounds> {
        require(RouteMath.valid(route));require(marginM in 250..5000) { "Marge : 250 m à 5 km" }
        val result=mutableListOf<MapBounds>()
        fun add(points:List<GeoPoint>) {
            val box=padded(bounds(points),marginM)
            val pieces=if(box.west < -180 || box.east > 180)spill(box) else listOf(box)
            for(b in pieces) {
                require(b.valid() && packM2(b)<=MAX_PACK_M2) { "Section cartographique trop étendue" }
                if(result.none { it.contains(b) }) { result.removeAll { b.contains(it) };result+=b }
                require(result.size<=OfflineMapLimits.MAX_SECTIONS) { "Parcours trop long : 128 sections maximum ; préparez plusieurs parcours" }
            }
        }
        // Respect GPX discontinuities before splitting the antimeridian.
        for(segment in RouteMath.segments(route))for(chain in splitChains(segment)) {
            var chunk=mutableListOf(chain.first());var length=0.0
            for((a,b) in chain.zipWithNext()) {
                val distance=RouteMath.distance(a,b)
                val steps=ceil(distance/5000.0).toInt().coerceAtLeast(1)
                require(steps<=OfflineMapLimits.MAX_SECTIONS) { "Section de parcours trop longue" }
                var previous=a
                for(i in 1..steps) {
                    val next=interpolate(a,b,i.toDouble()/steps)
                    val d=RouteMath.distance(previous,next)
                    if(length+d>5000 && chunk.size>1) { add(chunk);chunk=mutableListOf(previous);length=0.0 }
                    chunk+=next;length+=d;previous=next
                }
            }
            add(chunk)
        }
        require(result.isNotEmpty());return result
    }
    fun envelope(boxes:List<MapBounds>)=MapBounds(boxes.minOf { it.west },boxes.minOf { it.south },boxes.maxOf { it.east },boxes.maxOf { it.north })
    fun coverage(manifest:OfflineMapManifest)=if(manifest.schema==1)listOf(manifest.bounds) else manifest.coverageAreas

    /** Check the union, including holes between sections, rather than its bounding rectangle. */
    fun covers(areas:List<MapBounds>,box:MapBounds):Boolean {
        require(box.valid() && areas.size<=OfflineMapLimits.MAX_SECTIONS)
        val xs=(listOf(box.west,box.east)+areas.flatMap { listOf(it.west,it.east) }.filter { it>box.west && it<box.east }).distinct().sorted()
        return xs.zipWithNext().all { (left,right)->
            var north=box.south
            for(a in areas.filter { it.west<=left && it.east>=right }.sortedBy { it.south }) {
                if(a.south>north)break
                north=maxOf(north,a.north)
            }
            north>=box.north
        }
    }
    data class Response(val matched:Int,val returned:Int,val page:OfflineMapPage,val sourceIds:List<String>)
    fun parse(text:String,layer:OfflineMapLayer,area:MapBounds):Response {
        InputLimits.json(text,OfflineMapLimits.PAGE_BYTES)
        val root=Codec.json.parseToJsonElement(text).jsonObject
        require(root["type"]?.jsonPrimitive?.content=="FeatureCollection") { "Extraction IGN invalide" }
        val rows=root["features"]!!.jsonArray
        require(rows.size<=100)
        val count=root["numberMatched"]?.jsonPrimitive?.intOrNull ?: root["totalFeatures"]?.jsonPrimitive?.intOrNull ?: error("Nombre d’objets IGN inconnu")
        require(count in 0..1_000_000)
        var pointCount=0
        fun point(value:JsonElement):GeoPoint {
            require(++pointCount<=200000) { "Géométrie source trop dense" }
            val c=value.jsonArray;require(c.size in 2..3)
            val z=c.getOrNull(2)?.jsonPrimitive?.doubleOrNull?.takeIf { it.isFinite() && it in -500.0..9000.0 }
            return GeoPoint(c[1].jsonPrimitive.double,c[0].jsonPrimitive.double,z).also { require(it.valid()) }
        }
        val features=rows.mapNotNull { row->
            val f=row.jsonObject;val geometry=f["geometry"] as? JsonObject ?: return@mapNotNull null
            val type=geometry["type"]!!.jsonPrimitive.content;val c=geometry["coordinates"]!!.jsonArray
            val paths=when(type) {
                "Point"->listOf(listOf(point(c)))
                "MultiPoint"->c.map { listOf(point(it)) }
                "LineString"->listOf(c.map(::point))
                "MultiLineString","Polygon"->c.map { it.jsonArray.map(::point) }
                "MultiPolygon"->c.flatMap { p->p.jsonArray.map { it.jsonArray.map(::point) } }
                else->error("Type de géométrie IGN non pris en charge")
            }.filter { it.isNotEmpty() }
            if(paths.isEmpty())return@mapNotNull null
            val props=f["properties"] as? JsonObject ?: JsonObject(emptyMap())
            fun str(name:String)=(props[name] as? JsonPrimitive)?.contentOrNull?.takeUnless { it=="null" || it.isBlank() }
            val name=listOf("toponyme","nom","nom_collaboratif_gauche","nom_collaboratif_droite","name").firstNotNullOfOrNull(::str)?.take(200)
            val nature=(str("nature") ?: str("categorie"))?.take(120)
            val feature=OfflineMapFeature(f["id"]!!.jsonPrimitive.content.take(200),layer,type,paths,bounds(paths.flatten()),name,nature,
                str("altitude")?.toDoubleOrNull()?.takeIf { it.isFinite() && it in -500.0..9000.0 },str("acces_pieton")?.take(160))
            clip(feature,area)
        }
        val returned=root["numberReturned"]?.jsonPrimitive?.intOrNull ?: rows.size
        require(returned==rows.size && returned<=count)
        val ids=rows.map { it.jsonObject["id"]!!.jsonPrimitive.content }
        require(ids.all { it.length in 1..200 } && ids.distinct().size==ids.size)
        return Response(count,returned,OfflineMapPage(features),ids)
    }
    fun clip(feature:OfflineMapFeature,box:MapBounds):OfflineMapFeature? {
        val crossing = feature.paths.any { path -> path.zipWithNext().any { (a, b) -> crosses(a, b) } }
        if (!crossing) {
            if (!feature.bounds.intersects(box)) return null
            val paths = when (feature.geometry) {
                "Point","MultiPoint" -> feature.paths.map { p -> p.filter(box::contains) }.filter { it.isNotEmpty() }
                "Polygon","MultiPolygon" -> feature.paths.map { polygon(it, box) }.filter { it.size >= 3 }
                else -> feature.paths.flatMap { line(it, box) }
            }
            if (paths.isEmpty()) return null
            return feature.copy(paths = paths, bounds = bounds(paths.flatten()))
        }
        val paths = feature.paths.flatMap { clipCrossing(it, box, feature.geometry) }
        if (paths.isEmpty()) return null
        return feature.copy(paths = paths, bounds = bounds(paths.flatten()))
    }
    private fun interpolate(a:GeoPoint,b:GeoPoint,t:Double):GeoPoint {
        if(t<=0)return a
        if(t>=1)return b
        val az=a.elevation;val bz=b.elevation
        return GeoPoint(a.lat+(b.lat-a.lat)*t,a.lon+(b.lon-a.lon)*t,if(az!=null && bz!=null)az+(bz-az)*t else null)
    }
    private fun line(points:List<GeoPoint>,box:MapBounds):List<List<GeoPoint>> {
        val result=mutableListOf<MutableList<GeoPoint>>()
        points.zipWithNext().forEach { (a,b)->
            val dx=b.lon-a.lon;val dy=b.lat-a.lat;var lo=0.0;var hi=1.0;var valid=true
            listOf(-dx to (a.lon-box.west),dx to (box.east-a.lon),-dy to (a.lat-box.south),dy to (box.north-a.lat)).forEach { (p,q)->
                if(p==0.0) { if(q<0)valid=false } else { val r=q/p;if(p<0)lo=maxOf(lo,r) else hi=minOf(hi,r) }
            }
            if(valid && lo<=hi) {
                val x=interpolate(a,b,lo);val y=interpolate(a,b,hi)
                if(result.lastOrNull()?.lastOrNull()==x)result.last().add(y) else result.add(mutableListOf(x,y))
            }
        }
        return result
    }
    private fun polygon(points:List<GeoPoint>,box:MapBounds):List<GeoPoint> {
        var p=points
        for(edge in 0..3) {
            if(p.isEmpty())break
            fun inside(x:GeoPoint)=when(edge) { 0->x.lon>=box.west;1->x.lon<=box.east;2->x.lat>=box.south;else->x.lat<=box.north }
            fun cross(a:GeoPoint,b:GeoPoint):GeoPoint {
                val t=when(edge) { 0->(box.west-a.lon)/(b.lon-a.lon);1->(box.east-a.lon)/(b.lon-a.lon);2->(box.south-a.lat)/(b.lat-a.lat);else->(box.north-a.lat)/(b.lat-a.lat) }
                return interpolate(a,b,t.coerceIn(0.0,1.0))
            }
            val out=mutableListOf<GeoPoint>();var a=p.last()
            p.forEach { b->
                if(inside(b)) { if(!inside(a))out.add(cross(a,b));out.add(b) } else if(inside(a))out.add(cross(a,b))
                a=b
            };p=out
        }
        return p
    }
    fun validate(page:OfflineMapPage) {
        require(page.features.size<=100)
        require(page.features.sumOf { f->f.paths.sumOf { it.size } }<=200000)
        page.features.forEach { f->
            require(f.geometry in setOf("Point","MultiPoint","LineString","MultiLineString","Polygon","MultiPolygon"))
            require(f.altitudeM?.let { it.isFinite() && it in -500.0..9000.0 } != false)
            require(f.paths.isNotEmpty())
            require(f.id.length in 1..200 && f.bounds.valid() && f.paths.size<=200000 && f.paths.all { it.isNotEmpty() && it.all(GeoPoint::valid) })
            require((f.name?.length ?: 0)<=200 && (f.nature?.length ?: 0)<=120 && (f.access?.length ?: 0)<=160)
        }
    }

    private fun padded(b: MapBounds, marginM: Int): MapBounds {
        val d = marginM / 111000.0
        val dx = d / cos(Math.toRadians(maxOf(abs(b.south), abs(b.north)))).coerceAtLeast(.05)
        return MapBounds(b.west - dx, b.south - d, b.east + dx, b.north + d)
    }

    private fun packM2(box: MapBounds): Double =
        (box.east - box.west) * (box.north - box.south) * 111000.0 * 111000.0 * cos(Math.toRadians((box.south + box.north) / 2))

    /** Marge qui dépasse ±180° : boîte principale tronquée et lamelle de l'autre côté. Jamais une boîte de 360°. */
    private fun spill(box: MapBounds): List<MapBounds> {
        if (box.south < -85.0 || box.north > 85.0 || box.south >= box.north) return emptyList()
        val out = mutableListOf<MapBounds>()
        val mainWest = box.west.coerceAtLeast(-180.0)
        val mainEast = box.east.coerceAtMost(180.0)
        if (mainWest < mainEast) out += MapBounds(mainWest, box.south, mainEast, box.north)
        if (box.west < -180.0) {
            val overflow = -180.0 - box.west
            val w = 180.0 - overflow
            if (w < 180.0) out += MapBounds(w, box.south, 180.0, box.north)
        }
        if (box.east > 180.0) {
            val overflow = box.east - 180.0
            val e = -180.0 + overflow
            if (-180.0 < e) out += MapBounds(-180.0, box.south, e, box.north)
        }
        return out
    }

    private fun crosses(a: GeoPoint, b: GeoPoint) = abs(b.lon - a.lon) > 180.0

    private fun shortDelta(from: Double, to: Double): Double {
        var d = to - from
        if (d > 180.0) d -= 360.0 else if (d < -180.0) d += 360.0
        return d
    }

    /** Chaînes sans saut de longitude. Le point sur ±180° est un sommet de coupe, pas un point du parcours. */
    private fun splitChains(points: List<GeoPoint>): List<List<GeoPoint>> {
        val chains = mutableListOf<MutableList<GeoPoint>>()
        var cur = mutableListOf(points.first())
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            if (!crosses(a, b)) { cur.add(b); continue }
            val d = shortDelta(a.lon, b.lon)
            val t = if (d > 0.0) (180.0 - a.lon) / d else (-180.0 - a.lon) / d
            if (t <= 0.0 || t >= 1.0) { chains += cur; cur = mutableListOf(b); continue }
            val lat = a.lat + (b.lat - a.lat) * t
            val ae = a.elevation; val be = b.elevation
            val elev = if (ae != null && be != null) ae + (be - ae) * t else null
            cur.add(GeoPoint(lat, if (d > 0.0) 180.0 else -180.0, elev))
            chains += cur
            cur = mutableListOf(GeoPoint(lat, if (d > 0.0) -180.0 else 180.0, elev), b)
        }
        chains += cur
        return chains.filter { it.isNotEmpty() }
    }

    private fun unwrap(points: List<GeoPoint>): List<GeoPoint> {
        val out = ArrayList<GeoPoint>(points.size)
        out += points.first()
        var cursor = points.first().lon
        for (i in 1 until points.size) {
            cursor += shortDelta(points[i - 1].lon, points[i].lon)
            out += points[i].copy(lon = cursor)
        }
        return out
    }

    private fun placeOnSide(points: List<GeoPoint>): List<GeoPoint> {
        if (points.isEmpty()) return points
        val mid = points.sumOf { it.lon } / points.size
        val shift = when {
            mid > 180.0 -> -360.0
            mid < -180.0 -> 360.0
            else -> 0.0
        }
        return points.map { p ->
            var lon = p.lon + shift
            if (lon > 180.0) lon -= 360.0
            if (lon < -180.0) lon += 360.0
            p.copy(lon = lon)
        }
    }

    private fun clipCrossing(path: List<GeoPoint>, box: MapBounds, geometry: String): List<List<GeoPoint>> {
        if (path.isEmpty()) return emptyList()
        val open = unwrap(path)
        val minSize = when (geometry) {
            "Point", "MultiPoint" -> 1
            "Polygon", "MultiPolygon" -> 3
            else -> 2
        }
        val acc = mutableListOf<List<GeoPoint>>()
        for (shift in doubleArrayOf(-360.0, 0.0, 360.0)) {
            val shifted = MapBounds(box.west + shift, box.south, box.east + shift, box.north)
            val pieces: List<List<GeoPoint>> = when (geometry) {
                "Point", "MultiPoint" -> listOf(open.filter { shifted.contains(it) }).filter { it.isNotEmpty() }
                "Polygon", "MultiPolygon" -> listOf(polygon(open, shifted)).filter { it.size >= 3 }
                else -> line(open, shifted)
            }
            for (piece in pieces) {
                val norm = placeOnSide(piece)
                val parts = if (norm.zipWithNext().any { (a, b) -> crosses(a, b) }) splitChains(norm) else listOf(norm)
                parts.filter { it.size >= minSize && it.all(GeoPoint::valid) }.forEach { acc += it }
            }
        }
        return acc
    }
}
