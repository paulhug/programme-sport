package com.programmesport.experience.planning

import java.time.LocalDate
import java.time.ZoneId

/*
 * L'agenda du planning vivant (décisions §A.1 à §A.3) : quatorze jours groupés (« Aujourd'hui », « Demain »,
 * « mer. 22 oct. »), trois natures jamais confondues — Prévu (cours), Proposé (séance du Coach), Fait (journal) — et
 * les écarts dits. Pur : lit un [PlanningInput2027], ne recalcule rien.
 */

/** Un cours prévu ce jour-là : en place, annulé (barré) ou déplacé (montré au nouveau moment). */
enum class PlannedState { ON, CANCELLED, MOVED, CONTRADICTORY }

sealed interface PlanningRow {
    /** Clé stable de la ligne (dépliage, toucher, tests). */
    val key: String
    val startAt: Long
    /** « 18:30 – 20:00 », en tête de ligne. */
    val timeFr: String
    val titleFr: String
    /** Le mot de la nature : « Prévu », « Proposée par le Coach », « Fait · 52 min »… */
    val natureFr: String
}

/** Un cours (occurrence d'un engagement). Contour, sans fond. */
data class PlannedRow(
    override val key: String,
    val engagementId: String,
    override val startAt: Long,
    override val timeFr: String,
    override val titleFr: String,
    override val natureFr: String,
    val state: PlannedState,
    /** Jour de l'occurrence d'origine, convention du moteur (minuit local du fuseau de l'engagement). */
    val occurrenceDay: Long,
    val recurrent: Boolean,
    /** « Heure du lieu : 17:30 » quand le lieu n'a pas le fuseau de l'appareil ; sinon rien. */
    val zoneFr: String? = null,
    val detailFr: String? = null,
) : PlanningRow {
    /** « Rétablir » se montre sur la ligne même d'un cours annulé ou déplacé. */
    val restoreFr: String? get() = if (state == PlannedState.ON) null else "Rétablir"
}

/** Une séance complémentaire du Coach. Contour pointillé ; sa raison se déplie. */
data class ProposedRow(
    override val key: String,
    override val startAt: Long,
    override val timeFr: String,
    override val titleFr: String,
    /** « Course · 45 min ». */
    val detailFr: String,
    /** La raison du moteur, telle quelle (dates en mots locaux). */
    val reasonFr: String,
    /** « Commencer » seulement le jour même. */
    val startable: Boolean,
    val planId: String?,
    override val natureFr: String = PlanningAgenda.PROPOSED,
    val budgetFr: String? = null,
    val goalFr: String? = null,
    val goalIds: List<String>? = null,
    val placedForGoalId: String? = null,
    val servesFr: String? = null,
) : PlanningRow {
    val whyFr: String get() = PlanningAgenda.WHY
}

/** Une activité du journal ce jour-là. Fond plein, coche, durée mesurée. */
data class DoneRow(
    override val key: String,
    override val startAt: Long,
    override val timeFr: String,
    override val titleFr: String,
    override val natureFr: String,
    /** Le cours que cette activité confirme, s'il y en a un. */
    val engagementId: String?,
) : PlanningRow

data class PlanningDay(
    val date: LocalDate,
    val titleFr: String,
    val isToday: Boolean,
    val rows: List<PlanningRow>,
) {
    /** « Rien de prévu », en gris, sans remplissage. */
    val emptyFr: String? get() = if (rows.isEmpty()) PlanningAgenda.NOTHING else null
}

/** La ligne repliée des écarts : « 1 séance non placée · Pourquoi ? », qui déplie chaque raison. */
data class UnplacedLine(
    val countFr: String,
    val whyFr: String,
    val reasonsFr: List<String>,
    /** Avec les refus typés (PR #127) : les phrases du Coach, telles quelles, sous « Détail » ; vide sinon. */
    val detailFr: List<String> = emptyList(),
    val detailTitleFr: String = PlanningRefusals.DETAIL_FR,
)

/** Un cours suspendu n'a plus d'occurrence : il reste visible ici, avec « Reprendre ». */
data class SuspendedLine(val engagementId: String, val titleFr: String, val detailFr: String, val actionFr: String = "Reprendre")

data class PlanningScene(
    val titleFr: String,
    val subtitleFr: String,
    val addFr: String,
    val days: List<PlanningDay>,
    val unplaced: UnplacedLine?,
    val suspended: List<SuspendedLine>,
    /** Rien du tout à montrer : la phrase d'accueil (§A.5) remplace les jours. */
    val emptyFr: String?,
)

/** La section compacte « Cette semaine » d'Entraînement : aujourd'hui et les deux jours suivants. */
data class PlanningWeek(val titleFr: String, val openFr: String, val days: List<PlanningDay>, val emptyFr: String?)

enum class CourseAction { CANCEL_DAY, MOVE_DAY, RESTORE_DAY, EDIT, SUSPEND, RESUME, END }

data class SheetAction(val action: CourseAction, val labelFr: String)

/** La feuille d'un cours touché : « Ce jour-là seulement » puis « Tous les cours ». */
data class CourseSheet(
    val engagementId: String,
    val titleFr: String,
    val subtitleFr: String,
    /** « Annulé ce jour-là », « Déplacé · prévu mar. 18:30 » ; rien pour un cours en place. */
    val stateFr: String?,
    val dayGroupFr: String,
    val dayActions: List<SheetAction>,
    val allGroupFr: String,
    val allActions: List<SheetAction>,
    val endConfirmTitleFr: String,
    val endConfirmFr: String,
)

/** La feuille d'une séance proposée : on la voit, on la commence le jour même ; elle ne se déplace pas. */
data class ProposalSheet(
    val titleFr: String,
    val subtitleFr: String,
    val detailFr: String,
    val reasonFr: String,
    val viewFr: String,
    val startFr: String?,
    val noteFr: String,
    val budgetFr: String? = null,
)

object PlanningAgenda {
    const val PROPOSED = "Proposée par le Coach"
    const val WHY = "Pourquoi ce créneau ?"
    const val NOTHING = "Rien de prévu"
    const val ADD = "Ajouter un cours ou une activité"
    const val WELCOME = "Ajoute tes cours réguliers : le Coach placera tes séances autour."
    const val CANCELLED = "Annulé ce jour-là"
    const val CONTRADICTORY = "Deux changements contradictoires · aucun n'est appliqué"
    const val CONTRADICTORY_HELP = "Rétablis la date, puis annule-la ou déplace-la."

    /** Ancienne fenêtre de rapprochement, conservée pour compatibilité ; elle ne confirme plus un cours. */
    const val CONFIRM_BEFORE_MS = 60 * 60_000L

    fun scene(input: PlanningInput2027, startDate: LocalDate? = null, displayDays: Int? = null): PlanningScene {
        require((startDate == null) == (displayDays == null)) { "Le début et la durée de la vue se choisissent ensemble." }
        require(displayDays == null || displayDays in 1..31) { "La vue doit couvrir entre un et trente et un jours." }
        val zone = ZoneId.of(input.zoneId)
        val today = PlanningWords.localDate(input.nowAt, zone)
        val horizon = if (startDate != null) (0 until requireNotNull(displayDays)).map { startDate.plusDays(it.toLong()) }
            else (0 until input.horizonDays).map { today.plusDays(it.toLong()) }
        val byId = input.engagements.associateBy { it.id }
        val unused = input.activities.sortedBy { it.at }.toMutableList()
        val placed = mutableListOf<Pair<LocalDate, PlanningRow>>()

        for (o in input.occurrences.sortedBy { (if (it.cancelled) it else it.movedTo ?: it).startAt }) {
            val e = byId[o.engagementId]
            val eZone = e?.let { runCatching { ZoneId.of(it.zoneId) }.getOrNull() } ?: zone
            val originDate = PlanningWords.localDate(o.startAt, eZone)
            val dayKey = originDate.atStartOfDay(eZone).toInstant().toEpochMilli()
            val recurrent = e?.recurrence != Engagement2027.Recurrence.ONE_OFF
            // Le fuseau ne se dit que s'il diffère de celui de l'appareil : l'heure du lieu, sans nom de fuseau.
            val zoneFr = e?.zoneId?.takeIf { it != input.zoneId }?.let { "Heure du lieu : ${PlanningWords.hm(PlanningWords.minuteOfDay((o.movedTo ?: o).startAt, eZone))}" }
            val key = "course-${o.engagementId}-$dayKey"
            val effective = if (o.cancelled) o else o.movedTo ?: o
            val effDate = PlanningWords.localDate(effective.startAt, zone)
            val time = PlanningWords.range(PlanningWords.localTime(effective.startAt, zone), effective.minutes)
            val state = when {
                o.cancelled -> PlannedState.CANCELLED
                o.movedTo != null -> PlannedState.MOVED
                else -> PlannedState.ON
            }
            if (state != PlannedState.CANCELLED) {
                // Only a voluntary canonical link confirms an occurrence. Legacy/imported proximity is not evidence.
                val proof = unused.filter { a ->
                    a.engagementId == o.engagementId && a.occurrenceDay == dayKey && a.sport == o.sport &&
                        PlanningWords.localDate(a.at, eZone) in
                        PlanningWords.localDate(effective.startAt, eZone)..PlanningWords.localDate(effective.startAt + effective.minutes * 60_000L - 1, eZone)
                }.singleOrNull()
                if (proof != null) {
                    unused -= proof
                    placed += PlanningWords.localDate(proof.at, zone) to done(proof, o.label, o.engagementId, zone)
                    continue
                }
            }
            val nature = when (state) {
                PlannedState.CANCELLED -> CANCELLED
                PlannedState.MOVED -> "Déplacé · prévu " + PlanningWords.moment(originDate, PlanningWords.minuteOfDay(o.startAt, eZone), effDate)
                PlannedState.CONTRADICTORY -> CONTRADICTORY
                PlannedState.ON -> if (recurrent) "Prévu" else "Une fois"
            }
            // Un déplacement hors de l'horizon reste dit à son jour d'origine, jamais perdu.
            val (date, natureFr) = if (state == PlannedState.MOVED && effDate !in horizon)
                PlanningWords.localDate(o.startAt, zone) to "Déplacé au " + PlanningWords.shortDate(effDate) + " · " + PlanningWords.hm(PlanningWords.minuteOfDay(effective.startAt, zone))
            else effDate to nature
            val sourceRow = PlannedRow(key, o.engagementId, effective.startAt, time, o.label, natureFr, state, dayKey, recurrent, zoneFr)
            placed += date to sourceRow
            // Explicit calendar views retain a real overnight occurrence from the prior day.
            // Its canonical start and occurrence identity stay intact; no second course is invented.
            if (startDate != null && state != PlannedState.CANCELLED) {
                val endAt = effective.startAt + effective.minutes * 60_000L
                val lastDate = PlanningWords.localDate(endAt - 1, zone)
                horizon.filter { it > effDate && it <= lastDate }.forEach { continuationDate ->
                    placed += continuationDate to sourceRow.copy(key = "$key-continuation-$continuationDate",
                        timeFr = "Suite du cours · fin " + PlanningWords.hm(PlanningWords.minuteOfDay(endAt, zone)),
                        detailFr = "Commencé le " + PlanningWords.shortDate(effDate) + " · " + PlanningWords.hm(PlanningWords.minuteOfDay(effective.startAt, zone)))
                }
            }
        }

        for (p in input.proposals) {
            val start = p.slot.startAt
            val date = PlanningWords.localDate(start, zone)
            placed += date to ProposedRow(
                key = "proposal-${p.slot.dayAt}-${p.slot.startMinute}",
                startAt = start,
                timeFr = PlanningWords.range(PlanningWords.localTime(start, zone), p.proposal.minutes),
                titleFr = p.proposal.titleFr,
                detailFr = "${p.proposal.disciplineFr} · ${PlanningWords.duration(p.proposal.minutes)}",
                reasonFr = PlanningWords.humanizeDates(p.reason),
                startable = date == today,
                planId = p.proposal.planId,
                budgetFr = WeeklyBudgets.fitsFr(p.declaredDayBudgetMinutes, start, zone),
                goalIds = p.proposal.goalsServed, placedForGoalId = p.placedForGoalId, servesFr = PlanningGoals.servesFr(p, input),
                goalFr = p.placedForGoalId?.let { input.goalNames[it] }?.let { "Pour : $it" },
            )
        }

        // Seulement un instant exact réellement renvoyé par le moteur ; jamais dayAt + minutes.
        for (c in input.contradictions) {
            val start = c.originStartAt ?: continue
            val cZone = ZoneId.of(c.zoneId)
            val dayKey = c.localDate.atStartOfDay(cZone).toInstant().toEpochMilli()
            val readings = c.candidates.map { k ->
                if (k.kind == EngagementException2027.Kind.CANCELLED || k.targetDate == null) "annulé ce jour-là"
                else "déplacé au ${PlanningWords.shortDate(k.targetDate)}" + (k.targetStartMinute?.let { " · ${PlanningWords.hm(it)}" } ?: "")
            }.distinct()
            placed += PlanningWords.localDate(start, zone) to PlannedRow(
                key = "course-${c.engagementId}-$dayKey", engagementId = c.engagementId, startAt = start,
                timeFr = PlanningWords.range(PlanningWords.localTime(start, zone), c.minutes),
                zoneFr = c.zoneId.takeIf { it != input.zoneId }?.let { "Heure du lieu : ${PlanningWords.hm(c.localStartMinute)}" },
                titleFr = c.label, natureFr = CONTRADICTORY, state = PlannedState.CONTRADICTORY, occurrenceDay = dayKey,
                recurrent = byId[c.engagementId]?.recurrence != Engagement2027.Recurrence.ONE_OFF,
                detailFr = readings.joinToString(", ou ").replaceFirstChar { it.uppercaseChar() } + ". " + CONTRADICTORY_HELP)
        }

        for (a in unused) placed += PlanningWords.localDate(a.at, zone) to done(a, a.titleFr, a.engagementId, zone)

        val yesterday = today.minusDays(1)
        val dates = (if (startDate == null && placed.any { it.first == yesterday }) listOf(yesterday) else emptyList()) + horizon
        val order = mapOf(DoneRow::class to 0, PlannedRow::class to 1, ProposedRow::class to 2)
        val days = dates.map { d ->
            PlanningDay(d, PlanningWords.dayTitle(d, today), d == today,
                placed.filter { it.first == d }.map { it.second }.sortedWith(compareBy({ it.startAt }, { order[it::class] ?: 3 })))
        }
        val suspended = input.engagements.filter { it.status == Engagement2027.Status.SUSPENDED }.map { e ->
            SuspendedLine(e.id, e.label, "Suspendu · " + listOfNotNull(when (e.recurrence) {
                Engagement2027.Recurrence.RECURRENT -> e.dayIso?.let { "chaque ${PlanningWords.weekday(it)}" }
                Engagement2027.Recurrence.ONE_OFF -> e.dayAt?.let { PlanningWords.shortDate(PlanningWords.localDate(it, ZoneId.of(e.zoneId))) }
            }, PlanningWords.range(java.time.LocalTime.of(e.startMinute / 60, e.startMinute % 60), e.minutes)).joinToString(" · "))
        }
        // L'état vide se juge sur la période affichée (hier + les quatorze jours) : une activité
        // d'il y a six mois, ou un cours déplacé au-delà, ne rendent pas le planning visible non vide.
        val visible = dates.toSet()
        val nothing = placed.none { it.first in visible } && suspended.isEmpty()
        return PlanningScene(
            titleFr = "Planning",
            subtitleFr = "Tes cours et les séances du Coach, sur ${displayDays ?: input.horizonDays} jours",
            addFr = ADD,
            days = if (nothing && startDate == null) emptyList() else days,
            unplaced = unplaced(input.discarded - input.contradictions.filter { c -> c.originStartAt?.let { PlanningWords.localDate(it, zone) in horizon } == true }.map { it.reason }.toSet(), input),
            suspended = suspended,
            emptyFr = if (nothing) WELCOME else null,
        )
    }

    /** « Cette semaine » : aujourd'hui et les deux jours suivants (jamais hier). */
    fun week(scene: PlanningScene): PlanningWeek {
        val days = scene.days.filter { it.titleFr != PlanningWords.YESTERDAY }.take(3)
        return PlanningWeek("Cette semaine", "Voir le planning", days, scene.emptyFr)
    }

    /**
     * La ligne d'Aujourd'hui : « Ce soir : Judo · 18:30 – 20:00 » quand un cours a lieu le jour même et n'est pas fini,
     * rien sinon (ni pour une séance proposée, ni pour un cours annulé ou déjà fait).
     */
    fun todayLine(input: PlanningInput2027): String? {
        val zone = ZoneId.of(input.zoneId)
        val today = scene(input).days.firstOrNull { it.isToday } ?: return null
        // Le cours annoncé est celui qui a lieu aujourd'hui : un cours déplacé ailleurs reste
        // consultable à son jour d'origine, avec sa vraie date, mais n'est pas annoncé ce soir.
        val next = today.rows.filterIsInstance<PlannedRow>()
            .firstOrNull {
                it.state !in setOf(PlannedState.CANCELLED, PlannedState.CONTRADICTORY) &&
                    PlanningWords.localDate(it.startAt, zone) == today.date && endOf(it, input) > input.nowAt
            } ?: return null
        return "${PlanningWords.partOfDay(PlanningWords.minuteOfDay(next.startAt, zone))} : ${next.titleFr} · ${next.timeFr}"
    }

    fun courseSheet(row: PlannedRow, input: PlanningInput2027): CourseSheet {
        val zone = ZoneId.of(input.zoneId)
        val e = input.engagements.firstOrNull { it.id == row.engagementId }
        val date = PlanningWords.localDate(row.startAt, zone)
        val dayActions = if (row.state == PlannedState.ON) listOf(
            SheetAction(CourseAction.CANCEL_DAY, "Annuler ce jour-là"),
            SheetAction(CourseAction.MOVE_DAY, "Déplacer ce jour-là"),
        ) else listOf(SheetAction(CourseAction.RESTORE_DAY, "Rétablir ce jour-là"))
        val recurrent = row.recurrent
        val allActions = listOfNotNull(
            SheetAction(CourseAction.EDIT, "Modifier"),
            if (!recurrent) null
            else if (e?.status == Engagement2027.Status.SUSPENDED) SheetAction(CourseAction.RESUME, "Reprendre")
            else SheetAction(CourseAction.SUSPEND, "Suspendre"),
            SheetAction(CourseAction.END, "Arrêter ce cours"),
        )
        return CourseSheet(
            engagementId = row.engagementId,
            titleFr = row.titleFr,
            subtitleFr = "${PlanningWords.shortDate(date)} · ${row.timeFr}",
            stateFr = if (row.state == PlannedState.ON) null else listOfNotNull(row.natureFr, row.detailFr).joinToString(". "),
            dayGroupFr = "Ce jour-là seulement",
            dayActions = dayActions,
            allGroupFr = if (recurrent) "Tous les cours" else "Ce cours",
            allActions = allActions,
            endConfirmTitleFr = "Arrêter ${row.titleFr} ?",
            endConfirmFr = "Les séances passées restent dans ton journal.",
        )
    }

    fun proposalSheet(row: ProposedRow, input: PlanningInput2027): ProposalSheet {
        val date = PlanningWords.localDate(row.startAt, ZoneId.of(input.zoneId))
        return ProposalSheet(
            titleFr = row.titleFr,
            subtitleFr = "${PlanningWords.dayTitle(date, PlanningWords.localDate(input.nowAt, ZoneId.of(input.zoneId)))} · ${row.timeFr}",
            detailFr = row.detailFr,
            reasonFr = row.reasonFr,
            viewFr = "Voir la séance",
            startFr = if (row.startable) "Commencer" else null,
            noteFr = "Le Coach la replace si tes cours changent.",
            budgetFr = row.budgetFr,
        )
    }

    /**
     * L'intention d'une action directe de la feuille (annuler, rétablir, suspendre, reprendre, arrêter). Déplacer et
     * modifier passent par leur formulaire ([PlanningForm]) : null ici.
     */
    fun intentFor(row: PlannedRow, action: CourseAction, newId: () -> String): PlanningIntent? = when (action) {
        CourseAction.CANCEL_DAY -> PlanningIntent.CancelOn(row.engagementId, row.occurrenceDay, newId())
        CourseAction.RESTORE_DAY -> PlanningIntent.RestoreOn(row.engagementId, row.occurrenceDay)
        CourseAction.SUSPEND -> PlanningIntent.Suspend(row.engagementId)
        CourseAction.RESUME -> PlanningIntent.Resume(row.engagementId)
        CourseAction.END -> PlanningIntent.End(row.engagementId)
        CourseAction.MOVE_DAY, CourseAction.EDIT -> null
    }

    internal fun unplaced(discarded: List<String>, input: PlanningInput2027? = null): UnplacedLine? {
        // Refus typés (L-CL-29) : les mots viennent des codes et des faits ; les phrases restent le détail.
        input?.let(PlanningRefusals::unplacedFr)?.takeIf { it.isNotEmpty() }?.let { typed ->
            val without = PlanningRefusals.explain(input).count { it.whyNoneFr != null }
            val count = when {
                without == 1 -> "1 objectif sans séance"
                without > 1 -> "$without objectifs sans séance"
                else -> if (typed.size == 1) "1 jour écarté" else "${typed.size} remarques du Coach"
            }
            return UnplacedLine(count, "Pourquoi ?", typed.map(PlanningWords::humanizeDates), discarded.map(PlanningWords::humanizeDates))
        }
        if (discarded.isEmpty()) return null
        val count = if (discarded.size == 1) "1 séance non placée" else "${discarded.size} séances non placées"
        return UnplacedLine(count, "Pourquoi ?", discarded.map(PlanningWords::humanizeDates))
    }

    private fun done(a: DoneActivity2027, title: String, engagementId: String?, zone: ZoneId): DoneRow {
        val measured = a.activeSeconds ?: a.durationSeconds
        val elapsedMin = a.durationSeconds?.let { ((it + 30) / 60).toInt() }
        val start = PlanningWords.localTime(a.at, zone)
        return DoneRow(
            key = "done-${a.id}",
            startAt = a.at,
            timeFr = if (elapsedMin != null && elapsedMin > 0) PlanningWords.range(start, elapsedMin) else PlanningWords.hm(start),
            titleFr = title,
            natureFr = measured?.let { "Fait · ${PlanningWords.measured(it)}" } ?: "Fait",
            engagementId = engagementId,
        )
    }

    private fun endOf(row: PlannedRow, input: PlanningInput2027): Long {
        val o = input.occurrences.firstOrNull { it.engagementId == row.engagementId && (it.movedTo?.startAt ?: it.startAt) == row.startAt }
        val minutes = o?.let { it.movedTo?.minutes ?: it.minutes } ?: 0
        return row.startAt + minutes * 60_000L
    }
}
