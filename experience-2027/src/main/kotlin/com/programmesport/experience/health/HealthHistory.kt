package com.programmesport.experience.health

import java.math.BigDecimal
import java.math.MathContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * L'histoire longue d'une mesure (recette Galaxy 0.46, WC-G46-HEALTH-02) : plusieurs années, à
 * plusieurs résolutions, sans « fenêtre trop dense » ni faux zéro. La plateforme (Work,
 * `readHealthSummary`) agrège par jour, mois ou année et par source ; ce moteur décide ce qu'il est
 * honnête d'en montrer, à quelle échelle, et comment descendre d'une année à ses mois, d'un mois à
 * ses jours.
 *
 * Règles : une source à la fois (jamais de moyenne entre producteurs) ; une période sans mesure est
 * un vide dit, pas un zéro ; une quantité par intervalle (pas, énergie) n'a de total qu'à partir de
 * totaux journaliers vérifiés — sinon seul le nombre d'intervalles reçus est montré.
 */
enum class HistoryResolution(val labelFr: String, val unitFr: String, val pluralFr: String) {
    DAY("Jours", "jour", "jours"), MONTH("Mois", "mois", "mois"), YEAR("Années", "année", "années");
}

/** Une case de la plateforme : une série (métrique, unité, source) sur une période. */
data class HistoryBucket(
    val series: SeriesKey,
    val sourceFr: String,
    val from: LocalDate,
    val through: LocalDate,
    /** Observations retenues (exclusions personnelles déjà retirées par la plateforme). */
    val count: Long,
    val sum: BigDecimal,
    val min: BigDecimal,
    val max: BigDecimal,
    val latest: BigDecimal,
    val latestAt: Instant,
    /** Quantités par intervalle : somme des totaux journaliers **vérifiés** et nombre de jours couverts, si la plateforme les fournit. */
    val verifiedTotal: BigDecimal? = null,
    val verifiedDays: Int? = null,
)

sealed interface HistoryRead {
    /** Lecture en cours : enregistrements parcourus (la plateforme ne connaît pas le total à l'avance). */
    data class Reading(val scanned: Long) : HistoryRead
    data class Ready(val buckets: List<HistoryBucket>) : HistoryRead
    /**
     * Lecture abandonnée : l'archive a changé pendant la lecture (synchronisation, correction). Réessayer suffit.
     * Réservé au changement d'empreinte de l'archive (CV-SANTE-11) : une panne de lecture est [Failed].
     */
    data object Refused : HistoryRead
    /** Lecture refusée par la plateforme : trop de mesures à cette échelle pour une lecture entière (jamais partielle). */
    data object TooDense : HistoryRead
    /**
     * Lecture impossible : l'archive locale n'a pas pu être lue (CV-SANTE-11). Rien n'est effacé ; réessayer. Adaptateur
     * Work : le `catch` de `HealthHistoryHost2027` donne [Failed] ; seul un changement d'empreinte donne [Refused].
     */
    data object Failed : HistoryRead
}

/** Pourquoi une période n'a pas encore de mesure lue (CV-SANTE-5). */
enum class UnreadKind {
    /** Le rattrapage de ce canal ne l'a pas encore relue. */
    PENDING,
    /** Health Connect ne la donne qu'avec l'autorisation d'historique, non accordée. */
    NOT_AUTHORIZED,
}

/**
 * Une période qu'un canal n'a pas encore relue, bornes incluses : miroir des plages du plan de rattrapage
 * (`BackfillPlan`). Adaptateur Work, champ à champ : [HealthSync.unreadSpans] pour chaque canal actif ; la
 * correspondance source → canal va dans [HistoryInputs.channels].
 */
data class UnreadSpan(val channel: BackfillChannel, val from: LocalDate, val through: LocalDate, val kind: UnreadKind,
    /** Série réellement concernée ; null pour les scènes de démonstration antérieures. */
    val sourceKey: String? = null)

data class HistoryInputs(
    val metric: String,
    val unit: String,
    val labelFr: String,
    val from: LocalDate,
    val through: LocalDate,
    val resolution: HistoryResolution,
    val read: HistoryRead,
    /** Source choisie (`SeriesKey.sourceKey`) ; null = celle qui a le plus de mesures. */
    val source: String? = null,
    val today: LocalDate,
    val zone: ZoneId = ZoneId.systemDefault(),
    /** Périodes pas encore relues, par canal (CV-SANTE-5) : une colonne sans mesure qui en touche une le dit. */
    val unread: List<UnreadSpan> = emptyList(),
    /** Canal de rattrapage de chaque source (`SeriesKey.sourceKey`) ; une source sans canal (fichier importé) n'en a pas. */
    val channels: Map<String, BackfillChannel> = emptyMap(),
    /** État de preuve fourni par l'hôte, sans transformer une portée inconnue en couverture. */
    val readingEvidenceFr: Map<String,String> = emptyMap(),
    val sourceLabels: Map<String,String> = emptyMap(),
)

data class ResolutionChoice(val resolution: HistoryResolution, val enabled: Boolean, val recommended: Boolean, val whyNotFr: String?,
    /** L'échelle réellement montrée (pas celle du fil d'Ariane : « Mois » sur trois années reste « Mois »). */
    val selected: Boolean = false)

data class Crumb(val labelFr: String, val from: LocalDate, val through: LocalDate, val resolution: HistoryResolution)

data class SourceChip(val key: String, val labelFr: String, val count: Long, val selected: Boolean)

/** Une colonne de l'histoire : plage min–max et moyenne des mesures (positions 0–1), ou vide dit. */
data class HistoryColumn(
    val from: LocalDate,
    val through: LocalDate,
    val labelFr: String,
    val x0: Float,
    val x1: Float,
    /** null = aucune mesure sur la période (un vide, jamais un zéro). */
    val low: Float?,
    val high: Float?,
    val mid: Float?,
    val count: Long,
    /** « Mars 2024 : moyenne des mesures 58 bpm, de 51 à 71 bpm, 412 mesures » */
    val detailFr: String,
    /** Descendre d'un cran (année → mois → jours) ; null au jour (la journée s'ouvre dans la vue Jour). */
    val drill: Crumb?,
    /** Période incomplète (« en cours », « depuis le 4 mars ») : null quand la période est entière. */
    val partialFr: String? = null,
    /** Écart avec la période précédente qui a des mesures, sans précision inventée ; null sans base de comparaison. */
    val compareFr: String? = null,
    /**
     * Sans mesure parce que pas encore relue (ou pas lisible) par le canal de la source : contour pointillé, sans le
     * tiret d'un vide lu. Null : la période a été lue, ou sa source n'a pas de rattrapage.
     */
    val unread: UnreadKind? = null,
)

data class HistoryScene(
    val titleFr: String,
    val resolutions: List<ResolutionChoice>,
    val breadcrumb: List<Crumb>,
    val sources: List<SourceChip>,
    val columns: List<HistoryColumn>,
    val yTicks: List<AxisTick>,
    /** Ce que représente une colonne, dit une fois (« Plage des mesures et leur moyenne, par mois »). */
    val legendFr: String,
    /** Lecture, refus ou vide, en clair ; null quand les colonnes parlent d'elles-mêmes. */
    val statusFr: String?,
    val retry: Boolean,
    /** Couverture : « Mesures sur 41 mois des 60 de la période · 18 420 mesures ». */
    val coverageFr: String?,
    val summaryFr: String?,
    val descriptionFr: String,
    /** Quand la lecture est refusée pour densité : où aller pour la lire (échelle plus large, ou une année). */
    val fallback: Crumb? = null,
    /** Libellé du bouton de [fallback] (« Voir par année », « Ouvrir 2026 »). */
    val fallbackFr: String? = null,
    /** Les périodes pas encore relues ou non lisibles de la source montrée, une ligne chacune. */
    val unreadFr: List<String> = emptyList(),
    /**
     * « Rattraper cette période » : ouvre « Sources et imports » sur le bloc de ce canal. Null sans période en attente
     * (une période non lisible se règle par l'autorisation, pas par un rattrapage).
     */
    val catchUp: BackfillChannel? = null,
    val catchUpFr: String? = null,
    val readingEvidenceFr: String? = null,
)

object HealthHistory {
    private val FR = Locale.FRENCH
    private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", FR)
    private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM", FR)
    private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", FR)
    private val DAY_SHORT = DateTimeFormatter.ofPattern("d", FR)

    /** Colonnes au plus pour un écran : au-delà, la résolution plus large est proposée (jamais une fenêtre « trop dense »). */
    const val MAX_COLUMNS = 120

    /** Mesures au moins, de chaque côté, pour dire un écart de moyennes (en deçà : « trop peu de mesures »). */
    const val MIN_COMPARE = 3

    fun periods(from: LocalDate, through: LocalDate, r: HistoryResolution): Long = when (r) {
        HistoryResolution.DAY -> ChronoUnit.DAYS.between(from, through) + 1
        HistoryResolution.MONTH -> ChronoUnit.MONTHS.between(YearMonth.from(from), YearMonth.from(through)) + 1
        HistoryResolution.YEAR -> (through.year - from.year + 1).toLong()
    }

    /** La résolution qui montre la période en entier sans écraser les colonnes. */
    fun recommended(from: LocalDate, through: LocalDate): HistoryResolution = when {
        periods(from, through, HistoryResolution.DAY) <= 62 -> HistoryResolution.DAY
        periods(from, through, HistoryResolution.MONTH) <= 36 -> HistoryResolution.MONTH
        else -> HistoryResolution.YEAR
    }

    private fun start(d: LocalDate, r: HistoryResolution) = when (r) {
        HistoryResolution.DAY -> d; HistoryResolution.MONTH -> d.withDayOfMonth(1); HistoryResolution.YEAR -> d.withDayOfYear(1)
    }
    private fun next(d: LocalDate, r: HistoryResolution) = when (r) {
        HistoryResolution.DAY -> d.plusDays(1); HistoryResolution.MONTH -> d.plusMonths(1); HistoryResolution.YEAR -> d.plusYears(1)
    }

    private fun label(d: LocalDate, r: HistoryResolution, long: Boolean) = when (r) {
        HistoryResolution.DAY -> if (long) DAY.format(d) else DAY_SHORT.format(d)
        HistoryResolution.MONTH -> if (long) MONTH.format(d) else MONTH_SHORT.format(d).removeSuffix(".")
        HistoryResolution.YEAR -> d.year.toString()
    }

    /** Le fil d'Ariane d'une période : tout l'historique, puis l'année, puis le mois. */
    fun breadcrumb(all: Crumb, from: LocalDate, through: LocalDate, r: HistoryResolution): List<Crumb> = buildList {
        add(all)
        if (r != HistoryResolution.YEAR && from.year == through.year && (from != all.from || through != all.through)) {
            val y = LocalDate.of(from.year, 1, 1)
            add(Crumb(from.year.toString(), maxOf(y, all.from), minOf(y.plusYears(1).minusDays(1), all.through), HistoryResolution.MONTH))
            if (r == HistoryResolution.DAY && YearMonth.from(from) == YearMonth.from(through)) {
                val m = from.withDayOfMonth(1)
                add(Crumb(MONTH.format(m), maxOf(m, all.from), minOf(m.plusMonths(1).minusDays(1), all.through), HistoryResolution.DAY))
            }
        }
    }

    fun scene(input: HistoryInputs, all: Crumb = Crumb("Tout l'historique", input.from, input.through, recommended(input.from, input.through))): HistoryScene {
        val spec = HealthCatalog.spec(input.metric, label = input.labelFr)
        val r = input.resolution
        val resolutions = HistoryResolution.entries.map { res ->
            val n = periods(input.from, input.through, res)
            // Une échelle trop fine dit comment y arriver : ouvrir une colonne (année → mois → jours).
            val how = if (res == HistoryResolution.DAY) "ouvrez un mois pour lire ses jours" else "ouvrez une année pour lire ses mois"
            ResolutionChoice(res, n <= MAX_COLUMNS, res == recommended(input.from, input.through),
                if (n <= MAX_COLUMNS) null else "${grouped(n)} ${res.pluralFr} sur cette période : $how", selected = res == r)
        }
        val crumbs = breadcrumb(all, input.from, input.through, r)
        val interval = spec.nature == MetricNature.INTERVAL_QUANTITY
        val legend = when {
            interval -> "Moyenne par jour des totaux journaliers vérifiés, par ${r.unitFr}"
            else -> "Plage des mesures (minimum à maximum) et leur moyenne, par ${r.unitFr}"
        }
        fun empty(status: String?, retry: Boolean = false, fallback: Pair<Crumb, String>? = null, unread: List<String> = emptyList(),
                  catchUp: BackfillChannel? = null) = HistoryScene(spec.shortFr, resolutions, crumbs, emptyList(),
            emptyList(), emptyList(), legend, status, retry, null, null, listOfNotNull(spec.shortFr, status).joinToString(". "), fallback?.first, fallback?.second,
            unread, catchUp, CATCH_UP_FR.takeIf { catchUp != null }, input.source?.let { input.readingEvidenceFr[it] })
        val buckets = when (val read = input.read) {
            is HistoryRead.Reading -> return empty("Lecture de l'archive : ${grouped(read.scanned)} enregistrements parcourus…")
            HistoryRead.Refused -> return empty("Lecture interrompue : l'archive a changé pendant la lecture (une synchronisation ou une correction). " +
                "Rien n'est perdu ; réessayez.", retry = true)
            // CV-SANTE-11 : une panne n'est pas « l'archive a changé ».
            HistoryRead.Failed -> return empty("Lecture impossible : l'archive locale n'a pas pu être lue. Rien n'a été effacé.", retry = true)
            HistoryRead.TooDense -> {
                // Jamais une lecture partielle : on propose où lire en entier. Échelle plus large d'abord, sinon la dernière année.
                val coarser = HistoryResolution.entries.firstOrNull { it.ordinal > r.ordinal }
                val fallback = if (coarser != null) Crumb(crumbs.last().labelFr, input.from, input.through, coarser) to "Voir par ${coarser.unitFr}"
                    else if (input.from.year != input.through.year) LocalDate.of(input.through.year, 1, 1).let { y ->
                        Crumb(y.year.toString(), maxOf(y, input.from), input.through, HistoryResolution.MONTH) to "Ouvrir ${y.year}" }
                    else null
                return empty("Trop de mesures sur cette période pour la lire en entier à cette échelle. Rien n'est montré à moitié." +
                    (if (fallback == null) " Réessayez plus tard, ou ouvrez une période plus courte depuis l'historique." else ""), retry = fallback == null, fallback = fallback)
            }
            is HistoryRead.Ready -> read.buckets.filter { it.series.metric == input.metric && it.series.unit == input.unit }
        }
        // CV-SANTE-5 : une période que le rattrapage n'a pas encore relue n'est pas « sans mesure ».
        fun spansOf(channel: BackfillChannel?, source: String?) = input.unread.filter {
            (source == null || it.sourceKey == null || it.sourceKey == source) &&
                (channel == null || it.channel == channel) &&
                !it.through.isBefore(input.from) && !it.from.isAfter(input.through) }
        // Ne jamais changer implicitement de producteur parce que la période choisie est vide.
        val selectedIsEmpty = input.source != null && buckets.none { it.series.sourceKey == input.source }
        if (buckets.isEmpty() || selectedIsEmpty) {
            val selected = input.source
            val channel = selected?.let { input.channels[it] }
            val spans = if (selected != null && channel == null) emptyList() else spansOf(channel,selected)
            fun emptySelected(scene: HistoryScene): HistoryScene {
                val others=buckets.groupBy { it.series.sourceKey }.map { (key,list) ->
                    SourceChip(key,list.first().sourceFr,list.sumOf { it.count },key==selected) }
                val chips=if (selected != null && others.none { it.key==selected })
                    others + SourceChip(selected,input.sourceLabels[selected] ?: "Source choisie",0,true) else others
                return scene.copy(sources=chips)
            }
            if (spans.isEmpty()) return emptySelected(empty("Aucune mesure de cette donnée sur la période. Ce n'est pas une valeur nulle : rien n'a été reçu."))
            val pending = spans.firstOrNull { it.kind == UnreadKind.PENDING }
            return emptySelected(empty("Aucune mesure reçue pour l'instant : une partie de la période " +
                (if (pending != null) "n'est pas encore relue." else "n'est pas lisible."), unread = spans.map(::unreadLineFr), catchUp = pending?.channel))
        }
        val bySource = buckets.groupBy { it.series.sourceKey }
        val chosen = input.source?.takeIf { it in bySource } ?: bySource.maxBy { (_, list) -> list.sumOf { it.count } }.key
        val sources = bySource.map { (key, list) -> SourceChip(key, list.first().sourceFr, list.sumOf { it.count }, key == chosen) }.sortedByDescending { it.count }
        val mine = bySource.getValue(chosen).associateBy { start(it.from, r) }
        val channel = input.channels[chosen]
        val spans = channel?.let { spansOf(it,chosen) }.orEmpty()

        // Valeur affichée d'une case : moyenne des mesures, ou moyenne journalière des totaux vérifiés.
        fun mean(b: HistoryBucket): BigDecimal? = when {
            interval -> b.verifiedTotal?.takeIf { (b.verifiedDays ?: 0) > 0 }?.divide(BigDecimal(b.verifiedDays!!), MathContext.DECIMAL64)
            b.count > 0 -> b.sum.divide(BigDecimal(b.count), MathContext.DECIMAL64)
            else -> null
        }
        val values = mine.values.flatMap { b -> if (interval) listOfNotNull(mean(b)) else listOfNotNull(b.min, b.max) }
        // Une quantité part de zéro (une barre) ; une mesure a l'échelle de ses valeurs (une plage).
        val lo = if (interval) values.minOrNull()?.let { BigDecimal.ZERO } else values.minOrNull()
        val hi = values.maxOrNull()
        val axis = if (lo != null && hi != null) HealthAxes.valueAxis(lo, hi, input.unit, spec) else null
        /** Hauteur depuis le bas (0–1) ; les graduations de l'axe, elles, sont données depuis le haut. */
        fun y(v: BigDecimal): Float = axis?.let { a -> ((v - a.low).toDouble() / (a.high - a.low).toDouble().coerceAtLeast(1e-9)).toFloat().coerceIn(0f, 1f) } ?: .5f
        fun fmt(v: BigDecimal, calculated: Boolean = false) = HealthCatalog.format(v, input.unit, spec, calculated)

        // Écart avec la période précédente qui a des mesures : moyenne contre moyenne, arrondie comme les valeurs
        // affichées, avec les effectifs ; jamais en deçà de MIN_COMPARE mesures ni sur un total non vérifié.
        fun compare(b: HistoryBucket, m: BigDecimal?, at: LocalDate): String? {
            val prev = mine.entries.filter { it.key.isBefore(at) }.maxByOrNull { it.key }?.value ?: return null
            val pm = mean(prev)
            val name = label(start(prev.from, r), r, true).let { if (r == HistoryResolution.DAY) "le $it" else it }
            if (m == null || pm == null) return null
            val n = if (interval) b.verifiedDays!!.toLong() else b.count
            val pn = if (interval) prev.verifiedDays!!.toLong() else prev.count
            // Au jour, une mesure quotidienne seule n'est pas comparable : rien plutôt qu'un avertissement à chaque jour.
            if (n < MIN_COMPARE || pn < MIN_COMPARE) return if (r == HistoryResolution.DAY) null else "Trop peu de mesures pour comparer avec $name."
            val diff = fmt((m - pm).abs(), true)
            val same = fmt(m, true) == fmt(pm, true)
            val unitOf = if (interval) "jours vérifiés" else "mesures"
            val gap = if (same) "aucun à l'arrondi" else "${if (m > pm) "+" else "−"}$diff de moyenne"
            return "Écart avec $name : $gap (${grouped(n)} et ${grouped(pn)} $unitOf)."
        }

        val total = periods(input.from, input.through, r).toInt()
        val columns = mutableListOf<HistoryColumn>()
        var d = start(input.from, r)
        var i = 0
        while (!d.isAfter(input.through) && i < MAX_COLUMNS) {
            val b = mine[d]
            val periodEnd = minOf(next(d, r).minusDays(1), input.through)
            val from = maxOf(d, input.from)
            val m = b?.let(::mean)
            // Sans mesure : pas encore relue d'abord (elle va se remplir), puis non lisible ; sinon, un vide lu.
            val gap = if (b != null) null else spans.filter { !it.through.isBefore(from) && !it.from.isAfter(periodEnd) }.minOfOrNull { it.kind }
            val detail = when {
                gap == UnreadKind.PENDING -> "${label(d, r, true)} : pas encore relu depuis ${HealthSync.channelFr(channel!!)} (rattrapage en cours)"
                gap == UnreadKind.NOT_AUTHORIZED -> "${label(d, r, true)} : $NOT_AUTHORIZED_FR"
                b == null -> "${label(d, r, true)} : aucune mesure de cette source"
                interval && m == null -> "${label(d, r, true)} : ${grouped(b.count)} intervalles reçus ; total non vérifié à cette échelle — ouvrez la période pour les totaux journaliers"
                interval -> "${label(d, r, true)} : ${fmt(m!!, true)} par jour en moyenne sur ${b.verifiedDays} jour${if (b.verifiedDays!! > 1) "s" else ""} vérifiés, total ${fmt(b.verifiedTotal!!)}"
                else -> "${label(d, r, true)} : moyenne des mesures ${fmt(m!!, true)}, de ${fmt(b.min)} à ${fmt(b.max)}, ${grouped(b.count)} mesure${if (b.count > 1) "s" else ""}"
            }.replaceFirstChar { it.uppercase() }
            val naturalEnd = next(d, r).minusDays(1)
            val partial = when {
                // La période qui contient aujourd'hui (l'année, le mois, le jour même) n'est pas finie.
                !naturalEnd.isBefore(input.today) && !input.through.isBefore(input.today) -> "en cours"
                naturalEnd.isAfter(input.through) -> "jusqu'au ${DAY.format(input.through)}"
                d.isBefore(input.from) -> "depuis le ${DAY.format(input.from)}"
                else -> null
            }
            val drill = when (r) {
                HistoryResolution.YEAR -> Crumb(d.year.toString(), from, periodEnd, HistoryResolution.MONTH)
                HistoryResolution.MONTH -> Crumb(MONTH.format(d), from, periodEnd, HistoryResolution.DAY)
                HistoryResolution.DAY -> null
            }
            columns += HistoryColumn(from, periodEnd, label(d, r, false), i.toFloat() / total, (i + 1).toFloat() / total,
                low = if (b == null || interval) null else y(b.min),
                high = if (b == null) null else if (interval) m?.let(::y) else y(b.max),
                mid = m?.let(::y), count = b?.count ?: 0, detailFr = detail + (partial?.let { " (période incomplète : $it)" } ?: ""),
                drill = drill.takeIf { b != null }, partialFr = partial, compareFr = b?.let { compare(it, m, d) }, unread = gap)
            d = next(d, r); i++
        }
        val withData = columns.count { it.count > 0 }
        val count = mine.values.sumOf { it.count }
        // « Mesures sur 41 mois des 60 · 3 mois pas encore relus » : les périodes en attente ne comptent pas comme vides.
        val pendingCols = columns.count { it.unread == UnreadKind.PENDING }
        val lockedCols = columns.count { it.unread == UnreadKind.NOT_AUTHORIZED }
        fun periodsFr(n: Int) = "$n ${if (n > 1) r.pluralFr else r.unitFr}"
        val agree = (if (r == HistoryResolution.YEAR) "e" else "")
        val coverage = "Mesures sur $withData ${if (withData > 1) r.pluralFr else r.unitFr} des $total de la période" +
            (if (pendingCols > 0) " · ${periodsFr(pendingCols)} pas encore relu$agree${if (pendingCols > 1) "s" else ""}" else "") +
            (if (lockedCols > 0) " · ${periodsFr(lockedCols)} non lisible${if (lockedCols > 1) "s" else ""}" else "") +
            " · ${grouped(count)} mesure${if (count > 1) "s" else ""}" +
            (if (sources.size > 1) " · ${sources.size} sources, montrées séparément" else "")
        val catchUp = channel?.takeIf { pendingCols > 0 }
        val means = mine.values.mapNotNull { b -> mean(b)?.let { b to it } }
        val summary = if (means.size < 2) null else {
            val (lowB, lowV) = means.minBy { it.second }
            val (highB, highV) = means.maxBy { it.second }
            val latest = mine.values.maxBy { it.latestAt }
            "${if (interval) "Moyenne journalière" else "Moyenne des mesures"} la ${spec.lowerWordFr} : ${fmt(lowV, true)} (${label(lowB.from, r, true)}) ; " +
                "la ${spec.higherWordFr} : ${fmt(highV, true)} (${label(highB.from, r, true)}). Dernière mesure : ${fmt(latest.latest)} le ${DAY.format(latest.latestAt.atZone(input.zone).toLocalDate())}."
        }
        return HistoryScene(spec.shortFr, resolutions, crumbs, sources, columns, axis?.ticks.orEmpty(), legend, null, false, coverage, summary,
            listOfNotNull("${spec.shortFr}, ${sources.first { it.selected }.labelFr}, par ${r.unitFr}", coverage, summary).joinToString(". "),
            // Une plage n'est dite que si une colonne sans mesure la montre.
            unreadFr = spans.filter { s -> columns.any { c -> c.unread == s.kind && !s.through.isBefore(c.from) && !s.from.isAfter(c.through) } }
                .map(::unreadLineFr),
            catchUp = catchUp, catchUpFr = CATCH_UP_FR.takeIf { catchUp != null },
            readingEvidenceFr = input.readingEvidenceFr[chosen])
    }

    /** L'action d'une période pas encore relue : elle ouvre « Sources et imports » sur le bloc du canal. */
    const val CATCH_UP_FR = "Rattraper cette période"
    private const val NOT_AUTHORIZED_FR = "non lisible sans l'autorisation d'historique Health Connect"

    /** « Avant le 18 septembre 2026 : non lisible sans … » ; « Du 24 juillet au 20 août 2026 : pas encore relu depuis … ». */
    private fun unreadLineFr(s: UnreadSpan): String = when (s.kind) {
        UnreadKind.NOT_AUTHORIZED -> "Avant le ${DAY.format(s.through.plusDays(1))} : $NOT_AUTHORIZED_FR"
        UnreadKind.PENDING -> "${HealthSync.spanFr(s.from, s.through).replaceFirstChar { it.uppercase() }} : pas encore relu depuis " +
            "${HealthSync.channelFr(s.channel)} (rattrapage en cours)"
    }

    private fun grouped(n: Long): String = if (n < 10_000) n.toString() else n.toString().reversed().chunked(3).joinToString(" ").reversed()
}
