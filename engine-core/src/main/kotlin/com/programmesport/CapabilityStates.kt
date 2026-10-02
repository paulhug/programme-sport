package com.programmesport

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.roundToInt

/** Les domaines de capacité suivis séparément : un niveau n'est pas une étiquette globale. */
enum class CapabilityDomain(val label: String) {
    PUSH("force de poussée"),
    PULL("force de tirage"),
    LEGS("force des jambes"),
    ENDURANCE("endurance en course"),
    SPEED("vitesse en course"),
}

/** La confiance qu'on peut avoir dans une estimation, dite en clair au modèle et à l'écran. */
enum class DataConfidence(val label: String) { HIGH("élevée"), MEDIUM("moyenne"), LOW("faible") }

/**
 * L'état d'un domaine : ce qui a été démontré, ce qui a été vu récemment, et ce qu'on peut en
 * dire AUJOURD'HUI — avec sa confiance.
 *
 * [preGapE1rm] est la dernière capacité démontrée avant l'interruption en cours (en kg de 1RM
 * estimé) : c'est la base d'un recalibrage, jamais une charge à reprendre telle quelle.
 */
data class CapabilityState(
    val domain: CapabilityDomain,
    val reference: String,
    val best: String,
    val bestAt: Long,
    val latest: String,
    val latestAt: Long,
    val gapDays: Int,
    val estimate: String,
    val confidence: DataConfidence,
    val interrupted: Boolean,
    val exercise: String? = null,
    val preGapE1rm: Double? = null,
    val bestE1rm: Double? = null,
)

/**
 * « Passé démontré ≠ capacité actuelle » (loi XI), calculé.
 *
 * ## Le défaut que ce fichier corrige
 *
 * Jusqu'à la 0.42, l'Assistant ne voyait que les séances des soixante derniers jours et un
 * dernier test. Une personne qui avait développé 110 kg avant cinq mois d'arrêt était donc, pour
 * lui, soit inconnue (rien de récent), soit à 110 kg (si on lui montrait l'historique) — les deux
 * erreurs que la directive du 2 octobre 2026 nomme : programme de débutant, ou reprise au dernier
 * palier.
 *
 * ## La règle
 *
 * Pour chaque domaine : la **meilleure** donnée historique, la **dernière**, l'**écart** depuis la
 * dernière exposition, et une **estimation actuelle** qui part de la dernière capacité démontrée
 * (pas de la meilleure) et s'élargit avec l'écart. Les fourchettes ci-dessous sont une règle
 * prudente DU MOTEUR, pas une loi physiologique : elles ne servent qu'à dire « incertain, et dans
 * quel ordre de grandeur », et un recalibrage mesuré les remplace dès qu'il existe.
 *
 * | écart depuis la dernière exposition | estimation | confiance |
 * | --- | --- | --- |
 * | ≤ 21 jours | proche du dernier relevé | élevée (deux séances récentes) ou moyenne |
 * | 22 à 56 jours | 85 à 95 % du dernier relevé | moyenne |
 * | 57 à 180 jours | 75 à 90 % | faible |
 * | > 180 jours | 60 à 85 % | faible |
 */
object CapabilityStates {

    private const val DAY = 86_400_000L
    const val INTERRUPTION_DAYS = 28

    private val LOADED = setOf(LoadKind.BAR_TOTAL, LoadKind.OBJECT, LoadKind.MACHINE, LoadKind.PAIR, LoadKind.ADDED_UNKNOWN_TARE)

    /** La fourchette d'estimation actuelle, en fraction du dernier relevé, selon l'écart. */
    fun band(gapDays: Int): Pair<Double, Double>? = when {
        gapDays <= 21 -> null
        gapDays <= 56 -> 0.85 to 0.95
        gapDays <= 180 -> 0.75 to 0.90
        else -> 0.60 to 0.85
    }

    private fun confidenceFor(gapDays: Int, recentSessions: Int) = when {
        gapDays <= 21 && recentSessions >= 2 -> DataConfidence.HIGH
        gapDays <= 56 -> DataConfidence.MEDIUM
        else -> DataConfidence.LOW
    }

    /**
     * 1RM estimé d'une série (Epley), avec la marge déclarée quand elle existe : 100 kg × 5 à
     * RIR 2 vaut 100 × (1 + 7/30). Sans marge connue, la série est lue comme un échec à la
     * dernière répétition — c'est-à-dire l'estimation la plus BASSE, la prudente.
     */
    fun e1rm(set: SetResult): Double? {
        if (set.load.kind !in LOADED) return null
        val kg = set.load.kg?.takeIf { it > 0 && it.isFinite() } ?: return null
        val reps = set.reps?.takeIf { it in 1..15 } ?: return null
        val margin = set.rir ?: set.rpe?.let { EffortScale.rirFromRpe(it) } ?: 0
        return kg * (1 + (reps + margin.coerceIn(0, 5)) / 30.0)
    }

    fun build(sources: AthleteSources, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<CapabilityState> {
        val done = sources.activities.filter { it.state == ActivityState.COMPLETED && it.at <= now }
        return listOfNotNull(
            strength(CapabilityDomain.PUSH, "push", sources.exercises, done, now, zone),
            strength(CapabilityDomain.PULL, "pull", sources.exercises, done, now, zone),
            strength(CapabilityDomain.LEGS, "legs", sources.exercises, done, now, zone),
            endurance(done, now, zone),
            speed(sources, done, now, zone),
        )
    }

    /** Le domaine principal d'un exercice : celui de ses transferts de force le plus fort. */
    fun domainOf(exercise: Exercise): String? =
        listOf("push", "pull", "legs").filter { (exercise.transfers[it] ?: 0.0) > 0 }
            .maxByOrNull { exercise.transfers[it] ?: 0.0 }

    private data class Row(val activity: String, val at: Long, val set: SetResult)

    private fun strength(domain: CapabilityDomain, key: String, exercises: List<Exercise>, done: List<Activity>, now: Long, zone: ZoneId): CapabilityState? {
        val byId = exercises.associateBy { it.id }
        val rows = done.flatMap { a ->
            a.sets.filter { s -> s.context == "normal" && s.block != Block.WARMUP && byId[s.exercise]?.let(::domainOf) == key }
                .map { s -> Row(a.id, s.at.takeIf { it > 0 } ?: a.at, s) }
        }
        if (rows.isEmpty()) return null
        val lastExposure = rows.maxOf { it.at }
        val gap = days(lastExposure, now, zone)
        // L'exercice de référence : le plus pratiqué avec une charge mesurable, sinon le plus
        // pratiqué au poids du corps. Deux exercices différents ne se comparent pas.
        val loaded = rows.filter { e1rm(it.set) != null }
        val pool = loaded.ifEmpty { rows.filter { it.set.reps != null } }
        if (pool.isEmpty()) return null
        val exercise = pool.groupBy { it.set.exercise }.maxByOrNull { (_, r) -> r.map { it.activity }.distinct().size }!!.key
        val mine = pool.filter { it.set.exercise == exercise }
        val name = byId[exercise]?.fr ?: exercise
        val usesLoad = loaded.isNotEmpty()
        fun value(r: Row): Double = if (usesLoad) e1rm(r.set)!! else r.set.reps!!.toDouble()
        fun label(r: Row): String = if (usesLoad)
            "${r.set.load.label()} × ${r.set.reps}${margin(r.set)} (1RM estimé ${kg(value(r))} kg)"
        else "${r.set.reps} répétitions${margin(r.set)}"
        val best = mine.maxWith(compareBy<Row> { value(it) }.thenBy { it.at })
        val lastSession = mine.filter { it.activity == mine.maxBy { r -> r.at }.activity }
        val latest = lastSession.maxBy { value(it) }
        val recentSessions = mine.filter { days(it.at, now, zone) <= 42 }.map { it.activity }.distinct().size
        val interrupted = gap >= INTERRUPTION_DAYS
        val latestValue = value(latest)
        val estimate = band(gap)?.let { (low, high) ->
            if (usesLoad) "entre ${kg(latestValue * low)} et ${kg(latestValue * high)} kg de 1RM estimé, à confirmer par un recalibrage"
            else "entre ${floor(latestValue * low).toInt()} et ${(latestValue * high).roundToInt()} répétitions, à confirmer"
        } ?: if (usesLoad) "proche du dernier relevé (1RM estimé ${kg(latestValue)} kg)" else "proche du dernier relevé (${latestValue.toInt()} répétitions)"
        return CapabilityState(
            domain, name, label(best), best.at, label(latest), latest.at, gap, estimate,
            confidenceFor(gap, recentSessions), interrupted, exercise,
            preGapE1rm = if (usesLoad) latestValue else null,
            bestE1rm = if (usesLoad) value(best) else null,
        )
    }

    private fun endurance(done: List<Activity>, now: Long, zone: ZoneId): CapabilityState? {
        val runs = done.filter { it.sport == "run" && (it.distanceM ?: 0.0) > 0 }
        if (runs.isEmpty()) return null
        val last = runs.maxBy { it.at }
        val gap = days(last.at, now, zone)
        val longest = runs.maxWith(compareBy<Activity> { it.distanceM!! }.thenBy { it.at })
        val window = runs.filter { days(it.at, now, zone) in 0..27 }
        // Un journal plus jeune que quatre semaines se divise par ses semaines réelles : cinq jours
        // de course ne font pas une moyenne sur un mois.
        val first = runs.minOf { it.at }
        val weeks = ((days(first, now, zone) + 7) / 7).coerceIn(1, 4)
        val perWeek = window.sumOf { it.distanceM!! } / 1000.0 / weeks
        // Le volume d'avant l'interruption : les quatre semaines qui précèdent la dernière sortie.
        val weeksBefore = ((days(first, last.at, zone) + 7) / 7).coerceIn(1, 4)
        val before = runs.filter { days(it.at, last.at, zone) in 0..27 }.sumOf { it.distanceM!! } / 1000.0 / weeksBefore
        val latest = if (window.isNotEmpty()) "${number(Math.round(perWeek * 10) / 10.0)} km par semaine sur ${if (weeks == 4) "les quatre dernières semaines" else "les $weeks dernière(s) semaine(s) du journal"}"
        else "${number(Math.round(before * 10) / 10.0)} km par semaine dans les semaines avant la dernière sortie"
        val estimate = when {
            gap <= 14 -> "volume actuel connu (${number(Math.round(perWeek * 10) / 10.0)} km par semaine)"
            gap < INTERRUPTION_DAYS -> "en légère baisse probable : ${gap} jours sans courir"
            else -> "incertaine : $gap jours sans courir, l'ancien volume (${number(Math.round(before * 10) / 10.0)} km par semaine) n'est plus une référence actuelle"
        }
        return CapabilityState(CapabilityDomain.ENDURANCE, "course",
            "sortie la plus longue ${number(longest.distanceM!! / 1000)} km", longest.at, latest, last.at, gap, estimate,
            confidenceFor(gap, window.size), gap >= INTERRUPTION_DAYS)
    }

    private fun speed(sources: AthleteSources, done: List<Activity>, now: Long, zone: ZoneId): CapabilityState? {
        val timed = sources.tests.filter { t ->
            val p = sources.protocols.firstOrNull { it.id == t.protocol }
            t.protocol.startsWith("run_") && (p?.unit in setOf("s", "secondes") || t.lowerIsBetter) && t.value > 0
        }
        if (timed.isEmpty()) return null
        fun name(t: TestResult) = sources.protocols.firstOrNull { it.id == t.protocol }?.name ?: t.protocol
        val latest = timed.maxBy { it.at }
        val best = timed.filter { it.protocol == latest.protocol }.minWith(compareBy<TestResult> { it.value }.thenBy { it.at })
        val age = days(latest.at, now, zone)
        val lastRun = done.filter { it.sport == "run" }.maxOfOrNull { it.at }
        val runGap = lastRun?.let { days(it, now, zone) } ?: age
        val estimate = when {
            runGap >= INTERRUPTION_DAYS -> "très incertaine : $runGap jours sans courir, le chrono est une capacité historique"
            age <= 60 -> "repère actuel"
            age <= 120 -> "repère vieillissant ($age jours) : à revalider avant d'en tirer des allures"
            else -> "repère ancien ($age jours) : capacité historique, pas actuelle"
        }
        val confidence = when {
            runGap >= INTERRUPTION_DAYS || age > 120 -> DataConfidence.LOW
            age > 60 -> DataConfidence.MEDIUM
            else -> DataConfidence.HIGH
        }
        return CapabilityState(CapabilityDomain.SPEED, name(latest),
            "${name(best)} en ${RunningGoals.durationLabel(best.value)}", best.at,
            "${name(latest)} en ${RunningGoals.durationLabel(latest.value)}", latest.at, runGap, estimate, confidence,
            runGap >= INTERRUPTION_DAYS)
    }

    /** Une ligne datée, sourcée et qualifiée, pour le contexte du modèle et « Voir pourquoi ». */
    fun line(state: CapabilityState, now: Long, zone: ZoneId): String = buildString {
        append(state.domain.label.replaceFirstChar { it.uppercase() })
        if (state.domain in setOf(CapabilityDomain.PUSH, CapabilityDomain.PULL, CapabilityDomain.LEGS)) append(" (${state.reference})")
        append(" — meilleur : ${state.best}, ${when_(state.bestAt, now, zone)}")
        if (state.latestAt != state.bestAt) append(" ; dernier : ${state.latest}, ${when_(state.latestAt, now, zone)}")
        append(" ; dernière exposition ${ago(state.gapDays)}")
        append(" ; aujourd'hui : ${state.estimate} (confiance ${state.confidence.label})")
    }

    fun days(from: Long, to: Long, zone: ZoneId): Int = ChronoUnit.DAYS.between(
        Instant.ofEpochMilli(from).atZone(zone).toLocalDate(),
        Instant.ofEpochMilli(to).atZone(zone).toLocalDate(),
    ).toInt()

    /** « il y a 12 jours », « il y a 5 mois ». */
    fun ago(days: Int): String = when {
        days <= 0 -> "aujourd'hui"
        days == 1 -> "hier"
        days < 60 -> "il y a $days jours"
        days < 730 -> "il y a ${days / 30} mois"
        else -> "il y a ${days / 365} ans"
    }

    private fun when_(at: Long, now: Long, zone: ZoneId): String {
        val date = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        return "le %02d/%02d/%d (%s)".format(date.dayOfMonth, date.monthValue, date.year, ago(days(at, now, zone)))
    }

    private fun margin(set: SetResult): String =
        set.rir?.let { " à RIR $it" } ?: set.rpe?.let { " à RPE ${number(it)}" } ?: ""

    /** Un poids arrondi au demi-kilo, écrit à la française. */
    fun kg(value: Double): String = number((value * 2).roundToInt() / 2.0)
}
