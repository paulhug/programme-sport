package com.programmesport.experience.planning

/*
 * Planning sportif vivant (Sport 53) — ce que l'Experience lit. Décisions : docs/contracts/PLANNING-GUIDANCE-EXPERIENCE-20261018.md §A.
 *
 * Ces types reproduisent, champ pour champ, les sorties du moteur livré dans `programme-sport-lab` au commit
 * `57d183a5` (`domain-model/…/Model.kt` : `SportEngagement`, `EngagementException` ; `engine-core/…/SportPlanner.kt` :
 * `Plan`, `EngagementOccurrence`, `FreeSlot`, `ProposedSession`). Ils ne sont pas encore sur cette branche : quand Codex
 * raccorde Sport 53, l'adaptateur `SportPlanner.Plan` + journal → [PlanningInput2027] est une copie de champs, sans calcul
 * (voir [PlanningInput2027]). L'Experience ne recalcule jamais le planning : elle groupe, nomme et émet des intentions
 * ([PlanningIntent]).
 */

/**
 * Miroir de `SportEngagement` (Sport 53) : une contrainte de planification, jamais une activité réalisée.
 *
 * Adaptateur : `Engagement2027(e.id, e.label, e.sport, Recurrence.valueOf(e.recurrence.name), e.dayIso, e.dayAt,
 * e.startMinute, e.minutes, e.zoneId, e.fromAt, e.untilAt, Status.valueOf(e.status.name), e.exceptions.map { … })`, et
 * l'inverse à l'écriture.
 */
data class Engagement2027(
    val id: String,
    /** Libellé libre (« Judo », « Natation club »). */
    val label: String,
    /** Discipline (id du pack : run, swim… ou libre pour un club). */
    val sport: String,
    val recurrence: Recurrence,
    /** RÉCURRENT : jour ISO 1 (lundi) … 7 (dimanche), dans [zoneId]. */
    val dayIso: Int? = null,
    /** PONCTUEL : date exacte (epoch ms à minuit local de [zoneId]). */
    val dayAt: Long? = null,
    /** Heure locale de début dans [zoneId], minutes depuis minuit. */
    val startMinute: Int,
    val minutes: Int,
    /** Fuseau IANA du lieu. */
    val zoneId: String,
    val fromAt: Long? = null,
    /** Fin de validité (epoch ms) : le moteur garde les jours dont le début ne la dépasse pas. */
    val untilAt: Long? = null,
    val status: Status = Status.ACTIVE,
    val exceptions: List<EngagementException2027> = emptyList(),
) {
    enum class Recurrence { RECURRENT, ONE_OFF }
    enum class Status { ACTIVE, SUSPENDED, ENDED }

    init {
        require(startMinute in 0 until 24 * 60) { "Heure de début invalide." }
        require(minutes > 0) { "Durée d'engagement invalide." }
    }
}

/** Miroir de `EngagementException` : ce jour-là précisément, le cours est annulé ou déplacé. */
data class EngagementException2027(
    val id: String,
    /** Jour concerné (epoch ms à minuit local du fuseau de l'engagement). */
    val day: Long,
    val kind: Kind,
    val movedStartMinute: Int? = null,
    val movedDay: Long? = null,
) {
    enum class Kind { CANCELLED, MOVED }
}

/**
 * Miroir de `SportPlanner.EngagementOccurrence`. Une occurrence annulée reste dans la liste (marquée) ; une occurrence
 * déplacée garde son moment d'origine dans [startAt] et porte le moment effectif dans [movedTo].
 */
data class Occurrence2027(
    val engagementId: String,
    val label: String,
    val sport: String,
    /** Début (epoch ms). */
    val startAt: Long,
    val minutes: Int,
    val cancelled: Boolean = false,
    val movedTo: Occurrence2027? = null,
)

/**
 * Miroir de `SportPlanner.FreeSlot` : [dayAt] = premier instant du jour civil (fuseau de l'utilisateur), [startMinute]
 * heure civile depuis minuit, [startAt] l'instant réel de début (`it.slot.startAt`), seul à utiliser : `dayAt +
 * startMinute` est faux les jours de changement d'heure. Le défaut ne sert qu'aux bancs sans changement d'heure.
 */
data class FreeSlot2027(val dayAt: Long, val startMinute: Int, val minutes: Int, val startAt: Long = dayAt + startMinute * 60_000L)

/**
 * Ce que l'écran montre d'une `SessionOnDemandProposal` (absente de cette branche : seule la partie affichée est
 * gardée). Adaptateur : `titleFr = p.plan!!.plan.name`, `minutes = p.plan!!.estimatedMinutes`,
 * `disciplineFr = p.request.kind.label`, `sport = p.request.kind.sport` (le moteur n'émet une `ProposedSession` que si
 * `p.plan != null`). [planId] sert à « Voir la séance » (aperçu existant) : `p.plan!!.plan.id`.
 * [goalsServed] (§A.7) : `p.plan!!.goalsServed.map { it.id }` — les objectifs suivis que la séance sert selon
 * `Coach.serves`, dans l'ordre du moteur ; vide = elle n'en sert aucun ; null = non copié (rien n'est dit).
 */
data class SessionProposal2027(
    val titleFr: String,
    /** Durée estimée par le moteur, dite telle quelle. */
    val minutes: Int,
    val disciplineFr: String,
    val sport: String,
    val planId: String? = null,
    val goalsServed: List<String>? = null,
)

/**
 * Miroir de `SportPlanner.ProposedSession` : [reason] est affichée telle quelle (dates rendues en mots locaux).
 * [placedForGoalId] (§A.7) : l'objectif pour lequel le planificateur a cherché ce créneau, `s.placedForGoalId` (PR #127),
 * distinct de `goalsServed` ; jamais lu dans [reason].
 */
data class ProposedSession2027(
    val slot: FreeSlot2027,
    val proposal: SessionProposal2027,
    val reason: String,
    val placedForGoalId: String? = null,
    /** `ProposedSession.declaredDayBudgetMinutes` (PR #116) : le temps disponible déclaré pour ce jour ; null : non renseigné. */
    val declaredDayBudgetMinutes: Int? = null,
)

/**
 * Un objectif que le planning sert (§A.7) : miroir de `Goal` pour chaque objectif de `Coach.focusedGoals(input)` — la
 * liste même que `SportPlanner.plan` parcourt. Adaptateur : `PlanningGoal2027(g.id, g.name, g.programId)`.
 */
data class PlanningGoal2027(
    val id: String,
    /** Le nom donné par la personne (« 10 km en 50 min »), tel quel. */
    val nameFr: String,
    val programId: String? = null,
)

/**
 * Miroir de `GoalProgram` (§A.7), pour les programmes qu'un objectif de [PlanningInput2027.goals] désigne. Adaptateur :
 * `PlanningProgram2027(p.id, p.title, Status.valueOf(p.status.name), p.goalOrder)`.
 */
data class PlanningProgram2027(
    val id: String,
    val titleFr: String,
    val status: Status = Status.ACTIVE,
    /** Ordre des objectifs choisi dans le programme (`goalOrder`), repris pour les ranger. */
    val goalOrder: List<String> = emptyList(),
) {
    enum class Status { ACTIVE, PAUSED, COMPLETE, ARCHIVED }
}

/**
 * Quels objectifs le Coach suit (§A.7), copie de `Settings.coachGoalIds` : `null` → [ALL_ACTIVE] (tous les objectifs
 * actifs), un ensemble → [CHOSEN].
 */
enum class GoalSelection2027 { ALL_ACTIVE, CHOSEN }

/**
 * Une activité réalisée du journal (`Activity`, état COMPLETED) : la seule chose qui rend un cours « Fait ».
 *
 * Adaptateur : `DoneActivity2027(a.id, a.sport, libellé du sport (pack), a.at, a.duration, a.activeDuration)` pour les
 * activités de la veille et de l'horizon. [engagementId] reste nul tant que le journal ne relie pas une activité à un
 * cours : la correspondance se fait alors par discipline, jour et heure ([PlanningAgenda.CONFIRM_BEFORE_MS]).
 */
data class DoneActivity2027(
    val id: String,
    val sport: String,
    val titleFr: String,
    val at: Long,
    /** Temps écoulé entre départ et arrêt (secondes), pauses comprises. */
    val durationSeconds: Long? = null,
    /** Durée d'effort mesurée par la source (secondes), pauses exclues ; préférée quand elle existe. */
    val activeSeconds: Long? = null,
    val engagementId: String? = null,
)

/**
 * Tout ce que l'agenda lit. Adaptateur Codex (CW-PLANNING-001), sans aucun calcul :
 * ```
 * val plan = SportPlanner.plan(pack, input, engagements, nowAt, horizonDays = 14)
 * PlanningInput2027(
 *     engagements = engagements.map(::toExperience),            // y compris SUSPENDED (ligne « Reprendre »)
 *     occurrences = plan.occurrences.map(::toExperience),        // movedTo compris
 *     proposals = plan.proposals.map { ProposedSession2027(FreeSlot2027(it.slot.dayAt, it.slot.startMinute,
 *         it.slot.minutes, it.slot.startAt), SessionProposal2027(…, goalsServed = it.proposal.plan!!.goalsServed.map { g -> g.id }),
 *         it.reason, placedForGoalId = it.placedForGoalId) },
 *     goals = plan.examinedGoalIds.map { id -> input.goals.first { it.id == id }.let { PlanningGoal2027(it.id, it.name, it.programId) } },
 *     programs = snapshot.programs.filter { p -> goals.any { it.programId == p.id } }.map(::toExperience),
 *     goalSelection = if (input.settings.coachGoalIds == null) ALL_ACTIVE else CHOSEN,
 *     discarded = plan.discarded,
 *     refusals = plan.refusals.map(::toExperience),                // PlanningRefusals : champ à champ
 *     activities = journal.activities(depuis = hier 00:00, jusqu'à = fin de l'horizon).map(::toExperience),
 *     nowAt = nowAt,
 *     zoneId = settings.timeZoneId ?: ZoneId.systemDefault().id,
 *     horizonDays = plan.horizonDays,
 * )
 * ```
 */
data class PlanningInput2027(
    val engagements: List<Engagement2027>,
    val occurrences: List<Occurrence2027>,
    val proposals: List<ProposedSession2027>,
    /** Écarts du moteur (séances non placées, conflits), chacun avec sa raison : jamais silencieux. */
    val discarded: List<String>,
    val activities: List<DoneActivity2027>,
    val nowAt: Long,
    /** Fuseau de l'utilisateur (`Settings.timeZoneId`, celui de l'appareil). */
    val zoneId: String,
    val horizonDays: Int = 14,
    /**
     * Les objectifs que le planning sert (§A.7), dans l'ordre de `Coach.focusedGoals` ; null = non raccordé (l'agenda ne
     * dit rien des objectifs), vide = aucun objectif suivi (l'agenda le dit).
     */
    val goals: List<PlanningGoal2027>? = null,
    val programs: List<PlanningProgram2027> = emptyList(),
    val goalSelection: GoalSelection2027? = null,
    /** Le temps disponible conservé (`Settings.weeklyMinutes`) ; null tant que non raccordé : la section ne s'affiche pas. */
    val weeklyBudget: WeeklyBudget2027? = null,
    /** `Plan.contradictions` (PR #116) : dates portant des changements contradictoires, dites et non placées. */
    val contradictions: List<ContradictoryOccurrence2027> = emptyList(),
    /**
     * `Plan.refusals` (PR #127, [PlanningRefusals]) : pourquoi un objectif n'a pas de séance, ou pas ce jour-là. Vide :
     * non transmis, l'agenda garde [discarded] seul (rien n'est déduit des phrases).
     */
    val refusals: List<PlanningRefusal2027> = emptyList(),
)
