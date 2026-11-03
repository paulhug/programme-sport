package com.programmesport

import kotlinx.serialization.json.*

data class CandidateCapacityDefinition(val id: String, val facets: Map<String, Set<String>>, val optionalFacetKeys: Set<String> = emptySet())
data class CandidateCapacityScope(
    val id: String, val capacityId: String, val facets: Map<String, String>,
    val status: String, val protocolIds: Set<String>, val conditions: Map<String, String>,
)
data class CandidateCapacityLink(
    val capacityId: String, val facets: Map<String, String>, val scopeId: String?,
    val assessment: String, val limit: String,
)
data class CandidateTestBinding(
    val id: String, val metric: String, val unit: String, val version: String?,
    val links: List<CandidateCapacityLink>,
)

/** Loaded explicitly from proposal JSON by tooling. No assets, global registry or activation. */
class CandidateCapacityRegistry private constructor(
    val version: String,
    val capacities: Map<String, CandidateCapacityDefinition>,
    val scopes: Map<String, CandidateCapacityScope>,
    val tests: Map<String, CandidateTestBinding>,
    val exercises: Map<String, List<CandidateCapacityLink>>,
    val sports: Map<String, List<CandidateCapacityLink>>,
) {
    /** D35 declarations qualify methods only. No protocol link or measured capacity is fabricated. */
    fun withD35DeclarationScopes(): CandidateCapacityRegistry {
        val additions = com.programmesport.chemin.c5.D35CanonicalDeclarations.definitions.associate { d ->
            d.scopeId to CandidateCapacityScope(d.scopeId, d.capacityId, emptyMap(), "APPROVED_BY_CLAUDE", emptySet(), emptyMap()) }
        require(additions.all { (id, value) -> capacities.containsKey(value.capacityId) && scopes[id]?.let { it == value } != false })
        return CandidateCapacityRegistry(if (version.endsWith("+d35-declarations-v1")) version else "$version+d35-declarations-v1",
            capacities, scopes + additions, tests, exercises, sports)
    }

    /** Method scope only: running endurance is a prerequisite, never a measurement of eccentric tolerance. */
    fun withD35DownhillScope(): CandidateCapacityRegistry {
        val id = com.programmesport.chemin.c5.D35Downhill.SCOPE
        val capacity = capacities.getValue("muscle.eccentric_tolerance")
        val scope = CandidateCapacityScope(id, capacity.id, mapOf("modality" to "run"),
            "APPROVED_BY_CLAUDE", emptySet(), emptyMap())
        require(scopes[id]?.let { it == scope } != false)
        return CandidateCapacityRegistry("$version+d35-downhill-run", capacities + (capacity.id to
            capacity.copy(facets = capacity.facets + ("modality" to setOf("run")))), scopes + (id to scope), tests, exercises, sports)
    }

    /** D35 names vertical pullup endurance explicitly; other strength-endurance scopes have no pattern facet. */
    fun withD35LegacyMeasurements(): CandidateCapacityRegistry {
        val capacity = capacities.getValue("muscle.strength_endurance")
        val scopeId = "muscle.strength_endurance:pullup_repetitions"
        val facets = mapOf("pattern" to "vertical")
        val scope = scopes.getValue(scopeId).copy(facets = facets)
        val binding = tests.getValue("pullup_max")
        return CandidateCapacityRegistry(if (version.endsWith("+d35-guided-v1")) version else "$version+d35-guided-v1",
            capacities + (capacity.id to capacity.copy(facets = capacity.facets + ("pattern" to setOf("vertical")),
                optionalFacetKeys = capacity.optionalFacetKeys + "pattern")), scopes + (scopeId to scope),
            tests + (binding.id to binding.copy(links = binding.links.map { link ->
                if (link.scopeId == scopeId) link.copy(facets = facets) else link
            })), exercises, sports)
    }

    /** D35/CW035 versioned manual count, never a maximum or an implicit legacy-result promotion. */
    fun withD35SubmaxMeasurements(): CandidateCapacityRegistry {
        val submax = com.programmesport.chemin.c5.D35PushupSubmax
        val scope = scopes.getValue(submax.SCOPE)
        val binding = tests.getValue(submax.ID)
        require(scope.capacityId == "muscle.strength_endurance" && scope.facets.isEmpty() &&
            binding.metric == submax.METRIC && binding.unit == "répétitions" && binding.version in setOf(null, submax.VERSION))
        val replacement = binding.copy(version = submax.VERSION, links = binding.links.map { link ->
            if (link.scopeId == submax.SCOPE && link.capacityId == scope.capacityId && link.facets.isEmpty())
                link.copy(assessment = "QUALIFIED_PROTOCOL", limit = "Compte sous-maximal dans les mêmes conditions déclarées ; aucun maximum déduit.")
            else link })
        return CandidateCapacityRegistry(if (version.endsWith("+${submax.VERSION}")) version else "$version+${submax.VERSION}",
            capacities, scopes + (scope.id to scope.copy(protocolIds = scope.protocolIds + submax.ID)),
            tests + (replacement.id to replacement), exercises, sports)
    }

    /** Explicit D35 measurement projection. It adds no method, dose, physiological proxy or validity policy. */
    fun withD35ManualMeasurements(): CandidateCapacityRegistry {
        val d35 = com.programmesport.chemin.c5.D35ManualProtocols
        val rows = d35.definitions
        val additions = rows.associate { d -> d.scopeId to CandidateCapacityScope(d.scopeId, d.capacityId, d.facets,
            "APPROVED_BY_CLAUDE", setOf(d.id), emptyMap()) }
        val links = rows.groupBy { it.id }.mapValues { (id, definitions) ->
            val d = definitions.first()
            CandidateTestBinding(id, id, d.unit, d35.VERSION, definitions.map { definition ->
                CandidateCapacityLink(definition.capacityId, definition.facets, definition.scopeId, "QUALIFIED_PROTOCOL",
                    "D35 : indicateur manuel exact, mêmes conditions typées et version ; aucune méthode ni aptitude globale déduite.")
            })
        }
        require(additions.all { (id, value) -> scopes[id]?.let { it == value } != false })
        require(links.all { (id, value) -> tests[id]?.let { it == value } != false })
        return CandidateCapacityRegistry(if (version.endsWith("+${d35.VERSION}")) version else "$version+${d35.VERSION}",
            capacities, scopes + additions, tests + links, exercises, sports)
    }

    companion object {
        fun fromProposals(ontology: String, bindings: String, scopes: String): CandidateCapacityRegistry {
            val o = Json.parseToJsonElement(ontology).jsonObject
            val b = Json.parseToJsonElement(bindings).jsonObject
            val s = Json.parseToJsonElement(scopes).jsonObject
            require(o["runtime_enabled"]?.jsonPrimitive?.boolean == false)
            require(s["runtime_enabled"]?.jsonPrimitive?.boolean == false)
            fun links(row: JsonObject) = row.array("capacity_links").map { el ->
                val l = el.jsonObject
                CandidateCapacityLink(l.string("capacity_id"), l.stringMap("facets"), l.optional("scope_id"),
                    l.optional("assessment_kind") ?: l.optional("relation") ?: "PROXY_ONLY",
                    l.optional("limit_fr") ?: "Association documentaire C0 ; aucun transfert mesuré.")
            }.distinct()
            val definitions = o.array("capacities").map { el ->
                val c = el.jsonObject
                CandidateCapacityDefinition(c.string("id"), c["facets"]!!.jsonObject.mapValues { (_, v) ->
                    v.jsonArray.map { it.jsonPrimitive.content }.toSet()
                })
            }
            val scopeRows = s.array("scopes").map { el ->
                val c = el.jsonObject
                CandidateCapacityScope(c.string("id"), c.string("capacity_id"), c.stringMap("facets"),
                    c.string("status"), c.array("protocol_ids").map { it.jsonPrimitive.content }.toSet(),
                    c.stringMap("conditions").filterKeys { it in setOf("modality", "terrain", "load") })
            }
            val testRows = b.array("tests").map { el ->
                val c = el.jsonObject
                CandidateTestBinding(c.string("test_id"), c.string("source_metric"), c.string("source_unit"),
                    c.optional("source_version"), links(c))
            }
            fun indexed(rows: JsonArray, key: String) = rows.associate { el ->
                val c = el.jsonObject
                c.string(key) to links(c)
            }
            require(definitions.map { it.id }.distinct().size == definitions.size)
            require(scopeRows.map { it.id }.distinct().size == scopeRows.size)
            require(testRows.map { it.id }.distinct().size == testRows.size)
            return CandidateCapacityRegistry(o.string("ontology_version"), definitions.associateBy { it.id },
                scopeRows.associateBy { it.id }, testRows.associateBy { it.id },
                indexed(b.array("exercises"), "exercise_id"), indexed(b.array("sports"), "sport_id"))
        }
    }
}

private fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content
private fun JsonObject.optional(key: String): String? = get(key)?.takeUnless { it is JsonNull }?.jsonPrimitive?.content
private fun JsonObject.array(key: String): JsonArray = get(key)?.jsonArray ?: JsonArray(emptyList())
private fun JsonObject.stringMap(key: String): Map<String, String> = get(key)?.jsonObject?.entries
    ?.filter { it.value is JsonPrimitive && it.value !is JsonNull }
    ?.associate { it.key to it.value.jsonPrimitive.content }.orEmpty()
