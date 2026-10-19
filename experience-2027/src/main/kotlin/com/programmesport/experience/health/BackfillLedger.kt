package com.programmesport.experience.health

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Couverture démontrée, sans mesure déduite ni accès fournisseur. Les journées sont semi-ouvertes. */
data class BackfillRange(val from: LocalDate, val untilExclusive: LocalDate) {
    init { require(from < untilExclusive) }
}
data class BackfillFailure(val from: LocalDate, val untilExclusive: LocalDate, val code: String, val attempts: Int)
enum class BackfillPhase { RECENT, HISTORY }

/** Format v2 additif ; les champs v1 restent lisibles. Aucun réglage de consentement dans ce registre. */
object BackfillLedger {
    const val WINDOW_DAYS = 28
    fun ranges(c: BackfillCursor): List<BackfillRange> = merge(c.coverage + listOfNotNull(
        c.confirmedFrom?.let { a -> c.confirmedUntilExclusive?.takeIf { a < it }?.let { BackfillRange(a, it) } }))
    private fun merge(input: List<BackfillRange>): List<BackfillRange> {
        val result = mutableListOf<BackfillRange>()
        input.sortedBy { it.from }.forEach { r ->
            val last = result.lastOrNull()
            if (last != null && r.from <= last.untilExclusive) result[result.lastIndex] = BackfillRange(last.from, maxOf(last.untilExclusive, r.untilExclusive))
            else result += r
        }
        return result
    }
    fun missing(c: BackfillCursor, from: LocalDate, until: LocalDate): List<BackfillRange> {
        if (from >= until) return emptyList()
        var edge = from
        val gaps = mutableListOf<BackfillRange>()
        ranges(c).forEach { r ->
            if (edge < until && r.untilExclusive > edge) {
                if (r.from > edge) gaps += BackfillRange(edge, minOf(r.from, until))
                edge = maxOf(edge, r.untilExclusive)
            }
        }
        if (edge < until) gaps += BackfillRange(edge, until)
        return gaps
    }
    fun encode(c: BackfillCursor): String = listOf("2", c.horizon?.toString().orEmpty(), if (c.historyAuthorized) "1" else "0",
        c.confirmedFrom?.toString().orEmpty(), c.confirmedUntilExclusive?.toString().orEmpty(),
        c.pendingFrom?.toString().orEmpty(), c.pendingUntilExclusive?.toString().orEmpty(), c.refusal.orEmpty(),
        c.coverage.joinToString(";") { "${it.from},${it.untilExclusive}" }, c.recentFrom?.toString().orEmpty(), c.recentUntil?.toString().orEmpty(),
        c.failures.joinToString(";") { "${it.from},${it.untilExclusive},${it.code},${it.attempts}" }, c.recentAttemptAt?.toString().orEmpty()).joinToString("|")
    fun decode(raw: String?): BackfillCursor = runCatching {
        if (raw.isNullOrBlank()) return BackfillCursor()
        val p = raw.split('|')
        require((p.size == 8 && p[0] == "1") || (p.size in 12..13 && p[0] == "2"))
        require(p[2] in listOf("0", "1"))
        fun day(s: String) = s.takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
        fun range(a: String, b: String, bounded: Boolean): Pair<LocalDate?, LocalDate?> {
            if (a.isEmpty() && b.isEmpty()) return null to null
            val from = requireNotNull(day(a)); val until = requireNotNull(day(b))
            require(from < until && (!bounded || ChronoUnit.DAYS.between(from, until) <= WINDOW_DAYS))
            return from to until
        }
        val historical = range(p[3], p[4], false); val pending = range(p[5], p[6], true)
        val coverage = if (p.size >= 12 && p[8].isNotEmpty()) p[8].split(';').map { r ->
            val a = r.split(','); require(a.size == 2); BackfillRange(LocalDate.parse(a[0]), LocalDate.parse(a[1]))
        } else emptyList()
        val failures = if (p.size >= 12 && p[11].isNotEmpty()) p[11].split(';').map { r ->
            val a = r.split(','); require(a.size == 4 && a[2].matches(Regex("[A-Z_]{1,80}")))
            val from = LocalDate.parse(a[0]); val until = LocalDate.parse(a[1]); val attempts = a[3].toInt()
            require(from < until && attempts in 1..1_000_000); BackfillFailure(from, until, a[2], attempts)
        } else emptyList()
        BackfillCursor(day(p[1]), p[2] == "1", historical.first, historical.second, pending.first, pending.second, p[7].ifEmpty { null },
            coverage, if (p.size >= 12) day(p[9]) else null, if (p.size >= 12) p[10].takeIf { it.isNotEmpty() }?.let(Instant::parse) else null, failures, if (p.size == 13) p[12].takeIf { it.isNotEmpty() }?.let(Instant::parse) else null)
    }.getOrElse { BackfillCursor() }
    fun mark(c: BackfillCursor, from: LocalDate, until: LocalDate): BackfillCursor =
        if (from < until && ChronoUnit.DAYS.between(from, until) <= WINDOW_DAYS) c.copy(pendingFrom = from, pendingUntilExclusive = until) else c
    /** Compatibilité de confirmation d'une tranche : l'hôte réel utilise confirmRead avec l'instant du début de lecture. */
    fun confirm(c: BackfillCursor, from: LocalDate, until: LocalDate): BackfillCursor {
        if (c.pendingFrom != from || c.pendingUntilExclusive != until || from >= until || ChronoUnit.DAYS.between(from, until) > WINDOW_DAYS) return c
        return append(c, BackfillRange(from, until)).copy(pendingFrom = null, pendingUntilExclusive = null)
    }
    private fun append(c: BackfillCursor, r: BackfillRange): BackfillCursor {
        val all = merge(ranges(c) + r)
        return c.copy(confirmedFrom = all.first().from, confirmedUntilExclusive = all.first().untilExclusive, coverage = all)
    }
    /** readThrough est au plus le début de la lecture : jamais demain pour une lecture à 09 h. */
    fun confirmRead(c: BackfillCursor, from: LocalDate, until: LocalDate, readThrough: Instant, zone: ZoneId, manual: Boolean): BackfillCursor {
        if (from >= until || (!manual && (c.pendingFrom != from || c.pendingUntilExclusive != until || ChronoUnit.DAYS.between(from, until) > WINDOW_DAYS))) return c
        val end = minOf(until.atStartOfDay(zone).toInstant(), readThrough)
        if (end <= from.atStartOfDay(zone).toInstant()) return c
        val fullUntil = end.atZone(zone).toLocalDate()
        var result = if (from < fullUntil) append(c, BackfillRange(from, fullUntil)) else c
        if (end.atZone(zone).toLocalDate() == readThrough.atZone(zone).toLocalDate() && (result.recentUntil == null || end >= result.recentUntil))
            result = result.copy(recentFrom = maxOf(from, end.atZone(zone).toLocalDate().minusDays(2)), recentUntil = end)
        return result.copy(pendingFrom = if (c.pendingFrom == from && c.pendingUntilExclusive == until) null else c.pendingFrom,
            pendingUntilExclusive = if (c.pendingFrom == from && c.pendingUntilExclusive == until) null else c.pendingUntilExclusive,
            failures = result.failures.filterNot { it.from == from && it.untilExclusive == until })
    }
    fun failed(c: BackfillCursor, from: LocalDate, until: LocalDate, code: String): BackfillCursor {
        require(code.matches(Regex("[A-Z_]{1,80}")))
        val count = ((c.failures.firstOrNull { it.from == from && it.untilExclusive == until }?.attempts ?: 0) + 1).coerceAtMost(1_000_000)
        return c.copy(failures = c.failures.filterNot { it.from == from && it.untilExclusive == until } + BackfillFailure(from, until, code, count),
            pendingFrom = null, pendingUntilExclusive = null)
    }
    fun retry(c: BackfillCursor, from: LocalDate? = null, until: LocalDate? = null) = c.copy(failures = if (from == null || until == null) emptyList() else c.failures.filterNot { it.from == from && it.untilExclusive == until }, refusal = null)
    fun plan(today: LocalDate, zone: ZoneId, c: BackfillCursor, horizon: LocalDate, authorized: Boolean, floor: LocalDate?, phase: BackfillPhase): BackfillPlan {
        val refusal = if (floor != null && horizon < floor && c.refusal != "PROVIDER_LIMIT") "HISTORY_PERMISSION" else if (authorized && c.refusal == "HISTORY_PERMISSION") null else c.refusal
        val working = c.copy(horizon = horizon, historyAuthorized = authorized, refusal = refusal)
        val gaps = missing(working, horizon, today)
        val start = maxOf(today.minusDays(2), horizon, floor ?: horizon)
        var kind = BackfillKind.FRESHNESS
        val request = if (phase == BackfillPhase.RECENT) {
            if (start <= today) BackfillWindow(start, today.plusDays(1)) else null
        } else {
            val gap = gaps.lastOrNull { it.untilExclusive > (floor ?: horizon) }
            if (gap == null) { kind = if (gaps.isEmpty()) BackfillKind.DONE else BackfillKind.BLOCKED; null }
            else {
                val from = maxOf(gap.from, gap.untilExclusive.minusDays(WINDOW_DAYS.toLong()), floor ?: horizon)
                val failed = c.failures.firstOrNull { it.from == from && it.untilExclusive == gap.untilExclusive }
                if (c.refusal == "PROVIDER_LIMIT" || (failed?.attempts?.let { it >= 2 } == true || failed?.code == "PROVIDER_LIMIT")) { kind = BackfillKind.BLOCKED; null }
                else { kind = if (failed != null) BackfillKind.RETRY else BackfillKind.OLDER; BackfillWindow(from, gap.untilExclusive) }
            }
        }
        val all = ranges(working).mapNotNull { r -> minOf(r.untilExclusive, today).takeIf { r.from < it }?.let { BackfillRange(r.from, it) } }
        val last = c.recentUntil?.atZone(zone)
        val coverage = all.joinToString(" ; ") { "du ${it.from} au ${it.untilExclusive.minusDays(1)}" }
        val phrase = buildString {
            append(if (coverage.isEmpty()) "Aucune journée entière confirmée comme lue." else "Lu et conservé : $coverage.")
            if (last != null) append(" Lecture récente jusqu'au ${last.toLocalDate()} à ${last.toLocalTime().withSecond(0).withNano(0)}.")
            if (gaps.isEmpty()) append(" Historique choisi rattrapé. Les derniers jours sont relus à chaque ouverture.")
            else append(" Reste à relire : " + gaps.joinToString(" ; ") { "du ${it.from} au ${it.untilExclusive.minusDays(1)}" } + ".")
            c.failures.lastOrNull { (it.attempts >= 2 || it.code == "PROVIDER_LIMIT") && it.untilExclusive <= today.minusDays(2) }?.let { f ->
                val cause = when(f.code) { "PERMISSION_REQUIRED", "HISTORY_PERMISSION" -> "autorisation absente"; "PROVIDER_LIMIT" -> "limite du fournisseur"; "LOCAL_STORAGE_ERROR" -> "stockage local indisponible"; else -> "lecture temporairement indisponible" }
                append(" Rattrapage arrêté pour la période du ${f.from} au ${f.untilExclusive.minusDays(1)} (${f.attempts} essais) : $cause. Vos données récentes continuent d'être lues.")
            }
            if (kind == BackfillKind.BLOCKED) append(" Rattrapage en attente : autorisation, limite ou essais à vérifier. Les données récentes restent indépendantes.")
        }
        val refusalFr = when {
            floor != null && horizon < floor -> "Historique ancien non autorisé avant le $floor."
            c.refusal != null -> c.refusal
            c.failures.any { it.attempts >= 2 } -> "Deux essais en échec sur une période. Réessayez explicitement."
            else -> null
        }
        return BackfillPlan(working, request, kind, all.firstOrNull()?.from, all.firstOrNull()?.untilExclusive?.minusDays(1),
            gaps.firstOrNull()?.from, gaps.lastOrNull()?.untilExclusive?.minusDays(1), refusalFr, phrase, gaps,
            unreadableBefore = floor?.takeIf { horizon < it },
            otherRefusal = refusalFr != null && floor == null)
    }
}
