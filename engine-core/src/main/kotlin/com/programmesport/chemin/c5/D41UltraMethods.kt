package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.PathPlacement
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId

/** D41 extends RunningPrograms; configuration is a voluntary declaration, never a test or score. */
object D41UltraMethods {
    private val identityKeys = setOf("declaration_id", "declaration_revision", "declaration_version", "source_requirement_id")
    val fields = setOf("scope_id", "cycle_start", "fatigue_week", "fatigue_previous_week", "fatigue_current_week", "race_distance_m", "race_duration_hours")
    fun handles(selection: CapacitySelection) = selection.capacityId == "energy.ultra_endurance" && selection.scopeId == UltraRunning.SCOPE

    fun context(conditions: Map<String, String?>): UltraRunning.Context? {
        if (conditions.keys != fields || conditions["scope_id"] != UltraRunning.SCOPE) return null
        fun date(key: String) = conditions[key]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        fun boolean(key: String) = when (conditions[key]) { "true" -> true; "false" -> false; else -> null }
        fun number(key: String) = conditions[key]?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
        if (listOf("fatigue_previous_week", "fatigue_current_week").any { conditions[it] != null && boolean(it) == null } ||
            listOf("cycle_start", "fatigue_week").any { conditions[it] != null && date(it) == null } ||
            listOf("race_distance_m", "race_duration_hours").any { conditions[it] != null && number(it) == null }) return null
        return UltraRunning.Context(date("cycle_start"), date("fatigue_week"), boolean("fatigue_previous_week"),
            boolean("fatigue_current_week"), number("race_distance_m"), number("race_duration_hours"))
    }
    fun validFields(conditions: Map<String, String?>): Boolean = context(conditions) != null

    fun supports(requirement: PathRequirement): Boolean = requirement.selection.capacityId == "energy.ultra_endurance" &&
        requirement.selection.facets in setOf(emptyMap(), mapOf("modality" to "run")) &&
        requirement.selection.scopeId in setOf(null, UltraRunning.SCOPE)

    fun validChoice(requirement: PathRequirement, choice: AmbitionProtocolChoice): Boolean =
        supports(requirement) && choice.requirementId == requirement.id && choice.protocolId == null &&
            choice.protocolVersion == null && choice.declarationRef == null && context(choice.conditions) != null

    fun describeChoice(choice: AmbitionProtocolChoice): String? {
        val c = context(choice.conditions) ?: return null
        if (choice.protocolId != null || choice.protocolVersion != null || choice.declarationRef != null) return null
        fun fatigue(value: Boolean?) = when (value) { true -> "forte"; false -> "pas de fatigue forte"; null -> "inconnue" }
        return listOf("Sorties longues ultra : conditions déclarées, aucune mesure ajoutée.",
            "Début de cycle : ${c.cycleStart ?: "inconnu"}.", "Semaine de fatigue : ${c.fatigueWeek ?: "inconnue"}.",
            "Fatigue précédente : ${fatigue(c.strongFatiguePreviousWeek)} ; actuelle : ${fatigue(c.strongFatigueCurrentWeek)}.",
            "Distance de l'épreuve : ${c.raceDistanceM?.let { "$it m" } ?: "inconnue"} ; durée : ${c.raceDurationHours?.let { "$it h" } ?: "inconnue"}.",
            "La base aérobie précède la progression si une sortie réelle de 90 min ou une semaine de référence manque.")
            .joinToString("\n")
    }

    /** A P4 placement consumes the current canonical weekly margins again, never a prior preview. */
    fun placementBlockers(candidate: PathSessionCandidate, facts: PathFacts, startAt: Long): List<String> {
        if (candidate.methodId != UltraRunning.METHOD || candidate.methodVersion != UltraRunning.VERSION)
            return listOf("La méthode ultra doit être relue.")
        val zone = runCatching { ZoneId.of(requireNotNull(facts.journal.input.settings.timeZoneId)) }.getOrNull()
            ?: return listOf("Déclare un fuseau valide avant de placer cette sortie.")
        if (startAt < facts.at || Instant.ofEpochMilli(startAt).atZone(zone).toLocalDate() !=
            Instant.ofEpochMilli(facts.at).atZone(zone).toLocalDate())
            return listOf("Relis la sortie et déclare la fatigue du jour choisi ; aucune déclaration future n'est supposée.")
        val resolved = facts.journal.input.goals.flatMap { goal ->
            val head = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == goal.id && !it.deleted }
                ?: return@flatMap emptyList()
            if (candidate.sources.none { it.kind == "goal" && it.id == goal.id && it.revision == head.id })
                return@flatMap emptyList()
            goal.ambitionConfiguration?.choices.orEmpty().filter { it.requirementId in candidate.requirementIds && context(it.conditions) != null }
                .mapNotNull { choice -> resolve(selection(goal.id, head.id, choice.requirementId), facts)?.let { choice.requirementId to it } }
        }
        if (resolved.size != 1) return listOf("Relis la déclaration canonique ultra et son besoin exact avant placement.")
        val (_, source) = resolved.single()
        val distance = source.context.raceDistanceM?.takeIf { it in 100.0..200_000.0 }
            ?: return listOf("Distance ultra inconnue ou hors du contrat du moteur.")
        val goal = source.goal.copy(quality = "run", metric = RunningGoals.protocolForDistance(facts.pack,
            distance).metric, target = null, unit = "s")
        val current = RunningPrograms.buildUltra(facts.pack, source.input.copy(goals = listOf(goal)),
            facts.journal.tests, facts.at, goal.id, source.context)
        if (current.stage == UltraRunning.Stage.UNKNOWN)
            return listOf("Cette sortie ultra n'est plus autorisée par les faits et la fatigue courants.")
        if (current.running.plans.none { it == candidate.plan }) {
            // D37 replaces one existing easy segment, retaining the original ultra dose/identity
            // under its typed marker. Only an exact current C4 replay may authenticate that change.
            val hasDeclaredPractice = candidate.plan.steps.any { D37PracticeMarkers.read(it.id) != null }
            val project = if (!hasDeclaredPractice) null else runCatching {
                CheminProjector.project(com.programmesport.chemin.AmbitionUnderstanding.understand(source.goal.name),
                    facts, AmbitionProtocols.selections(source.goal, facts))
            }.getOrNull()
            val replay = project?.sessions?.singleOrNull { it.id == candidate.id }
            if (replay != candidate)
                return listOf("Le volume réalisé, prévu ou les conditions de pratique ont changé : recompose cette sortie avant placement.")
        }
        return emptyList()
    }

    /** Only engine-authored ultra targets require this additional transaction-time replay. */
    fun requiresPlacementReplay(activities: List<Activity>): Boolean = activities.any { activity ->
        activity.targets.any { UltraRunning.isUltraStep(it.id) }
    }

    /** Additional refusal gate inside the existing P4 transaction, never a separate write permit. */
    fun replayPlacement(review: PathPlacement.Review, facts: PathFacts, p4CurrentIds: List<String>,
        selections: (Goal, PathFacts) -> Map<String, CapacitySelection>): List<String> {
        if (!requiresPlacementReplay(review.adoption.activities) && review.candidate.methodId != UltraRunning.METHOD)
            return emptyList()
        fun refuse() = listOf("Les faits, la fatigue ou les marges ultra ont changé : relis la sortie avant de la placer.")
        val candidate = review.candidate
        val activity = review.adoption.activities.singleOrNull() ?: return refuse()
        if (candidate.methodId != UltraRunning.METHOD || candidate.methodVersion != UltraRunning.VERSION ||
            review.sources != candidate.sources || activity.targets != candidate.plan.steps || activity.at != review.startAt)
            return refuse()
        val sources = candidate.sources.filter { it.kind == "goal" }
        val pairs = sources.mapNotNull { source -> facts.journal.entries.singleOrNull {
            it.kind == "goal" && it.entity == source.id && !it.deleted && it.id == source.revision && it.at == source.at
        }?.let { source to it } }
        val (source, head) = pairs.singleOrNull() ?: return refuse()
        val goal = runCatching { Codec.json.decodeFromString<Goal>(head.payload) }.getOrNull() ?: return refuse()
        val project = runCatching { CheminProjector.project(
            com.programmesport.chemin.AmbitionUnderstanding.understand(goal.name), facts, selections(goal, facts)) }
            .getOrNull() ?: return refuse()
        val replay = PathPlacement.prepare(project, facts, candidate.id, review.choice, p4CurrentIds)
        if (replay !is PathPlacement.Result.Ready || replay.review.candidate != candidate ||
            replay.review.startAt != review.startAt || replay.review.endAt != review.endAt ||
            replay.review.adoption.journalRevisions != review.adoption.journalRevisions) return refuse()
        val expected = replay.review.adoption.activities.single()
        if (activity.sources.size != expected.sources.size || activity.sources.any {
                it.at?.let { sourceAt -> sourceAt in review.choice.chosenAt..facts.at } != true }) return refuse()
        // A live replay may advance the clock; only the already reviewed source-read instant differs.
        val normalized = activity.copy(sources = activity.sources.mapIndexed { index, sourceEntry ->
            sourceEntry.copy(at = expected.sources[index].at) })
        if (normalized != expected) return refuse()
        return emptyList()
    }

    fun selection(goalId: String, revision: String, requirementId: String) = CapacitySelection("energy.ultra_endurance",
        mapOf("modality" to "run"), UltraRunning.SCOPE, "longest_actual_run_seconds", mapOf(
            "declaration_id" to goalId, "declaration_revision" to revision, "declaration_version" to "1", "source_requirement_id" to requirementId))

    fun descriptor(s: CapacitySelection): PathMethod? {
        if (!handles(s) || s.facets != mapOf("modality" to "run") || s.metric != "longest_actual_run_seconds" ||
            s.conditions.keys != identityKeys || s.conditions.any { it.value.isBlank() } || s.conditions["declaration_version"] != "1") return null
        return PathMethod(UltraRunning.METHOD, UltraRunning.VERSION, "RunningPrograms.buildUltra", s, emptySet(),
            MethodSupport.QUALIFIED_SCOPED, listOf(
                "engine-core/src/test/kotlin/com/programmesport/UltraRunningProgramsTest.kt#ultraLongRunGrowsAtMost15MinPerWeek",
                "engine-core/src/test/kotlin/com/programmesport/UltraRunningProgramsTest.kt#ultraBackToBackOnlyAfter3hAndEvery3Weeks",
                "engine-core/src/test/kotlin/com/programmesport/UltraRunningProgramsTest.kt#ultraOver100kmIsAccompanied",
                "engine-core/src/test/kotlin/com/programmesport/UltraRunningProgramsTest.kt#ultraWeeklyVolumeAtMost10PercentOverBestOfLast3",
                "engine-core/src/test/kotlin/com/programmesport/UltraRunningProgramsTest.kt#ultraLongRunAtMost40PercentOfWeek"),
            "docs/le-chemin/DECISION-CLAUDE-C5-V5-ULTRA.md (D41), DECISION-CLAUDE-D43-ARBITRAGES.md §1", UltraRunning.limitsFr,
            MethodBasis.CANONICAL_DECLARATION, CanonicalDeclarationKind.AMBITION_CONFIGURATION)
    }

    private data class Resolved(val goal: Goal, val entry: Entry, val context: UltraRunning.Context, val input: Input)
    private fun resolve(selection: CapacitySelection, facts: PathFacts): Resolved? {
        if (descriptor(selection) == null || facts.canonicalRevision != AmbitionAdoption.revision(facts.journal.entries) ||
            facts.journal.entries.groupBy { it.kind to it.entity }.any { it.value.size != 1 }) return null
        val e = facts.journal.entries.singleOrNull { it.kind == "goal" && it.entity == selection.conditions["declaration_id"] } ?: return null
        if (e.deleted || e.id != selection.conditions["declaration_revision"] || e.at !in 0..facts.at || e.recorded !in 0..facts.at) return null
        val g = runCatching { Codec.json.decodeFromString<Goal>(e.payload) }.getOrNull() ?: return null
        if (g.id != e.entity || !Coach.active(g) || facts.journal.input.goals.singleOrNull { it.id == g.id } != g) return null
        // SportJournalSnapshot.input intentionally omits intentions. Only canonical current heads
        // may supply the PLANNED support consumed by the weekly total/40% checks.
        val declared = facts.journal.entries.filter { it.kind == "activity" && !it.deleted }.map { row ->
            if (row.recorded !in 0..facts.at || row.at < 0) return null
            val activity = runCatching { Codec.json.decodeFromString<Activity>(row.payload) }.getOrNull() ?: return null
            if (row.entity != activity.id) return null
            activity
        }
        val intent = declared.filter { it.sport == "run" && ActivityFacts.isIntent(it) }
        if (facts.journal.input.activities.filter(ActivityFacts::isIntent).any { supplied -> supplied !in intent }) return null
        val normalizedInput = facts.journal.input.copy(activities =
            facts.journal.input.activities.filterNot(ActivityFacts::isIntent) + intent)
        val usedActivities = UltraRunning.actualRuns(normalizedInput, facts.at).map { it.first } + intent
        if (usedActivities.any { a ->
            val row = facts.journal.entries.singleOrNull { it.kind == "activity" && it.entity == a.id } ?: return@any true
            row.deleted || row.at < 0 || (!ActivityFacts.isIntent(a) && row.at > facts.at) || row.recorded !in 0..facts.at ||
                runCatching { Codec.json.decodeFromString<Activity>(row.payload) }.getOrNull() != a
        }) return null
        val c = g.ambitionConfiguration ?: return null
        if (!c.validShape() || c.phrase != g.name || c.packVersion != facts.pack.version || c.packFingerprint != AmbitionProtocols.packFingerprint(facts.pack)) return null
        val choice = c.choices.singleOrNull { it.requirementId == selection.conditions["source_requirement_id"] } ?: return null
        if (choice.protocolId != null || choice.protocolVersion != null || choice.declarationRef != null) return null
        return Resolved(g, e, context(choice.conditions) ?: return null, normalizedInput)
    }
    fun inputsAdmitted(method: PathMethod, facts: PathFacts) = descriptor(method.selection) == method && resolve(method.selection, facts) != null

    fun evaluate(requirement: PathRequirement, facts: PathFacts): MethodOffer {
        val method = descriptor(requirement.selection)
        fun refused(reason: String) = MethodOffer(setOf(requirement.id), method, PathSeal.OUT_OF_SCOPE,
            emptyList(), null, emptyList(), listOf(reason), emptyList())
        val resolved = resolve(requirement.selection, facts) ?: return refused("Choisis une déclaration ultra canonique courante et complète ; aucun cycle ni fatigue ne sont supposés.")
        if (!facts.understandingConfirmed || facts.journal.input.live || facts.journal.input.declined || requirement.target != null)
            return refused("Compréhension, repos ou cible non qualifiée : aucune prescription ultra.")
        val distance = resolved.context.raceDistanceM ?: return refused("Distance de course non déclarée : aucun format marathon n’est fabriqué depuis une durée.")
        if (distance !in 100.0..200_000.0) return refused("Distance hors du contrat du moteur de course existant.")
        val protocol = RunningGoals.protocolForDistance(facts.pack, distance)
        // Local adapter parameter only, never a canonical timed goal or invented race target.
        val goal = resolved.goal.copy(quality = "run", metric = protocol.metric, target = null, unit = "s")
        val report = RunningPrograms.buildUltra(facts.pack, resolved.input.copy(goals = listOf(goal)),
            facts.journal.tests, facts.at, goal.id, resolved.context)
        val source = SourceRef("goal", resolved.goal.id, resolved.entry.id, resolved.entry.at)
        val activitySources = (UltraRunning.actualRuns(resolved.input, facts.at).map { it.first } +
            resolved.input.activities.filter { it.sport == "run" && ActivityFacts.isIntent(it) }).distinctBy { it.id }.map { a ->
            val head = facts.journal.entries.singleOrNull { it.kind == "activity" && it.entity == a.id && !it.deleted }
            // Future placement consumes a known declaration, never a future realized performance.
            SourceRef("activity", a.id, head?.id, if (ActivityFacts.isIntent(a)) head?.recorded else a.at)
        }
        val seal = when (report.ceiling) {
            UltraRunning.Ceiling.ACCOMPANIED -> PathSeal.ACCOMPANIED
            UltraRunning.Ceiling.ADAPTED -> PathSeal.ADAPTED
            UltraRunning.Ceiling.UNKNOWN -> PathSeal.OUT_OF_SCOPE
        }
        val blockers = if (report.running.plans.isNotEmpty()) emptyList() else report.running.blockers
        return MethodOffer(setOf(requirement.id), method, seal, report.running.plans, goal, listOf(source) + activitySources,
            blockers, listOf("Plus longue sortie réellement documentée : " + (report.longestActual?.let { "${ActiveDuration.admissibleSeconds(it)} s, le ${it.at}." } ?: "inconnue.")),
            report.notices + if (report.stage == UltraRunning.Stage.BASE) report.running.blockers else emptyList())
    }
}
