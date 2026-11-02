package com.programmesport.experience.timeline

import com.programmesport.Activity
import com.programmesport.ActivityFacts
import com.programmesport.ActivityState
import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.Origin
import com.programmesport.Pain
import com.programmesport.ReviewState
import com.programmesport.TestResult
import com.programmesport.experience.journal.SportNames
import com.programmesport.experience.planning.PlannedRow
import com.programmesport.experience.planning.PlannedState
import com.programmesport.experience.planning.PlanningAgenda
import com.programmesport.experience.planning.PlanningInput2027
import com.programmesport.experience.planning.ProposedRow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * P5 — LE FIL DU TEMPS. Passé, présent et futur sur un seul fil.
 *
 * Le fil ne calcule rien de neuf : il range sur l'axe du temps ce que l'application sait déjà.
 * - **Faits** : les activités observées du journal (terminées ou partielles), les tests, les douleurs déclarées.
 * - **Présent** : la séance en cours, s'il y en a une.
 * - **Intentions** : le planning réel (créneaux prévus, séances proposées par le Coach) sur son horizon, puis les
 *   échéances d'objectifs. Au-delà de l'horizon du planning, rien n'est inventé : c'est le brouillard.
 * - **Projections (P6)** : un emplacement est prêt ([TimelineProjection]) ; il reste vide tant qu'aucun moteur ne le
 *   remplit. Une projection n'est jamais un fait et se dessine comme un fantôme.
 *
 * Règles : une durée inconnue n'est jamais un zéro (elle est comptée à part) ; chaque évènement garde sa source ;
 * aucune valeur de santé n'entre ici sans la fenêtre de lecture sécurisée (capacité demandée à Codex).
 */
enum class TimeScale(val labelFr: String) { DAYS("Jours"), WEEKS("Semaines"), MONTHS("Mois"), YEARS("Années") }

/** Les couloirs du fil : une famille de pratique, une couleur. */
enum class Lane(val labelFr: String) {
    STRENGTH("Force"), RUN("Course"), WALK("Marche"), BIKE("Vélo"), SWIM("Nage"), CLIMB("Escalade"),
    COMBAT("Combat"), MOBILITY("Mobilité"), OTHER("Autre");

    companion object {
        private val COMBAT_WORDS = listOf("judo", "jjb", "bjj", "jiu", "box", "mma", "karat", "lutte", "grappl", "taekwon",
            "kick", "muay", "combat", "martial", "escrime", "aikido", "krav", "sambo", "capoeira")

        fun of(sport: String?): Lane {
            val s = sport?.trim()?.lowercase().orEmpty()
            return when {
                s in setOf("strength", "hyrox", "musculation", "crossfit") -> STRENGTH
                s in setOf("run", "trail", "course") -> RUN
                s in setOf("walk", "hike", "ruck", "marche", "randonnee", "randonnée") -> WALK
                s in setOf("bike", "mtb", "velo", "vélo", "cycling") -> BIKE
                s in setOf("swim", "natation", "row") -> SWIM
                s in setOf("climb", "escalade", "bloc") -> CLIMB
                s in setOf("mobility", "mobilite", "mobilité", "yoga", "stretch") -> MOBILITY
                COMBAT_WORDS.any { it in s } -> COMBAT
                else -> OTHER
            }
        }
    }
}

/** Ce qu'est un évènement : un fait, le présent, une intention, une échéance ou une projection. */
enum class Nature(val labelFr: String, val isFact: Boolean) {
    DONE("Réalisé", true), LIVE("En cours", true), TEST("Test", true), PAIN("Douleur déclarée", true),
    PLANNED("Prévu", false), PROPOSED("Proposé par le Coach", false), DEADLINE("Échéance", false),
}

/** Où mène un évènement quand on le touche. */
sealed interface TimelineRef {
    data class ActivityRef(val id: String) : TimelineRef
    data class LiveRef(val id: String) : TimelineRef
    data class ProposalRef(val planId: String?, val startable: Boolean) : TimelineRef
    data class PlannedRef(val engagementId: String) : TimelineRef
    data class TestRef(val id: String) : TimelineRef
    data class PainRef(val id: String) : TimelineRef
    data class GoalRef(val id: String) : TimelineRef
}

data class TimelineEvent(
    val id: String,
    val nature: Nature,
    val at: Long,
    val day: LocalDate,
    val lane: Lane?,
    val titleFr: String,
    val detailFr: String,
    /** Provenance dite telle quelle (« Mesuré · Samsung Health », « Saisi », « Planning »). */
    val sourceFr: String,
    val ref: TimelineRef,
    /** Durée connue en secondes ; null = inconnue, jamais zéro. */
    val seconds: Long? = null,
    val distanceM: Double? = null,
    /** Fait à revoir (import non vérifié, séance partielle) : dit à l'écran. */
    val caveatFr: String? = null,
)

/** Emplacement P6 : une valeur projetée par un moteur, datée, avec sa fourchette et sa méthode. Vide pour l'instant. */
data class TimelineProjection(val day: LocalDate, val lane: Lane?, val labelFr: String, val low: Double, val high: Double, val methodFr: String)

enum class Temporal { PAST, NOW, KNOWN_FUTURE, FOG }

data class Bucket(
    val start: LocalDate,
    /** Exclu. */
    val end: LocalDate,
    val labelFr: String,
    /** Étiquette courte sous l'axe ; null quand le pas n'en pose pas. */
    val tickFr: String?,
    val temporal: Temporal,
    val doneSeconds: Map<Lane, Long>,
    val doneCount: Map<Lane, Int>,
    val unknownDuration: Int,
    val distanceM: Double,
    val intendedSeconds: Map<Lane, Long>,
    val plannedCount: Int,
    val proposedCount: Int,
    val tests: Int,
    val pains: Int,
    val deadlines: Int,
    val live: Boolean,
    val events: List<TimelineEvent>,
    /** La part prévue (engagements) des intentions ; le reste est proposé par le Coach. */
    val plannedSeconds: Map<Lane, Long> = emptyMap(),
) {
    val proposedSeconds: Map<Lane, Long> get() = intendedSeconds.mapValues { (l, v) -> v - (plannedSeconds[l] ?: 0L) }.filterValues { it > 0 }
    val doneTotalSeconds: Long get() = doneSeconds.values.sum()
    val intendedTotalSeconds: Long get() = intendedSeconds.values.sum()
    val factCount: Int get() = doneCount.values.sum()
    val isEmpty: Boolean get() = events.isEmpty()
    fun contains(d: LocalDate) = !d.isBefore(start) && d.isBefore(end)
}

data class TimelineSummary(val sinceFr: String?, val factCount: Int, val lanes: List<Lane>, val yearsFr: String?, val headlineFr: String,
    /** D-10 : premier jour de santé connu, quand il précède le journal sportif ; null sinon. */
    val healthSinceFr: String? = null,
    /** D-10 : la phrase de légende « avant le …, seules tes mesures de santé sont connues » ; null sinon. */
    val beforeSportFr: String? = null)

data class LifeTimelineScene(
    val scale: TimeScale,
    val buckets: List<Bucket>,
    val nowIndex: Int,
    /** Dernier jour couvert par le planning réel ; au-delà, le brouillard. */
    val horizon: LocalDate,
    val summary: TimelineSummary,
    val lanes: List<Lane>,
    /** Plus grande hauteur (secondes) parmi les seaux, faits et intentions confondus ; ≥ 1. */
    val peakSeconds: Long,
    val projections: List<TimelineProjection>,
    /** Premier fait sportif du journal ; null si le journal est vide. */
    val sportSince: LocalDate? = null,
    /** D-10 : origine Santé retenue (elle précède le journal sportif) ; null sinon. */
    val healthOrigin: LocalDate? = null,
) {
    fun bucketOf(d: LocalDate): Int = buckets.indexOfFirst { it.contains(d) }

    /** Un seau passé, entièrement avant le journal sportif, qui n'existe que par l'archive Santé. */
    fun beforeSportJournal(b: Bucket): Boolean =
        healthOrigin != null && b.end.isAfter(healthOrigin) && b.temporal == Temporal.PAST && (sportSince == null || !b.end.isAfter(sportSince))
}

data class TimelineInput(
    val activities: List<Activity>,
    val tests: List<TestResult> = emptyList(),
    val pains: List<Pain> = emptyList(),
    val goals: List<Goal> = emptyList(),
    /** Planning réel (même calcul que l'écran Planning) ; null si indisponible : le futur reste alors brouillard. */
    val planning: PlanningInput2027? = null,
    /** Séance en cours : id et départ. */
    val live: Pair<String, Long>? = null,
    val liveTitleFr: String? = null,
    val nowAt: Long,
    val zone: ZoneId,
    val testNameFr: (String) -> String = { it },
    val projections: List<TimelineProjection> = emptyList(),
    val commitments: PlanningInput2027? = null,
    /**
     * D-10 : plus ancien jour d'une mesure de santé de l'archive locale, lu seulement avec l'accès Santé accordé ; null sinon.
     * Il étend l'étendue navigable du Fil. Il ne crée aucun fait, aucune colonne, aucune activité.
     */
    val healthOrigin: LocalDate? = null,
)

/**
 * Les quatre états d'un avenir, jamais confondus : **accompli** (fait du journal, plein), **prévu** (un engagement daté,
 * contour plein), **proposé** (une séance placée par le Coach, contour pointillé), **sous conditions** (une séance que le
 * moteur voudrait proposer mais n'a pas pu placer, avec sa raison — non datée, donc listée, jamais dessinée).
 */
data class ConditionalLine(val titleFr: String, val whyFr: String, val reasonsFr: List<String>)

/**
 * Contrat d'intégration P6 (simulateur « Et si », PR #175) : une lecture du futur, tel qu'il est ou sous hypothèse.
 * L'adaptateur de Codex le remplit depuis `SimulationReport` (bras, comparaisons, `CalendarReading`, `GoalOutlook`) ;
 * l'écran le compare à la trajectoire actuelle sans jamais le mêler aux faits. Aucune valeur n'est fabriquée ici.
 */
data class FutureDeadline(val id:String,val name:String,val day:LocalDate,val insideCalculable:Boolean)

data class FutureUnknownBand(val from:LocalDate,val until:LocalDate,val reasonFr:String)

data class FutureArm(
    val id: String,
    val labelFr: String,
    /** Lecture datée (engagements), estimée (fenêtres déclarées) ou non calendaire (propositions sans date). */
    val calendarFr: String,
    /** Séances datées de cette lecture, au format du Fil (nature PLANNED ou PROPOSED). */
    val dated: List<TimelineEvent>,
    /** Propositions sans date et leurs minutes de planification. */
    val conditional: List<Pair<String, Int>>,
    /** Statut de couverture par objectif, repris tel quel du Coach (« couvert », « non couvert aujourd'hui »…). */
    val goalsFr: List<Pair<String, String>>,
    /** Hypothèse refusée : la phrase du moteur ; aucune trajectoire n'est alors dessinée. */
    val refusedFr: String? = null,
    val provenanceFr: String,
    /** Partial calendar gap; does not refuse the known commitments. */
    val calendarGapFr: String? = null,
    val unknown:List<FutureUnknownBand> = emptyList(),
    val declaredWeeklyMinutes:Int?=null,
    val declaredMinutesByDay:Map<Int,Int>?=null,
    val deadlines:List<FutureDeadline> = emptyList(),
    val zoneId:String?=null,
)

object LifeTimeline {
    const val P6_PENDING_FR = "Le simulateur « Et si » n'est pas encore relié à cette version : aucune trajectoire hypothétique n'est dessinée."

    /** Ce que le planning n'a pas pu placer, avec ses raisons (sous conditions). */
    fun conditions(planning: PlanningInput2027?): List<ConditionalLine> = planning?.let { p ->
        PlanningAgenda.scene(p).unplaced?.let { listOf(ConditionalLine(it.countFr, it.whyFr, it.reasonsFr)) }
    }.orEmpty()

    const val FOG_FR = "Au-delà des propositions du planning, seuls tes engagements déclarés et tes échéances sont connus."
    const val EMPTY_FR = "Rien d'enregistré sur cette période."
    const val BEFORE_SPORT_FR = "Aucune activité sportive enregistrée : seules tes mesures de santé couvrent cette période."
    const val UNKNOWN_DURATION_FR = "durée non renseignée"
    private val FR = Locale.FRENCH
    private val DAY_FR = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", FR)
    private val SHORT_FR = DateTimeFormatter.ofPattern("d MMM", FR)
    private val MONTH_FR = DateTimeFormatter.ofPattern("MMMM yyyy", FR)
    private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM", FR)
    private val SINCE_FR = DateTimeFormatter.ofPattern("d MMMM yyyy", FR)

    /** Tous les évènements, faits puis intentions, triés par instant. Pur : rien n'est lu ni écrit ailleurs. */
    fun events(input: TimelineInput): List<TimelineEvent> {
        val z = input.zone
        fun day(at: Long) = Instant.ofEpochMilli(at).atZone(z).toLocalDate()
        val out = mutableListOf<TimelineEvent>()
        input.activities.filter(ActivityFacts::isObserved).forEach { a ->
            val secs = (a.activeDuration ?: a.duration)?.takeIf { it > 0 }
            val parts = buildList {
                add(secs?.let(::durationFr) ?: UNKNOWN_DURATION_FR)
                a.distanceM?.takeIf { it > 0 }?.let { add(distanceFr(it)) }
                if (a.sets.isNotEmpty()) add("${a.sets.size} série" + if (a.sets.size > 1) "s" else "")
            }
            val caveat = when {
                a.state == ActivityState.PARTIAL -> "Séance partielle"
                a.reviewState == ReviewState.TO_REVIEW -> "Import à vérifier"
                else -> null
            }
            out += TimelineEvent("act-${a.id}", Nature.DONE, a.at, day(a.at), Lane.of(a.sport), SportNames.fr(a.sport),
                parts.joinToString(" · "), sourceFr(a), TimelineRef.ActivityRef(a.id), secs, a.distanceM?.takeIf { it > 0 }, caveat)
        }
        input.activities.filter { ActivityFacts.isIntent(it) && it.id != input.live?.first }.forEach { a ->
            val adopted = a.state == ActivityState.PLANNED
            val title = a.sources.firstOrNull { it.recordId?.startsWith("planner:") == true }?.name ?: SportNames.fr(a.sport)
            out += TimelineEvent("intent-${a.id}", if (adopted) Nature.PLANNED else Nature.PROPOSED,
                a.at, day(a.at), Lane.of(a.sport), title,
                a.duration?.takeIf { it > 0 }?.let { "${durationFr(it)} prévues" } ?: "durée prévue non renseignée",
                "Journal · ${if(adopted) "séance adoptée" else "proposition non adoptée"}", TimelineRef.ActivityRef(a.id),
                a.duration?.takeIf { it > 0 }, caveatFr = "Intention, pas activité réalisée")
        }
        input.live?.let { (id, at) ->
            out += TimelineEvent("live-$id", Nature.LIVE, at, day(at), null, input.liveTitleFr ?: "Séance en cours",
                "commencée à ${hm(at, z)}", "Journal · en direct", TimelineRef.LiveRef(id))
        }
        input.tests.forEach { t ->
            out += TimelineEvent("test-${t.id}", Nature.TEST, t.at, day(t.at), null, input.testNameFr(t.protocol),
                number(t.value) + if (!t.respected) " · protocole non respecté" else "", "Test enregistré", TimelineRef.TestRef(t.id))
        }
        input.pains.forEach { p ->
            out += TimelineEvent("pain-${p.id}", Nature.PAIN, p.at, day(p.at), null, "Douleur · ${p.zone}",
                p.intensity?.let { "intensité $it/10" } ?: "intensité non dite", "Déclaré", TimelineRef.PainRef(p.id))
        }
        input.goals.filter { it.deadline != null && it.status == GoalStatus.ACTIVE }.forEach { g ->
            val at = g.deadline!!
            out += TimelineEvent("goal-${g.id}", Nature.DEADLINE, at, day(at), null, g.name, "échéance de l'objectif",
                "Objectif", TimelineRef.GoalRef(g.id))
        }
        listOfNotNull(input.planning,input.commitments?.copy(proposals=emptyList())).forEachIndexed { planIndex,plan ->
            val today = day(input.nowAt)
            val sportOf = plan.engagements.associate { it.id to it.sport }
            val minutesOf = plan.engagements.associate { it.id to it.minutes }
            val proposalOf = plan.proposals.associateBy { "proposal-${it.slot.dayAt}-${it.slot.startMinute}" }
            PlanningAgenda.scene(plan).days.forEach { d ->
                if (d.date.isBefore(today)) return@forEach
                if(planIndex>0 && d.date<today.plusDays(input.planning?.horizonDays?.toLong() ?: 0L))return@forEach
                d.rows.forEach { r ->
                    when (r) {
                        is PlannedRow -> if (r.state != PlannedState.CANCELLED && r.startAt >= input.nowAt) out += TimelineEvent(
                            "plan-${r.key}", Nature.PLANNED, r.startAt, day(r.startAt), Lane.of(sportOf[r.engagementId]), r.titleFr,
                            listOfNotNull(r.timeFr, r.natureFr, r.detailFr).joinToString(" · ") + if (r.state == PlannedState.CONTRADICTORY) " · en conflit" else "",
                            if(r.recurrent) "Engagement récurrent déclaré" else "Rendez-vous déclaré", TimelineRef.PlannedRef(r.engagementId), minutesOf[r.engagementId]?.let { it * 60L })
                        is ProposedRow -> if (r.startAt >= input.nowAt) {
                            val p = proposalOf[r.key]
                            out += TimelineEvent("prop-${r.key}", Nature.PROPOSED, r.startAt, d.date, Lane.of(p?.proposal?.sport), r.titleFr,
                                "${r.timeFr} · ${r.detailFr}", "Coach · ${r.reasonFr}", TimelineRef.ProposalRef(r.planId, r.startable),
                                p?.proposal?.minutes?.let { it * 60L })
                        }
                        else -> Unit // DoneRow : déjà présent comme fait du journal.
                    }
                }
            }
        }
        return out.distinctBy { it.id }.sortedBy { it.at }
    }

    fun scene(input: TimelineInput, scale: TimeScale, events: List<TimelineEvent> = events(input),
        documentaryOrigin: LocalDate? = null): LifeTimelineScene {
        val today = Instant.ofEpochMilli(input.nowAt).atZone(input.zone).toLocalDate()
        val horizonDays = input.planning?.horizonDays?.toLong() ?: 1L
        val horizon = today.plusDays(horizonDays - 1)
        val firstFact = events.filter { it.nature.isFact }.minOfOrNull { it.day }
        val lastDeadline = events.filter { (it.nature == Nature.DEADLINE || it.nature == Nature.PLANNED) && it.day.isAfter(today) }.maxOfOrNull { it.day }
        // Fenêtre : du premier fait (ou un court passé quand le journal est vide) jusqu'à l'horizon,
        // prolongée jusqu'à la dernière échéance (bornée à 3 ans pour ne pas dessiner un désert).
        val minPast = when (scale) { TimeScale.DAYS -> 13L; TimeScale.WEEKS -> 7L * 7; TimeScale.MONTHS -> 150L; TimeScale.YEARS -> 330L }
        val firstSport = events.filter { it.nature == Nature.DONE }.minOfOrNull { it.day }
        // D-10 : l'archive Santé n'étend le Fil que si elle précède le journal sportif, et jamais au-delà d'aujourd'hui.
        val healthOrigin = input.healthOrigin?.takeIf { !it.isAfter(today) && (firstSport == null || it.isBefore(firstSport)) }
        // A real adopted document can predate sport/health history. It extends navigation only,
        // never sporting aggregates, health provenance or the future horizon.
        // Canonical HeldPathDecision dates are nonnegative epoch milliseconds; earlier dates are not documents.
        val earliestDocumentDay = Instant.EPOCH.atZone(input.zone).toLocalDate()
        val documentOrigin = documentaryOrigin?.takeIf { !it.isAfter(today) && !it.isBefore(earliestDocumentDay) }
        val from = listOfNotNull(firstFact, healthOrigin, documentOrigin, today.minusDays(minPast), today).min()
        val minFuture = when (scale) { TimeScale.DAYS -> horizonDays + 6; TimeScale.WEEKS -> 6L * 7; TimeScale.MONTHS -> 120L; TimeScale.YEARS -> 330L }
        val to = maxOf(today.plusDays(minFuture), minOf(lastDeadline ?: today, today.plusYears(3)))
        val starts = generateSequence(floor(from, scale)) { next(it, scale) }.takeWhile { !it.isAfter(to) }.toList()
        val byBucket = HashMap<Int, MutableList<TimelineEvent>>()
        events.forEach { e ->
            val i = indexOf(starts, e.day)
            if (i >= 0) byBucket.getOrPut(i) { mutableListOf() } += e
        }
        val buckets = starts.mapIndexed { i, s ->
            val e = next(s, scale)
            val evs = byBucket[i].orEmpty()
            val done = evs.filter { it.nature == Nature.DONE }
            val intended = evs.filter { it.nature == Nature.PLANNED || it.nature == Nature.PROPOSED }
            val temporal = when {
                !today.isBefore(s) && today.isBefore(e) -> Temporal.NOW
                e.isAfter(today).not() -> Temporal.PAST
                s.isAfter(horizon) && evs.none { it.nature==Nature.PLANNED } -> Temporal.FOG
                else -> Temporal.KNOWN_FUTURE
            }
            Bucket(s, e, label(s, e, scale), tick(s, scale), temporal,
                done.filter { it.seconds != null }.groupBy { it.lane!! }.mapValues { (_, l) -> l.sumOf { it.seconds!! } },
                done.groupBy { it.lane!! }.mapValues { it.value.size },
                done.count { it.seconds == null },
                done.sumOf { it.distanceM ?: 0.0 },
                intended.filter { it.seconds != null && it.lane != null }.groupBy { it.lane!! }.mapValues { (_, l) -> l.sumOf { it.seconds!! } },
                intended.count { it.nature == Nature.PLANNED }, intended.count { it.nature == Nature.PROPOSED },
                evs.count { it.nature == Nature.TEST }, evs.count { it.nature == Nature.PAIN }, evs.count { it.nature == Nature.DEADLINE },
                evs.any { it.nature == Nature.LIVE }, evs,
                intended.filter { it.nature == Nature.PLANNED && it.seconds != null && it.lane != null }.groupBy { it.lane!! }.mapValues { (_, l) -> l.sumOf { it.seconds!! } })
        }
        val now = buckets.indexOfFirst { it.temporal == Temporal.NOW }
        val lanes = Lane.entries.filter { l -> buckets.any { l in it.doneCount || l in it.intendedSeconds } }
        val peak = buckets.maxOfOrNull { maxOf(it.doneTotalSeconds, it.intendedTotalSeconds) }?.coerceAtLeast(1) ?: 1
        return LifeTimelineScene(scale, buckets, now, horizon, summary(events, today, healthOrigin), lanes, peak, input.projections, firstSport, healthOrigin)
    }

    fun summary(events: List<TimelineEvent>, today: LocalDate, healthOrigin: LocalDate? = null): TimelineSummary {
        val facts = events.filter { it.nature == Nature.DONE }
        val health = healthOrigin?.takeIf { h -> !h.isAfter(today) && facts.none { !it.day.isAfter(h) } }
        val healthSince = health?.let(SINCE_FR::format)
        if (facts.isEmpty()) return if (health == null) TimelineSummary(null, 0, emptyList(), null,
            "Ton fil commence aujourd'hui. Chaque séance enregistrée s'y posera, et ton planning dessine déjà la suite.")
        else TimelineSummary(null, 0, emptyList(), null,
            "Ton journal sportif commence aujourd'hui · ta santé remonte au $healthSince. Chaque séance enregistrée s'y posera.",
            healthSince, "Avant aujourd'hui, seules tes mesures de santé sont connues : aucune activité n'en est déduite.")
        val first = facts.minOf { it.day }
        val lanes = facts.mapNotNull { it.lane }.distinct().sortedBy { it.ordinal }
        val years = ChronoUnit.YEARS.between(first, today)
        val yearsFr = if (years >= 1) "$years an" + (if (years > 1) "s" else "") + " de pratique" else null
        val n = facts.size
        val origin = health?.let { "Ton fil commence en ${it.year} · ton journal sportif le " } ?: "Depuis le "
        return TimelineSummary(SINCE_FR.format(first), n, lanes, yearsFr,
            "$origin${SINCE_FR.format(first)} · $n activité" + (if (n > 1) "s" else "") + " · " +
                lanes.size + " famille" + (if (lanes.size > 1) "s" else ""),
            healthSince, health?.let { "Avant le ${SINCE_FR.format(first)}, seules tes mesures de santé sont connues : aucune activité n'en est déduite." })
    }

    /** Le résumé chiffré d'un seau, en mots. Les durées inconnues sont dites, jamais additionnées. */
    fun lensFiguresFr(b: Bucket): List<Pair<String, String>> = buildList {
        if (b.factCount > 0) add(b.factCount.toString() to ("activité" + if (b.factCount > 1) "s" else ""))
        if (b.doneTotalSeconds > 0) add(durationFr(b.doneTotalSeconds) to "connues")
        if (b.unknownDuration > 0) add(b.unknownDuration.toString() to "sans durée")
        if (b.distanceM > 0) add(distanceFr(b.distanceM).removeSuffix(" km") to "km")
        if (b.plannedCount > 0) add(b.plannedCount.toString() to ("prévu" + if (b.plannedCount > 1) "s" else ""))
        if (b.proposedCount > 0) add(b.proposedCount.toString() to ("proposé" + if (b.proposedCount > 1) "s" else ""))
        if (b.tests > 0) add(b.tests.toString() to ("test" + if (b.tests > 1) "s" else ""))
        if (b.deadlines > 0) add(b.deadlines.toString() to ("échéance" + if (b.deadlines > 1) "s" else ""))
    }

    fun emptyLensFr(b: Bucket): String = when (b.temporal) {
        Temporal.FOG -> FOG_FR
        Temporal.KNOWN_FUTURE -> "Rien de prévu ni de proposé sur cette période."
        Temporal.NOW -> "Rien d'enregistré pour l'instant sur cette période."
        Temporal.PAST -> EMPTY_FR
    }

    /** D-10 : un seau passé antérieur au journal sportif dit qu'il n'existe que par la Santé, jamais « rien d'enregistré ». */
    fun emptyLensFr(b: Bucket, scene: LifeTimelineScene): String =
        if (scene.beforeSportJournal(b)) BEFORE_SPORT_FR else emptyLensFr(b)

    /** La phrase TalkBack d'un seau : période, nature, chiffres. */
    fun describeFr(b: Bucket): String {
        val when_ = when (b.temporal) { Temporal.NOW -> "maintenant, "; Temporal.FOG -> "au-delà du planning, "; Temporal.KNOWN_FUTURE -> "à venir, "; else -> "" }
        val figs = lensFiguresFr(b).joinToString(", ") { "${it.first} ${it.second}" }
        return "${b.labelFr}, $when_" + (figs.ifEmpty { if (b.temporal == Temporal.FOG) "rien de posé" else "rien" })
    }

    private fun indexOf(starts: List<LocalDate>, d: LocalDate): Int {
        var lo = 0; var hi = starts.size - 1; var ans = -1
        while (lo <= hi) { val m = (lo + hi) ushr 1; if (!starts[m].isAfter(d)) { ans = m; lo = m + 1 } else hi = m - 1 }
        return ans
    }

    private fun floor(d: LocalDate, s: TimeScale): LocalDate = when (s) {
        TimeScale.DAYS -> d
        TimeScale.WEEKS -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        TimeScale.MONTHS, TimeScale.YEARS -> d.withDayOfMonth(1)
    }

    private fun next(d: LocalDate, s: TimeScale): LocalDate = when (s) {
        TimeScale.DAYS -> d.plusDays(1)
        TimeScale.WEEKS -> d.plusWeeks(1)
        TimeScale.MONTHS, TimeScale.YEARS -> d.plusMonths(1)
    }

    private fun label(s: LocalDate, e: LocalDate, scale: TimeScale): String = when (scale) {
        TimeScale.DAYS -> DAY_FR.format(s).replaceFirstChar { it.uppercase() }
        TimeScale.WEEKS -> "Semaine du ${SHORT_FR.format(s)} au ${SHORT_FR.format(e.minusDays(1))} ${e.minusDays(1).year}"
        TimeScale.MONTHS, TimeScale.YEARS -> MONTH_FR.format(s).replaceFirstChar { it.uppercase() }
    }

    private fun tick(s: LocalDate, scale: TimeScale): String? = when (scale) {
        TimeScale.DAYS -> if (s.dayOfMonth == 1 || s.dayOfWeek == DayOfWeek.MONDAY) SHORT_FR.format(s) else null
        // Janvier porte l'année seule : une étiquette courte, sans chevauchement.
        TimeScale.WEEKS -> if (s.dayOfMonth <= 7) (if (s.monthValue == 1) s.year.toString() else MONTH_SHORT.format(s)) else null
        TimeScale.MONTHS -> if (s.monthValue == 1) s.year.toString() else MONTH_SHORT.format(s)
        TimeScale.YEARS -> if (s.monthValue == 1) s.year.toString() else null
    }

    private fun sourceFr(a: Activity): String {
        val src = a.sources.firstOrNull() ?: return "Source non dite"
        val how = when (src.origin) {
            Origin.MEASURED -> "Mesuré"; Origin.MANUAL -> "Saisi"; Origin.ASSISTANT -> "Saisi avec l'Assistant"
            Origin.IMPORTED -> "Importé"; Origin.ESTIMATED -> "Estimé"; Origin.CALCULATED -> "Calculé"
            else -> "Enregistré"
        }
        return if (src.name.isBlank()) how else "$how · ${src.name}"
    }

    fun durationFr(seconds: Long): String {
        val m = (seconds + 30) / 60
        return if (m < 60) "$m min" else "${m / 60} h" + if (m % 60 > 0) " %02d".format(m % 60) else ""
    }


    fun distanceFr(m: Double): String = "%.1f km".format(FR, m / 1000).replace(",0 km", " km")
    private fun number(v: Double) = if (v == Math.rint(v)) v.toLong().toString() else "%.1f".format(FR, v)
    private fun hm(at: Long, z: ZoneId) = DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(at).atZone(z))
}
