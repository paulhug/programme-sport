package com.programmesport.experience.health

import com.programmesport.healtharchive.HealthDashboardValue
import com.programmesport.healtharchive.SleepOverview
import com.programmesport.healtharchive.SleepPhase
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

/**
 * **DONNÉES DE DÉMONSTRATION** — synthétiques, déterministes, sans aucune donnée réelle d'une
 * personne. Servent aux tests du moteur et au prototype vivant ; jamais embarquées dans l'app.
 * Sources fictives nommées « DÉMO » pour qu'aucune capture ne puisse passer pour une vraie mesure.
 */
object HealthDemo {
    val zone: ZoneId = ZoneId.of("Europe/Paris")
    val now: ZonedDateTime = ZonedDateTime.of(2026, 10, 9, 9, 30, 0, 0, zone)
    val today: LocalDate = now.toLocalDate()

    const val WATCH = "[\"samsung_direct\",\"com.sec.android.app.shealth\",\"DEMO-W\",\"Samsung\",\"Galaxy Watch (DÉMO)\"]"
    const val PHONE = "[\"health_connect\",\"com.demo.steps\",\"DEMO-P\",\"Demo\",\"Téléphone (DÉMO)\"]"
    const val SCALE = "[\"health_connect\",\"com.demo.scale\",\"DEMO-S\",\"Demo\",\"Balance (DÉMO)\"]"
    const val WATCH_FR = "Samsung Health · Samsung direct · Galaxy Watch (DÉMO)"
    const val PHONE_FR = "Application de pas (DÉMO) · Health Connect · Téléphone (DÉMO)"
    const val SCALE_FR = "Balance (DÉMO) · Health Connect"

    private var counter = 0
    fun value(metric: String, family: String, label: String, v: Number, unit: String, at: Instant, source: String = WATCH_FR, key: String = WATCH, revision: String? = null) =
        HealthDashboardValue(metric, family, label, BigDecimal(v.toString()), unit, at, revision ?: "demo-rev-${counter++}", source, "fields.$metric", key)

    private fun at(day: LocalDate, h: Int, m: Int = 0) = day.atTime(h, m).atZone(zone).toInstant()

    /** FC au repos quotidienne sur 90 jours, avec deux silences (3 jours il y a 20 jours, une semaine il y a 60 jours). */
    fun resting(days: Int = 90): List<HealthDashboardValue> {
        val r = Random(7)
        return (0 until days).mapNotNull { i ->
            val d = today.minusDays(i.toLong())
            if (i in 20..22 || i in 58..64) return@mapNotNull null
            val base = 55 + (if (i < 5) 1 else 0) + r.nextInt(-3, 4)
            value("resting_heart_rate", "Cardio", "Fréquence cardiaque au repos", base, "bpm", at(d, 6, 25 + r.nextInt(0, 30)))
        }
    }

    /** FC fine d'aujourd'hui, toutes les 5 min de 0 h à 9 h 25, montre retirée de 3 h 10 à 4 h 40, course de 7 h à 7 h 40. */
    fun heartToday(): List<HealthDashboardValue> {
        val r = Random(11)
        return (0 until 114).mapNotNull { i ->
            val t = today.atStartOfDay(zone).plusMinutes(5L * i)
            val minutes = t.hour * 60 + t.minute
            if (minutes in 190..279) return@mapNotNull null
            val running = minutes in 420..460
            val bpm = if (running) 135 + r.nextInt(-8, 20) else if (minutes < 380) 52 + r.nextInt(-3, 6) else 68 + r.nextInt(-6, 12)
            value("heart_rate", "Cardio", "Fréquence cardiaque", bpm, "bpm", t.toInstant(), revision = "demo-hr-${today}", key = WATCH)
                .let { it.copy(path = "fields.samples[$i].beatsPerMinute") }
        }
    }

    /** Pas par intervalle horaire (téléphone) sur 35 jours, deux jours sans réception, aujourd'hui en cours. */
    fun steps(days: Int = 35): List<HealthDashboardValue> {
        val r = Random(3)
        return (0 until days).flatMap { i ->
            val d = today.minusDays(i.toLong())
            if (i == 9 || i == 10) return@flatMap emptyList()
            val lastHour = if (i == 0) 9 else 22
            (7..lastHour).map { h -> value("steps", "Activité", "Pas · intervalle source", r.nextInt(80, 1400), "count", at(d, h), PHONE_FR, PHONE).copy(until = at(d, h).plusSeconds(3600)) }
        }
    }

    /** Pesées irrégulières sur 150 jours, avec un mois sans pesée. */
    fun weight(): List<HealthDashboardValue> {
        val r = Random(5)
        return (0 until 150 step 4).filter { it !in 40..70 }.map { i ->
            val kg = BigDecimal(74.8 - i * 0.012 + r.nextDouble(-0.4, 0.4)).setScale(1, RoundingMode.HALF_UP)
            value("weight", "Corps", "Poids", kg, "kg", at(today.minusDays(i.toLong()), 7, 5), SCALE_FR, SCALE)
        }
    }

    fun hrv(): List<HealthDashboardValue> {
        val r = Random(9)
        return (1 until 40).map { i -> value("hrv_rmssd", "Récupération", "Variabilité cardiaque RMSSD", 38 + r.nextInt(-8, 9), "ms", at(today.minusDays(i.toLong()), 6, 30)) } +
            value("hrv_rmssd", "Récupération", "Variabilité cardiaque RMSSD", 61, "ms", at(today, 6, 31))
    }

    fun oxygen(): List<HealthDashboardValue> = (0 until 6).map { i -> value("oxygen", "Cardio", "Saturation en oxygène", 96 + i % 3, "%", at(today.minusDays(i * 3L), 3, 10)) }

    /** Tension : trois mesures complètes et une systolique seule (paire absente, jamais devinée). */
    fun pressure(): List<HealthDashboardValue> = listOf(1L, 8L, 15L).flatMap { d ->
        val rev = "demo-bp-$d"; val t = at(today.minusDays(d), 8, 15)
        listOf(value("systolic", "Cardio", "Pression systolique", 118 + d, "mmHg", t, revision = rev).copy(path = "fields.SYSTOLIC"),
            value("diastolic", "Cardio", "Pression diastolique", 76 + d / 4, "mmHg", t, revision = rev).copy(path = "fields.DIASTOLIC"))
    } + value("systolic", "Cardio", "Pression systolique", 125, "mmHg", at(today.minusDays(20), 8, 0), revision = "demo-bp-alone")

    /** Nuits : phases synthétiques, une nuit sans phases, une nuit vue par deux sources, deux nuits absentes. */
    fun nights(count: Int = 60): List<SleepNightInput> {
        val r = Random(13)
        return (0 until count).mapNotNull { i ->
            val wake = today.minusDays(i.toLong())
            if (i == 4 || i == 17) return@mapNotNull null
            // Coucher entre 22 h 50 et 0 h 25 : l'heure peut franchir minuit, la date suit.
            val bed = wake.minusDays(1).atTime(22, 50).atZone(zone).plusMinutes(r.nextLong(0, 95)).toInstant()
            val end = wake.atTime(LocalTime.of(6, 40).plusMinutes(r.nextLong(0, 70))).atZone(zone).toInstant()
            val rev = "demo-sleep-$i"
            val phases = if (i == 2) emptyList() else hypnogram(bed, end, rev, r)
            val overview = phases.takeIf { it.isNotEmpty() }?.let(::overview)
            val provided = overview?.asleepSeconds ?: BigDecimal(Duration.between(bed, end).seconds - 1800)
            SleepNightInput("demo-night-$i", bed, end, overview ?: SleepOverview(emptyList(), emptyMap(), null, null, null,
                BigDecimal(Duration.between(bed, end).seconds), null, emptyList()),
                provided, WATCH_FR, if (i % 3 == 0) BigDecimal(70 + r.nextInt(0, 20)) else null, listOf(WATCH_FR) + if (i == 1) listOf(PHONE_FR) else emptyList(),
                observations = if (i == 1) 2 else 1, evidenceRevision = rev)
        }
    }

    private fun hypnogram(bed: Instant, end: Instant, rev: String, r: Random): List<SleepPhase> {
        val out = ArrayList<SleepPhase>(); var t = bed; var i = 0
        val cycle = listOf("LIGHT", "DEEP", "LIGHT", "REM")
        while (t < end) {
            val stage = if (i > 0 && r.nextInt(0, 9) == 0) "AWAKE" else cycle[i % cycle.size]
            val minutes = when (stage) { "DEEP" -> r.nextLong(15, 45); "REM" -> r.nextLong(10, 30); "AWAKE" -> r.nextLong(2, 9); else -> r.nextLong(20, 50) }
            val e = minOf(end, t.plusSeconds(minutes * 60))
            out += SleepPhase(stage, t, e, rev, "fields.SLEEP_STAGE[$i]"); t = e; i++
        }
        return out
    }

    private fun overview(phases: List<SleepPhase>): SleepOverview {
        fun s(p: SleepPhase) = BigDecimal(Duration.between(p.start, p.end).seconds)
        val totals = phases.groupBy { it.stage }.mapValues { (_, l) -> l.fold(BigDecimal.ZERO) { a, p -> a + s(p) } }
        val covered = totals.values.fold(BigDecimal.ZERO, BigDecimal::add)
        val awake = totals["AWAKE"] ?: BigDecimal.ZERO
        val awakenings = phases.zipWithNext().count { (a, b) -> a.stage != "AWAKE" && b.stage == "AWAKE" }
        return SleepOverview(phases, totals, covered - awake, awake, covered, BigDecimal(Duration.between(phases.first().start, phases.last().end).seconds), awakenings, emptyList())
    }

    fun activities(): List<ActivityEventInput> = listOf(
        ActivityEventInput("demo-run-today", "Course à pied", at(today, 7, 0), at(today, 7, 41), BigDecimal(2410), BigDecimal(7820), BigDecimal(512),
            listOf(WATCH_FR, PHONE_FR), observations = 2, evidenceRevision = "demo-run-rev"),
        ActivityEventInput("demo-bike", "Vélo", at(today.minusDays(3), 18, 5), at(today.minusDays(3), 19, 20), null, BigDecimal(24300), null,
            listOf(WATCH_FR), conflictsFr = listOf("distance")),
        ActivityEventInput("demo-strength", "Renforcement", at(today.minusDays(5), 12, 30), at(today.minusDays(5), 13, 15), null, null, BigDecimal(210), listOf(WATCH_FR)),
        ActivityEventInput("demo-run-old", "Course à pied", at(today.minusDays(12), 7, 10), at(today.minusDays(12), 7, 52), BigDecimal(2400), BigDecimal(8010), null, listOf(WATCH_FR)),
    )

    fun everything(): List<HealthDashboardValue> = resting() + steps() + weight() + hrv() + oxygen() + pressure()
}
