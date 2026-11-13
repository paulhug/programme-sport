package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.HeldPathCodec
import kotlinx.serialization.encodeToString

/** D-28/D-43: one authorization projection for current facts and immutable C7 references.
 * The raw journal remains local. In particular, a Goal's historical held document is never
 * retained in the Assistant's otherwise filtered journal.
 */
object AssistantPathFacts {
    fun fromEntries(pack: Pack, heads: List<Entry>, at: Long, healthAllowed: Boolean): PathFacts {
        val projected = entries(heads, healthAllowed)
        return AmbitionAdoption.facts(pack, projected, at).let { facts -> facts.copy(
            journal = facts.journal.copy(input = facts.journal.input.copy(settings =
                facts.journal.input.settings.copy(assistantHealthAccess = healthAllowed)),
                health = HealthReadGrant.absent()), assistantHealthAuthorized = healthAllowed)
        }
    }

    /** The same rules as AssistantModelPrivacy: denial withholds every observation and
     * every activity recognized as Health, including legacy imported/measured origins.
     * TestResult has no typed source: a non-manual test cannot establish a non-Health origin.
     * No measurement is inferred from a label, an ID, or a free-text reason.
     */
    fun entries(heads: List<Entry>, healthAllowed: Boolean): List<Entry> {
        // Resolve against the original heads, before withholding raw or Health context.
        val provenance=CanonicalActivityProvenance.fromCurrent(heads)
        val allowed = heads.filterNot { it.kind in setOf("assistant_turn", "conversation_meta") }
            .filter { entry -> healthAllowed || when (entry.kind) {
                "observation" -> false // Do not decode a withheld observation payload.
                "activity" -> runCatching {
                    provenance.read(Codec.json.decodeFromString<Activity>(entry.payload)).shareableWithoutHealth
                }.getOrDefault(false)
                "raw_activity" -> runCatching {
                    !AssistantModelPrivacy.containsHealth(Codec.json.decodeFromString<RawActivityObservation>(entry.payload).activity)
                }.getOrDefault(false)
                "test" -> entry.source == "manual"
                else -> true
            } }
        val tests = allowed.filter { it.kind == "test" }.map { it.entity }.toSet()
        return allowed.filter { entry -> entry.kind != "battery_result_link" || entry.deleted ||
            Codec.json.decodeFromString<BatteryResultLink>(entry.payload).testId in tests
        }.map { entry ->
            val stripped = HeldPathCodec.strip(entry)
            if (!healthAllowed && stripped.kind == "settings" && !stripped.deleted) stripped.copy(payload =
                Codec.json.encodeToString(Codec.json.decodeFromString<Settings>(stripped.payload)
                    .copy(assistantHealthAccess = false))) else stripped
        }
    }

    /** Historical context keeps its original equipment seed and clock. Authorization never
     * replaces a missing reference or changes a persisted event.
     */
    fun journal(journal: SelfJournal, healthAllowed: Boolean): SelfJournal {
        val provenance=CanonicalActivityProvenance.fromCurrent(journal.entries)
        val allowedEntries = entries(journal.entries, healthAllowed)
        val allowedTests = allowedEntries.filter { it.kind == "test" && !it.deleted }.map { it.entity }.toSet()
        return journal.copy(
            input = journal.input.copy(
                goals = journal.input.goals.map { it.copy(heldPath = null) },
                activities = if (healthAllowed) journal.input.activities else
                    journal.input.activities.filter {provenance.read(it).shareableWithoutHealth},
                settings = journal.input.settings.copy(assistantHealthAccess = healthAllowed)),
            observations = if (healthAllowed) journal.observations else emptyList(),
            tests = journal.tests.filter { it.id in allowedTests }, entries = allowedEntries,
            health = if (healthAllowed) journal.health else HealthReadGrant.absent())
    }
}
