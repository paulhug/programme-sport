package com.programmesport

import java.util.UUID

enum class RouteSegmentStatus { WAITING, RUNNING, READY, FAILED }
data class RouteSegmentResult(val index:Int, val from:String, val to:String,
    val status:RouteSegmentStatus=RouteSegmentStatus.WAITING, val route:RunningRoute?=null,
    val error:String?=null, val reused:Boolean=false)

/** Sum only validated source legs. Separate geometries never acquire a made-up joining edge. */
object RouteSegments {
    fun join(request:RouteRequest, legs:List<RunningRoute>):RunningRoute {
        val required=RouteItinerary.points(request)
        require(legs.size==required.size-1 && legs.all(RouteMath::valid)) { "Des tronçons restent à valider" }
        val segments=legs.flatMap(RouteMath::segments)
        require(segments.sumOf { it.size }<=20000) { "Trek trop détaillé pour un seul tracé ; les tronçons restent consultables séparément" }
        val distance=legs.sumOf { it.distanceM }
        val gaps=legs.zipWithNext().map { (a,b)->RouteMath.distance(a.points.last(),b.points.first()) }
        val result=legs.first().copy(id=UUID.randomUUID().toString(),name=RouteItinerary.label(request),
            origin=request.origin,points=segments.flatten(),segments=segments,distanceM=distance,requestedDistanceM=null,
            durationEstimateSeconds=if(legs.all { it.durationEstimateSeconds!=null })legs.sumOf { it.durationEstimateSeconds!! } else null,
            ascentM=if(legs.all { it.ascentM!=null })legs.sumOf { it.ascentM!! } else null,
            trailShare=if(legs.all { it.trailShare!=null })legs.sumOf { it.trailShare!!*it.distanceM }/distance else null,
            elevationProfile=if(legs.size==1)legs.single().elevationProfile else emptyList(),
            elevationSegments=legs.map { it.elevationProfile },
            shape=request.shape,waypoints=request.waypoints,outAndBack=request.shape==RouteShape.OUT_AND_BACK,
            closed=RouteMath.distance(segments.first().first(),segments.last().last())<=30 && gaps.all { it<=10 },
            source=legs.map { it.source }.distinct().joinToString(" / "),
            sourceVersion=legs.mapNotNull { it.sourceVersion }.distinct().joinToString(" / ").ifBlank { null },
            computedAt=legs.maxOf { it.computedAt },terrain=legs.flatMap { it.terrain },
            repeatedDistanceM=legs.mapNotNull { it.repeatedDistanceM }.sum(),
            notes=buildList {
                val durations = if (legs.all { it.durationEstimateSeconds != null }) " Durées additionnées à partir de leurs tracés."
                else " Durées non additionnées : au moins un tronçon n'en a pas."
                add("${legs.size} tronçons validés dans l’ordre. Distances additionnées à partir de leurs tracés.$durations")
                gaps.forEachIndexed { i,gap->if(gap>10)add("Étape ${i+1} : ${gap.toInt()} m séparent les accès calculés. Aucune liaison n’est dessinée ni comptée ; vérifiez le passage sur place.") }
                legs.flatMap { it.notes }.distinct().forEach(::add)
            })
        require(RouteMath.valid(result)) { "Le trek assemblé dépasse les limites ; consultez les tronçons séparément" }
        return result
    }
}
