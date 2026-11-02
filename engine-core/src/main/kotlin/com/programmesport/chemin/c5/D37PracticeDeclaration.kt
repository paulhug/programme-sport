package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import java.time.LocalDate
import java.time.ZoneId

/** Closed declaration inside the existing canonical AmbitionConfiguration. No notes parser or new journal kind. */
object D37PracticeDeclaration {
    const val VERSION = "d37-practices-v1"
    private const val AUTHORITY = "docs/le-chemin/DECISION-CLAUDE-C5-V2-DESCENTE-NUIT.md (D37)"
    private const val TEST = "engine-core/src/test/kotlin/com/programmesport/RunSessionsOnDemandD37Test.kt"
    private val common = setOf("scope_id", "candidate_id", "base_plan_id", "base_hash", "civil_day", "start_at", "confirmed_at", "expires_at")
    private val descent = setOf("segment_step_id", "route_id", "existing_descent", "marked_trail", "dry", "terrain_stage", "stage_confirmed", "poles")
    private val night = setOf("route_id", "night_of", "lights", "route_known", "contact", "warm", "fatigue")
    private val identity = setOf("declaration_id", "declaration_revision", "declaration_version", "source_requirement_id")
    data class Resolved(val requirement: PathRequirement, val goal: Goal, val head: Entry,
        val choice: AmbitionProtocolChoice, val conditions: Map<String, String>, val source: SourceRef)

    private fun baseConditions(scope: String, candidate: PathSessionCandidate, startAt: Long, confirmedAt: Long): Map<String, String?> {
        val envelope = requireNotNull(candidate.envelope) { "Relis le jour de la sortie avant de choisir une pratique." }
        return mapOf("scope_id" to scope, "candidate_id" to candidate.id, "base_plan_id" to candidate.plan.id,
            "base_hash" to D37PracticeProjection.baseHash(candidate), "civil_day" to envelope.civilDay,
            "start_at" to startAt.toString(), "confirmed_at" to confirmedAt.toString(),
            "expires_at" to startAt.toString())
    }

    fun technicalChoice(requirementId: String, candidate: PathSessionCandidate, request: TechnicalDescent.Request,
        confirmedAt: Long): AmbitionProtocolChoice {
        require(request.stage != null && request.existingDescentDeclared != null && request.markedTrail != null &&
            request.dry != null && request.poles != null) { "Les conditions de descente sont encore inconnues." }
        return AmbitionProtocolChoice(requirementId, conditions = baseConditions(TechnicalDescent.SCOPE, candidate, request.startAt, confirmedAt) + mapOf(
            "segment_step_id" to request.segmentStepId, "route_id" to request.routeId, "existing_descent" to request.existingDescentDeclared.toString(),
            "marked_trail" to request.markedTrail.toString(), "dry" to request.dry.toString(), "terrain_stage" to request.stage.name,
            "stage_confirmed" to request.stageExplicitlyConfirmed.toString(), "poles" to request.poles.toString())).also { require(validChoice(it)) }
    }

    fun nightChoice(requirementId: String, candidate: PathSessionCandidate, request: NightRehearsal.Request,
        confirmedAt: Long): AmbitionProtocolChoice {
        require(request.nightOf != null && request.nightExplicitlyChosen && request.checklist.complete) { "La liste doit être confirmée volontairement." }
        return AmbitionProtocolChoice(requirementId, conditions = baseConditions(NightRehearsal.SCOPE, candidate, request.startAt, confirmedAt) + mapOf(
            "route_id" to request.routeId, "night_of" to request.nightOf.toString(), "lights" to request.checklist.lightsCharged.toString(),
            "route_known" to request.checklist.routeDoneByDay.toString(), "contact" to request.checklist.contactAndReturnTime.toString(),
            "warm" to request.checklist.warmClothing.toString(), "fatigue" to (request.fatigue ?: NightRehearsal.Fatigue.UNKNOWN).name)).also { require(validChoice(it)) }
    }

    fun handles(selection: CapacitySelection): Boolean = selection.scopeId in setOf(TechnicalDescent.SCOPE, NightRehearsal.SCOPE)
    private fun capacity(scope: String) = when (scope) {
        TechnicalDescent.SCOPE -> "terrain.technical_descent"
        NightRehearsal.SCOPE -> "terrain.night"
        else -> null
    }
    private fun bool(value: String?) = value in setOf("true", "false")
    fun validChoice(choice: AmbitionProtocolChoice): Boolean {
        val c = choice.conditions
        val scope = c["scope_id"] ?: return false
        val allowed = common + (if (scope == TechnicalDescent.SCOPE) descent else night)
        if (capacity(scope) == null || choice.protocolId != null || choice.protocolVersion != null ||
            c.keys != allowed || c.values.any { it.isNullOrBlank() }) return false
        if (c["base_hash"]?.matches(Regex("[a-f0-9]{64}")) != true) return false
        if (c.getValue("candidate_id")!!.length > 200 || c.getValue("base_plan_id")!!.length > 200 || c.getValue("route_id")!!.length > 200) return false
        if (runCatching { LocalDate.parse(c.getValue("civil_day")) }.isFailure || c["start_at"]?.toLongOrNull()?.let { it >= 0 } != true) return false
        val confirmed = c["confirmed_at"]?.toLongOrNull() ?: return false
        val expiry = c["expires_at"]?.toLongOrNull() ?: return false
        // Canonical conditions belong to this explicitly chosen outing. P4's short-lived permit
        // is separate: it must not silently expire an already-confirmed declaration after 60 seconds.
        if (confirmed < 0 || expiry != c["start_at"]?.toLongOrNull() || expiry < confirmed) return false
        return if (scope == TechnicalDescent.SCOPE) {
            c["segment_step_id"]!!.length <= 200 && listOf("existing_descent", "marked_trail", "dry", "stage_confirmed", "poles").all { bool(c[it]) } &&
                TechnicalDescent.TerrainStage.entries.any { it.name == c["terrain_stage"] }
        } else listOf("lights", "route_known", "contact", "warm").all { bool(c[it]) } &&
            runCatching { LocalDate.parse(c.getValue("night_of")) }.isSuccess &&
            NightRehearsal.Fatigue.entries.any { it.name == c["fatigue"] }
    }

    /** Pre-P4 shape/binding validation only. It cannot manufacture a canonical source or selection. */
    fun validChoice(requirement: PathRequirement, choice: AmbitionProtocolChoice): Boolean =
        validChoice(choice) && requirement.id == choice.requirementId && requirement.selection.facets.isEmpty() &&
            requirement.selection.capacityId == capacity(choice.conditions["scope_id"].orEmpty())

    /** Presentation only: identities, hashes and replay guards remain in the trace, never in the P4 prose. */
    fun describeChoice(choice: AmbitionProtocolChoice): String? {
        if (!validChoice(choice)) return null
        val c = choice.conditions
        fun checked(key: String, label: String) =
            if (c[key] == "true") "• ☑ $label" else "• ☐ $label : non confirmé"
        return if (c["scope_id"] == TechnicalDescent.SCOPE) {
            val terrain = when (c["terrain_stage"]) {
                TechnicalDescent.TerrainStage.DRY_ROLLING.name -> "sec et roulant"
                TechnicalDescent.TerrainStage.ROOTS_AND_STONES.name -> "racines et cailloux"
                else -> "raide"
            }
            listOf("Descente technique sur une partie déjà prévue.", "Itinéraire déclaré : ${c["route_id"]}.",
                checked("existing_descent", "Descente existante"), checked("marked_trail", "Sentier balisé"),
                checked("dry", "Sol sec"), "Terrain choisi : $terrain.", checked("stage_confirmed", "Palier choisi"),
                "${if (c["poles"] == "true") "Avec" else "Sans"} bâtons.").joinToString("\n")
        } else {
            val day = LocalDate.parse(c.getValue("night_of")).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.FRENCH))
            val fatigue = when (c["fatigue"]) { NightRehearsal.Fatigue.STRONG.name -> "forte"; NightRehearsal.Fatigue.NOT_STRONG.name -> "pas de fatigue forte"; else -> "inconnue" }
            listOf("Répétition de nuit, nuit du $day.", "Itinéraire déjà connu déclaré : ${c["route_id"]}.",
                checked("lights", "Éclairages chargés"), checked("route_known", "Itinéraire parcouru de jour"),
                checked("contact", "Contact et heure de retour"), checked("warm", "Vêtement chaud"),
                "Fatigue déclarée : $fatigue.").joinToString("\n")
        }
    }

    fun descriptor(s: CapacitySelection): PathMethod? {
        val scope = s.scopeId ?: return null
        if (s.capacityId != capacity(scope) || s.facets.isNotEmpty() || s.metric != scope.substringAfter(':') ||
            s.conditions.keys != identity + ((common + if (scope == TechnicalDescent.SCOPE) descent else night) - "scope_id") ||
            s.conditions["declaration_version"] != "1" || identity.any { s.conditions[it].isNullOrBlank() }) return null
        val choice = AmbitionProtocolChoice(s.conditions.getValue("source_requirement_id"), conditions =
            s.conditions.filterKeys { it !in identity } + ("scope_id" to scope))
        if (!validChoice(choice)) return null
        val technical = scope == TechnicalDescent.SCOPE
        return PathMethod(if (technical) TechnicalDescent.METHOD else NightRehearsal.METHOD, VERSION,
            if (technical) "RunSessionsOnDemand.technicalDescent" else "RunSessionsOnDemand.nightRehearsal", s, emptySet(),
            if (technical) MethodSupport.PROXY else MethodSupport.QUALIFIED_SCOPED,
            listOf("$TEST#${if (technical) "technicalDescentReplacesSegmentWithoutVolume" else "nightRehearsalKeepsDoseAndRequiresChecklist"}"),
            AUTHORITY, listOf("Pratique déclarée sur une sortie facile existante ; aucune dose ajoutée, aucune aptitude ou niveau déduit."),
            MethodBasis.CANONICAL_DECLARATION, CanonicalDeclarationKind.AMBITION_CONFIGURATION)
    }

    /** Used by the owner's canonical selection bridge; never chooses a declaration on the person's behalf. */
    fun selection(head: Entry, goal: Goal, choice: AmbitionProtocolChoice): CapacitySelection? {
        if (head.deleted || head.kind != "goal" || head.entity != goal.id || !validChoice(choice)) return null
        val canonical = runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull() ?: return null
        val configuration = goal.ambitionConfiguration ?: return null
        if (canonical != goal || !configuration.validShape() ||
            configuration.choices.singleOrNull { it.requirementId == choice.requirementId } != choice) return null
        val scope = choice.conditions.getValue("scope_id")!!
        return CapacitySelection(capacity(scope)!!, scopeId = scope, metric = scope.substringAfter(':'), conditions =
            choice.conditions.filterKeys { it != "scope_id" }.mapValues { it.value!! } + mapOf(
                "declaration_id" to goal.id, "declaration_revision" to head.id, "declaration_version" to "1", "source_requirement_id" to choice.requirementId))
    }

    fun resolve(r: PathRequirement, facts: PathFacts): Resolved? {
        val s = r.selection
        if (descriptor(s) == null) return null
        val entries = facts.journal.entries
        if (entries.map { it.kind to it.entity }.distinct().size != entries.size) return null
        val head = entries.singleOrNull { it.kind == "goal" && it.entity == s.conditions["declaration_id"] && !it.deleted } ?: return null
        if (head.id != s.conditions["declaration_revision"] || head.recorded !in 0..facts.at) return null
        val goal = runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull() ?: return null
        val config = goal.ambitionConfiguration ?: return null
        if (goal.id != head.entity || !AmbitionAdoption.isAmbition(goal) || !Coach.active(goal) || goal.modified !in 0..facts.at ||
            !config.validShape() || config.phrase != goal.name || config.packVersion != facts.pack.version ||
            config.packFingerprint != AmbitionProtocols.packFingerprint(facts.pack)) return null
        val choice = config.choices.singleOrNull { it.requirementId == s.conditions["source_requirement_id"] } ?: return null
        if (!validChoice(choice) || selection(head, goal, choice) != s) return null
        val understood = AmbitionUnderstanding.understand(goal.name)
        if (!understood.qualification.proceeds || CheminProjector.requirements(listOf(understood), facts.pack).none {
                validChoice(it, choice) }) return null
        val c = choice.conditions.mapValues { it.value!! }
        val confirmed = c.getValue("confirmed_at").toLong()
        // Repository prepares the Goal a few milliseconds after the closed draft. Metadata writes may
        // also produce another real head. The canonical confirmed payload, not clock equality, is proof.
        if (confirmed > goal.modified || goal.modified > head.recorded || confirmed > facts.at ||
            facts.at > c.getValue("expires_at").toLong()) return null
        if (s.scopeId == NightRehearsal.SCOPE && facts.practiceRuntime?.refusal(facts) != null) return null
        if (s.scopeId == NightRehearsal.SCOPE && facts.practiceRuntime == null) return null
        return Resolved(r, goal, head, choice, c, SourceRef("goal", goal.id, head.id, head.recorded))
    }

    fun inputsAdmitted(method: PathMethod, facts: PathFacts): Boolean = descriptor(method.selection) == method &&
        resolve(PathRequirement("declaration", 0, method.selection, null, RequirementImportance.DETERMINING, "D37"), facts) != null

    fun evaluate(r: PathRequirement, facts: PathFacts): MethodOffer {
        val method = descriptor(r.selection)
        val declaration = resolve(r, facts)
        return MethodOffer(setOf(r.id), method, if (method == null) PathSeal.OUT_OF_SCOPE else PathSeal.ADAPTED,
            emptyList(), null, listOfNotNull(declaration?.source),
            if (declaration == null) listOf("La déclaration de pratique manque, a changé ou a expiré : relis ses conditions.") else emptyList(),
            emptyList())
    }

    fun apply(declaration: Resolved, existing: D37ExistingEasyOuting, facts: PathFacts): D37PracticeReport {
        val c = declaration.conditions
        val at = c.getValue("start_at").toLong()
        val zone = facts.journal.input.settings.timeZoneId ?: return D37PracticeReport(existing.plan, null, false, listOf("Précise le fuseau."), emptyList())
        return if (declaration.requirement.selection.scopeId == TechnicalDescent.SCOPE)
            RunSessionsOnDemand.technicalDescent(existing, facts.journal, facts.at, TechnicalDescent.Request(at, zone,
                c.getValue("segment_step_id"), c.getValue("route_id"), c["existing_descent"].toBoolean(), c["marked_trail"].toBoolean(),
                c["dry"].toBoolean(), TechnicalDescent.TerrainStage.valueOf(c.getValue("terrain_stage")), c["stage_confirmed"].toBoolean(), c["poles"].toBoolean()))
        else RunSessionsOnDemand.nightRehearsal(existing, facts.journal, facts.at, NightRehearsal.Request(at, zone,
            c.getValue("route_id"), LocalDate.parse(c.getValue("night_of")), true,
            NightRehearsal.Checklist(c["lights"].toBoolean(), c["route_known"].toBoolean(), c["contact"].toBoolean(), c["warm"].toBoolean()),
            NightRehearsal.Fatigue.valueOf(c.getValue("fatigue")), declaration.goal.deadline?.let {
                java.time.Instant.ofEpochMilli(it).atZone(ZoneId.of(zone)).toLocalDate() }, facts.practiceRuntime?.sleep))
    }
}
