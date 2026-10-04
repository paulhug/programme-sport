package com.programmesport

import kotlin.math.*
import kotlinx.serialization.json.*

/** Cartographic clipping only: these polygons/lines never form a routing graph. */
object OfflineMapGeometry {
    fun bounds(points:List<GeoPoint>):MapBounds {
        require(points.isNotEmpty() && points.all { it.valid() })
        val w=points.minOf { it.lon };val e=points.maxOf { it.lon };val s=points.minOf { it.lat };val n=points.maxOf { it.lat }
        return MapBounds((w-1e-8).coerceAtLeast(-180.0),(s-1e-8).coerceAtLeast(-85.0),(e+1e-8).coerceAtMost(180.0),(n+1e-8).coerceAtMost(85.0))
    }
    fun area(route:RunningRoute,marginM:Int):MapBounds {
        require(RouteMath.valid(route));require(marginM in 250..5000) { "Marge : 250 m à 5 km" }
        val b=bounds(route.points);val d=marginM/111000.0;val dx=d/cos(Math.toRadians(maxOf(abs(b.south),abs(b.north)))).coerceAtLeast(.05)
        val box=MapBounds(b.west-dx,b.south-d,b.east+dx,b.north+d)
        require(box.valid() && (box.east-box.west)*(box.north-box.south)*111000*111000*cos(Math.toRadians((box.south+box.north)/2))<=500_000_000) {
            "Zone trop étendue pour un paquet ; réduisez la marge ou préparez plusieurs sorties"
        }
        return box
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
        if(!feature.bounds.intersects(box))return null
        val paths=when(feature.geometry) {
            "Point","MultiPoint"->feature.paths.map { p->p.filter(box::contains) }.filter { it.isNotEmpty() }
            "Polygon","MultiPolygon"->feature.paths.map { polygon(it,box) }.filter { it.size>=3 }
            else->feature.paths.flatMap { line(it,box) }
        }
        if(paths.isEmpty())return null
        return feature.copy(paths=paths,bounds=bounds(paths.flatten()))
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
}
