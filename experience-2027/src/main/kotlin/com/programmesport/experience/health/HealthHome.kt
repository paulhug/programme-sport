package com.programmesport.experience.health

import com.programmesport.HumanDuration
import com.programmesport.experience.chart.TimeGaps
import com.programmesport.healtharchive.HealthDashboardValue
import com.programmesport.healtharchive.HealthMetricRange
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

/**
 * État de lecture d'une source, tel que la couverture le calcule. Seul [REVIEW] autorise à dire que la lecture
 * « attend » : une interruption, un échec, une autorisation retirée ou un état inconnu ne sont jamais présentés
 * comme une attente.
 */
enum class SourceReadKind(val noteFr: String) {
    REVIEW("aperçu lu, à vérifier"),
    READING("lecture en cours"),
    PAUSED("lecture interrompue"),
    CANCELLED("dernier essai annulé"),
    PARTIAL("lecture partielle"),
    FAILED("erreur de lecture"),
    PERMISSION("autorisation de lecture retirée"),
    /** Lecture complète jusqu’à aujourd’hui, fenêtre couvrant le dernier jour archivé : la source n’a rien de plus récent. */
    SOURCE_EMPTY("lue jusqu’à aujourd’hui, aucune mesure plus récente"),
    UNKNOWN("état de lecture inconnu"),
}

data class SourceRead(val sourceFr: String, val kind: SourceReadKind)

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
    /** État de lecture des sources (couverture Work), si problématique — texte libre, cause inconnue : préférer [reads]. */
    val readStatusFr: String? = null,
    val intervalObservations: List<HealthDashboardValue> = values,
    val factWindow: HealthMetricRange? = null,
    /** États de lecture problématiques, source par source : ils décident ce que la tête peut dire de la cause. */
    val reads: List<SourceRead> = emptyList(),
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
        override val descriptionFr: String,
        /** Ce que la courbe montre et ce qu'elle ne montre pas : sa source, sa dernière mesure si elle est ancienne. */
        val trendNoteFr: String? = null) : HomeObject {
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
            sleep.trend?.unusual?.let { changes += HomeNote(NoteKind.CHANGE, HealthFamily.SLEEP, "Durée de sommeil fournie, ${latest.titleFr.lowercase(Locale.FRENCH)} : ${it.textFr.afterColon()}", nightId = latest.id) }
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
            restingDays?.unusual?.let { changes += HomeNote(NoteKind.CHANGE, HealthFamily.CARDIO, "FC au repos (${it.subjectFr}) : ${it.textFr.afterColon()}", restingDays.key) }
        }

        // Mouvement : pas reçus aujourd'hui (journée en cours), 14 jours, dernière séance.
        val steps = primary["steps"]?.first
        val stepDays = steps?.let { daily.fromValues(it, values, maxOf(input.from, today.minusDays(13)), today, now.toInstant(), previous = values,
            intervalObservations = input.intervalObservations, factWindow = input.factWindow) }
        val todaySlot = stepDays?.slots?.lastOrNull() as? DaySlot.Present
        val monday = today.with(java.time.DayOfWeek.MONDAY)
        // Resolved events count once; unresolved observations retain separate IDs.
        val weekSessions = ActivityComposer(zone).compose(input.activities, maxOf(monday, input.from), today).sessions.size
        val todaySessions = ActivityComposer(zone).compose(input.activities, today, today).sessions.size
        if (steps != null || activity.sessions.isNotEmpty()) {
            objects += HomeObject.Movement(line("steps"), todaySlot, stepDays, activity.sessions.firstOrNull(), weekSessions, listOfNotNull(
                todaySlot?.let { "${it.valueFr} reçus aujourd'hui (journée en cours, somme des intervalles)." + (it.quantityNoteFr?.let { n -> " $n" } ?: "") },
                activity.sessions.firstOrNull()?.let { "Dernière activité : ${it.titleFr}, ${it.whenFr}, ${it.durationFr}." },
                if (weekSessions > 0) "$weekSessions séance${if (weekSessions > 1) "s" else ""} cette semaine." else null).joinToString(" "))
            stepDays?.unusual?.let { changes += HomeNote(NoteKind.CHANGE, HealthFamily.ACTIVITY, "Pas reçus (${it.subjectFr}) : ${it.textFr.afterColon()}", stepDays.key) }
        }

        // Corps, Récupération, Nutrition, Autres : lignes datées, tendance du poids si elle existe.
        val composer = SeriesComposer(zone, budget = 60)
        listOf(HealthFamily.BODY, HealthFamily.RECOVERY, HealthFamily.NUTRITION, HealthFamily.OTHER).forEach { family ->
            val metrics = primary.keys.filter { HealthCatalog.spec(it, series.getValue(primary.getValue(it).first).first().family).family == family }
                .sortedBy { m -> ORDER.indexOf(m).let { if (it < 0) 99 else it } }
            val lines = metrics.mapNotNull(::line)
            if (lines.isEmpty()) return@forEach
            val weight = if (family == HealthFamily.BODY) weightTrend(series, primary, latest("weight"), composer, input.from, today, now) else null
            objects += HomeObject.Lines(family, lines, weight?.first, lines.joinToString(" ") { "${it.labelFr} ${it.valueFr}, ${it.whenFr}." } +
                (weight?.let { " ${it.second}" } ?: ""), weight?.second)
        }

        // Inhabituel démontrable pour les valeurs quotidiennes et ponctuelles (hors cardio déjà traité).
        listOf("hrv_rmssd", "weight", "respiration", "body_fat").forEach { metric ->
            val key = primary[metric]?.first ?: return@forEach
            val list = series.getValue(key).sortedBy { it.at }
            val spec = HealthCatalog.spec(metric)
            Unusual.of(list.last().value, list.dropLast(1).map { it.value }, spec)?.let {
                changes += HomeNote(NoteKind.CHANGE, spec.family, "${spec.shortFr} (${age(list.last().at, now)}) : ${it.textFr.afterColon()}", key)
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
        val readFr = input.reads.takeIf { it.isNotEmpty() }?.joinToString(" ; ") { "${it.sourceFr} : ${it.kind.noteFr}" } ?: input.readStatusFr
        readFr?.let {
            val review = input.reads.any { r -> r.kind == SourceReadKind.REVIEW }
            missing += HomeNote(NoteKind.READ, null, "Sources : $it." +
                (if (review) " Les lectures automatiques sont suspendues jusqu'à votre vérification." else "") +
                " Les absences récentes peuvent venir de la lecture, pas de vos journées.")
        }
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
            empty -> "Aucune donnée de santé reçue depuis le ${SHORT.format(input.from)}."
            else -> "Aujourd'hui : " + listOfNotNull(
                objects.filterIsInstance<HomeObject.Night>().firstOrNull()?.let { n -> n.night.providedFr?.let { "$it de sommeil fournies" } ?: "une nuit reçue" },
                resting?.takeIf { it.whenFr.startsWith("aujourd") || it.whenFr.startsWith("il y a") }?.let { "FC au repos ${it.valueFr}" },
                todaySlot?.let { "${it.valueFr} reçus" },
                todaySessions.takeIf { it > 0 }?.let { if (it == 1) "une activité" else "$it activités" },
            ).ifEmpty { listOf("rien de nouveau reçu pour l'instant") }.joinToString(", ") + "."
        }.let { h ->
            // Rien de nouveau depuis plus de 36 h : on le date, et on n'en dit la cause que si elle est connue. « Attend »
            // seulement pour un aperçu à vérifier ; une interruption, un échec ou un état inconnu ne sont pas une attente.
            val stale = latestAt != null && Duration.between(latestAt, now.toInstant()) > Duration.ofHours(36)
            if (!empty && stale && h.endsWith("rien de nouveau reçu pour l'instant."))
                "Rien de nouveau depuis le ${LONG.format(latestAt.atZone(zone))}" + (cause(input.reads)?.let { " : $it." } ?: ".")
            else h
        }
        val description = buildString {
            append("Santé, $dateFr. $headline")
            objects.forEach { append(" ${it.titleFr} : ${it.descriptionFr}") }
            if (changes.isNotEmpty()) append(" Changements : ${changes.joinToString(" ") { it.textFr }}")
            if (missing.isNotEmpty()) append(" Manques : ${missing.joinToString(" ") { it.textFr }}")
        }
        return HealthHomeScene(dateFr, headline, latestAt?.let { "Dernière mesure ${age(it, now)}" }, objects, changes, missing, families,
            if (empty) "Rien n'a encore été reçu. Connectez une source (Samsung Health, Health Connect) ou importez un fichier : vos mesures apparaîtront ici, avec leur source." else null,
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

    /**
     * La courbe du poids sur l'accueil. Elle suit la source de la valeur montrée si cette source a au moins deux pesées,
     * sinon la plus fournie. Si sa dernière pesée a plus de sept jours, la fenêtre s'arrête quelques jours après elle (pas
     * trois semaines hachurées) et la note le dit : rien n'est prolongé, rien n'est masqué sans explication.
     */
    private fun weightTrend(series: Map<SeriesKey, List<HealthDashboardValue>>, primary: Map<String, Pair<SeriesKey, Int>>,
                            shown: HealthDashboardValue?, composer: SeriesComposer, from: LocalDate, today: LocalDate,
                            now: ZonedDateTime): Pair<SeriesScene, String>? {
        val key = shown?.let(SeriesKey::of)?.takeIf { (series[it]?.size ?: 0) >= 2 } ?: primary["weight"]?.first ?: return null
        val list = series.getValue(key)
        if (list.size < 2) return null
        val last = list.maxWith(compareBy<HealthDashboardValue> { it.at }.thenBy { it.id })
        val lastDay = last.at.atZone(zone).toLocalDate()
        val quiet = ChronoUnit.DAYS.between(lastDay, today)
        val until = if (quiet > STALE_TREND_DAYS) lastDay.plusDays(TREND_MARGIN_DAYS + 1) else today.plusDays(1)
        val window = TimeWindow(from.atStartOfDay(zone).toInstant(), until.atStartOfDay(zone).toInstant())
        val scene = composer.compose(key, list, window, now.toInstant()).takeIf { (it.stats?.count ?: 0) >= 2 } ?: return null
        val notes = buildList {
            add("Courbe : ${last.source}.")
            if (quiet > STALE_TREND_DAYS) add("Aucune pesée de cette source depuis le ${LONG.format(lastDay)} ($quiet jours) : la courbe s'arrête à sa dernière mesure.")
            if (shown != null && SeriesKey.of(shown) != key) add("La valeur ci-dessous, ${age(shown.at, now)}, vient de ${shown.source}.")
        }
        return scene to notes.joinToString(" ")
    }

    /** La cause dite en tête, seulement si elle est connue ; la plus déterminante d'abord, une seconde au plus. */
    private fun cause(reads: List<SourceRead>): String? {
        val kinds = reads.map { it.kind }.filter { it != SourceReadKind.UNKNOWN }.distinct().sortedBy { CAUSE_ORDER.indexOf(it) }
        if (kinds.isEmpty()) return null
        fun clause(k: SourceReadKind, other: Boolean) = when (k) {
            SourceReadKind.REVIEW -> if (other) "un autre aperçu attend votre vérification" else "un aperçu de vos sources attend votre vérification"
            SourceReadKind.READING -> if (other) "une autre lecture est en cours" else "une lecture est en cours"
            SourceReadKind.PAUSED, SourceReadKind.CANCELLED -> if (other) "une autre lecture est interrompue" else "la lecture de vos sources est interrompue"
            SourceReadKind.PARTIAL -> if (other) "une autre lecture est partielle" else "la dernière lecture est partielle"
            SourceReadKind.FAILED -> if (other) "une autre lecture a échoué" else "la dernière lecture a échoué"
            SourceReadKind.PERMISSION -> if (other) "une autre autorisation de lecture est retirée" else "une autorisation de lecture est retirée"
            SourceReadKind.SOURCE_EMPTY -> if (other) "une autre source a été lue et n’a pas de mesure plus récente" else "vos sources ont été lues et n’ont pas de mesure plus récente"
            SourceReadKind.UNKNOWN -> error("UNKNOWN")
        }
        return clause(kinds[0], false) + (kinds.getOrNull(1)?.let { ", et ${clause(it, true)}" } ?: "")
    }

    /** Après deux-points, la phrase continue en minuscule (« : plus haute que… », jamais « : Plus haute »). */
    private fun String.afterColon() = replaceFirstChar { it.lowercase(Locale.FRENCH) }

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
        /** Au-delà, la courbe d'accueil s'arrête à sa dernière mesure (+ [TREND_MARGIN_DAYS]) et le dit. */
        const val STALE_TREND_DAYS = 7L
        const val TREND_MARGIN_DAYS = 3L
        private val CAUSE_ORDER = listOf(SourceReadKind.PERMISSION, SourceReadKind.REVIEW, SourceReadKind.FAILED, SourceReadKind.PAUSED,
            SourceReadKind.CANCELLED, SourceReadKind.PARTIAL, SourceReadKind.READING, SourceReadKind.SOURCE_EMPTY)
        private val ORDER = listOf("weight", "body_fat", "muscle", "lean_mass", "body_water_mass", "body_water_volume",
            "hrv_rmssd", "respiration", "temperature", "skin_temperature", "energy_score", "water", "food_energy")
    }
}
