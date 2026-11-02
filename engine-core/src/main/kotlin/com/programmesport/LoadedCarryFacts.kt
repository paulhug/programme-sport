package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.math.BigDecimal
import kotlin.math.abs

/** Current canonical facts only. No old head, future completion or Health grant is manufactured. */
internal object LoadedCarryFacts {
    const val DAY = 86_400_000L
    val walkingSports = setOf("walk", "hike", "ruck")
    data class State(val heads: Map<Pair<String, String>, Entry>, val activities: List<Activity>,
        val observations: List<Observation>, val withheld: Boolean) {
        fun source(kind: String, id: String, at: Long): SourceRef? = heads[kind to id]?.takeIf { !it.deleted }
            ?.let { SourceRef(kind, id, it.id, at) }
    }
    data class Weight(val kilograms: Double, val source: SourceRef)

    fun state(journal: SelfJournal, now: Long): State? {
        val rows = journal.entries
        if (rows.any { it.recorded !in 0..now } || rows.map { it.kind to it.entity }.distinct().size != rows.size ||
            rows.map { it.id }.distinct().size != rows.size) return null
        val heads = rows.associateBy { it.kind to it.entity }
        var withheld = false
        val activities = runCatching { rows.filter { it.kind == "activity" && !it.deleted }.mapNotNull { row ->
            val a = Codec.json.decodeFromString<Activity>(row.payload)
            require(a.id == row.entity && a.at >= 0)
            if (HealthGate.isHealth(a) && !HealthGate.admits(journal.input.settings, journal.health, a.at)) {
                withheld = true; null
            } else a
        } }.getOrNull() ?: return null
        val gate = HealthGate.gate(journal)
        if (gate.activities.any { value -> activities.none { it == value } }) return null
        val observations = gate.observations.filter { o ->
            val head = heads["observation" to o.id]
            head != null && !head.deleted && head.at == o.at && o.at in 0..now &&
                runCatching { Codec.json.decodeFromString<Observation>(head.payload) }.getOrNull() == o
        }
        return State(heads, activities, observations, withheld || gate.withheldHealth > 0)
    }

    fun completedWalk(a: Activity, now: Long): Boolean = a.sport in walkingSports && a.at in 0..now &&
        ActivityFacts.isCompleted(a) && a.reviewState == ReviewState.VERIFIED && a.conflicts.isEmpty() && a.context == "normal" &&
        a.targets.filter { it.block == Block.MAIN }.all { it.exercise == "walk" } &&
        a.sets.filter { it.block == Block.MAIN }.all { it.exercise == "walk" } && ActiveDuration.admissibleSeconds(a) != null

    fun loadedWalk(a: Activity): Boolean = a.sport in walkingSports &&
        (a.sport == "ruck" || a.carriedKg?.let { it.isFinite() && it > 0 } == true)
    fun loadedRun(a: Activity): Boolean = a.sport == "run" && a.carriedKg?.let { it.isFinite() && it > 0 } == true

    fun zone(journal: SelfJournal, defaultZone: ZoneId): ZoneId? {
        val declared = journal.input.settings.timeZoneId ?: return defaultZone
        return runCatching { ZoneId.of(declared) }.getOrNull()
    }

    fun amount(value: Double): String = BigDecimal.valueOf(value).round(java.math.MathContext(12, java.math.RoundingMode.DOWN)).stripTrailingZeros().toPlainString().replace('.', ',')
    fun minutes(seconds: Long): String = amount(seconds / 60.0)
    fun date(at: Long, zone: ZoneId): String = Instant.ofEpochMilli(at).atZone(zone)
        .format(DateTimeFormatter.ofPattern("d MMMM uuuu 'à' HH:mm", Locale.FRENCH))
    fun weekLabel(at: Long, now: Long, zone: ZoneId): String {
        fun monday(value: Long) = Instant.ofEpochMilli(value).atZone(zone).toLocalDate()
            .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val start = monday(at)
        return if (start == monday(now)) "Cette semaine" else "La semaine du " +
            start.format(DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.FRENCH))
    }

    /** Find the next admissible instant across every relevant observed or intended outing.
     * A future completion remains unavailable as history. Open interval boundaries preserve the existing cadence.
     */
    fun cadenceBlocker(activities: List<Activity>, now: Long, startAt: Long, days: Int, zone: ZoneId,
        relevant: (Activity) -> Boolean): String? {
        var next = startAt
        val spacing = days * DAY
        for (a in activities.filter { relevant(it) &&
            (ActivityFacts.isIntent(it) || ActivityFacts.isObserved(it) && it.at <= now) }.sortedBy { it.at }) {
            if (abs(next - a.at) < spacing)
                next = runCatching { Math.addExact(a.at, spacing) }.getOrNull()
                    ?: return "Je ne peux pas proposer de date pour l'instant."
        }
        return if (next == startAt) null else "Prochaine sortie avec sac possible le ${date(next, zone)}."
    }

    private fun weightCandidates(state: State, now: Long) = state.observations.filter {
        it.metric == "weight" && it.unit == "kg" && it.value.isFinite() && it.value > 0 &&
            it.source.origin != Origin.ESTIMATED && it.at <= now && now - it.at <= 30 * DAY
    }
    fun weightConflict(state: State, now: Long): Boolean {
        val candidates = weightCandidates(state, now)
        val last = candidates.maxOfOrNull { it.at } ?: return false
        return candidates.filter { it.at == last }.map { it.value }.distinct().size > 1
    }
    fun weight(state: State, now: Long): Weight? {
        val candidates = weightCandidates(state, now)
        val at = candidates.maxOfOrNull { it.at } ?: return null
        val latest = candidates.filter { it.at == at }
        if (latest.map { it.value }.distinct().size != 1) return null
        val chosen = latest.minByOrNull { it.id } ?: return null
        val source = state.source("observation", chosen.id, chosen.at) ?: return null
        // Reuse the existing journal weight policy after Health/source gating; no new freshness threshold.
        val known = Analytics.weight(now, listOf(chosen))?.takeUnless { it.estimated } ?: return null
        return Weight(known.kg, source)
    }

    fun commonBlockers(journal: SelfJournal, now: Long, startAt: Long, heat: LoadedHeatSignal?, running: Boolean, zone: ZoneId): List<String> = buildList {
        if (startAt < now || now < 0) add("Choisis une date à venir.")
        if (journal.input.live || journal.input.declined || journal.input.sessions.any { it.finished == null })
            add("Repos choisi ou séance en cours : attends avant cette sortie.")
        val active = journal.input.pain.filter { RestrictionGate.isOpen(it, now) }
        if (RestrictionGate.redFlag(active, now) || active.any { pain ->
                RestrictionGate.unmapped(pain.rules).isNotEmpty() ||
                    BodyLocation.affects(pain.zone, setOf("dos", "epaule", "hanche", "genou", "pied", "cheville")) ||
                    running && ("no_run" in pain.rules || "no_impact" in pain.rules)
            }) add("Douleur ou restriction active : portage en pause.")
        run {
            val day = Instant.ofEpochMilli(startAt).atZone(zone).toLocalDate()
            if (heat == null || heat.forCivilDay != day || heat.heat == LoadedHeat.UNKNOWN)
                add("Fera-t-il très chaud ce jour-là ?")
            else if (heat.heat == LoadedHeat.STRONG) add("Chaleur forte : pas de sortie avec sac.")
        }
        val discipline = if (running) "run" else "walk"
        if (journal.input.settings.availability[discipline]?.let { it != "active" } == true ||
            !running && journal.input.settings.availability["ruck"]?.let { it != "active" } == true)
            add("Pratique en pause dans tes réglages.")
    }
}
