package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.PathPlacement
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** D38 canonical adapter. The two existing qualified helpers remain the only physical policies. */
object D38LoadedMethods {
    const val WALK_SCOPE = "terrain.loaded_carry_endurance:loaded_walk"
    const val KIT_SCOPE = "terrain.loaded_carry_endurance:race_kit_run"
    const val WALK_METHOD = "method:loaded_walk_progression_v1"
    const val KIT_METHOD = "method:race_kit_run_v1"
    val walkFields = setOf("scope_id", "carried_kg", "terrain", "change", "duration_minutes", "for_civil_day", "heat")
    val kitFields = setOf("scope_id", "carried_kg", "for_civil_day", "heat", "candidate_id", "base_plan_id", "base_hash")
    private val identities = setOf("declaration_id", "declaration_revision", "declaration_version", "source_requirement_id")
    private val notes = listOf("Ces plafonds sont des précautions, pas une norme pour tout le monde.",
        "Les portés lourds renforcent, mais ne remplacent pas la marche avec sac.")

    fun handles(selection: CapacitySelection) = selection.capacityId == "terrain.loaded_carry_endurance" &&
        selection.scopeId in setOf(WALK_SCOPE, KIT_SCOPE)
    fun supports(requirement: PathRequirement) = requirement.selection.capacityId == "terrain.loaded_carry_endurance" &&
        requirement.selection.facets.isEmpty() && requirement.selection.scopeId in setOf(null, WALK_SCOPE, KIT_SCOPE)

    private fun decimal(text: String?): BigDecimal? = text?.takeIf { it.matches(Regex("[0-9]+(?:[.,][0-9]+)?")) }
        ?.replace(',', '.')?.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
    fun minutesToSeconds(text: String?): Long? = decimal(text)?.let {
        runCatching { it.multiply(BigDecimal.valueOf(60)).longValueExact() }.getOrNull()?.takeIf { seconds -> seconds > 0 }
    }
    private fun kilograms(text: String?) = decimal(text)?.toDouble()?.takeIf { it.isFinite() && it > 0 }
    private fun day(text: String?) = text?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    private inline fun <reified T : Enum<T>> enum(text: String?): T? = text?.let { runCatching { enumValueOf<T>(it) }.getOrNull() }

    fun validFields(conditions: Map<String, String?>): Boolean {
        val scope = conditions["scope_id"]
        val fields = when (scope) { WALK_SCOPE -> walkFields; KIT_SCOPE -> kitFields; else -> return false }
        if (conditions.keys != fields || conditions["carried_kg"]?.let { kilograms(it) == null } == true ||
            conditions["for_civil_day"]?.let { day(it) == null } == true ||
            conditions["heat"]?.let { enum<LoadedHeat>(it) == null } == true) return false
        return if (scope == WALK_SCOPE) {
            conditions["terrain"]?.let { enum<LoadedTerrain>(it) == null } != true &&
                conditions["change"]?.let { enum<CarryChange>(it) == null } != true &&
                conditions["duration_minutes"]?.let { minutesToSeconds(it) == null } != true
        } else listOf("candidate_id", "base_plan_id", "base_hash").all { key ->
            conditions[key]?.let { it.isNotBlank() && it.length <= 1024 && it.none(Char::isISOControl) } != false
        }
    }
    fun validChoice(requirement: PathRequirement, choice: AmbitionProtocolChoice) = supports(requirement) &&
        choice.requirementId == requirement.id && choice.protocolId == null && choice.protocolVersion == null &&
        choice.declarationRef == null && validFields(choice.conditions)

    fun describeChoice(choice: AmbitionProtocolChoice): String? {
        if (choice.protocolId != null || choice.protocolVersion != null || choice.declarationRef != null || !validFields(choice.conditions)) return null
        val c = choice.conditions
        val method = if (c["scope_id"] == WALK_SCOPE) "Marche avec sac" else "Sac de course sur une sortie facile"
        val bag = kilograms(c["carried_kg"])?.let { "${BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',')} kg" } ?: "poids inconnu"
        val heat = when (enum<LoadedHeat>(c["heat"])) { LoadedHeat.NOT_STRONG -> "pas de chaleur forte"; LoadedHeat.STRONG -> "chaleur forte"; else -> "chaleur inconnue" }
        val terrain = when (enum<LoadedTerrain>(c["terrain"])) { LoadedTerrain.FLAT -> "plat"; LoadedTerrain.HILLY -> "vallonné"; else -> "terrain inconnu" }
        return listOfNotNull("$method : $bag.", "Jour : ${c["for_civil_day"] ?: "inconnu"} ; $heat.",
            if (c["scope_id"] == WALK_SCOPE) "$terrain ; ${c["duration_minutes"]?.let { "$it min demandées" } ?: "durée inconnue"}." else null)
            .joinToString("\n")
    }

    fun selection(goalId: String, revision: String, requirementId: String, scope: String): CapacitySelection =
        CapacitySelection("terrain.loaded_carry_endurance", emptyMap(), scope,
            if (scope == WALK_SCOPE) "loaded_walk_actual_duration_seconds" else "race_kit_existing_easy_outing",
            mapOf("declaration_id" to goalId, "declaration_revision" to revision, "declaration_version" to "1",
                "source_requirement_id" to requirementId))
    fun descriptor(selection: CapacitySelection): PathMethod? {
        if (!handles(selection) || selection.facets.isNotEmpty() || selection.conditions.keys != identities ||
            selection.conditions.any { it.value.isBlank() } || selection.conditions["declaration_version"] != "1" ||
            selection != selection(selection.conditions.getValue("declaration_id"),
                selection.conditions.getValue("declaration_revision"), selection.conditions.getValue("source_requirement_id"), selection.scopeId!!)) return null
        val walking = selection.scopeId == WALK_SCOPE
        return PathMethod(if (walking) WALK_METHOD else KIT_METHOD,
            if (walking) LoadedWalkPrograms.VERSION else RaceKitRun.VERSION,
            if (walking) "LoadedWalkPrograms.build" else "RaceKitRun.apply", selection, emptySet(),
            MethodSupport.QUALIFIED_SCOPED, listOf("engine-core/src/test/kotlin/com/programmesport/" +
                if (walking) "LoadedWalkProgramsTest.kt#loadedWalkChangesOneVariableAtATime"
                else "RaceKitRunTest.kt#raceKitRunKeepsDoseAndCaps3kg"),
            "docs/le-chemin/DECISION-CLAUDE-C5-V3-PORTAGE.md (D38)", notes,
            MethodBasis.CANONICAL_DECLARATION, CanonicalDeclarationKind.AMBITION_CONFIGURATION)
    }

    internal data class Resolved(val requirement: PathRequirement, val goal: Goal, val head: Entry,
        val choice: AmbitionProtocolChoice) {
        val fields get() = choice.conditions
        val source get() = SourceRef("goal", goal.id, head.id, head.at)
        val carriedKg get() = kilograms(fields["carried_kg"])
        val civilDay get() = day(fields["for_civil_day"])
        val heat get() = civilDay?.let { date -> enum<LoadedHeat>(fields["heat"])?.let { LoadedHeatSignal(date, it) } }
        fun walkRequest(): LoadedWalkRequest? {
            val change = enum<CarryChange>(fields["change"]) ?: return null
            return LoadedWalkRequest(carriedKg, enum(fields["terrain"]), change, minutesToSeconds(fields["duration_minutes"]), heat)
        }
    }
    internal fun resolve(requirement: PathRequirement, facts: PathFacts): Resolved? {
        val selection = requirement.selection
        if (descriptor(selection) == null || facts.canonicalRevision != AmbitionAdoption.revision(facts.journal.entries) ||
            facts.journal.entries.groupBy { it.kind to it.entity }.any { it.value.size != 1 }) return null
        val head = facts.journal.entries.singleOrNull { it.kind == "goal" && !it.deleted &&
            it.entity == selection.conditions["declaration_id"] && it.id == selection.conditions["declaration_revision"] } ?: return null
        if (head.at !in 0..facts.at || head.recorded !in 0..facts.at) return null
        val goal = runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull() ?: return null
        val configuration = goal.ambitionConfiguration ?: return null
        if (goal.id != head.entity || !AmbitionAdoption.isAmbition(goal) || !Coach.active(goal) ||
            goal.modified !in 0..facts.at || facts.journal.input.goals.singleOrNull { it.id == goal.id } != goal ||
            !configuration.validShape() || configuration.phrase != goal.name || configuration.packVersion != facts.pack.version ||
            configuration.packFingerprint != AmbitionProtocols.packFingerprint(facts.pack)) return null
        val choice = configuration.choices.singleOrNull { it.requirementId == selection.conditions["source_requirement_id"] } ?: return null
        val real = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(goal.name)), facts.pack)
            .singleOrNull { it.id == choice.requirementId } ?: return null
        if (!validChoice(real, choice) || choice.conditions["scope_id"] != selection.scopeId) return null
        return Resolved(requirement, goal, head, choice)
    }
    fun inputsAdmitted(method: PathMethod, facts: PathFacts) = descriptor(method.selection) == method &&
        resolve(PathRequirement(method.selection.conditions["source_requirement_id"].orEmpty(), 0,
            method.selection, null, RequirementImportance.DETERMINING, "D38"), facts) != null

    internal fun start(resolved: Resolved, facts: PathFacts): Long? {
        val zone = runCatching { ZoneId.of(requireNotNull(facts.journal.input.settings.timeZoneId)) }.getOrNull() ?: return null
        val date = resolved.civilDay ?: return null
        val today = Instant.ofEpochMilli(facts.at).atZone(zone).toLocalDate()
        return when { date < today -> null; date == today -> facts.at; else -> CivilInstant.startOfDay(date, zone) }
    }
    /** The single C4 ledger may reserve only the explicitly declared weather day. */
    fun allowedCivilDay(offer: MethodOffer, facts: PathFacts): String? = offer.method?.takeIf { it.id == WALK_METHOD }
        ?.let { method -> resolve(PathRequirement(method.selection.conditions.getValue("source_requirement_id"), 0,
            method.selection, null, RequirementImportance.DETERMINING, "D38"), facts)?.civilDay?.toString() }

    private fun walkReport(resolved: Resolved, facts: PathFacts, startAt: Long): LoadedWalkReport? {
        val request = resolved.walkRequest() ?: return null
        val zone = runCatching { ZoneId.of(requireNotNull(facts.journal.input.settings.timeZoneId)) }.getOrNull() ?: return null
        val report = LoadedWalkPrograms.build(facts.pack, facts.journal, facts.at, startAt, request, zone)
        val identity = AssistantGateway.digest((resolved.goal.id + "\u0000" + resolved.choice.requirementId + "\u0000" +
            resolved.fields.toSortedMap().entries.joinToString("\u0000") { "${it.key}=${it.value}" }).toByteArray(Charsets.UTF_8))
        // The existing helper embeds its read clock in ids. Keep all physical fields exact,
        // while assigning this adapter's closed stable identities for C7 and P4 replays.
        return report.copy(plan = report.plan?.copy(id = "d38-loaded-walk/$identity", steps = report.plan.steps.mapIndexed { index, step ->
            step.copy(id = "d38-loaded-walk/$identity/$index") }))
    }

    fun evaluate(requirement: PathRequirement, facts: PathFacts): MethodOffer {
        val method = descriptor(requirement.selection)
        fun refused(reason: String, seal: PathSeal = PathSeal.OUT_OF_SCOPE, sources: List<SourceRef> = emptyList()) =
            MethodOffer(setOf(requirement.id), method, seal, emptyList(), null, sources, listOf(reason), emptyList())
        val resolved = resolve(requirement, facts) ?: return refused("Renseigne les conditions de ta sortie avec sac.")
        if (!facts.understandingConfirmed || facts.journal.input.live || facts.journal.input.declined || requirement.target != null)
            return refused("Relis ton objectif ou termine ta séance avant cette sortie.")
        val start = start(resolved, facts) ?: return refused("Choisis le jour de ta sortie.")
        if (requirement.selection.scopeId == KIT_SCOPE) {
            if (listOf("candidate_id", "base_plan_id", "base_hash").any { resolved.fields[it] == null })
                return refused("Choisis une sortie facile déjà proposée.")
            if (resolved.goal.deadline == null) return refused("Choisis une date d'échéance.")
            if (resolved.carriedKg == null || resolved.carriedKg!! > RaceKitRun.MAX_KG)
                return refused("Poids de ton sac de course (3 kg au plus).")
            val conditions = LoadedCarryFacts.commonBlockers(facts.journal, facts.at, start, resolved.heat, true,
                ZoneId.of(facts.journal.input.settings.timeZoneId!!))
            return MethodOffer(setOf(requirement.id), method, PathSeal.ADAPTED, emptyList(), null,
                listOf(resolved.source), conditions, emptyList(), listOf("Même sortie facile, même durée et même intensité ; sac réel déclaré."))
        }
        val report = walkReport(resolved, facts, start)
            ?: return refused("Choisis de commencer, maintenir ou ajuster ta sortie.")
        return MethodOffer(setOf(requirement.id), method,
            if (report.accompanied) PathSeal.ACCOMPANIED else if (report.plan == null) PathSeal.OUT_OF_SCOPE else PathSeal.BUILT,
            listOfNotNull(report.plan), null, (listOf(resolved.source) + report.sources).distinct(), report.blockers,
            emptyList(), report.notes, carriedKg = report.dose?.carriedKg)
    }

    internal fun candidateDeclaration(candidate: PathSessionCandidate, facts: PathFacts): Resolved? {
        val matches = facts.journal.input.goals.flatMap { goal ->
            val head = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goal.id && !it.deleted }
                ?: return@flatMap emptyList()
            goal.ambitionConfiguration?.choices.orEmpty().filter { choice ->
                choice.requirementId in candidate.requirementIds && choice.conditions["scope_id"] in setOf(WALK_SCOPE, KIT_SCOPE)
            }.mapNotNull { choice -> resolve(PathRequirement(choice.requirementId, 0,
                selection(goal.id, head.id, choice.requirementId, choice.conditions.getValue("scope_id")!!), null,
                RequirementImportance.DETERMINING, "D38"), facts)?.takeIf { it.source in candidate.sources } }
        }
        return matches.singleOrNull()
    }
    fun placementBlockers(candidate: PathSessionCandidate, facts: PathFacts, startAt: Long): List<String> {
        if (candidate.methodId != WALK_METHOD && candidate.carriedKg == null) return emptyList()
        val resolved = candidateDeclaration(candidate, facts) ?: return listOf("Relis les conditions de ton sac.")
        val zone = runCatching { ZoneId.of(requireNotNull(facts.journal.input.settings.timeZoneId)) }.getOrNull()
            ?: return listOf("Vérifie le fuseau de ta sortie.")
        if (resolved.civilDay != Instant.ofEpochMilli(startAt).atZone(zone).toLocalDate() || candidate.carriedKg != resolved.carriedKg)
            return listOf("Le jour ou le poids du sac a changé : relis la sortie.")
        if (resolved.requirement.selection.scopeId == WALK_SCOPE) {
            val report = walkReport(resolved, facts, startAt) ?: return listOf("Relis les conditions de marche avec sac.")
            return report.blockers + if (report.plan != candidate.plan || report.dose?.carriedKg != candidate.carriedKg)
                listOf("Ta marche a changé : relis la sortie.") else emptyList()
        }
        return D38LoadedProjection.kitPlacementBlockers(candidate, facts, startAt, resolved)
    }
    fun requiresPlacementReplay(activities: List<Activity>) = activities.any { activity ->
        activity.targets.any { it.id.startsWith("d38-loaded-walk/") }
    }
    fun replayPlacement(review: PathPlacement.Review, facts: PathFacts, p4CurrentIds: List<String>,
        selections: (Goal, PathFacts) -> Map<String, CapacitySelection>): List<String> {
        if (!requiresPlacementReplay(review.adoption.activities) && review.adoption.activities.none { it.carriedKg != null } &&
            review.candidate.methodId != WALK_METHOD &&
            review.candidate.carriedKg == null) return emptyList()
        fun refused() = listOf("Ta sortie avec sac a changé : relis-la.")
        val resolved = candidateDeclaration(review.candidate, facts) ?: return refused()
        val activity = review.adoption.activities.singleOrNull() ?: return refused()
        if (review.candidate.carriedKg?.let { it.isFinite() && it > 0 } != true ||
            resolved.requirement.selection.scopeId == WALK_SCOPE &&
                (review.candidate.methodId != WALK_METHOD || review.candidate.methodVersion != LoadedWalkPrograms.VERSION)) return refused()
        if (review.sources != review.candidate.sources || activity.targets != review.candidate.plan.steps ||
            activity.carriedKg != review.candidate.carriedKg || activity.at != review.startAt) return refused()
        val project = runCatching { CheminProjector.project(AmbitionUnderstanding.understand(resolved.goal.name), facts,
            selections(resolved.goal, facts)) }.getOrNull() ?: return refused()
        val replay = PathPlacement.prepare(project, facts, review.candidate.id, review.choice, p4CurrentIds)
        if (replay !is PathPlacement.Result.Ready || replay.review.candidate != review.candidate ||
            replay.review.startAt != review.startAt || replay.review.endAt != review.endAt ||
            replay.review.adoption.journalRevisions != review.adoption.journalRevisions) return refused()
        val expected = replay.review.adoption.activities.single()
        if (activity.sources.size != expected.sources.size || activity.sources.any {
                it.at?.let { readAt -> readAt in review.choice.chosenAt..facts.at } != true }) return refused()
        val normalized = activity.copy(sources = activity.sources.mapIndexed { index, source -> source.copy(at = expected.sources[index].at) })
        return if (normalized == expected) emptyList() else refused()
    }
}
