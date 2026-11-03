package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import java.time.LocalDate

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
