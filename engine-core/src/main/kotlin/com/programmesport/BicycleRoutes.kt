package com.programmesport

import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.json.*

/** Explicit bicycle profiles; never substitute IGN pedestrian or car geometry. */
object BicycleRoutes {
    fun profile(mode: RunMode) = if (mode == RunMode.ROAD) "fastbike-verylowtraffic" else "trekking"

    /**
     * Marche hors de France. Le profil public nommé hiking a répondu HTTP 500 vide le 2026-10-20.
     * hiking-beta est le profil qui a répondu, et le nom de la réponse doit le confirmer.
     * L'altitude du profil n'est pas recopiée : ce n'est pas le relief du corridor.
     */
    const val HIKING_PROFILE = "hiking-beta"

    fun hikingUrl(points: List<GeoPoint>, alternativeIndex: Int = 0, nogos: String? = null): String {
        require(alternativeIndex in 0..3)
        val params = linkedMapOf(
            "lonlats" to points.joinToString("|") { "${it.lon},${it.lat}" },
            "profile" to HIKING_PROFILE,
            "alternativeidx" to alternativeIndex.toString(),
            "format" to "geojson",
            "profile:allow_ferries" to "0",
        )
        if (!nogos.isNullOrEmpty()) params["nogos"] = nogos
        return "https://brouter.de/brouter?" + RouteMath.query(params)
    }

    fun url(points: List<GeoPoint>, mode: RunMode, alternativeIndex: Int = 0, nogos: String? = null): String {
        require(alternativeIndex in 0..3)
        val params = linkedMapOf(
            "lonlats" to points.joinToString("|") { "${it.lon},${it.lat}" },
            "profile" to profile(mode),
            "alternativeidx" to alternativeIndex.toString(),
            "format" to "geojson",
            "profile:allow_steps" to "0",
            "profile:allow_ferries" to "0",
            "profile:allow_motorways" to "0",
            "profile:add_beeline" to "0",
        )
        if (!nogos.isNullOrEmpty()) params["nogos"] = nogos
        return "https://brouter.de/brouter?" + RouteMath.query(params)
    }

    fun parse(text: String, request: RouteRequest, at: Long): RunningRoute {
        InputLimits.json(text)
        require(request.travel == TravelMode.BIKE)
        fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull
        val root = Codec.json.parseToJsonElement(text).jsonObject
        require(root.str("type") == "FeatureCollection") {
            "Le service vélo n’a pas renvoyé un tracé exploitable"
        }
        val features = root["features"]!!.jsonArray
        require(features.size == 1)
        val f = features.single().jsonObject
        val props = f["properties"]!!.jsonObject
        require(
            props.str("creator")?.startsWith("BRouter-") == true &&
                props.str("name")?.startsWith("brouter_${profile(request.mode)}_") == true
        ) {
            "Le service n’a pas confirmé le profil vélo demandé"
        }
        val geom = f["geometry"]!!.jsonObject
        require(geom.str("type") == "LineString")
        val coords = geom["coordinates"]!!.jsonArray
        require(coords.size in 2..20000)
        val points = coords.map {
            val c = it.jsonArray
            require(c.size in 2..3)
            GeoPoint(
                    c[1].jsonPrimitive.double,
                    c[0].jsonPrimitive.double,
                    c.getOrNull(2)?.jsonPrimitive?.doubleOrNull?.takeIf { z ->
                        z.isFinite() && z in -500.0..9000.0
                    },
                )
                .also { p -> require(p.valid()) }
        }
        require(points.zipWithNext().all { RouteMath.distance(it.first, it.second) <= 1500 }) {
            "Tracé vélo discontinu"
        }
        val measured = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
        val metres = props.str("track-length")?.toDoubleOrNull() ?: error("Distance vélo absente")
        require(
            metres.isFinite() &&
                metres in 100.0..RouteMath.maxCalculatedDistanceM(request.travel) &&
                abs(measured - metres) / metres <= .15
        ) {
            "Distance vélo incohérente avec le tracé"
        }
        RouteItinerary.validateGeometry(points,request)
        val quality=RouteQuality.inspect(points,request)
        val messages = props["messages"]?.jsonArray ?: error("Informations de réseau vélo absentes")
        require(messages.size in 2..20001)
        val headings = messages.first().jsonArray.map { it.jsonPrimitive.content }
        val tagsIndex = headings.indexOf("WayTags")
        require(tagsIndex >= 0)
        val distanceIndex=headings.indexOf("Distance");val nodeIndex=headings.indexOf("NodeTags")
        val terrain=mutableListOf<RouteTerrain>()
        var bicycleBan = false
        var bicycleBanM = 0.0
        messages.drop(1).forEach { row ->
            val tags =
                row.jsonArray
                    .getOrNull(tagsIndex)
                    ?.jsonPrimitive
                    ?.content
                    .orEmpty()
                    .split(' ')
                    .mapNotNull {
                        val parts = it.split('=', limit = 2)
                        if (parts.size == 2) parts[0] to parts[1] else null
                    }
                    .toMap()
            val nodes=row.jsonArray.getOrNull(nodeIndex)?.jsonPrimitive?.content.orEmpty().split(' ').mapNotNull {
                val pair=it.split('=',limit=2);if(pair.size==2)pair[0] to pair[1] else null
            }.toMap()
            val length=row.jsonArray.getOrNull(distanceIndex)?.jsonPrimitive?.content?.toDoubleOrNull()
            val banned = bicycleBanned(tags, nodes)
            if (banned) {
                bicycleBan = true
                if (length != null && length.isFinite() && length > 0) bicycleBanM += length
            }
            if(length!=null && length.isFinite() && length in 0.0..metres && !banned) {
                fun tag(k:String)=(tags[k] ?: nodes[k])?.take(120)
                terrain+=RouteTerrain(tags["highway"]?.take(160) ?: "Nature non renseignée",length,
                    tag("bicycle") ?: tag("access"),tag("surface"),tag("smoothness"),tag("sac_scale"),tag("mtb:scale"),tag("bridge"),tag("ford"),tag("barrier"))
            }
            val nodeAllowed=nodes["bicycle"] in setOf("yes","designated","official","permissive")
            require(nodeAllowed || (nodes["access"] !in setOf("no","private") && nodes["vehicle"] !in setOf("no","private"))) {
                "Un passage comporte une interdiction vélo explicite ; essayez un autre itinéraire"
            }
            val bicycleAllowed =
                tags["bicycle"] in setOf("yes", "designated", "official", "permissive")
            require(
                tags["highway"] !in setOf("motorway", "motorway_link", "steps") &&
                    tags["route"] != "ferry" &&
                    (bicycleAllowed ||
                        (tags["vehicle"] !in setOf("private", "no") &&
                            tags["access"] !in setOf("private", "no")))
            ) {
                "Un tronçon n’est pas compatible avec ce parcours vélo ; essayez une autre boucle"
            }
        }
        if (bicycleBan) {
            val metresBanned = bicycleBanM.roundToInt()
            throw IllegalArgumentException(
                if (metresBanned > 0)
                    "Le service a calculé ce tracé, mais $metresBanned m sont annoncés interdits au vélo (étiquette bicycle). Il n'est pas présenté. Aucun autre tracé n'est inventé."
                else
                    "Un tronçon n’est pas compatible avec ce parcours vélo ; essayez une autre boucle",
            )
        }
        val terrainComplete=terrain.isNotEmpty() && kotlin.math.abs(terrain.sumOf {it.distanceM}-metres)<=maxOf(30.0,metres*.03)
        val target = RouteItinerary.target(request)
        val elevation =
            if (points.all { it.elevation != null }) RouteMath.sampled(points) else emptyList()
        return RunningRoute(
                id = UUID.randomUUID().toString(),
                name = RouteItinerary.label(request)+" · vélo",
                origin = request.origin,
                points = points,
                distanceM = metres,
                requestedDistanceM = target,
                durationEstimateSeconds =
                    RouteMath.pace(request)?.let { (metres / 1000 * it).roundToInt() },
                ascentM = RouteMath.ascent(points),
                mode = request.mode,
                travel = TravelMode.BIKE,
                closed=RouteMath.distance(points.first(),points.last())<=30,
                outAndBack=request.shape==RouteShape.OUT_AND_BACK,
                shape=request.shape,waypoints=request.waypoints,repeatedDistanceM=quality.repeatedM,
                terrain=if(terrainComplete)terrain else emptyList(),
                computedAt = at,
                source = "BRouter · © contributeurs OpenStreetMap (ODbL)",
                sourceVersion = props.str("creator"),
                elevationProfile = elevation,
                notes =
                    buildList {
                        addAll(quality.notes)
                        if(!terrainComplete)add("Répartition des surfaces non publiée : distances des attributs absentes ou incohérentes avec le tracé.")
                        if (points.any { it.elevation != null })
                            add("L'altitude des points vient du profil de routage, pas du relief IGN. Ce n'est pas un dénivelé de corridor.")
                        addAll(RouteItinerary.endpointNotes(points,request))
                        add(
                            "Profil vélo ${if (request.mode == RunMode.ROAD) "route à trafic réduit" else "balade / chemins roulants"}. Vérifier la signalisation et le revêtement sur place ; des portions restent partagées avec les véhicules."
                        )
                        if (target != null && abs(target - metres) / target > .10)
                            add("La distance souhaitée n’a pas été atteinte à 10 % près.")
                        val offset = RouteMath.distance(points.first(), request.origin)
                        if (offset > 10)
                            add("Départ recalé de ${offset.roundToInt()} m sur le réseau vélo.")
                        if (request.mode == RunMode.TRAIL)
                            add(
                                "Chemins roulants : ce profil n’évalue pas la difficulté technique d’un sentier VTT."
                            )
                    },
            )
            .also { require(RouteMath.valid(it)) }
    }

    fun parseHiking(text: String, request: RouteRequest, at: Long): RunningRoute {
        InputLimits.json(text)
        require(request.travel != TravelMode.BIKE)
        fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull
        val root = Codec.json.parseToJsonElement(text).jsonObject
        require(root.str("type") == "FeatureCollection") { "Le service de marche n'a pas renvoyé un tracé exploitable" }
        val features = root["features"]!!.jsonArray
        require(features.size == 1)
        val feature = features.single().jsonObject
        val props = feature["properties"]!!.jsonObject
        require(props.str("creator")?.startsWith("BRouter-") == true && props.str("name")?.startsWith("brouter_${HIKING_PROFILE}_") == true) {
            "Le service n'a pas confirmé le profil de marche demandé"
        }
        val geom = feature["geometry"]!!.jsonObject
        require(geom.str("type") == "LineString")
        val coords = geom["coordinates"]!!.jsonArray
        require(coords.size in 2..20000)
        val points = coords.map { item ->
            val c = item.jsonArray
            require(c.size in 2..3)
            GeoPoint(c[1].jsonPrimitive.double, c[0].jsonPrimitive.double).also { require(it.valid()) }
        }
        require(points.zipWithNext().all { RouteMath.distance(it.first, it.second) <= 1500 }) { "Tracé de marche discontinu" }
        val measured = points.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) }
        val metres = props.str("track-length")?.toDoubleOrNull() ?: error("Distance de marche absente")
        require(metres.isFinite() && metres in 100.0..RouteMath.maxCalculatedDistanceM(request.travel) && abs(measured - metres) / metres <= .15) {
            "Distance de marche incohérente avec le tracé"
        }
        RouteItinerary.validateGeometry(points, request)
        val quality = RouteQuality.inspect(points, request)
        val messages = props["messages"]?.jsonArray ?: error("Informations de réseau de marche absentes")
        require(messages.size in 2..20001)
        val headings = messages.first().jsonArray.map { it.jsonPrimitive.content }
        val tagsIndex = headings.indexOf("WayTags")
        val distanceIndex = headings.indexOf("Distance")
        val nodeIndex = headings.indexOf("NodeTags")
        require(tagsIndex >= 0 && nodeIndex >= 0)
        val terrain = mutableListOf<RouteTerrain>()
        var footBan = false
        var footBanM = 0.0
        var privateFootM = 0.0
        messages.drop(1).forEach { row ->
            val cells = row.jsonArray
            fun bag(index: Int) = cells.getOrNull(index)?.jsonPrimitive?.content.orEmpty().split(' ').mapNotNull {
                val pair = it.split('=', limit = 2)
                if (pair.size == 2) pair[0] to pair[1] else null
            }.toMap()
            val tags = bag(tagsIndex)
            val nodes = bag(nodeIndex)
            fun allowed(attributes: Map<String, String>) = footAllowed(attributes)
            // A public way does not override a separately forbidden gate/node.
            require(tags["highway"] !in setOf("motorway", "motorway_link") && tags["route"] != "ferry") {
                "Un tronçon n'est pas annoncé accessible à pied"
            }
            val length = cells.getOrNull(distanceIndex)?.jsonPrimitive?.content?.toDoubleOrNull()
            if (!allowed(tags) || !allowed(nodes)) {
                footBan = true
                if (length != null && length.isFinite() && length > 0) footBanM += length
                return@forEach
            }
            if (tags["access"] == "private" &&
                tags["foot"] in setOf("yes", "designated", "official", "permissive") &&
                length != null && length.isFinite() && length > 0
            ) privateFootM += length
            if (length != null && length.isFinite() && length in 0.0..metres) {
                fun tag(key: String) = (tags[key] ?: nodes[key])?.take(120)
                terrain += RouteTerrain(tags["highway"]?.take(160) ?: "Nature non renseignée", length,
                    tag("foot") ?: tag("access"), tag("surface"), tag("smoothness"), tag("sac_scale"),
                    tag("mtb:scale"), tag("bridge"), tag("ford"), tag("barrier"))
            }
        }
        if (footBan) {
            val metresBanned = footBanM.roundToInt()
            throw IllegalArgumentException(
                if (metresBanned > 0)
                    "Le service a calculé ce tracé, mais $metresBanned m sont annoncés interdits à pied (étiquette foot). Il n'est pas présenté. Aucun autre tracé n'est inventé."
                else
                    "Un tronçon n'est pas annoncé accessible à pied",
            )
        }
        val terrainComplete = terrain.isNotEmpty() && kotlin.math.abs(terrain.sumOf { it.distanceM } - metres) <= maxOf(30.0, metres * .03)
        fun metresOf(klass: RouteNetworkRank.WayClass) =
            terrain.filter { RouteNetworkRank.wayClass(it.nature) == klass }.sumOf { it.distanceM }
        val footM = metresOf(RouteNetworkRank.WayClass.FOOT)
        val roadM = metresOf(RouteNetworkRank.WayClass.CARRIAGE)
        val gravelM = metresOf(RouteNetworkRank.WayClass.GRAVEL)
        val stepsM = metresOf(RouteNetworkRank.WayClass.STEPS)
        val known = footM + roadM + gravelM + stepsM + metresOf(RouteNetworkRank.WayClass.OTHER)
        val ratio =
            if (terrainComplete && metres > 0 && known >= metres * .8) (footM / known).coerceIn(0.0, 1.0) else null
        val proposedM = terrain.filter { it.nature == "proposed" }.sumOf { it.distanceM }
        return RunningRoute(
            id = UUID.randomUUID().toString(),
            name = RouteItinerary.label(request),
            origin = request.origin,
            points = points,
            distanceM = metres,
            requestedDistanceM = RouteItinerary.target(request),
            durationEstimateSeconds = RouteMath.pace(request)?.let { (metres / 1000 * it).roundToInt() },
            ascentM = null,
            mode = request.mode,
            travel = request.travel,
            closed = RouteMath.distance(points.first(), points.last()) <= 30,
            outAndBack = request.shape == RouteShape.OUT_AND_BACK,
            shape = request.shape,
            waypoints = request.waypoints,
            repeatedDistanceM = quality.repeatedM,
            terrain = if (terrainComplete) terrain else emptyList(),
            trailShare = ratio,
            computedAt = at,
            source = "BRouter · © contributeurs OpenStreetMap (ODbL)",
            sourceVersion = props.str("creator"),
            elevationProfile = emptyList(),
            notes = buildList {
                addAll(quality.notes)
                addAll(RouteItinerary.endpointNotes(points, request))
                add("Itinéraire BRouter profil $HIKING_PROFILE, OSM. Altitude du profil non reprise dans le relief.")
                if (!terrainComplete) add("Répartition des voies non publiée : distances des attributs absentes ou incohérentes avec le tracé.")
                if (terrainComplete && roadM > 0) add("${number(roadM / 1000)} km de voirie routière identifiée ; trottoirs, accotements, trafic et visibilité non évalués.")
                if (terrainComplete && gravelM > 0) add("${number(gravelM / 1000)} km de route empierrée : ni sentier ni chemin. Accès et revêtement non détaillés par cette ligne.")
                if (terrainComplete && stepsM > 0) add("${stepsM.roundToInt()} m d'escaliers (étiquette steps). Ni leur praticabilité à la course, ni un contournement ne sont établis.")
                if (terrainComplete && proposedM > 0) add("${proposedM.roundToInt()} m sont étiquetés proposed : la voie n'est pas confirmée comme existante. Aucun détour n'est inventé.")
                if (privateFootM > 0) add("${privateFootM.roundToInt()} m ont access=private et une étiquette foot qui les laisse passer. Ce n'est pas une autorisation de pénétrer.")
                if (terrainComplete && request.mode == RunMode.TRAIL && (ratio == null || ratio < .5))
                    add("La majorité de chemins souhaitée n’est pas confirmée pour ce tracé.")
                add("Le profil public nommé hiking a répondu vide le 2026-10-20. Ce tracé est celui de hiking-beta, confirmé par le nom de la réponse.")
            },
        ).also { require(RouteMath.valid(it)) }
    }

    /** One tagged stretch the parser already refuses. Coordinates are the middle of that stretch, not a new path. */
    data class BannedSegment(val latitude: Double, val longitude: Double, val metres: Double)

    /** A body the existing parser refuses because a positive length is explicitly forbidden. */
    data class AccessBan(
        val metres: Int,
        val message: String,
        val profile: String,
        val segments: List<BannedSegment>,
    )

    /**
     * Null when the body is acceptable, or when the refusal is not a demonstrated access ban.
     * Does not relax [parse] or [parseHiking].
     */
    fun accessBan(text: String, request: RouteRequest): AccessBan? {
        val failure = try {
            if (request.travel == TravelMode.BIKE) parse(text, request, 0) else parseHiking(text, request, 0)
            null
        } catch (error: IllegalArgumentException) {
            error
        } ?: return null
        val message = failure.message ?: return null
        if ("annoncés interdits" !in message) return null
        val metres = Regex("""(\d+) m sont annoncés interdits""").find(message)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        if (metres <= 0) return null
        return AccessBan(metres, message, confirmedProfile(text, request), bannedSegments(text, request.travel))
    }

    internal fun bicycleBanned(tags: Map<String, String>, nodes: Map<String, String>) =
        nodes["bicycle"] in setOf("no", "private", "dismount", "use_sidepath") ||
            tags["bicycle"] in setOf("no", "private", "dismount", "use_sidepath")

    internal fun footAllowed(attributes: Map<String, String>): Boolean {
        val foot = attributes["foot"]
        return foot !in setOf("no", "private") &&
            (foot in setOf("yes", "designated", "official", "permissive") || attributes["access"] !in setOf("no", "private"))
    }

    private fun confirmedProfile(text: String, request: RouteRequest): String {
        val name = runCatching {
            Codec.json.parseToJsonElement(text).jsonObject["features"]!!
                .jsonArray.single().jsonObject["properties"]!!.jsonObject["name"]!!.jsonPrimitive.content
        }.getOrNull()
        if (name != null && name.startsWith("brouter_")) {
            val body = name.removePrefix("brouter_")
            val cut = body.lastIndexOf('_')
            if (cut > 0) return body.substring(0, cut)
        }
        return if (request.travel == TravelMode.BIKE) profile(request.mode) else HIKING_PROFILE
    }

    private fun bannedSegments(text: String, travel: TravelMode): List<BannedSegment> {
        val root = runCatching { Codec.json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return emptyList()
        val messages = root["features"]?.jsonArray?.singleOrNull()?.jsonObject
            ?.get("properties")?.jsonObject?.get("messages")?.jsonArray ?: return emptyList()
        if (messages.isEmpty()) return emptyList()
        val headings = messages.first().jsonArray.map { it.jsonPrimitive.content }
        val tagsIndex = headings.indexOf("WayTags")
        val distanceIndex = headings.indexOf("Distance")
        val nodeIndex = headings.indexOf("NodeTags")
        val lonIndex = headings.indexOf("Longitude")
        val latIndex = headings.indexOf("Latitude")
        if (tagsIndex < 0 || lonIndex < 0 || latIndex < 0) return emptyList()
        val found = mutableListOf<BannedSegment>()
        var previous: Pair<Double, Double>? = null
        messages.drop(1).forEach { row ->
            val cells = row.jsonArray
            fun bag(index: Int) = cells.getOrNull(index)?.jsonPrimitive?.content.orEmpty().split(' ').mapNotNull {
                val pair = it.split('=', limit = 2)
                if (pair.size == 2) pair[0] to pair[1] else null
            }.toMap()
            val lon = axis(cells.getOrNull(lonIndex)?.jsonPrimitive?.content, 180.0)
            val lat = axis(cells.getOrNull(latIndex)?.jsonPrimitive?.content, 85.0)
            val tags = bag(tagsIndex)
            val nodes = if (nodeIndex >= 0) bag(nodeIndex) else emptyMap()
            val denied = if (travel == TravelMode.BIKE) bicycleBanned(tags, nodes)
            else !footAllowed(tags) || !footAllowed(nodes)
            val length = cells.getOrNull(distanceIndex)?.jsonPrimitive?.content?.toDoubleOrNull()
            if (denied && lon != null && lat != null && length != null && length.isFinite() && length > 0) {
                val start = previous
                val midLat = if (start == null) lat else (start.second + lat) / 2.0
                val midLon = if (start == null) lon else (start.first + lon) / 2.0
                found += BannedSegment(midLat, midLon, length)
            }
            if (lon != null && lat != null) previous = lon to lat
        }
        return found
    }

    private fun axis(raw: String?, limit: Double): Double? {
        val number = raw?.toDoubleOrNull() ?: return null
        val value = if (kotlin.math.abs(number) > limit) number / 1_000_000.0 else number
        return value.takeIf { it.isFinite() && kotlin.math.abs(it) <= limit }
    }
}
