package com.programmesport.experience.health

import com.programmesport.HumanDuration
import com.programmesport.experience.chart.TimeGaps
import com.programmesport.healtharchive.HealthDashboardValue
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Mesure fine disponible (séries d'échantillons connues par leur catalogue), à ouvrir par fenêtre. */
data class FineMetricInput(val key: SeriesKey, val labelFr: String, val familyName: String, val sourceFr: String, val lastAt: Instant)

data class HealthHomeInputs(
    val now: ZonedDateTime,
    /** Premier jour de la fenêtre lue (≈ 35 jours) : rien n'est affirmé au-delà. */
    val from: LocalDate,
    val values: List<HealthDashboardValue>,
    val nights: List<SleepNightInput> = emptyList(),
    val activities: List<ActivityEventInput> = emptyList(),
    val fineMetrics: List<FineMetricInput> = emptyList(),
    /** Lecture trop dense : aucune synthèse partielle. */
    val limited: Boolean = false,
    /** État de lecture des sources (couverture Work), si problématique. */
    val readStatusFr: String? = null,
)

data class MetricLine(
    val key: SeriesKey,
    val family: HealthFamily,
    val labelFr: String,
    val valueFr: String,
    val whenFr: String,
    val sourceFr: String,
    val otherSources: Int,
    val evidenceId: String,
    val evidenceRevision: String,
)

sealed interface HomeObject {
    val family: HealthFamily
    val titleFr: String
    val descriptionFr: String

    data class Night(val night: NightView, val recent: List<NightTrendSlot>, val whenFr: String,
        override val descriptionFr: String) : HomeObject {
        override val family = HealthFamily.SLEEP
        override val titleFr = "Nuit"
    }

    data class Heart(val resting: MetricLine?, val restingDays: DailyScene?, val others: List<MetricLine>, val fineAvailable: Boolean,
        override val descriptionFr: String) : HomeObject {
        override val family = HealthFamily.CARDIO
        override val titleFr = "Cœur"
    }

    data class Movement(val steps: MetricLine?, val today: DaySlot.Present?, val days: DailyScene?, val lastSession: SessionView?,
        val sessionsThisWeek: Int, override val descriptionFr: String) : HomeObject {
        override val family = HealthFamily.ACTIVITY
        override val titleFr = "Mouvement"
    }

    data class Lines(override val family: HealthFamily, val lines: List<MetricLine>, val trend: SeriesScene?,
        override val descriptionFr: String) : HomeObject {
        override val titleFr = family.titleFr
    }
}

enum class NoteKind { CHANGE, MISSING, READ }

data class HomeNote(val kind: NoteKind, val family: HealthFamily?, val textFr: String, val key: SeriesKey? = null, val nightId: String? = null)

data class FamilyEntry(val family: HealthFamily, val summaryFr: String)

data class HealthHomeScene(
    val dateFr: String,
    /** Phrase factuelle d'ouverture : ce qui existe aujourd'hui (aucun score, aucune cause). */
    val headlineFr: String,
    val lastMeasureFr: String?,
    val objects: List<HomeObject>,
    val changes: List<HomeNote>,
    val missing: List<HomeNote>,
    val families: List<FamilyEntry>,
    val emptyFr: String?,
    val limitedFr: String?,
    val descriptionFr: String,
)

/**
 * L'accueil Santé : une lecture en quelques secondes, sans mur de statistiques. Seuls les objets dont
 * les données existent apparaissent ; « ce qui a changé » ne contient que des comptages démontrables ;
 * « ce qui manque » dit les silences mesurables de la fenêtre lue et l'état des sources.
 */
class HealthHomeComposer(private val zone: ZoneId) {
    private val DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.FRENCH)
    private val WEEKDAY = DateTimeFormatter.ofPattern("EEEE", Locale.FRENCH)
    private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
    /** En fin de phrase : le mois en entier (« 8 septembre. », jamais « 8 sept.. »). */
    private val LONG = DateTimeFormatter.ofPattern("d\u00A0MMMM", Locale.FRENCH)

    fun compose(input: HealthHomeInputs): HealthHomeScene {
        val now = input.now.withZoneSameInstant(zone)
        val today = now.toLocalDate()
        val dateFr = DATE.format(now).replaceFirstChar { it.uppercase(Locale.FRENCH) }
        if (input.limited) return HealthHomeScene(dateFr, "Vos données de ces dernières semaines sont trop denses pour une synthèse sûre.", null,
            emptyList(), emptyList(), listOf(HomeNote(NoteKind.READ, null, "Aucune synthèse partielle n'est affichée : ouvrez une famille ou toutes vos données, période par période.")),
            emptyList(), null, "Lecture limitée", "Santé : lecture limitée, aucune synthèse partielle.")

        val values = input.values.filter { it.at.atZone(zone).toLocalDate() in input.from..today && !it.at.isAfter(now.toInstant()) }.distinctBy { it.id }
        val series = values.groupBy(SeriesKey::of)
        // Une métrique, plusieurs producteurs : la série la plus fournie représente la métrique ; les autres restent comptées.
        val primary = series.entries.groupBy { it.key.metric }.mapValues { (_, list) ->
            list.maxWith(compareBy<Map.Entry<SeriesKey, List<HealthDashboardValue>>> { it.value.size }.thenBy { e -> e.value.maxOf { it.at } }).let { it.key to list.size - 1 }
        }
        // La valeur montrée est la plus RÉCENTE de la métrique, toutes sources confondues (bêta 0.46 : « Poids 82,5 kg le
        // 16 sept. » sur l'accueil, alors qu'une pesée du 3 oct. venait d'une autre source et que Progrès la montrait).
        // La série la plus fournie reste celle des tendances.
        fun latest(metric: String): HealthDashboardValue? = series.filterKeys { it.metric == metric }.values.flatten()
            .maxWithOrNull(compareBy<HealthDashboardValue> { it.at }.thenBy { it.id })
        fun line(metric: String): MetricLine? = primary[metric]?.let { (_, others) ->
            val last = latest(metric)!!
            val key = SeriesKey.of(last)
            val spec = HealthCatalog.spec(metric, last.family, last.label)
            MetricLine(key, spec.family, spec.shortFr, HealthCatalog.format(last.value, last.unit, spec), age(last.at, now), last.source, others, last.id, last.revision)
        }
        val daily = DailyComposer(zone)
        val sleep = SleepComposer(zone).compose(input.nights, input.from, today, now.toInstant())
        val activity = ActivityComposer(zone).compose(input.activities, input.from, today)

        val objects = ArrayList<HomeObject>()
        val changes = ArrayList<HomeNote>()
        val missing = ArrayList<HomeNote>()

        // Nuit : la plus récente si elle s'est terminée hier ou aujourd'hui ; sinon c'est un manque.
        sleep.nights.firstOrNull()?.let { latest ->
            val age = ChronoUnit.DAYS.between(latest.wakeDay, today)
            if (age <= 1) {
                val recent = sleep.trend?.slots.orEmpty().takeLast(7)
                objects += HomeObject.Night(latest, recent, if (age == 0L) "Cette nuit" else "La nuit dernière reçue", latest.descriptionFr)
            } else missing += HomeNote(NoteKind.MISSING, HealthFamily.SLEEP, "Sommeil : aucune nuit reçue depuis $age nuits (dernière : ${latest.titleFr.lowercase(Locale.FRENCH)}).", nightId = latest.id)
            sleep.trend?.unusual?.let { changes += HomeNote(NoteKind.CHANGE, HealthFamily.SLEEP, "Durée de sommeil fournie, ${latest.titleFr.lowercase(Locale.FRENCH)} : ${it.textFr}", nightId = latest.id) }
        }

        // Cœur : FC au repos fournie (jour par jour), autres mesures cardio datées.
        val resting = line("resting_heart_rate")
        val restingDays = primary["resting_heart_rate"]?.first?.let { daily.fromValues(it, values, input.from, today, now.toInstant()) }
        val cardioOthers = listOfNotNull(line("oxygen"), pressureLine(series, primary, now), line("heart_rate").takeIf { resting == null })
        val fineHeart = input.fineMetrics.any { it.key.metric == "heart_rate" }
        if (resting != null || cardioOthers.isNotEmpty() || fineHeart) {
            objects += HomeObject.Heart(resting, restingDays, cardioOthers, fineHeart, listOfNotNull(
                resting?.let { "FC au repos ${it.valueFr}, ${it.whenFr} (${it.sourceFr})." },
                cardioOthers.joinToString(" ") { "${it.labelFr} ${it.valueFr}, ${it.whenFr}." }.ifEmpty { null },
                if (fineHeart) "Fréquence cardiaque détaillée disponible par journée." else null).joinToString(" "))
            restingDays?.unusual?.let { changes += HomeNote(NoteKind.CHANGE, HealthFamily.CARDIO, "FC au repos (${it.subjectFr}) : ${it.textFr}", restingDays.key) }
        }

        // Mouvement : pas reçus aujourd'hui (journée en cours), 14 jours, dernière séance.
        val steps = primary["steps"]?.first
        val stepDays = steps?.let { daily.fromValues(it, values, maxOf(input.from, today.minusDays(13)), today, now.toInstant(), previous = values) }
        val todaySlot = stepDays?.slots?.lastOrNull() as? DaySlot.Present
        val monday = today.with(java.time.DayOfWeek.MONDAY)
        // Comptes de séances par le moteur d'activité : une séance vue par deux sources non rapprochées compte une fois.
        val weekSessions = ActivityComposer(zone).compose(input.activities, maxOf(monday, input.from), today).sessions.size
        val todaySessions = ActivityComposer(zone).compose(input.activities, today, today).sessions.size
        if (steps != null || activity.sessions.isNotEmpty()) {
            objects += HomeObject.Movement(line("steps"), todaySlot, stepDays, activity.sessions.firstOrNull(), weekSessions, listOfNotNull(
                todaySlot?.let { "${it.valueFr} reçus aujourd'hui (journée en cours, somme des intervalles)." },
                activity.sessions.firstOrNull()?.let { "Dernière activité : ${it.titleFr}, ${it.whenFr}, ${it.durationFr}." },
                if (weekSessions > 0) "$weekSessions séance${if (weekSessions > 1) "s" else ""} cette semaine." else null).joinToString(" "))
            stepDays?.unusual?.let { changes += HomeNote(NoteKind.CHANGE, HealthFamily.ACTIVITY, "Pas reçus (${it.subjectFr}) : ${it.textFr}", stepDays.key) }
        }

        // Corps, Récupération, Nutrition, Autres : lignes datées, tendance du poids si elle existe.
        val composer = SeriesComposer(zone, budget = 60)
        val window = TimeWindow(input.from.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())
        listOf(HealthFamily.BODY, HealthFamily.RECOVERY, HealthFamily.NUTRITION, HealthFamily.OTHER).forEach { family ->
            val metrics = primary.keys.filter { HealthCatalog.spec(it, series.getValue(primary.getValue(it).first).first().family).family == family }
                .sortedBy { m -> ORDER.indexOf(m).let { if (it < 0) 99 else it } }
            val lines = metrics.mapNotNull(::line)
            if (lines.isEmpty()) return@forEach
            val trend = if (family == HealthFamily.BODY) primary["weight"]?.first?.let { composer.compose(it, values, window, now.toInstant()) }?.takeIf { (it.stats?.count ?: 0) >= 2 } else null
            objects += HomeObject.Lines(family, lines, trend, lines.joinToString(" ") { "${it.labelFr} ${it.valueFr}, ${it.whenFr}." })
        }

        // Inhabituel démontrable pour les valeurs quotidiennes et ponctuelles (hors cardio déjà traité).
        listOf("hrv_rmssd", "weight", "respiration", "body_fat").forEach { metric ->
            val key = primary[metric]?.first ?: return@forEach
            val list = series.getValue(key).sortedBy { it.at }
            val spec = HealthCatalog.spec(metric)
            Unusual.of(list.last().value, list.dropLast(1).map { it.value }, spec)?.let {
                changes += HomeNote(NoteKind.CHANGE, spec.family, "${spec.shortFr} (${age(list.last().at, now)}) : ${it.textFr}", key)
            }
        }

        // Silences mesurables : une série régulière qui se tait depuis plus que sa cadence ne l'explique.
        // La cadence vient de la série la plus fournie ; le silence part de la dernière mesure, toutes sources confondues.
        val silences = primary.mapNotNull { (metric, pair) ->
            val list = series.getValue(pair.first).sortedBy { it.at }
            val threshold = TimeGaps.thresholdMillis(list.map { it.at.toEpochMilli() }) ?: return@mapNotNull null
            val last = latest(metric)!!
            val silence = Duration.between(last.at, now.toInstant()).toMillis()
            if (silence > threshold && silence > Duration.ofHours(36).toMillis()) Triple(metric, pair.first, last) else null
        }
        // Une source ne se répète que si les silences en ont plusieurs (bêta 0.46 : 13 lignes « …, Samsung Health · Samsung direct »).
        val oneSource = silences.map { it.third.source }.distinct().size <= 1
        // Bêta 0.46 : la cause (« Sources : … lecture à confirmer ») était la 13e ligne. Elle passe en tête.
        input.readStatusFr?.let { missing += HomeNote(NoteKind.READ, null, "Sources : $it. Les absences récentes peuvent venir de la lecture, pas de vos journées.") }
        silences.forEach { (metric, key, last) ->
            val spec = HealthCatalog.spec(metric, last.family, last.label)
            val silence = Duration.between(last.at, now.toInstant())
            missing += HomeNote(NoteKind.MISSING, spec.family, "${spec.shortFr} : aucune mesure depuis ${since(silence)} (dernière ${age(last.at, now)}" +
                (if (oneSource) ")." else ", ${last.source})."), key)
        }

        val families = buildList {
            val present = (values.map { HealthCatalog.spec(it.metric, it.family, it.label).family } +
                (if (input.nights.isNotEmpty()) listOf(HealthFamily.SLEEP) else emptyList()) +
                (if (input.activities.isNotEmpty()) listOf(HealthFamily.ACTIVITY) else emptyList()) +
                input.fineMetrics.map { HealthCatalog.spec(it.key.metric, it.familyName).family }).toSet()
            HealthFamily.entries.filter { it in present }.forEach { f ->
                // Les durées et fenêtres de nuit sont déjà comptées comme nuits : jamais deux fois.
                val count = values.count { HealthCatalog.spec(it.metric, it.family, it.label).family == f &&
                    !(input.nights.isNotEmpty() && it.metric in setOf("sleep_window", "sleep_duration")) }
                val nights = if (f == HealthFamily.SLEEP) sleep.nights.size else 0
                val sessions = if (f == HealthFamily.ACTIVITY) activity.sessions.size else 0
                add(FamilyEntry(f, listOfNotNull(
                    count.takeIf { it > 0 }?.let { "$it mesure${if (it > 1) "s" else ""}" },
                    nights.takeIf { it > 0 }?.let { "$it nuit${if (it > 1) "s" else ""}" },
                    sessions.takeIf { it > 0 }?.let { "$it séance${if (it > 1) "s" else ""}" },
                ).joinToString(" · ").ifEmpty { f.intentFr } + " depuis le ${SHORT.format(input.from)}"))
            }
        }

        val latestAt = (values.map { it.at } + input.nights.map { it.end } + input.activities.map { it.end }).filter { !it.isAfter(now.toInstant()) }.maxOrNull()
        val empty = objects.isEmpty() && families.isEmpty()
        val headline = when {
            // La fenêtre ne couvre que les dernières semaines : « depuis le … », jamais « rien n'a jamais été reçu ».
            empty -> "Aucune mesure reçue depuis le ${LONG.format(input.from)}."
            else -> "Aujourd'hui : " + listOfNotNull(
                objects.filterIsInstance<HomeObject.Night>().firstOrNull()?.let { n -> n.night.providedFr?.let { "$it de sommeil fournies" } ?: "une nuit reçue" },
                resting?.takeIf { it.whenFr.startsWith("aujourd") || it.whenFr.startsWith("il y a") }?.let { "FC au repos ${it.valueFr}" },
                todaySlot?.let { "${it.valueFr} reçus" },
                todaySessions.takeIf { it > 0 }?.let { if (it == 1) "une activité" else "$it activités" },
            ).ifEmpty { listOf("rien de nouveau reçu pour l'instant") }.joinToString(", ") + "."
        }.let { h ->
            // Rien de nouveau ET une lecture en attente ou interrompue : on dit pourquoi, au lieu d'un silence neutre.
            val stale = latestAt != null && Duration.between(latestAt, now.toInstant()) > Duration.ofHours(36)
            if (!empty && stale && input.readStatusFr != null && h.endsWith("rien de nouveau reçu pour l'instant."))
                "Rien de nouveau depuis le ${LONG.format(latestAt!!.atZone(zone))} : la lecture de vos sources attend."
            else h
        }
        val description = buildString {
            append("Santé, $dateFr. $headline")
            objects.forEach { append(" ${it.titleFr} : ${it.descriptionFr}") }
            if (changes.isNotEmpty()) append(" Changements : ${changes.joinToString(" ") { it.textFr }}")
            if (missing.isNotEmpty()) append(" Manques : ${missing.joinToString(" ") { it.textFr }}")
        }
        return HealthHomeScene(dateFr, headline, latestAt?.let { "Dernière mesure ${age(it, now)}" }, objects, changes, missing, families,
            if (empty) "Connectez une source (Samsung Health, Health Connect) ou importez un fichier : chaque mesure apparaîtra ici avec sa source. Des mesures plus anciennes, s'il y en a, restent dans « Toutes mes données »." else null,
            null, description)
    }

    private fun pressureLine(series: Map<SeriesKey, List<HealthDashboardValue>>, primary: Map<String, Pair<SeriesKey, Int>>, now: ZonedDateTime): MetricLine? {
        val sysKey = primary["systolic"]?.first ?: return null
        val sys = series.getValue(sysKey).maxBy { it.at }
        val dia = series.entries.filter { it.key.metric == "diastolic" }.flatMap { it.value }.firstOrNull { it.revision == sys.revision && it.at == sys.at } ?: return null
        val spec = HealthCatalog.spec("systolic")
        return MetricLine(sysKey, HealthFamily.CARDIO, "Tension", "${sys.value.stripTrailingZeros().toPlainString()}/${HealthCatalog.format(dia.value, dia.unit, spec)}",
            age(sys.at, now), sys.source, primary.getValue("systolic").second, sys.id, sys.revision)
    }

    /** Durée d'un silence : en jours au-delà de deux jours (« 9 jours »), sinon en heures ; jamais à la minute. */
    private fun since(d: Duration): String = when {
        d.toDays() >= 2 -> "${d.toDays()} jours"
        d.toHours() >= 2 -> "${d.toHours()} h"
        else -> HumanDuration.seconds(d.seconds)
    }

    /** Âge humain d'un instant : « il y a 12 min », « aujourd'hui à 07:12 », « hier à 22:40 », « lundi à 07:12 », « le 3 oct. ». */
    fun age(at: Instant, now: ZonedDateTime): String {
        val z = at.atZone(zone); val d = Duration.between(at, now.toInstant())
        val days = ChronoUnit.DAYS.between(z.toLocalDate(), now.toLocalDate())
        return when {
            d.isNegative -> "le ${SHORT.format(z)} à ${TIME.format(z)}"
            d.toMinutes() < 60 -> if (d.toMinutes() < 1) "à l'instant" else "il y a ${d.toMinutes()} min"
            days == 0L -> "aujourd'hui à ${TIME.format(z)}"
            days == 1L -> "hier à ${TIME.format(z)}"
            days < 7 -> "${WEEKDAY.format(z)} à ${TIME.format(z)}"
            else -> "le ${SHORT.format(z)}"
        }
    }

    companion object {
        private val ORDER = listOf("weight", "body_fat", "muscle", "lean_mass", "body_water_mass", "body_water_volume",
            "hrv_rmssd", "respiration", "temperature", "skin_temperature", "energy_score", "water", "food_energy")
    }
}
