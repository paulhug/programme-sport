package com.programmesport

/** Clock projection and accumulation only. All training transitions stay in SessionReducer. */
object SessionTime {
    fun validClock(c: BenchmarkClock) = c.wall >= 0 && c.mono >= 0 && c.boot.length in 1..100
    fun valid(t: Timer): Boolean {
        val duration = t.durationMillis
        val frozenMillis = t.frozenMillis
        val frozen = t.frozen
        return t.wall >= 0 && t.mono >= 0 && t.boot.length in 1..100 &&
        t.seconds >= 0 && (t.frozen == null || t.frozen in 0..t.seconds) &&
        (duration == null || duration in 0..t.seconds.toLong() * 1000 && (duration + 999) / 1000 == t.seconds.toLong()) &&
        (frozenMillis == null || frozen != null && frozenMillis in 0..(duration ?: t.seconds.toLong() * 1000) && (frozenMillis + 999) / 1000 == frozen.toLong())
    }
    fun valid(t: SessionTiming): Boolean {
        if (t.schema != 1 || !validClock(t.anchor) || t.byStageMillis.size > Stage.entries.size) return false
        var total = 0L
        for (v in t.byStageMillis.values) {
            if (v < 0 || Long.MAX_VALUE - total < v) return false
            total += v
        }
        return true
    }

    private fun reading(millis: Long) = SessionTimerReading(((millis + 999) / 1000).toInt(), millis = millis)

    fun issue(from: BenchmarkClock, now: BenchmarkClock): SessionClockIssue? = when {
        !validClock(from) || !validClock(now) -> SessionClockIssue.INVALID_CLOCK
        from.boot == "unknown" || now.boot == "unknown" -> SessionClockIssue.UNKNOWN_ORIGIN
        from.boot != now.boot -> SessionClockIssue.ORIGIN_CHANGED
        now.mono < from.mono -> SessionClockIssue.MONOTONIC_REGRESSION
        else -> null
    }

    fun remaining(t: Timer, now: BenchmarkClock): SessionTimerReading {
        if (!valid(t)) return SessionTimerReading(null, SessionClockIssue.INVALID_CLOCK)
        t.clockIssue?.let { return SessionTimerReading(null, it) }
        t.frozen?.let { return reading(t.frozenMillis ?: it.toLong() * 1000) }
        issue(BenchmarkClock(t.wall, t.mono, t.boot), now)?.let {
            return SessionTimerReading(null, it)
        }
        return reading(((t.durationMillis ?: t.seconds.toLong() * 1000) - (now.mono - t.mono)).coerceAtLeast(0))
    }

    fun freeze(t: Timer, now: BenchmarkClock): Timer {
        val r = remaining(t, now)
        return t.copy(frozen = r.seconds, frozenMillis = r.millis, clockIssue = r.issue)
    }

    fun resume(t: Timer, now: BenchmarkClock): Timer {
        require(valid(t) && validClock(now)) { "Minuteur ou horloge illisible : conserve la séance et reprends manuellement la suite." }
        if (t.clockIssue != null) return t
        val remaining = remaining(t, now)
        val millis = remaining.millis ?: return t.copy(clockIssue = remaining.issue ?: SessionClockIssue.UNKNOWN_ORIGIN)
        return Timer(now.wall, now.mono, now.boot, ((millis + 999) / 1000).toInt(), durationMillis = millis)
    }

    fun extend(t: Timer, now: BenchmarkClock): Timer {
        val ms = requireNotNull(remaining(t, now).millis) { "Origine du minuteur inconnue" }
        val span = (ms + 30000).coerceAtMost(Int.MAX_VALUE.toLong() * 1000)
        return Timer(now.wall, now.mono, now.boot, ((span + 999) / 1000).toInt(), durationMillis = span)
    }

    fun reading(s: Session, now: BenchmarkClock): SessionDurationReading {
        val timing = s.timing ?: return SessionDurationReading(0, emptyMap(), SessionClockIssue.LEGACY_NO_ORIGIN)
        require(valid(timing)) { "Horloges de séance invalides" }
        val values = timing.byStageMillis.toMutableMap()
        val anomaly = if (s.finished == null) issue(timing.anchor, now) else null
        if (s.finished == null && anomaly == null) {
            val delta = now.mono - timing.anchor.mono
            val total = values.values.sum()
            if (Long.MAX_VALUE - total < delta)
                return SessionDurationReading(total, values, SessionClockIssue.INVALID_CLOCK)
            values[s.stage] = (values[s.stage] ?: 0) + delta
        }
        return SessionDurationReading(values.values.sum(), values, timing.issue ?: anomaly)
    }

    fun advance(s: Session, now: BenchmarkClock): SessionTiming {
        require(validClock(now)) { "Horloge de commande invalide" }
        val r = reading(s, now)
        return SessionTiming(now, r.byStageMillis, r.issue)
    }
}
