package com.programmesport

import java.net.URLEncoder
import java.math.BigDecimal
import java.util.Locale
import java.util.UUID
import kotlin.math.*
import kotlinx.serialization.json.*

/** Geometry and strict wire decoding. Never constructs a routable line from straight waypoints. */
object RouteMath {
    const val EARTH_M = 6371008.8

    fun maxTargetDistanceM(travel: TravelMode) =
        if (travel == TravelMode.BIKE) 200000.0 else 50000.0

    // Keep a margin for network detours so the next request can correct the measured distance.
    fun maxCalculatedDistanceM(travel: TravelMode) = maxTargetDistanceM(travel) * 2

    fun maxTargetDurationSeconds(travel: TravelMode) =
        if (travel == TravelMode.BIKE) 86400 else 21600

    fun distance(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h =
            sin(dLat / 2).pow(2) +
                cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun destination(origin: GeoPoint, metres: Double, bearing: Double): GeoPoint {
        val d = metres / EARTH_M
        val t = Math.toRadians(bearing)
        val lat = Math.toRadians(origin.lat)
        val lon = Math.toRadians(origin.lon)
        val outLat = asin(sin(lat) * cos(d) + cos(lat) * sin(d) * cos(t))
        val outLon = lon + atan2(sin(t) * sin(d) * cos(lat), cos(d) - sin(lat) * sin(outLat))
        return GeoPoint(Math.toDegrees(outLat), ((Math.toDegrees(outLon) + 540) % 360) - 180)
    }

    fun target(request: RouteRequest): Double {
        require(request.origin.valid()) { "Point de départ invalide" }
        val pace = pace(request)
        require((request.distanceM != null) xor (request.durationSeconds != null)) {
            "Choisir une distance ou une durée"
        }
        val target =
            request.distanceM
                ?: run {
                    require(
                        request.durationSeconds!! in 60..maxTargetDurationSeconds(request.travel)
                    ) {
                        "Durée souhaitée : 1 à ${maxTargetDurationSeconds(request.travel) / 60} minutes"
                    }
                    require(pace != null) {
                        "Une durée nécessite votre allure ou votre vitesse prévue"
                    }
                    request.durationSeconds!!.toDouble() / pace!! * 1000
                }
        require(target.isFinite() && target in 500.0..maxTargetDistanceM(request.travel)) {
            "Choisissez une boucle de 0,5 à ${number(maxTargetDistanceM(request.travel) / 1000)} km ${if (request.travel == TravelMode.BIKE) "à vélo" else "à pied"}"
        }
        require(request.desiredAscentM?.let { it.isFinite() && it in 0.0..5000.0 } != false)
        return target
    }

    fun pace(request: RouteRequest): Double? {
        if (request.travel == TravelMode.BIKE) {
            val speed = request.speedKmh
            require(request.paceSecondsPerKm == null) { "À vélo, renseignez une vitesse en km/h" }
            require(speed == null || speed.isFinite() && speed in 3.0..60.0) {
                "Vitesse prévue : 3 à 60 km/h"
            }
            return speed?.let { 3600 / it }
        }
        require(request.speedKmh == null) { "À pied, renseignez une allure en minutes par km" }
        val range = PaceInput.range(request.travel)
        require(request.paceSecondsPerKm == null || request.paceSecondsPerKm in range) {
            PaceInput.rangeLabel(request.travel)
        }
        return request.paceSecondsPerKm?.toDouble()
    }

    fun waypoints(
        origin: GeoPoint,
        targetM: Double,
        seed: Int,
        variant: Int,
        scale: Double = 1.0,
    ): List<GeoPoint> {
        // Triangle away from the start; routing detours are measured and corrected after the first
        // response.
        val bearing = (seed.toLong() * 47 + variant * 72).mod(360).toDouble()
        val radius = targetM / 4.4 * scale
        return listOf(
            origin,
            destination(origin, radius, bearing - 40),
            destination(origin, radius * 1.20, bearing),
            destination(origin, radius, bearing + 40),
            origin,
        )
    }

    fun query(params: Map<String, String>) =
        params.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }

    fun routeUrl(
        points: List<GeoPoint>,
        mode: RunMode,
        travel: TravelMode = TravelMode.RUN,
        constraintOverride: List<String>? = null,
        abroadOnFoot: Boolean = false,
    ): String {
        require(points.size in 2..17 && points.all { it.valid() })
        if (travel == TravelMode.BIKE) return BicycleRoutes.url(points, mode)
        if (abroadOnFoot) return BicycleRoutes.hikingUrl(points)
        fun point(p: GeoPoint) = "${p.lon},${p.lat}"
        val constraints = constraintOverride ?: footConstraints(mode, travel)
        val params =
            linkedMapOf(
                "resource" to "bdtopo-pgr",
                "start" to point(points.first()),
                "end" to point(points.last()),
                "intermediates" to
                    points.drop(1).dropLast(1).joinToString("|", transform = ::point),
                "profile" to "pedestrian",
                "optimization" to "shortest",
                "geometryFormat" to "geojson",
                "distanceUnit" to "meter",
                "timeUnit" to "second",
                "getSteps" to "true",
                "getBbox" to "true",
                "waysAttributes" to "nature|acces_pieton|name|position_par_rapport_au_sol|nature_de_la_restriction|cleabs",
            )
        if (constraints.isNotEmpty()) params["constraints"] = constraints.joinToString("|")
        // Sondage du 2026-10-25 : GetCapabilities nomme l'opération `route` sur `/route`,
        // mais cet URL répond 404 `no Route matched with those values` (le routeur HTTP, pas un
        // itinéraire). `/navigation/itineraire` répond aussi 404, y compris l'exemple documenté,
        // sans clé : l'en-tête www-authenticate est celui de Kong, pas une clé d'application.
        // Les fixtures et cet appel restent sur `/itineraire`. Le repli hiking-beta des boucles
        // est dans RouteService, uniquement pour 403 ou 404. Aucune clé n'est ajoutée.
        return "https://data.geopf.fr/navigation/itineraire?" + query(params)
    }

    /**
     * Contraintes acceptées par `bdtopo-pgr` (GetCapabilities lu le 12/10/2026, SHA `15d8b15`).
     * `nature` n'accepte que `banned`. Un `prefer` sur `nature=sentier` est rejeté (HTTP 400).
     * Marche et trail envoient `prefer` sur `importance=6` : la BD TOPO réserve cette valeur aux tronçons non carrossables.
     * Les routes ne sont pas interdites. Le service peut garder la même géométrie.
     * Ce n'est pas une garantie de sentier ni un avis de sécurité.
     * Course et vélo sur route continuent d'exclure sentier, chemin et escalier. Le vélo part vers BRouter avant cet appel.
     */
    fun footConstraints(mode: RunMode, travel: TravelMode): List<String> {
        if (travel == TravelMode.BIKE) return emptyList()
        fun ban(value: String) =
            """{"constraintType":"banned","key":"nature","operator":"=","value":"$value"}"""
        val preferNonCarriage = """{"constraintType":"prefer","key":"importance","operator":"=","value":6}"""
        return when {
            mode == RunMode.HILLS -> emptyList()
            mode == RunMode.ROAD -> listOf("sentier", "chemin", "escalier").map(::ban)
            mode == RunMode.TRAIL || travel == TravelMode.WALK -> listOf(preferNonCarriage)
            else -> emptyList()
        }
    }

    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.num(key: String) = this[key]?.jsonPrimitive?.doubleOrNull

    enum class IgnFootAsk { INFERRED, NONE, IMPORTANCE_6 }

    fun parseRoute(text: String, request: RouteRequest, at: Long, ask: IgnFootAsk = IgnFootAsk.INFERRED): RunningRoute {
        InputLimits.json(text)
        if (request.travel == TravelMode.BIKE) return BicycleRoutes.parse(text, request, at)
        require(text.length <= 4_000_000) { "Réponse cartographique trop volumineuse" }
        val obj = Codec.json.parseToJsonElement(text).jsonObject
        if (obj.str("type") == "FeatureCollection") return BicycleRoutes.parseHiking(text, request, at)
        require(obj.str("profile") == null || obj.str("profile") == "pedestrian") {
            "Le service n’a pas renvoyé un itinéraire piéton"
        }
        val geometry = obj["geometry"]?.jsonObject ?: error("Le service n’a pas renvoyé de tracé")
        require(geometry.str("type") == "LineString") {
            "Géométrie de parcours non prise en charge"
        }
        val coordinates = geometry["coordinates"]!!.jsonArray
        require(coordinates.size in 2..20000)
        val points = coordinates.map { c ->
            val v = c.jsonArray
            require(v.size >= 2)
            GeoPoint(v[1].jsonPrimitive.double, v[0].jsonPrimitive.double).also {
                require(it.valid())
            }
        }
        require(points.zipWithNext().all { distance(it.first, it.second) <= 1500 }) {
            "Tracé discontinu : ne pas utiliser ce parcours"
        }
        val length = points.zipWithNext().sumOf { distance(it.first, it.second) }
        val distanceM = obj.num("distance") ?: error("Distance du parcours absente")
        require(obj.str("distanceUnit") in setOf(null, "meter"))
        require(
            distanceM.isFinite() &&
                distanceM in 100.0..maxCalculatedDistanceM(request.travel) &&
                length > 0 &&
                abs(length - distanceM) / distanceM <= 0.15
        ) {
            "Distance incohérente avec la géométrie"
        }
        RouteItinerary.validateGeometry(points,request)
        val quality=RouteQuality.inspect(points,request)
        val steps =
            obj["portions"]?.jsonArray.orEmpty().flatMap {
                it.jsonObject["steps"]?.jsonArray.orEmpty()
            }
        require(steps.size<=20000) { "Trop de tronçons dans la réponse cartographique" }
        val terrain=mutableListOf<RouteTerrain>()
        var known = 0.0
        var trails = 0.0
        steps.forEach { step ->
            val v = step.jsonObject
            val attrs = v["attributes"] as? JsonObject ?: JsonObject(emptyMap())
            val nature = attrs.str("nature")?.trim()?.takeIf {it.isNotEmpty()}?.lowercase(Locale.ROOT)?.replace(' ', '_')
            val access = attrs.str("acces_pieton")?.lowercase(Locale.ROOT).orEmpty()
            require(
                !access.contains("interdit") &&
                    !access.contains("impossible") &&
                    !access.contains("restreint") &&
                    !access.contains("priv")
            ) {
                "Un tronçon n’est pas annoncé librement accessible aux piétons"
            }
            require(nature !in setOf("bac_ou_liaison_maritime", "type_autoroutier")) {
                "Un tronçon est incompatible avec une sortie de course"
            }
            val d = v.num("distance") ?: 0.0
            if (d.isFinite() && d > 0) {
                terrain+=RouteTerrain(nature ?: "Nature non renseignée",d,access.takeIf { it.isNotBlank() })
                if (nature != null) known += d
                if (nature != null && RouteNetworkRank.wayClass(nature) == RouteNetworkRank.WayClass.FOOT)
                    trails += d
            }
        }
        val target = RouteItinerary.target(request)
        val ratio = if (known >= distanceM * .8) (trails / known).coerceIn(0.0, 1.0) else null
        val route = RunningRoute(
            UUID.randomUUID().toString(),
            RouteItinerary.label(request),
            request.origin,
            points,
            distanceM,
            target,
            pace(request)?.let { (distanceM / 1000 * it).roundToInt() },
            trailShare = ratio,
            mode = request.mode,
            outAndBack = request.venue != null || request.shape==RouteShape.OUT_AND_BACK,
            closed=distance(points.first(),points.last())<=30,
            shape=request.shape,waypoints=request.waypoints,terrain=terrain, repeatedDistanceM=quality.repeatedM,
            sourceVersion = obj.str("resourceVersion"),
            computedAt = at,
            travel = request.travel,
            notes =
                buildList {
                    addAll(quality.notes)
                    addAll(RouteItinerary.endpointNotes(points,request))
                    add("Nature de voie renseignée sur ${number(minOf(known,distanceM)/1000)} km sur ${number(distanceM/1000)} km ; nature de voie et revêtement sont des informations différentes.")
                    if(known<distanceM)add("Nature de voie partiellement inconnue ; aucune garantie de sécurité ou d’ouverture.")
                    if (distance(points.first(), request.origin) > 10)
                        add(
                            "Départ recalé de ${distance(points.first(),request.origin).roundToInt()} m sur le réseau piéton."
                        )
                    if (target != null && abs(target - distanceM) / target > .10)
                        add("La distance souhaitée n’a pas été atteinte à 10 % près.")
                    if (request.mode == RunMode.TRAIL && (ratio == null || ratio < .5))
                        add("La majorité de chemins souhaitée n’est pas confirmée pour ce tracé.")
                    val roadM = terrain.filter { RouteNetworkRank.wayClass(it.nature) == RouteNetworkRank.WayClass.CARRIAGE }.sumOf { it.distanceM }
                    val gravelM = terrain.filter { RouteNetworkRank.wayClass(it.nature) == RouteNetworkRank.WayClass.GRAVEL }.sumOf { it.distanceM }
                    if (roadM > 0) add("${number(roadM / 1000)} km de voirie routière identifiée ; trottoirs, accotements, trafic et visibilité non évalués.")
                    if (gravelM > 0) add("${number(gravelM / 1000)} km de route empierrée : ni sentier ni chemin. Accès et revêtement non détaillés par cette ligne.")
                    val prefersFoot = when (ask) {
                        IgnFootAsk.NONE -> false
                        IgnFootAsk.IMPORTANCE_6 -> true
                        IgnFootAsk.INFERRED -> request.mode != RunMode.HILLS && (request.mode == RunMode.TRAIL || (request.travel == TravelMode.WALK && request.mode != RunMode.ROAD))
                    }
                    if (prefersFoot)
                        add("Préférence demandée : importance 6 (BD TOPO, tronçons non carrossables). Les routes ne sont pas exclues. Le service peut renvoyer la même route ; ce n'est pas une appréciation de sécurité.")
                    add("Difficulté technique des sentiers non évaluée par cette source ; balisage, ouverture et praticabilité ne sont pas garantis.")
                },
        )
        return RouteDuration.apply(route, request)
    }

    fun parsePlaces(text: String): List<PlaceResult> {
        InputLimits.json(text, 2_000_000)
        return Codec.json
            .parseToJsonElement(text)
            .jsonObject["features"]
            ?.jsonArray
            .orEmpty()
            .take(15)
            .mapNotNull { f ->
                runCatching {
                    val obj = f.jsonObject
                    val props = obj["properties"]!!.jsonObject
                    val geom = obj["geometry"]!!.jsonObject
                    require(geom.str("type") == "Point")
                    val c = geom["coordinates"]!!.jsonArray
                    val point = GeoPoint(c[1].jsonPrimitive.double, c[0].jsonPrimitive.double)
                    require(point.valid())
                    fun textValue(key: String): String? = when (val value = props[key]) {
                        is JsonPrimitive -> value.contentOrNull
                        is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.firstOrNull()
                        else -> null
                    }?.takeIf { it.isNotBlank() }?.take(240)
                    PlaceResult(
                        textValue("label") ?: textValue("name") ?: textValue("toponym") ?: "Point cartographique",
                        point,
                        textValue("city"),
                        props.str("_type"),
                        categories = when (val value = props["category"]) {
                            is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.take(80)?.takeIf { name -> name.isNotEmpty() } }.take(12)
                            is JsonPrimitive -> listOfNotNull(value.contentOrNull?.trim()?.take(80)?.takeIf { it.isNotEmpty() })
                            else -> emptyList()
                        },
                        ignType = textValue("type"),
                    )
                }
                    .getOrNull()
            }
    }

    fun valid(r: RunningRoute) =
        r.id.isNotBlank() &&
            r.origin.valid() &&
            r.points.size in 2..20000 &&
            r.points.all { it.valid() } &&
            (r.segments.isEmpty() ||
                (r.segments.size <= 20000 &&
                    r.segments.all { it.isNotEmpty() } &&
                    r.segments.flatten() == r.points)) &&
            r.distanceM.isFinite() &&
            r.distanceM in
                (if (r.imported) 1.0..1000000.0 else 100.0..maxCalculatedDistanceM(r.travel)) &&
            (r.ascentM?.let { it.isFinite() && it >= 0 } != false) &&
            (r.trailShare?.let { it.isFinite() && it in 0.0..1.0 } != false) &&
            (r.durationEstimateSeconds?.let { it > 0 } != false) &&
            r.elevationSegments.size <= 16 && r.elevationSegments.all { segment ->
                segment.size <= 180 && segment.all { it.valid() && it.elevation != null } } &&
            r.elevationProfile.size <= 180 &&
            r.elevationProfile.all { it.valid() && it.elevation != null } &&
            r.waypoints.size<=16 && r.waypoints.all { it.id.isNotBlank() && it.id.length<=100 && it.label.length<=240 && it.point.valid() } &&
            r.waypoints.map { it.id }.distinct().size==r.waypoints.size &&
            r.terrain.size<=20000 && r.terrain.all { it.nature.length<=160 && it.distanceM.isFinite() && it.distanceM>=0 && (it.access?.length ?: 0)<=240 && listOf(it.surface,it.smoothness,it.hikingGrade,it.mtbGrade,it.bridge,it.ford,it.barrier).all { s->(s?.length ?: 0)<=120 } } &&
            (r.repeatedDistanceM?.let { it.isFinite() && it>=0 && it<=r.distanceM*1.15 } != false)

    fun segments(route: RunningRoute): List<List<GeoPoint>> =
        route.segments.ifEmpty { listOf(route.points) }

    fun sampled(points: List<GeoPoint>, max: Int = 180): List<GeoPoint> =
        if (points.size <= max) points
        else
            (0 until max).map {
                points[(it.toDouble() * (points.size - 1) / (max - 1)).roundToInt()]
            }

    fun parseElevation(text: String, points: List<GeoPoint>): List<GeoPoint>? {
        InputLimits.json(text)
        val elevations =
            Codec.json.parseToJsonElement(text).jsonObject["elevations"]?.jsonArray ?: return null
        if (elevations.size != points.size) return null
        return elevations.mapIndexed { index, e ->
            val z = if (e is JsonPrimitive) e.doubleOrNull else e.jsonObject.num("z")
            if (z == null || !z.isFinite() || z !in -500.0..9000.0) return null
            points[index].copy(elevation = z)
        }
    }

    /**
     * Même réponse IGN, en conservant les trous. Une valeur absente, non finie ou hors plage
     * reste nulle : elle n'est ni remplacée ni interpolée. Un tableau de mauvaise taille est inexploitable.
     */
    fun parseSourcedElevations(text: String, count: Int): List<Double?>? {
        InputLimits.json(text)
        val elevations = Codec.json.parseToJsonElement(text).jsonObject["elevations"]?.jsonArray ?: return null
        if (elevations.size != count || count < 0) return null
        return elevations.map { element ->
            val z = when (element) {
                is JsonNull -> null
                is JsonPrimitive -> element.doubleOrNull
                is JsonObject -> element.num("z")
                else -> null
            }
            if (z == null || !z.isFinite() || z !in -500.0..9000.0) null else z
        }
    }

    fun ascent(points: List<GeoPoint>): Double? {
        if (points.size < 2 || points.any { it.elevation == null }) return null
        // 3 m hysteresis limits accumulation of elevation raster noise; it is still an estimate.
        var anchor = points.first().elevation!!
        var gain = 0.0
        points.drop(1).forEach { p ->
            val z = p.elevation!!
            if (z - anchor >= 3) {
                gain += z - anchor
                anchor = z
            } else if (anchor - z >= 3) anchor = z
        }
        return gain
    }

    fun gpx(route: RunningRoute): String {
        require(valid(route))
        // GPX uses xsd:decimal: Double.toString may emit an exponent near the equator
        // or Greenwich. Preserve the value without rounding it to a fixed precision.
        fun decimal(value: Double) = BigDecimal.valueOf(value).toPlainString()
        fun xml(s: String) =
            buildString {
                s.codePoints().forEach { cp ->
                    if (cp == 9 || cp == 10 || cp == 13 || cp in 0x20..0xd7ff ||
                        cp in 0xe000..0xfffd || cp in 0x10000..0x10ffff) appendCodePoint(cp)
                }
            }.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
        fun coordinates(point: GeoPoint) = "lat=\"${decimal(point.lat)}\" lon=\"${decimal(point.lon)}\""
        fun elevation(point: GeoPoint) = point.elevation?.let { "<ele>${decimal(it)}</ele>" } ?: ""
        return """<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="Programme Sport" xmlns="http://www.topografix.com/GPX/1/1"><metadata><desc>Parcours prévu, non réalisé. ${xml(route.source)}</desc></metadata>""" +
            route.waypoints.joinToString("") {
                "<wpt ${coordinates(it.point)}>${elevation(it.point)}<name>${xml(it.label)}</name></wpt>"
            } + "<trk><name>${xml(route.name)}</name>" +
            segments(route).joinToString("") { segment ->
                "<trkseg>" +
                    segment.joinToString("") {
                        "<trkpt ${coordinates(it)}>${elevation(it)}</trkpt>"
                    } +
                    "</trkseg>"
            } +
            "</trk></gpx>"
    }
}
