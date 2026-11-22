package com.programmesport.cerveau

import com.programmesport.CoachTrajectory
import com.programmesport.Input
import com.programmesport.Pack
import com.programmesport.SourceRef
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Lot 4 — l'explication (docs/CERVEAU-COACHING.md §6). Une phrase par raison, puis les entrées
 * du journal qui la portent, datées. Rien n'est reformulé par un modèle : tout vient des
 * `SourceRef` de la décision.
 */
object CoachingExplanation {
    private val DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)

    /** « D'après 3 séances du 2 au 14 juin et 1 douleur déclarée. » ; `null` si rien n'est cité. */
    fun citedFr(sources: List<SourceRef>, zone: ZoneId): String? {
        val unique = sources.distinct()
        fun day(at: Long) = DAY.format(Instant.ofEpochMilli(at).atZone(zone).toLocalDate())
        val activities = unique.filter { it.kind == "activity" }
        val parts = buildList {
            if (activities.isNotEmpty()) {
                val times = activities.mapNotNull { it.at }.sorted()
                val span = when {
                    times.isEmpty() -> ""
                    day(times.first()) == day(times.last()) -> " du ${day(times.first())}"
                    else -> " du ${day(times.first())} au ${day(times.last())}"
                }
                add("${activities.size} séance${if (activities.size > 1) "s" else ""}$span")
            }
            unique.count { it.kind == "pain" }.takeIf { it > 0 }?.let { add("$it douleur${if (it > 1) "s" else ""} déclarée${if (it > 1) "s" else ""}") }
            unique.count { it.kind == "goal" }.takeIf { it > 0 }?.let { add("$it objectif${if (it > 1) "s" else ""}") }
        }
        if (parts.isEmpty()) return null
        return "D'après " + (if (parts.size == 1) parts.single() else parts.dropLast(1).joinToString(", ") + " et " + parts.last()) + "."
    }

    /** Les lignes à montrer pour une décision : chaque raison, puis ce qu'elle cite. */
    fun linesFr(decision: CoachingDecision, zone: ZoneId): List<String> = decision.reasons.sortedByDescending { it.verdict.ordinal }.flatMap { reason ->
        listOfNotNull(reason.whyFr, citedFr(reason.sources, zone) ?: "Rien dans ton journal sur ce point.".takeIf { reason.journalEmpty })
    }.distinct()
}

/**
 * Pont depuis les moteurs existants : la trajectoire du `Coach` devient des candidates. Les
 * séances d'une trajectoire ne sont pas datées ; chacune est donc relue seule, comme « prochaine
 * séance possible aujourd'hui ». Rien n'est écrit, et le `Coach` n'est pas modifié.
 */
object CoachingBridge {
    fun journal(input: Input) = CoachingJournal(input.activities, input.pain)

    fun candidates(trajectory: CoachTrajectory): List<SessionCandidate> = trajectory.sessions.map { s ->
        SessionCandidate(s.plan, 0, s.goals.map { it.id }.toSet(), s.priority.weight)
    }

    /** Chaque séance de la trajectoire, relue seule par le gouverneur ; clé = identifiant du plan. */
    fun review(pack: Pack, input: Input, atlas: RegionAtlas, trajectory: CoachTrajectory, now: Long, zone: ZoneId): Map<String, AdaptedSession> =
        candidates(trajectory).sortedBy { it.plan.id }.associate { c ->
            c.plan.id to CoachingBrain.propose(pack, journal(input), atlas, listOf(c), now, zone).sessions.single()
        }
}
