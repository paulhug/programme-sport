package com.programmesport

import java.security.MessageDigest
import kotlinx.serialization.json.*

/** Read-only Work capability, awaiting product adoption. No network, inferred identity,
 * regulatory defaults, risk threshold, route substitution, storage or safety verdict. */
enum class OsmAccessState { ALLOWED_BY_TAG, RESTRICTED_BY_TAG, LIMITED_BY_TAG, CONDITIONAL_UNRESOLVED, UNKNOWN }
data class OsmAccessEvidence(val state: OsmAccessState, val key: String?, val value: String?)
data class OsmWayRef(val id: Long, val reversed: Boolean = false)
enum class OsmTopologyProblem { MISSING_WAY, INVALID_GEOMETRY, CONFLICTING_NODE_GEOMETRY, UNPROVEN_JUNCTION }
data class OsmTopologyIssue(val ordinal: Int, val way: Long, val problem: OsmTopologyProblem)
data class OsmWayEvidence(
    val id: Long,
    val geometryValid: Boolean,
    val lengthM: Double?,
    val access: OsmAccessEvidence,
    val highway: String?,
    val sacScale: String?, val recognisedSacScale: Boolean,
    val trailVisibility: String?, val recognisedVisibility: Boolean,
    val surface: String?, val incline: String?,
    val rawTags: Map<String, String>,
    /** Actual membership only; marking does not prove current conditions or safety. */
    val walkingRelations: List<Long>,
    val unknown: Set<String>,
) { override fun toString() = "OsmWayEvidence($id, geometry=$geometryValid, location/tags redacted)" }
data class OsmPathEvidence(val sourceSha256: String, val topologyProven: Boolean,
    val issues: List<OsmTopologyIssue>, val ways: List<OsmWayEvidence>) {
    override fun toString() = "OsmPathEvidence(topology=$topologyProven, data redacted)"
}

/** Caller supplies explicit OSM way IDs/directions. Shared coordinates without shared node IDs
 * are not a junction; a shared ID with inconsistent geometry also prevents certification.
 * IGN CLEABS, nearby lines and relation ordering are never silently converted into OSM IDs.
 * Parse and assess off Android's main thread. Bounds apply to a public/local response, not
 * to a claim about dataset completeness. Missing nodes/ways remain visible issues. */
class OsmTopologyEvidence private constructor(
    val sourceSha256: String,
    private val ways: Map<Long, Way>,
    private val inconsistentNodes: Set<Long>,
    private val relations: Map<Long, List<Long>>,
) {
    private data class Vertex(val id: Long, val point: GeoPoint)
    private data class Way(val id: Long, val vertices: List<Vertex>?, val tags: Map<String, String>)

    fun assess(refs: List<OsmWayRef>, travel: TravelMode): OsmPathEvidence {
        require(refs.size <= 20_000)
        val issues = mutableListOf<OsmTopologyIssue>()
        val facts = mutableListOf<OsmWayEvidence>()
        var previous: Vertex? = null
        refs.forEachIndexed { ordinal, ref ->
            val way = ways[ref.id]
            if (way == null) {
                issues += OsmTopologyIssue(ordinal, ref.id, OsmTopologyProblem.MISSING_WAY)
                previous = null
                return@forEachIndexed
            }
            val vertices = way.vertices?.let { if (ref.reversed) it.asReversed() else it }
            if (vertices == null) issues += OsmTopologyIssue(ordinal, ref.id, OsmTopologyProblem.INVALID_GEOMETRY)
            else {
                if (vertices.any { it.id in inconsistentNodes }) issues += OsmTopologyIssue(ordinal, ref.id, OsmTopologyProblem.CONFLICTING_NODE_GEOMETRY)
                if (previous != null && previous != vertices.first()) issues += OsmTopologyIssue(ordinal, ref.id, OsmTopologyProblem.UNPROVEN_JUNCTION)
            }
            previous = vertices?.last()
            val tags = way.tags
            val sac = tags["sac_scale"]; val visibility = tags["trail_visibility"]
            val access = access(tags, if (travel == TravelMode.BIKE) "bicycle" else "foot")
            facts += OsmWayEvidence(way.id, vertices != null,
                vertices?.zipWithNext()?.sumOf { (a,b) -> RouteMath.distance(a.point,b.point) }, access,
                tags["highway"], sac, sac in sacValues, visibility, visibility in visibilityValues,
                tags["surface"], tags["incline"], tags, relations[way.id].orEmpty(), buildSet {
                    if (access.state == OsmAccessState.UNKNOWN) add("regulatory_access")
                    if (access.state == OsmAccessState.CONDITIONAL_UNRESOLVED) add("access_conditions")
                    if (sac !in sacValues) add("technical_difficulty")
                    if (visibility !in visibilityValues) add("trail_visibility")
                    if (tags["surface"].isNullOrBlank()) add("surface")
                    addAll(listOf("activity_suitability", "exposure", "current_conditions", "traffic", "shoulder_continuity"))
                })
        }
        return OsmPathEvidence(sourceSha256, refs.isNotEmpty() && issues.isEmpty(), issues, facts)
    }

    companion object {
        private val sacValues = setOf("hiking","mountain_hiking","demanding_mountain_hiking","alpine_hiking","demanding_alpine_hiking","difficult_alpine_hiking")
        private val visibilityValues = setOf("excellent","good","intermediate","bad","horrible","no")
        private fun access(tags: Map<String,String>, mode: String): OsmAccessEvidence {
            val conditional = listOf("$mode:conditional", "access:conditional").firstOrNull { !tags[it].isNullOrBlank() }
            if (conditional != null) return OsmAccessEvidence(OsmAccessState.CONDITIONAL_UNRESOLVED, conditional, tags[conditional])
            val key = if (mode in tags) mode else "access".takeIf { it in tags }
            val value = tags[key]
            val state = when (value) {
                "yes", "designated", "permissive" -> OsmAccessState.ALLOWED_BY_TAG
                "no", "private" -> OsmAccessState.RESTRICTED_BY_TAG
                "destination", "customers", "permit", "forestry", "agricultural" -> OsmAccessState.LIMITED_BY_TAG
                else -> OsmAccessState.UNKNOWN
            }
            return OsmAccessEvidence(state, key, value)
        }
        fun parse(text: String): OsmTopologyEvidence {
            require(text.length <= 8 * 1024 * 1024)
            val bytes = text.toByteArray(Charsets.UTF_8)
            require(bytes.size <= 8 * 1024 * 1024)
            val elements = Json.parseToJsonElement(text).jsonObject["elements"]!!.jsonArray
            require(elements.size <= 30_000)
            val ways = linkedMapOf<Long,Way>(); val nodes = hashMapOf<Long,GeoPoint>(); val conflicts = hashSetOf<Long>()
            var totalVertices = 0
            val memberships = linkedMapOf<Long,MutableList<Long>>()
            for (element in elements) {
                val e=element.jsonObject
                fun string(key:String)=e[key]?.jsonPrimitive?.contentOrNull
                fun tags()=e["tags"]?.jsonObject?.mapValues { (_,v) -> v.jsonPrimitive.content }.orEmpty()
                when (string("type")) {
                    "way" -> {
                        val id=e["id"]!!.jsonPrimitive.long
                        require(id > 0 && id !in ways && ways.size < 10_000)
                        val ids=e["nodes"]?.jsonArray
                        val geometry=e["geometry"]?.jsonArray
                        val vertices = if (ids == null || geometry == null || ids.size != geometry.size || ids.size < 2) null
                        else {
                            totalVertices += ids.size
                            require(totalVertices <= 250_000)
                            val parsed=ids.zip(geometry).mapNotNull { (n,p) ->
                                val node=n.jsonPrimitive.longOrNull ?: return@mapNotNull null
                                val coordinate=p as? JsonObject ?: return@mapNotNull null
                                val lat=coordinate["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                                val lon=coordinate["lon"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                                val point=GeoPoint(lat,lon)
                                if (node <= 0 || !point.valid()) null else Vertex(node,point)
                            }.takeIf { it.size == ids.size }
                            parsed?.forEach { vertex ->
                                nodes.putIfAbsent(vertex.id,vertex.point)?.let { if(it != vertex.point) conflicts+=vertex.id }
                            }
                            parsed
                        }
                        ways[id]=Way(id,vertices,tags())
                    }
                    "relation" -> {
                        val tags=tags()
                        if(tags["type"] == "route" && tags["route"] in setOf("hiking","foot")) {
                            val id=e["id"]!!.jsonPrimitive.long
                            val members=e["members"]?.jsonArray.orEmpty()
                            require(members.size <= 20_000)
                            members.forEach { member ->
                                val m=member.jsonObject
                                if(m["type"]?.jsonPrimitive?.content == "way") {
                                    val way=m["ref"]!!.jsonPrimitive.long
                                    memberships.getOrPut(way) {mutableListOf()}.apply { if(id !in this) add(id) }
                                }
                            }
                        }
                    }
                }
            }
            return OsmTopologyEvidence(MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) },
                ways,conflicts,memberships)
        }
    }
}
