package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.ScreenFailures
import java.math.BigDecimal
import java.time.*

/**
 * Contrat de lecture seule : faits Santé exploitables pour l'IA — sommeil, poids, pas.
 *
 * Lot P-faits (GLM, novembre 2026). Ce fichier ne crée ni second moteur Santé ni interprétation :
 * il réutilise les lectures bornées existantes (`readDashboard`) et leurs projections exactes
 * (valeurs scalaires par source, totaux d'intervalles reçus avec leurs problèmes, épisodes de
 * sommeil et leurs résumés de phases), puis les traduit en résultats typés destinés au raccord
 * décidé par Claude. Aucune écriture, aucun modèle, aucun journal ; les données ne quittent pas
 * l'appareil et les types sont REDACTED dans tout affichage accidentel.
 *
 * Règles tenues ici (H2) :
 *  - durée fournie, fenêtre coucher-réveil et phases restent trois dimensions distinctes ;
 *  - aucune journée sans mesure n'est remplie, interpolée ou comptée zéro ;
 *  - deux producteurs de pas ne sont jamais additionnés : chaque série reste séparée ;
 *  - des intervalles recouvrants ou en double dans une série invalident son total du jour
 *    (problème listé, total absent) ; aucun total partiel n'est présenté comme complet ;
 *  - révisions (révision fournisseur) et corrections (exclusion) restent visibles ;
 *  - une fenêtre refusée (trop longue ou trop dense) produit un refus entier, jamais un extrait.
 */
internal object HealthFacts {
    /** Sport scope uses the existing canonical projections and daily-provider aggregates, never a raw sum. */
    suspend fun sport(data: HealthDataStore, type: String, window: Window, zone: ZoneId,
        port: HealthSportFacts.Port = HealthSportFacts.archive(data)): Read<HealthSportFacts.Facts> =
        HealthSportFacts.read(port, type, window, zone)
    suspend fun sportCatalog(data: HealthDataStore, window: Window, zone: ZoneId,
        port: HealthSportFacts.Port = HealthSportFacts.archive(data)): Read<List<HealthSportFacts.FamilyState>> =
        HealthSportFacts.catalog(port, window, zone)

    /** Fenêtre bornée d'une question : aujourd'hui, 7, 30, 90 jours ou période datée. */
    data class Window(val from: LocalDate, val through: LocalDate) {
        init { require(!from.isAfter(through)) { "HEALTH_FACTS_WINDOW_INVALID" } }
        val labelFr get() = "du $from au $through"
        companion object {
            fun today(now: LocalDate) = Window(now, now)
            fun lastDays(days: Long, now: LocalDate) = Window(now.minusDays(days - 1), now)
            fun between(from: LocalDate, through: LocalDate) = Window(from, through)
        }
    }

    /** Refus entier ou faits complets pour la fenêtre demandée ; jamais d'extrait partiel. */
    data class Read<T>(val window: Window, val zone: ZoneId, val data: T?,
        val limited: Boolean, val refusalFr: String?, val suggestionFr: String?, val limitsFr: String) {
        init { require((data == null) == limited) { "HEALTH_FACTS_ENVELOPE_INVALID" } }
        override fun toString() = "HealthFacts.Read(REDACTED)"
    }

    private const val DENSE_REFUSAL_FR =
        "Cette période est trop longue ou trop dense pour une lecture sûre : aucun fait n'est extrait, rien n'est inventé."
    private const val SHORTER_FR =
        "Essaie une période plus courte : aujourd'hui, 7 jours, 30 jours ou 90 jours."
    private const val LIMITS_FR =
        "Lecture bornée à la période demandée ; jours sans mesure non remplis ; totaux reçus seulement, " +
            "jamais l'exhaustivité du fournisseur ; chaque source reste une série séparée."

    private suspend fun <T> bounded(data: HealthDataStore, window: Window, zone: ZoneId,
        facts: (DashboardRead) -> T): Read<T> {
        // A first read may itself prepare the index/projection, which changes the archive stamp it compares at the
        // end: that read reports "limited" although nothing is dense. Re-read (bounded) before refusing.
        var read = readDashboard(data, window.from, window.through, zone)
        repeat(2) { if (read.limited) read = readDashboard(data, window.from, window.through, zone) }
        if (read.limited) return Read(window, zone, null, true, DENSE_REFUSAL_FR, SHORTER_FR, LIMITS_FR)
        return Read(window, zone, facts(read), false, null, null, LIMITS_FR)
    }

    // ——— Sommeil —————————————————————————————————————————————————————————————————

    /** Une nuit reçue : fenêtre, durée fournie et phases restent distinctes (H2). */
    data class SleepNight(val nightId: String, val bedAt: Instant, val wakeAt: Instant,
        /** Fenêtre coucher→réveil de la session déclarée, calculée par l'archive (jamais la durée dormie). */
        val windowSeconds: BigDecimal?,
        /** Durée de sommeil fournie par une source, si la source la déclare (unité s). */
        val providedSeconds: BigDecimal?, val providedSourceFr: String?,
        /** Score de sommeil fourni par une source (score Samsung), s'il existe. */
        val providedScore: BigDecimal?, val providedScoreSourceFr: String?,
        /** État des phases réellement reçues (résumé compact, jamais décodées ici). */
        val phasesState: String?, val phasesCoveredSeconds: BigDecimal?, val phasesWindowSeconds: BigDecimal?,
        val phasesWarnings: List<String>,
        val sourcesFr: List<String>, val observations: Int,
        val revisions: List<String>) {
        override fun toString() = "HealthFacts.SleepNight(REDACTED)"
    }

    /** Les nuits de la fenêtre, la plus récente d'abord ; l'identité multi-source est celle de l'archive. */
    suspend fun sleepNights(data: HealthDataStore, window: Window, zone: ZoneId): Read<List<SleepNight>> =
        bounded(data, window, zone) { read ->
            val byRevision = read.values
                .filter { it.metric in setOf("sleep_duration", "sleep_score", "sleep_window") }
                .groupBy { it.revision }
            read.episodes.filter { it.kind == HealthEpisodeKind.SLEEP }.map { episode ->
                val own = episode.sourceRevisions.flatMap { byRevision[it].orEmpty() }
                val summary = read.sleepSummaries.firstOrNull { it.episodeId == episode.id }
                SleepNight(episode.id, episode.start, episode.end,
                    own.firstOrNull { it.metric == "sleep_window" }?.value,
                    own.firstOrNull { it.metric == "sleep_duration" && it.unit == "s" }?.value,
                    own.firstOrNull { it.metric == "sleep_duration" }?.source,
                    own.firstOrNull { it.metric == "sleep_score" }?.value,
                    own.firstOrNull { it.metric == "sleep_score" }?.source,
                    summary?.facts?.state?.name,
                    summary?.facts?.coveredSeconds?.let(::BigDecimal),
                    summary?.facts?.windowSeconds?.let(::BigDecimal),
                    summary?.facts?.warnings.orEmpty(),
                    episode.seeds.map { HealthMetricExplorer.sourceLabel(it.raw) }.distinct(),
                    episode.seeds.map { it.raw.key }.distinct().size,
                    episode.sourceRevisions)
            }.sortedByDescending { it.bedAt }
        }

    // ——— Poids ———————————————————————————————————————————————————————————————————

    /**
     * Une mesure de poids réellement enregistrée, avec sa révision. Les mesures exclues par
     * décision personnelle ne sont jamais listées ici : elles restent dans l'archive (fiche source)
     * et sont comptées par série dans [WeightFacts.excludedSeries].
     */
    data class WeightMeasure(val at: Instant, val value: BigDecimal, val unit: String,
        val sourceFr: String, val sourceKey: String, val revision: String,
        val providerRevised: Boolean?) {
        override fun toString() = "HealthFacts.WeightMeasure(REDACTED)"
    }

    /** Mesures de la fenêtre, décisions incluses uniquement ; aucune journée remplie (H2). */
    data class ExcludedSeries(val sourceKey: String, val unit: String, val excludedCount: Int) {
        override fun toString() = "HealthFacts.ExcludedSeries(REDACTED)"
    }
    data class WeightFacts(val measures: List<WeightMeasure>, val excludedSeries: List<ExcludedSeries>,
        /** Dernière mesure non exclue de la fenêtre, s'il en existe une. */
        val latest: WeightMeasure?,
        /** Évolution première→dernière de la même série (source+unité), seulement si au moins deux mesures. */
        val change: BigDecimal?, val changeUnit: String?,
        /** Jours de la fenêtre avec au moins une mesure : jamais des zéros pour les autres. */
        val daysWithMeasure: List<LocalDate>) {
        override fun toString() = "HealthFacts.WeightFacts(REDACTED)"
    }

    suspend fun weight(data: HealthDataStore, window: Window, zone: ZoneId): Read<WeightFacts> =
        bounded(data, window, zone) { read ->
            fun fact(v: HealthDashboardValue) = WeightMeasure(v.at, v.value, v.unit, v.source, v.sourceKey,
                v.revision, v.revisionInfo?.providerRevised)
            val measures = read.values.filter { it.metric == "weight" }
                .sortedWith(compareBy<HealthDashboardValue> { it.at }.thenBy { it.revision }).map(::fact)
            // Les exclusions sont comptées par série (la lecture bornée ne rend pas les valeurs exclues,
            // elles restent dans l'archive et visibles par la fiche source). Jamais dans les mesures.
            val excludedSeries = read.exclusions.series
                .filter { s -> s.series.metric == "weight" }
                .map { s -> ExcludedSeries(s.series.sourceKey, s.series.unit, s.excluded) }
            val latest = measures.lastOrNull()
            val series = latest?.let { l -> measures.filter { it.sourceKey == l.sourceKey && it.unit == l.unit } }
            val change = series?.takeIf { it.size >= 2 }?.let { it.last().value.subtract(it.first().value) }
            WeightFacts(measures, excludedSeries, latest, change, latest?.unit,
                measures.map { it.at.atZone(zone).toLocalDate() }.distinct().sorted())
        }

    // ——— Pas ————————————————————————————————————————————————————————————————————

    /** Les pas reçus d'UNE source pour UN jour : total reçu seulement si les intervalles sont sûrs. */
    data class StepsDay(val day: LocalDate, val unit: String, val observations: Int,
        /** Somme des intervalles reçus ; absente si recouvrement, doublon ou intervalle invalide. */
        val receivedTotal: BigDecimal?,
        /** Problèmes réels de la série ce jour (OVERLAP, DUPLICATE_INTERVAL…), jamais vides pour un total absent. */
        val issues: List<String>,
        /** La lecture couvre ce jour entier ; sinon le jour reste indicatif, jamais complet. */
        val covered: Boolean,
        /** Provider cache reading time, when supplied; never replaced by this Assistant request time. */
        val dailyReadAt: Instant? = null) {
        override fun toString() = "HealthFacts.StepsDay(REDACTED)"
    }

    /** Une série de pas par producteur ; jamais additionnée à une autre série (H2). */
    data class StepsSeries(val sourceFr: String, val sourceKey: String,
        val days: List<StepsDay>,   // uniquement les jours avec observations reçues
        val unit: String) {
        override fun toString() = "HealthFacts.StepsSeries(REDACTED)"
    }

    /** V1.1 lot 5 : les totaux journaliers (Samsung Health d'abord, jamais additionnés) passent avant les pas bruts. */
    suspend fun steps(data: HealthDataStore, window: Window, zone: ZoneId): Read<List<StepsSeries>> {
        val revision=data.changes.value
        val presentation=data.presentationEpoch.value
        val raw = rawSteps(data, window, zone)
        val totals = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            data.healthConnectDailyTotals(window.from, window.through.plusDays(1), zone) } }.getOrElse {
                if(it is kotlin.coroutines.cancellation.CancellationException || ScreenFailures.fatal(it))throw it
                // Daily totals are an addition: when they cannot be read, the raw step series stay the honest answer.
                emptyList()
            }
            .filter { it.type == "StepsRecord" && it.value != null }
        if(data.changes.value!=revision || data.presentationEpoch.value!=presentation)
            return Read(window,zone,null,true,"Les sources ou tes corrections ont changé pendant la lecture.","Réessaie pour relire les faits à jour.",LIMITS_FR)
        if (totals.isEmpty() || raw.data == null) return raw
        val daily = StepsSeries("Totaux du jour (Samsung Health d'abord, autres sources seulement les jours sans Samsung)", "health_connect_daily_totals",
            totals.sortedBy { it.day }.map { t ->
                val day=LocalDate.parse(t.day)
                StepsDay(day, "count", 1, BigDecimal.valueOf(t.value!!).setScale(0, java.math.RoundingMode.HALF_UP), emptyList(),
                    !Instant.parse(t.readAt).isBefore(day.plusDays(1).atStartOfDay(zone).toInstant()),
                    dailyReadAt=Instant.parse(t.readAt)) },
            "count")
        return raw.copy(data = listOf(daily) + raw.data)
    }

    private suspend fun rawSteps(data: HealthDataStore, window: Window, zone: ZoneId): Read<List<StepsSeries>> =
        bounded(data, window, zone) { read ->
            val observations = read.intervalObservations.filter { it.metric == "steps" }
            observations.groupBy { it.sourceKey }.map { (sourceKey, series) ->
                val byDay = series.groupBy { it.at.atZone(zone).toLocalDate() }.toSortedMap()
                val days = byDay.map { (day, values) ->
                    val quantity = read.quantityDay(day, zone)
                    val total = quantity.totals.firstOrNull {
                        it.series.metric == "steps" && it.series.sourceKey == sourceKey
                    }
                    StepsDay(day, values.first().unit, total?.observations ?: values.distinctBy { it.id }.size,
                        total?.verifiedTotal, total?.issues?.map { issue -> issue.name }.orEmpty(),
                        quantity.complete)
                }
                StepsSeries(series.first().source, sourceKey, days, series.first().unit)
            }.sortedBy { it.sourceKey }
        }
}
