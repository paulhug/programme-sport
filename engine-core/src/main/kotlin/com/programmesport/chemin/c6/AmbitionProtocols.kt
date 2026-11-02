package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import kotlinx.serialization.encodeToString

/** Presentation inventory, not another admission registry. Every option is checked by PathMethods. */
data class AmbitionProtocolOption(val protocol: TestProtocol, val conditionKeys: Set<String>,
    val conditionOptions: Map<String, List<String>>, val whyFr: String, val consequenceFr: String)
data class AmbitionProtocolQuestion(val requirement: PathRequirement, val options: List<AmbitionProtocolOption>,
    val selected: AmbitionProtocolChoice?, val whyFr: String, val consequenceFr: String,
    val needsClarification: Boolean = true)

/** Typed, optional Goal declaration. C3 comparison and the existing C4 adapters remain authoritative. */
object AmbitionProtocols {
    private const val PROBE_GRIP = "catalogue-only-not-a-user-choice"
    private val reserved = setOf("protocol", "protocol_version")
    private const val CONSEQUENCE = "Choix déclaré seulement. C3 compare les faits existants ; C4 décide si une méthode et des références réellement comparables permettent une prescription."
    fun packFingerprint(pack: Pack): String = AssistantGateway.digest(Codec.json.encodeToString(pack).toByteArray(Charsets.UTF_8))
    private fun requirements(phrase: String, pack: Pack) = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)

    private fun probeFacts(pack: Pack) = PathFacts(pack,
        SelfJournal(Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings())), 0, "protocol-catalogue-v1", false)

    // These are candidate descriptors to ask the EXISTING adapter about, not permission to activate
    // a documentary C0/D35 scope. Rejection by PathMethods removes an option from this inventory.
    private fun descriptor(requirement: PathRequirement, protocol: TestProtocol): CapacitySelection? = when (requirement.selection.capacityId) {
        "muscle.grip_endurance" -> requirement.selection.copy(scopeId = PathMethods.HANG_SCOPE, metric = protocol.metric,
            conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version,
                "grip" to PROBE_GRIP, "load" to "bodyweight"))
        "energy.aerobic_base" -> requirement.selection.copy(scopeId = PathMethods.RUN_SCOPE, metric = protocol.metric,
            conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version, "terrain" to "road"))
        else -> null
    }
    private fun admitted(pack: Pack, requirement: PathRequirement, selection: CapacitySelection): PathMethod? =
        PathMethods.evaluate(listOf(requirement.copy(selection = selection)), probeFacts(pack)).single().method
            ?.takeIf(PathMethods::admits)

    private fun options(pack: Pack, requirement: PathRequirement): List<AmbitionProtocolOption> = pack.tests.mapNotNull { protocol ->
        // A running duration belongs to its exact distance: choosing another test must not
        // transplant a 10 km target to 5 km, or round an official event distance.
        if (requirement.selection.capacityId == "energy.aerobic_base" &&
            (requirement.selection.scopeId != PathMethods.RUN_SCOPE ||
                requirement.selection.conditions["protocol"] != protocol.id)) return@mapNotNull null
        val probe = descriptor(requirement, protocol) ?: return@mapNotNull null
        val method = admitted(pack, requirement, probe) ?: return@mapNotNull null
        val keys = probe.conditions.keys - reserved
        val enumerated = keys.mapNotNull { key ->
            val candidates = when (key) { "terrain" -> listOf("road", "flat", "trail", "track", "treadmill")
                "load" -> listOf("bodyweight", "external", "bodyweight_plus", "assisted")
                else -> emptyList() }
            candidates.filter { value -> admitted(pack, requirement, probe.copy(conditions = probe.conditions + (key to value))) != null }
                .takeIf { it.isNotEmpty() }?.let { key to it }
        }.toMap()
        AmbitionProtocolOption(protocol, keys, enumerated, method.limitsFr.joinToString(" "), CONSEQUENCE)
    }

    fun configure(phrase: String, pack: Pack, choices: List<AmbitionProtocolChoice>): AmbitionConfiguration {
        val frozen = choices.map { it.copy(conditions = it.conditions.toMap()) }
        val result = AmbitionConfiguration(phrase, pack.version, packFingerprint(pack), frozen)
        validate(phrase, pack, result)
        return result
    }

    private fun validate(phrase: String, pack: Pack, configuration: AmbitionConfiguration) {
        require(configuration.validShape()) { "Configuration d’ambition invalide." }
        require(configuration.phrase == phrase) { "La phrase a changé : relire les choix de protocole." }
        require(configuration.packVersion == pack.version && configuration.packFingerprint == packFingerprint(pack)) {
            "Le catalogue ou un protocole a changé : relire les choix de l’ambition."
        }
        val byId = requirements(phrase, pack).associateBy { it.id }
        configuration.choices.forEach { choice ->
            val requirement = requireNotNull(byId[choice.requirementId]) { "Cette capacité n’appartient plus à l’ambition." }
            val available = options(pack, requirement)
            val option = choice.protocolId?.let { id -> requireNotNull(available.singleOrNull {
                it.protocol.id == id && it.protocol.version == choice.protocolVersion
            }) { "Ce protocole et cette version ne sont pas dans le raccord qualifié courant." } }
            val allowedKeys = option?.conditionKeys ?: available.flatMap { it.conditionKeys }.toSet()
            require(choice.conditions.keys.all { it in allowedKeys }) { "Condition non déclarée par ce protocole." }
            choice.conditions.forEach { (key, value) ->
                val allowed = option?.conditionOptions?.get(key)
                require(value == null || allowed == null || value in allowed) { "Cette condition n’est pas admise par le protocole choisi." }
            }
        }
    }

    /** Null is legacy/unconfigured. A stale non-null declaration is NEVER silently replaced by defaults. */
    fun selections(goal: Goal, pack: Pack): Map<String, CapacitySelection> = selections(goal.name, pack, goal.ambitionConfiguration)
    fun selections(phrase: String, pack: Pack, configuration: AmbitionConfiguration?): Map<String, CapacitySelection> {
        if (configuration == null) return emptyMap()
        validate(phrase, pack, configuration)
        val byId = requirements(phrase, pack).associateBy { it.id }
        // A non-null configuration leaves every omitted requirement unknown too. It never
        // inherits an inferred/default protocol behind a partial declaration.
        return byId.mapValues { (id, requirement) ->
            val choice = configuration.choices.singleOrNull { it.requirementId == id }
            val base = requirement.selection.copy(scopeId = null, metric = null, conditions = emptyMap())
            if (choice?.protocolId == null) base else {
                val protocol = pack.tests.single { it.id == choice.protocolId && it.version == choice.protocolVersion }
                val admittedShape = requireNotNull(descriptor(requirement, protocol))
                val conditions = buildMap {
                    put("protocol", protocol.id); put("protocol_version", protocol.version)
                    choice.conditions.forEach { (key, value) -> if (value != null) put(key, value) }
                }
                val option = options(pack, requirement).single { it.protocol.id == protocol.id && it.protocol.version == protocol.version }
                if (option.conditionKeys.any { choice.conditions[it] == null }) base.copy(conditions = conditions)
                else admittedShape.copy(conditions = conditions)
            }
        }
    }

    fun catalogue(facts: PathFacts, phrase: String, configuration: AmbitionConfiguration? = null): List<AmbitionProtocolQuestion> {
        if (configuration != null) validate(phrase, facts.pack, configuration)
        val currentSelections = selections(phrase, facts.pack, configuration)
        return requirements(phrase, facts.pack).mapNotNull { requirement ->
            val available = options(facts.pack, requirement)
            if (available.isEmpty()) null else {
                val current = PathMethods.evaluate(listOf(requirement.copy(
                    selection = currentSelections[requirement.id] ?: requirement.selection)), facts).single()
                val useful = current.method == null || current.sources.isEmpty()
                AmbitionProtocolQuestion(requirement, available,
                    configuration?.choices?.singleOrNull { it.requirementId == requirement.id },
                    (current.blockersFr + available.map { it.whyFr }).distinct().joinToString(" "), CONSEQUENCE, useful)
            }
        }
    }

    fun describe(configuration: AmbitionConfiguration?, pack: Pack): String {
        if (configuration == null) return "Aucun choix personnel conservé ; lecture historique du Chemin."
        if (configuration.choices.isEmpty()) return "Protocoles et conditions laissés inconnus."
        return configuration.choices.joinToString("\n") { choice ->
            val protocol = pack.tests.firstOrNull { it.id == choice.protocolId && it.version == choice.protocolVersion }
            val name = protocol?.let { "${it.name} · ${it.version}" }
                ?: choice.protocolId?.let { "$it · ${choice.protocolVersion} (ancien catalogue)" } ?: "Protocole inconnu"
            name + choice.conditions.entries.sortedBy { it.key }.joinToString("") { (key, value) -> " · $key : ${value ?: "inconnu"}" }
        } + "\nLes autres capacités restent inconnues. Aucune mesure ni prescription ajoutée."
    }
}
