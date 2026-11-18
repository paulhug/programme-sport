package com.programmesport.chemin.c6

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c5.D35ManualProtocols
import com.programmesport.chemin.c5.D35LegacyMethods
import com.programmesport.chemin.c5.D35Downhill
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import com.programmesport.chemin.c5.D37PracticeDeclaration
import com.programmesport.chemin.c5.D41UltraMethods
import com.programmesport.chemin.c5.D38LoadedMethods
import com.programmesport.chemin.c5.D38LoadedProjection
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString

/** Presentation inventory, not another admission registry. Every option is checked by PathMethods. */
data class AmbitionProtocolOption(val protocol: TestProtocol, val conditionKeys: Set<String>,
    val conditionOptions: Map<String, List<String>>, val whyFr: String, val consequenceFr: String,
    val labelFr: String? = null, val measureLabelFr: String? = "Le mesurer plutôt")
data class AmbitionDeclarationOption(val reference: AmbitionDeclarationReference, val labelFr: String,
    val detailFr: String, val recordedAt: Long?)

/** A person selects one current outing; its technical witnesses are never editable text fields. */
data class AmbitionConfigurationBinding(val key: String, val labelFr: String, val conditions: Map<String, String>)
data class AmbitionConfigurationForm(val scope: String, val fields: List<String>, val requiredKeys: Set<String>,
    val conditionOptions: Map<String, List<String>> = emptyMap(),
    val bindingOptions: List<AmbitionConfigurationBinding> = emptyList(), val bindingRequired: Boolean = false)
data class AmbitionProtocolQuestion(val requirement: PathRequirement, val options: List<AmbitionProtocolOption>,
    val selected: AmbitionProtocolChoice?, val whyFr: String, val consequenceFr: String,
    val needsClarification: Boolean = true, val declarations: List<AmbitionDeclarationOption> = emptyList(),
    val declarationSupported: Boolean = false,
    val configurationScope: String? = null, val configurationFields: Set<String> = emptySet(),
    val configurationOptions: Map<String, List<String>> = emptyMap(),
    val configurationAlternatives: List<AmbitionConfigurationForm> = emptyList())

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
    private fun descriptor(requirement: PathRequirement, protocol: TestProtocol): CapacitySelection? {
        val raw = requirement.selection
        val submax = com.programmesport.chemin.c5.D35PushupSubmax
        if (raw.capacityId == "muscle.strength_endurance" && raw.facets.isEmpty() &&
            (raw.scopeId == null || raw.scopeId == submax.SCOPE) && submax.supports(protocol))
            return submax.comparisonSelection(protocol, mapOf("variant" to submax.COACH_VARIANT, "amplitude" to submax.COACH_AMPLITUDE, "margin" to PROBE_GRIP))
        val legacy = D35LegacyMethods.bindings.singleOrNull { binding ->
            binding.capacity == raw.capacityId &&
                (raw.scopeId == null || raw.scopeId == binding.scope) &&
                (binding.capacity != "muscle.strength_endurance" || raw.facets == binding.facets) &&
                raw.facets.all { binding.facets[it.key] == it.value } &&
                D35LegacyMethods.supports(protocol, binding) &&
                (binding.scope != D35LegacyMethods.FIRST_SCOPE || requirement.target == null ||
                    requirement.target.kind == com.programmesport.chemin.Magnitude.Kind.REPS &&
                    requirement.target.value.toDoubleOrNull() == 1.0 && requirement.target.unit in setOf("reps", "répétitions"))
        }
        if (legacy != null) return CapacitySelection(legacy.capacity, legacy.facets, legacy.scope, legacy.metric,
            mapOf("protocol" to protocol.id, "protocol_version" to protocol.version) + when {
                legacy.scope == D35LegacyMethods.FIRST_SCOPE -> mapOf("grip_category" to "shoulder", "strict" to "true", "kipping" to "false")
                legacy.exercise == null -> mapOf("terrain" to "road")
                else -> mapOf("description" to PROBE_GRIP)
            })
        if (raw.capacityId == "muscle.eccentric_tolerance" && raw.facets.all { (key, value) -> key == "modality" && value == "run" } &&
            protocol.id == "run_continuous_minutes" && D35ManualProtocols.supports(protocol))
            return CapacitySelection(raw.capacityId, mapOf("modality" to "run"), D35Downhill.SCOPE, D35Downhill.METRIC,
                mapOf("protocol" to protocol.id, "protocol_version" to protocol.version, "terrain" to PROBE_GRIP,
                    "slope_percent" to "1", "technical" to "false"))
        return when (raw.capacityId) {
            "muscle.grip_endurance" -> raw.copy(scopeId = PathMethods.HANG_SCOPE, metric = protocol.metric,
                conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version,
                    "grip" to PROBE_GRIP, "load" to "bodyweight"))
            "energy.aerobic_base" -> raw.copy(scopeId = PathMethods.RUN_SCOPE, metric = protocol.metric,
                conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version, "terrain" to "road"))
            else -> null
        }
    }
    private fun admitted(pack: Pack, requirement: PathRequirement, selection: CapacitySelection): PathMethod? =
        PathMethods.evaluate(listOf(requirement.copy(selection = selection)), probeFacts(pack)).single().method
            ?.takeIf(PathMethods::admits)

    private fun options(pack: Pack, requirement: PathRequirement): List<AmbitionProtocolOption> = pack.tests.mapNotNull { protocol ->
        // The same manual running test is a prerequisite for downhill, never its capacity measure.
        val directShape = descriptor(requirement, protocol)
        val directMethod = directShape?.let { admitted(pack, requirement, it) }
        if (D35ManualProtocols.supports(protocol) && directMethod == null) {
            if (!D35ManualProtocols.offersFor(protocol, requirement.selection)) return@mapNotNull null
            val keys = D35ManualProtocols.comparabilityKeys(protocol)
            val enumerated = buildMap {
                if ("side" in keys) put("side", listOf("left", "right"))
                if ("modality" in keys) requirement.selection.facets["modality"]?.let { put("modality", listOf(it)) }
            }
            return@mapNotNull AmbitionProtocolOption(protocol, keys, enumerated,
                "Ce protocole fournit une mesure, pas un niveau de préparation.",
                "Ces conditions servent à comparer tes relevés. Elles ne créent ni mesure ni séance.")
        }
        // A running duration belongs to its exact distance: choosing another test must not
        // transplant a 10 km target to 5 km, or round an official event distance.
        if (requirement.selection.capacityId == "energy.aerobic_base" &&
            (requirement.selection.scopeId != PathMethods.RUN_SCOPE ||
                requirement.selection.conditions["protocol"] != protocol.id)) return@mapNotNull null
        val probe = directShape ?: return@mapNotNull null
        val method = directMethod ?: return@mapNotNull null
        val keys = probe.conditions.keys - reserved
        val enumerated = keys.mapNotNull { key ->
            val candidates = when (key) {
                "variant" -> listOf(com.programmesport.chemin.c5.D35PushupSubmax.COACH_VARIANT)
                "amplitude" -> listOf(com.programmesport.chemin.c5.D35PushupSubmax.COACH_AMPLITUDE)
                "terrain" -> if (probe.scopeId == D35Downhill.SCOPE) emptyList()
                    else listOf("road", "flat", "trail", "track", "treadmill")
                "load" -> listOf("bodyweight", "external", "bodyweight_plus", "assisted")
                "grip_category" -> listOf("narrow", "shoulder", "wider")
                "strict", "kipping", "technical" -> listOf("true", "false")
                else -> emptyList() }
            candidates.filter { value -> admitted(pack, requirement, probe.copy(conditions = probe.conditions + (key to value))) != null }
                .takeIf { it.isNotEmpty() }?.let { key to it }
        }.toMap()
        AmbitionProtocolOption(protocol, keys, enumerated, method.limitsFr.joinToString(" "), CONSEQUENCE,
            labelFr = when (probe.scopeId) {
                D35Downhill.SCOPE -> "Descente en course facile · prérequis de course continue"
                D35LegacyMethods.FIRST_SCOPE -> "Première traction · repères sous-maximaux"
                else -> null
            }, measureLabelFr = when (probe.scopeId) {
                D35Downhill.SCOPE -> "Prérequis : courir 20 min sans t'arrêter. Ce n'est pas un test de descente."
                D35LegacyMethods.FIRST_SCOPE -> null
                else -> "Le mesurer plutôt"
            })
    }

    fun configure(phrase: String, pack: Pack, choices: List<AmbitionProtocolChoice>): AmbitionConfiguration {
        val frozen = choices.map { it.copy(conditions = it.conditions.toMap()) }
        val result = AmbitionConfiguration(phrase, pack.version, packFingerprint(pack), frozen)
        validate(phrase, pack, result)
        return result
    }

    /** Draft for one explicitly selected outing practice. The P4 before/after must confirm
     * these exact retained choices too; this function neither writes nor claims a future head. */
    fun configurePractice(goal: Goal, adopted: PathProject?, facts: PathFacts,
        choice: AmbitionProtocolChoice): AmbitionConfiguration {
        val head = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goal.id && !it.deleted }
        require(head != null && Codec.json.decodeFromString<Goal>(head.payload) == goal &&
            AmbitionAdoption.isAmbition(goal) && Coach.active(goal)) { "Relis cette ambition active avant de choisir une pratique." }
        val required = requirements(goal.name, facts.pack)
        require(required.singleOrNull { it.id == choice.requirementId }?.let {
            D37PracticeDeclaration.validChoice(it, choice)
        } == true) { "Cette pratique ne correspond pas au besoin de l’ambition." }
        val retained = goal.ambitionConfiguration?.let { previous ->
            validate(goal.name, facts.pack, previous)
            selections(goal, facts) // Refuse stale references before preparing another edit.
            previous.choices
        } ?: run {
            val held = requireNotNull(goal.heldPath) { "Adopte d’abord un chemin avant de reprendre ses choix." }
            require(adopted != null && HeldPathCodec.readProject(held) == adopted &&
                held.packVersion == facts.pack.version && held.packFingerprint == packFingerprint(facts.pack) &&
                adopted.ambitions.singleOrNull() == AmbitionUnderstanding.understand(goal.name)) {
                "Relis et confirme le chemin actuel avant de reprendre ses choix."
            }
            val previous = adopted.requirements.mapNotNull { old ->
                val s = old.selection
                if (s.scopeId == null && s.metric == null && s.conditions.isEmpty()) return@mapNotNull null
                val current = requireNotNull(required.singleOrNull { it.id == old.id }) { "Un besoin adopté doit être relu." }
                val protocol = s.conditions["protocol"]
                val version = s.conditions["protocol_version"]
                val option = options(facts.pack, current).singleOrNull {
                    it.protocol.id == protocol && it.protocol.version == version
                }
                val fields = s.conditions.filterKeys { it !in reserved }
                require(option != null && fields.keys == option.conditionKeys) {
                    "Confirme les protocoles dans l’Atelier avant de choisir cette pratique."
                }
                AmbitionProtocolChoice(old.id, option.protocol.id, option.protocol.version, fields)
            }
            val restored = selections(goal.name, facts, configure(goal.name, facts.pack, previous))
            require(adopted.requirements.all { restored[it.id] == it.selection }) {
                "Les choix repris diffèrent du document adopté : confirme-les dans l’Atelier."
            }
            previous
        }
        // One practice replaces earlier outing-specific practices, including expired ones.
        // The existing P4 configuration diff exposes every removed and retained choice.
        return configure(goal.name, facts.pack, retained.filterNot {
            it.requirementId == choice.requirementId || D37PracticeDeclaration.validChoice(it)
        } + choice)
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
            // A reference is wire metadata only here. Actual authority is resolved from fresh facts below.
            if (choice.declarationRef != null) return@forEach
            if (D37PracticeDeclaration.validChoice(choice)) {
                require(D37PracticeDeclaration.validChoice(requirement, choice)) {
                    "Cette pratique ne correspond pas au besoin de l’ambition."
                }
                return@forEach
            }
            if (choice.conditions["scope_id"] == UltraRunning.SCOPE) {
                require(D41UltraMethods.validChoice(requirement, choice)) {
                    "Les conditions ultra ne correspondent pas au besoin ; aucune fatigue ni date de cycle n'est devinée."
                }
                return@forEach
            }
            if (choice.conditions["scope_id"] in setOf(D38LoadedMethods.WALK_SCOPE, D38LoadedMethods.KIT_SCOPE)) {
                require(D38LoadedMethods.validChoice(requirement, choice)) {
                    "Relis le poids, le terrain, le jour et la chaleur de cette préparation avec sac."
                }
                return@forEach
            }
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
            val directShape = option?.let { descriptor(requirement, it.protocol) }
            if (option != null && directShape != null && admitted(pack, requirement, directShape) != null &&
                option.conditionKeys.all { choice.conditions[it] != null }) {
                val declared = directShape.copy(conditions = mapOf("protocol" to option.protocol.id,
                    "protocol_version" to option.protocol.version) + choice.conditions.mapNotNull { (k, v) -> v?.let { k to it } }.toMap())
                require(admitted(pack, requirement, declared) != null) { "Ces conditions ne sont pas admises par la méthode qualifiée." }
            } else if (option != null && D35ManualProtocols.supports(option.protocol) &&
                option.conditionKeys.all { choice.conditions[it] != null }) {
                val selected = requireNotNull(D35ManualProtocols.comparisonSelection(option.protocol,
                    choice.conditions.mapNotNull { (k, v) -> v?.let { k to it } }.toMap())) { "Conditions de comparaison incomplètes." }
                require(selected.capacityId == requirement.selection.capacityId && selected.facets == requirement.selection.facets) {
                    "Les conditions ne correspondent pas à la capacité demandée."
                }
            }
        }
    }

    private fun declarationSources(requirement: PathRequirement, facts: PathFacts, excludedEntityIds: Set<String>): List<D35CanonicalDeclarations.Option> {
        // A generic repetition requirement must not silently become a named burpee station.
        if (requirement.selection.capacityId == "muscle.strength_endurance" &&
            requirement.selection.scopeId != D35CanonicalDeclarations.BURPEE) return emptyList()
        return D35CanonicalDeclarations.options(requirement, facts, excludedEntityIds)
    }

    /** Null is legacy/unconfigured. A stale non-null declaration is NEVER silently replaced by defaults. */
    fun selections(goal: Goal, pack: Pack): Map<String, CapacitySelection> = selections(goal.name, pack, goal.ambitionConfiguration)
    fun selections(goal: Goal, facts: PathFacts): Map<String, CapacitySelection> =
        readSelections(goal.name, facts.pack, goal.ambitionConfiguration, facts, setOf(goal.id), goal)
    fun selections(phrase: String, pack: Pack, configuration: AmbitionConfiguration?): Map<String, CapacitySelection> =
        readSelections(phrase, pack, configuration, null, emptySet())
    fun selections(phrase: String, facts: PathFacts, configuration: AmbitionConfiguration?,
        excludedEntityIds: Set<String> = emptySet()): Map<String, CapacitySelection> =
        readSelections(phrase, facts.pack, configuration, facts, excludedEntityIds)

    private fun readSelections(phrase: String, pack: Pack, configuration: AmbitionConfiguration?,
        facts: PathFacts?, excludedEntityIds: Set<String>, canonicalGoal: Goal? = null): Map<String, CapacitySelection> {
        if (configuration == null) return emptyMap()
        validate(phrase, pack, configuration)
        val byId = requirements(phrase, pack).associateBy { it.id }
        // A non-null configuration leaves every omitted requirement unknown too. It never
        // inherits an inferred/default protocol behind a partial declaration.
        return byId.mapValues { (id, requirement) ->
            val choice = configuration.choices.singleOrNull { it.requirementId == id }
            // V1.1 : la préparation générale ne demande aucun protocole ; son périmètre vient de la phrase seule.
            if (choice == null && com.programmesport.chemin.c5.V11GeneralMethods.handles(requirement.selection)) return@mapValues requirement.selection
            if (choice == null && com.programmesport.chemin.c5.GripMeasurementPreparation.handles(requirement.selection)) return@mapValues requirement.selection
            val base = requirement.selection.copy(scopeId = null, metric = null, conditions = emptyMap())
            val reference = choice?.declarationRef
            if (reference != null) {
                val current = requireNotNull(facts) { "Relire les faits canoniques avant d’utiliser cette déclaration." }
                val exact = declarationSources(requirement, current, excludedEntityIds).singleOrNull { option ->
                    reference.kind == option.kind.name && reference.id == option.source.id &&
                        reference.revision == option.source.revision && reference.version == option.sourceVersion &&
                        reference.sourceRequirementId == option.sourceRequirementId
                }
                requireNotNull(exact) { "La déclaration choisie a changé, a été supprimée ou désigne cette ambition. Choisis une source actuelle avant de confirmer." }.selection
            } else if (choice != null && D37PracticeDeclaration.validChoice(choice)) {
                // A reviewed draft can validate its closed shape, never borrow the current head.
                // Only the Goal overload may resolve an exact persisted Goal/configuration/choice.
                val current = canonicalGoal?.takeIf { it.name == phrase && it.ambitionConfiguration == configuration }
                val head = current?.let { goal -> facts?.journal?.entries?.singleOrNull {
                    it.kind == "goal" && it.entity == goal.id && !it.deleted
                } }
                if (head == null || current == null) base
                else D37PracticeDeclaration.selection(head, current, choice)?.takeIf {
                    it.capacityId == requirement.selection.capacityId && it.facets == requirement.selection.facets
                } ?: base
            } else if (choice != null && D41UltraMethods.validChoice(requirement, choice)) {
                val current = canonicalGoal?.takeIf { it.name == phrase && it.ambitionConfiguration == configuration }
                val head = current?.let { goal -> facts?.journal?.entries?.singleOrNull {
                    it.kind == "goal" && it.entity == goal.id && !it.deleted
                } }
                if (head == null || current == null) base
                else D41UltraMethods.selection(current.id, head.id, choice.requirementId)
            } else if (choice != null && D38LoadedMethods.validChoice(requirement, choice)) {
                val current = canonicalGoal?.takeIf { it.name == phrase && it.ambitionConfiguration == configuration }
                val head = current?.let { goal -> facts?.journal?.entries?.singleOrNull {
                    it.kind == "goal" && it.entity == goal.id && !it.deleted
                } }
                if (head == null || current == null) base
                else D38LoadedMethods.selection(current.id, head.id, choice.requirementId,
                    requireNotNull(choice.conditions["scope_id"]))
            } else if (choice?.protocolId == null) base else {
                val protocol = pack.tests.single { it.id == choice.protocolId && it.version == choice.protocolVersion }
                val directShape = descriptor(requirement, protocol)?.takeIf { admitted(pack, requirement, it) != null }
                if (D35ManualProtocols.supports(protocol) && directShape == null) {
                    val fields = choice.conditions.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
                    return@mapValues D35ManualProtocols.comparisonSelection(protocol, fields)
                        ?: base.copy(conditions = mapOf("protocol" to protocol.id, "protocol_version" to protocol.version) + fields)
                }
                val admittedShape = requireNotNull(directShape)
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

    fun catalogue(facts: PathFacts, phrase: String, configuration: AmbitionConfiguration? = null,
        excludedEntityIds: Set<String> = emptySet()): List<AmbitionProtocolQuestion> {
        if (configuration != null) validate(phrase, facts.pack, configuration)
        val currentSelections = selections(phrase, facts, configuration, excludedEntityIds)
        return requirements(phrase, facts.pack).mapNotNull { requirement ->
            if (D38LoadedMethods.supports(requirement)) {
                val choice = configuration?.choices?.singleOrNull { it.requirementId == requirement.id }
                val goal = facts.journal.input.goals.singleOrNull { it.id in excludedEntityIds && it.name == phrase }
                val kitOptions = goal?.let { D38LoadedProjection.options(it, facts) }.orEmpty()
                val heatOptions = mapOf("heat" to listOf("STRONG", "NOT_STRONG", "UNKNOWN"))
                return@mapNotNull AmbitionProtocolQuestion(requirement, emptyList(), choice,
                    "Le poids du sac, le terrain et la chaleur sont tes déclarations du jour. Une marche réalisée sert de point de départ ; un sac de course se porte seulement dans une sortie facile déjà proposée.",
                    "Après revue et confirmation, ces conditions sont conservées dans cette ambition. Aucune sortie ni mesure n'est enregistrée. La dose et les protections sont relues avant chaque placement.",
                    needsClarification = choice == null || !D38LoadedMethods.validChoice(requirement, choice),
                    configurationAlternatives = listOf(
                        AmbitionConfigurationForm(D38LoadedMethods.WALK_SCOPE,
                            listOf("carried_kg", "terrain", "change", "duration_minutes", "for_civil_day", "heat"),
                            setOf("terrain", "change", "for_civil_day", "heat"),
                            heatOptions + mapOf("terrain" to listOf("FLAT", "HILLY"),
                                "change" to listOf("INITIAL", "MAINTAIN", "LOAD", "DURATION"))),
                        AmbitionConfigurationForm(D38LoadedMethods.KIT_SCOPE,
                            listOf("carried_kg", "for_civil_day", "heat"), setOf("for_civil_day", "heat"), heatOptions,
                            kitOptions.map { option -> AmbitionConfigurationBinding(option.candidateId, option.labelFr,
                                mapOf("candidate_id" to option.candidateId, "base_plan_id" to option.planId,
                                    "base_hash" to option.baseHash)) }, bindingRequired = true)))
            }
            if (D41UltraMethods.supports(requirement)) {
                val choice = configuration?.choices?.singleOrNull { it.requirementId == requirement.id }
                val context = choice?.let { D41UltraMethods.context(it.conditions) }
                val zone = runCatching { ZoneId.of(requireNotNull(facts.journal.input.settings.timeZoneId)) }.getOrNull()
                val incomplete = context == null || zone == null || UltraRunning.contextIssues(context, facts.at, zone).isNotEmpty()
                return@mapNotNull AmbitionProtocolQuestion(requirement, emptyList(), choice,
                    "Le cycle et les deux semaines de fatigue sont des déclarations. La sortie de 90 min et le volume viennent seulement du journal réel.",
                    "Après revue et validation P4, ces conditions sont conservées dans cette ambition. Aucune séance ni mesure n'est enregistrée ; le chemin doit ensuite être relu.",
                    needsClarification = incomplete, configurationScope = UltraRunning.SCOPE,
                    configurationFields = D41UltraMethods.fields - "scope_id",
                    configurationOptions = mapOf("fatigue_previous_week" to listOf("true", "false"),
                        "fatigue_current_week" to listOf("true", "false")))
            }
            val available = options(facts.pack, requirement)
            val supportsDeclaration = D35CanonicalDeclarations.definitions.any { it.capacityId == requirement.selection.capacityId &&
                requirement.selection.facets.isEmpty() && (requirement.selection.scopeId == null || requirement.selection.scopeId == it.scopeId) &&
                (it.capacityId != "muscle.strength_endurance" || requirement.selection.scopeId == D35CanonicalDeclarations.BURPEE) }
            val declarations = declarationSources(requirement, facts, excludedEntityIds).map { option ->
                val reference = AmbitionDeclarationReference(option.kind.name, option.source.id, requireNotNull(option.source.revision),
                    option.sourceVersion, option.sourceRequirementId)
                val details = declarationDetailFr(option.selection.conditions)
                AmbitionDeclarationOption(reference, option.labelFr, details,
                    facts.journal.entries.singleOrNull { it.id == option.source.revision }?.recorded)
            }
            if (available.isEmpty() && !supportsDeclaration) null else {
                val current = PathMethods.evaluate(listOf(requirement.copy(
                    selection = currentSelections[requirement.id] ?: requirement.selection)), facts).single()
                val selection = currentSelections[requirement.id] ?: requirement.selection
                val choice = configuration?.choices?.singleOrNull { it.requirementId == requirement.id }
                val selectedProtocol = choice?.protocolId?.let { id -> available.singleOrNull { it.protocol.id == id }?.protocol }
                val useful = if (choice?.declarationRef != null) false else if (selectedProtocol != null && D35ManualProtocols.supports(selectedProtocol) &&
                    descriptor(requirement, selectedProtocol)?.let { admitted(facts.pack, requirement, it) } == null)
                    manualNeedsMeasure(facts, selection) else current.method == null || current.sources.isEmpty()
                AmbitionProtocolQuestion(requirement, available,
                    configuration?.choices?.singleOrNull { it.requirementId == requirement.id },
                    (current.blockersFr + available.map { it.whyFr } + if (supportsDeclaration) listOf(
                        "Choisis une déclaration enregistrée précise. Elle peut permettre une méthode, jamais une mesure de capacité.") else emptyList()).distinct().joinToString(" "),
                    CONSEQUENCE, useful, declarations, supportsDeclaration)
            }
        }
    }

    /** C3 alone decides whether a real comparable measurement exists, including for a measure-only scope. */
    private fun manualNeedsMeasure(facts: PathFacts, selection: CapacitySelection): Boolean {
        if (selection.scopeId == null || selection.metric == null) return true
        val zone = runCatching { ZoneId.of(facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id) }.getOrDefault(ZoneId.of("UTC"))
        val report = SelfModel.readCandidateCapacities(facts.pack, facts.journal, PathEvidenceRegistry.read(), listOf(selection),
            CapacityReadContext(Clock.fixed(Instant.ofEpochMilli(facts.at), zone), zone,
                CapacityReadWindow(0, facts.at + 1), facts.canonicalRevision))
        return "RECORD_BOUND_EXCEEDED" !in report.limits && report.states.single().value == null
    }

    private fun declarationDetailFr(conditions: Map<String, String>): String = conditions
        .filterKeys { it !in setOf("declaration_id", "declaration_revision", "declaration_version", "source_requirement_id") }
        .entries.sortedBy { it.key }.joinToString(" · ") { (key, value) -> when (key) {
            "sequence" -> "Enchaînement déclaré : " + value.split("→").joinToString(" puis ") { phase -> when (phase) {
                "bike" -> "vélo"; "run" -> "course"; "swim" -> "natation"; "burpee" -> "burpees"
                "reverse_lunge" -> "fentes arrière"; "pushup" -> "pompes"; "step_up" -> "montées sur support"
                "wall_ball" -> "lancers de ballon"; "kb_swing" -> "balancements de kettlebell"
                "farmer" -> "portés"; "sled_push" -> "poussées de traîneau"; else -> "un mouvement"
            } }
            "repetitions" -> "$value répétitions déclarées"
            "pool_length_m" -> "Bassin déclaré : $value m"
            "supervised" -> "Encadrement déclaré : ${if (value == "true") "oui" else "non"}"
            "autonomous" -> "Autonomie déclarée : ${if (value == "true") "oui" else "non"}"
            "swim_focus" -> "Objectif aquatique déclaré : ${SwimSchool.focuses[value] ?: "à préciser"}"
            else -> "Condition à relire"
        } }

    /** Presentation only: exact sources name a prepared choice; stale sources are never relabelled from a new head. */
    fun describe(configuration: AmbitionConfiguration?, facts: PathFacts, excludedEntityIds: Set<String> = emptySet()): String {
        val descriptions = configuration?.let { config -> requirements(config.phrase, facts.pack).flatMap { requirement ->
            declarationSources(requirement, facts, excludedEntityIds).map { option ->
                AmbitionDeclarationReference(option.kind.name, option.source.id, requireNotNull(option.source.revision),
                    option.sourceVersion, option.sourceRequirementId) to
                    "${option.labelFr} · ${declarationDetailFr(option.selection.conditions)}"
            }
        }.toMap() }.orEmpty()
        return describe(configuration, facts.pack, descriptions)
    }

    fun describe(configuration: AmbitionConfiguration?, pack: Pack,
        declarationDescriptions: Map<AmbitionDeclarationReference, String> = emptyMap()): String {
        if (configuration == null) return "Aucun choix personnel conservé ; lecture historique du Chemin."
        if (configuration.choices.isEmpty()) return "Protocoles et conditions laissés inconnus."
        return configuration.choices.joinToString("\n") { choice ->
            choice.declarationRef?.let { ref ->
                return@joinToString declarationDescriptions[ref]?.let { "Déclaration choisie · $it" }
                    ?: "Déclaration choisie auparavant · source à relire"
            }
            D37PracticeDeclaration.describeChoice(choice)?.let { return@joinToString it }
            D41UltraMethods.describeChoice(choice)?.let { return@joinToString it }
            D38LoadedMethods.describeChoice(choice)?.let { return@joinToString it }
            val protocol = pack.tests.firstOrNull { it.id == choice.protocolId && it.version == choice.protocolVersion }
            val name = protocol?.let { "${it.name} · ${it.version}" }
                ?: choice.protocolId?.let { "$it · ${choice.protocolVersion} (ancien catalogue)" } ?: "Protocole inconnu"
            name + choice.conditions.entries.sortedBy { it.key }.joinToString("") { (key, value) -> " · $key : ${value ?: "inconnu"}" }
        } + "\nLes autres capacités restent inconnues. Aucune mesure ni prescription ajoutée."
    }
}
