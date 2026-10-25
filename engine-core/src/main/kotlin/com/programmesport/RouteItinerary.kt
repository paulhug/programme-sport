package com.programmesport

import kotlin.math.*

/** Requested stops are never treated as routable straight lines. Only service geometry is kept. */
object RouteItinerary {
    fun points(request:RouteRequest):List<GeoPoint> {
        require(request.origin.valid()) { "Départ invalide" }
        require(request.venue==null) { "Le terrain d’entraînement possède son propre accès" }
        require(request.shape!=RouteShape.GENERATED_LOOP) { "Choisissez un parcours par étapes" }
        val stops=request.waypoints
        require(stops.size in 1..16 && stops.all { it.id.isNotBlank() && it.id.length<=100 && it.label.length<=240 && it.point.valid() } && stops.map { it.id }.distinct().size==stops.size) {
            "Ajoutez une destination et au maximum seize étapes valides"
        }
        require(request.shape!=RouteShape.POINT_TO_POINT || stops.size==1) { "Le mode A → B accepte une arrivée ; choisissez Trek pour plusieurs étapes" }
        val outward=listOf(request.origin)+stops.map { it.point }
        val result=when(request.shape) {
            RouteShape.CIRCUIT->if(RouteMath.distance(outward.last(),request.origin)<5)outward else outward+request.origin
            RouteShape.OUT_AND_BACK->outward+outward.dropLast(1).reversed()
            else->outward
        }
        require(result.size<=17) { "Ce circuit accepte quinze étapes, ou huit pour un aller-retour" }
        require(result.zipWithNext().all { RouteMath.distance(it.first,it.second)>=5 }) { "Deux étapes successives sont confondues ; retirez le doublon" }
        require(result.zipWithNext().sumOf { RouteMath.distance(it.first,it.second) }<=RouteMath.maxCalculatedDistanceM(request.travel)) {
            "Étapes trop éloignées pour un seul calcul ; préparez plusieurs sorties"
        }
        return result
    }
    fun label(request:RouteRequest)=when {
        request.venue!=null->"Accès au terrain · aller-retour"
        request.shape==RouteShape.ORDERED->"Trek multiétapes"
        request.shape==RouteShape.POINT_TO_POINT->"Parcours A → B"
        request.shape==RouteShape.CIRCUIT->"Circuit par étapes"
        request.shape==RouteShape.OUT_AND_BACK->"Aller-retour par étapes"
        else->"Boucle proposée"
    }
    fun target(request:RouteRequest)=if(request.venue!=null || request.shape!=RouteShape.GENERATED_LOOP)null else RouteMath.target(request)
    fun validateGeometry(geometry:List<GeoPoint>,request:RouteRequest) {
        val required=when {
            request.venue!=null->listOf(request.origin,request.venue!!,request.origin)
            request.shape!=RouteShape.GENERATED_LOOP->points(request)
            else->listOf(request.origin,request.origin)
        }
        // Le géocodeur peut renvoyer le centre d'un lieu alors que le graphe piéton ne peut
        // terminer que sur un chemin. Pour un itinéraire explicite, accepter un recalage borné
        // et le signaler ensuite ; ne jamais fabriquer une liaison droite à travers le terrain.
        val explicitItinerary=request.shape!=RouteShape.GENERATED_LOOP && request.venue==null
        val startTolerance=if(explicitItinerary)250 else 100
        val destinationTolerance=if(explicitItinerary)350 else 100
        val waypointTolerance=if(explicitItinerary)250 else 120
        require(RouteMath.distance(geometry.first(),required.first())<=startTolerance &&
            RouteMath.distance(geometry.last(),required.last())<=destinationTolerance) {
            "Le réseau piéton ne rejoint pas assez près le départ ou l’arrivée demandés"
        }
        if(RouteMath.distance(required.first(),required.last())<5) require(RouteMath.distance(geometry.first(),geometry.last())<=30) {
            "Le circuit reçu n’est pas fermé au départ demandé"
        }
        // Check stops in requested order along the received geometry, including repeated stops.
        var earliest=0.0
        required.drop(1).dropLast(1).forEach { point->
            var nearest=Double.POSITIVE_INFINITY;var position=-1.0
            geometry.zipWithNext().forEachIndexed { i,(a,b)->
                val (distance,fraction)=segmentDistance(point,a,b)
                val at=i+fraction
                if(at>=earliest && distance<nearest) { nearest=distance;position=at }
            }
            require(nearest<=waypointTolerance) { "Une étape obligatoire n’est pas desservie assez près dans l’ordre demandé" }
            earliest=position
        }
    }
    fun endpointNotes(geometry:List<GeoPoint>,request:RouteRequest):List<String> {
        if(request.shape !in setOf(RouteShape.ORDERED,RouteShape.POINT_TO_POINT))return emptyList()
        val gap=RouteMath.distance(geometry.last(),points(request).last())
        return if(gap>10)listOf("L’accès calculé s’arrête à ${gap.roundToInt()} m du point recherché. Le centre d’un lieu (village, lac, sommet…) n’est pas forcément sur le réseau ; aucune liaison à travers le terrain n’est ajoutée. Vérifiez le dernier tronçon sur la carte.") else emptyList()
    }
    /** Short-segment projection, only for validation/coverage, never a graph connection. */
    fun segmentDistance(p:GeoPoint,a:GeoPoint,b:GeoPoint):Pair<Double,Double> {
        val scale=cos(Math.toRadians(p.lat));val ax=(a.lon-p.lon)*scale;val ay=a.lat-p.lat
        val dx=(b.lon-a.lon)*scale;val dy=b.lat-a.lat;val sq=dx*dx+dy*dy
        val f=if(sq==0.0)0.0 else (-(ax*dx+ay*dy)/sq).coerceIn(0.0,1.0)
        return RouteMath.distance(p,GeoPoint(a.lat+(b.lat-a.lat)*f,a.lon+(b.lon-a.lon)*f)) to f
    }
}

data class RouteQualityResult(val repeatedM:Double,val unjustifiedSpurM:Double,val notes:List<String>)
object RouteQuality {
    /** Match repeated source vertices; geometric intersections never create a navigable edge. */
    fun inspect(points:List<GeoPoint>,request:RouteRequest):RouteQualityResult {
        fun key(p:GeoPoint)="${(p.lat*1e6).roundToLong()}:${(p.lon*1e6).roundToLong()}"
        val keys=points.map(::key);val seen=mutableSetOf<String>();var repeated=0.0;var spur=0.0
        points.zipWithNext().forEachIndexed { i,(a,b)->
            val edge=listOf(keys[i],keys[i+1]).sorted().joinToString("/")
            if(!seen.add(edge))repeated+=RouteMath.distance(a,b)
        }
        val deliberate=request.shape==RouteShape.OUT_AND_BACK || request.venue!=null
        // IGN pédestre renvoie parfois le même chemin aller/retour avec quelques mètres de
        // jitter. BRouter vélo, lui, peut avoir deux branches parallèles proches sans qu'elles
        // soient le même tronçon : conserver pour le vélo l'égalité historique des sommets tant
        // qu'on n'exploite pas un identifiant d'arête fournisseur fiable.
        fun sameCorridor(a:Int,b:Int)=if(request.travel==TravelMode.BIKE)keys[a]==keys[b]
            else RouteMath.distance(points[a],points[b])<=20
        var comparisons=0
        if(!deliberate)for(tip in 1 until points.lastIndex) {
            if(!sameCorridor(tip-1,tip+1))continue
            var n=1;var length=0.0
            while(tip-n>=0 && tip+n<points.size && sameCorridor(tip-n,tip+n)) {
                require(++comparisons<=200000) { "Trop de retracements pour valider ce parcours ; proposition écartée" }
                length+=RouteMath.distance(points[tip-n],points[tip-n+1]);n++
            }
            // A mandatory destination at the end of a dead-end is a justified detour.
            if(request.waypoints.none { RouteMath.distance(it.point,points[tip])<=120 })spur=maxOf(spur,length*2)
        }
        val length=points.zipWithNext().sumOf { RouteMath.distance(it.first,it.second) }
        val notes=buildList {
            if(repeated>30)add("${repeated.roundToInt()} m de segments parcourus à nouveau${if(deliberate)" pour l’aller-retour demandé" else " ; vérifiez les accès communs et les étapes"}.")
        }
        // A generated loop's intermediate points are search seeds, not stops the person chose.
        // BRouter reaches them and comes back: a real 5 km Paris loop measured on 2026-10-25
        // had a 558 m spur. That is still a loop. An out-and-back that is the route itself stays rejected.
        val spurLimit = if (request.shape == RouteShape.GENERATED_LOOP) maxOf(250.0, length * .15) else maxOf(60.0, length * .015)
        require(spur<=spurLimit) { "Branche suivie d’un demi-tour sans étape obligatoire : proposition écartée" }
        require(request.shape!=RouteShape.GENERATED_LOOP || deliberate || repeated<=length*.30) {
            "Trop de doubles passages pour une boucle : proposition écartée"
        }
        return RouteQualityResult(repeated,spur,notes)
    }
}
