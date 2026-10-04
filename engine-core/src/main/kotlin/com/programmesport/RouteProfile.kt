package com.programmesport

/** Grades between measured/cartographic samples, never a guarantee of maximum terrain slope. */
object RouteProfile {
    data class Slopes(val uphillPercent:Double?,val downhillPercent:Double?,val coveredM:Double,val pairs:Int)
    fun slopes(points:List<GeoPoint>):Slopes {
        require(points.size<=20000 && points.all {it.valid()})
        val grades=points.zipWithNext().mapNotNull { (a,b)->
            val az=a.elevation ?: return@mapNotNull null;val bz=b.elevation ?: return@mapNotNull null
            val distance=RouteMath.distance(a,b)
            if(distance<20 || distance>2000)return@mapNotNull null
            distance to (100*(bz-az)/distance)
        }
        return Slopes(grades.map {it.second}.filter {it>0}.maxOrNull(),grades.map {it.second}.filter {it<0}.minOrNull(),grades.sumOf {it.first},grades.size)
    }
}
