package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * SPORT 53 — PLANNING SPORTIF ADAPTATIF ET ACTIVITÉS EN CLUB.
 *
 * Un engagement ([SportEngagement]) est une CONTRAINTE DE PLANIFICATION, jamais
 * une activité réalisée : un cours simplement prévu ne crée ni résultat, ni
 * charge mesurée, ni séance terminée (le Coach existant et ses états de qualité
 * restent alimentés uniquement par le journal — Sport 48 à 52 inchangés).
 *
 * Ce moteur ne construit PAS un deuxième Coach : il PLACE des séances
 * complémentaires dans les créneaux libres, en réutilisant les propositions
 * existantes ([SessionOnDemand.propose] — prescriptions complètes : échauffement,
 * exercices, charges typées, allures chiffrées sourcées, séries, récupération,
 * retour au calme) et les objectifs actifs ([Coach.focusedGoals]).
 *
 * Trajectoire GLISSANTE : une annulation ou une indisponibilité entraîne une
 * nouvelle proposition au créneau adapté — jamais une dette de séance à
 * rattraper. Chaque placement porte sa RAISON (pourquoi ce créneau, pourquoi un
 * écart) ; chaque séance écartée porte la sienne.
 *
 * Pur : aucune écriture, aucune horloge interne (l'instant est reçu), le fuseau
 * de chaque engagement est respecté (récurrences évaluées en heure locale).
 *
 * Heures civiles (correctif P1 changement d'heure) : toute heure déclarée
 * (engagement, déplacement, fenêtre de disponibilité) est convertie en instant
 * par [CivilInstant.resolve] — jamais par `minuit + minutes`. Une heure
 * inexistante ou ambiguë n'est jamais placée silencieusement : voir
 * [UnresolvedOccurrence]. Les durées (cours, créneaux) sont des durées écoulées.
 */
object SportPlanner {

    /** Identical adopted work is not a second composite opportunity. This proves no axis achievement.
     * Legacy sources need a single canonical goal; v1 sources carry the exact occurrence owner. */
    private fun samePrescription(left: com.programmesport.Plan, right: com.programmesport.Plan): Boolean {
        if (left.sport != right.sport || left.calibration != right.calibration || left.steps.size != right.steps.size) return false
        val ids = left.steps.mapIndexed { index, step -> step.id to right.steps[index].id }.toMap()
        if (ids.size != left.steps.size || right.steps.map { it.id }.distinct().size != right.steps.size) return false
        return left.steps.zip(right.steps).all { (a, b) ->
            val dependencies = a.dependsOn.map { ids[it] ?: return false }.toSet()
            val prepares = a.prepares?.let { ids[it] ?: return false }
            a.copy(id = b.id, dependsOn = dependencies, prepares = prepares) == b
        }
    }

    /** Une occurrence concrète d'un engagement sur un jour donné. */
    data class EngagementOccurrence(
        val engagementId: String,
        val label: String,
        val sport: String,
        /**
         * Début (epoch ms) de l'occurrence D'ORIGINE : instant réel où l'heure
         * civile déclarée ([SportEngagement.startMinute]) est affichée dans le
         * fuseau de l'engagement ce jour-là (changements d'heure inclus).
         */
        val startAt: Long,
        val minutes: Int,
        /** Annulée pour ce jour (exception CANCELLED) : le créneau redevient libre. */
        val cancelled: Boolean,
        /** Déplacée (exception MOVED) : occurrence effective au nouveau moment. */
        val movedTo: EngagementOccurrence?,
    )

    /** Un créneau libre candidat pour une séance complémentaire. */
    data class FreeSlot(
        /** Premier instant du jour civil (fuseau des réglages). */
        val dayAt: Long,
        /** Heure civile locale de début (minutes depuis minuit), telle qu'affichée. */
        val startMinute: Int,
        /** Durée RÉELLE disponible (minutes écoulées), bornée à la fin de fenêtre. */
        val minutes: Int,
        /**
         * Instant réel de début = [startMinute] du jour civil [dayAt] dans le fuseau
         * des réglages. À utiliser à la place de `dayAt + startMinute * 60 000`,
         * faux les jours de changement d'heure.
         */
        val startAt: Long,
    )

    /**
     * Occurrence dont l'heure civile ne désigne pas UN instant (heure inexistante
     * au printemps, ambiguë à l'automne). Elle n'est JAMAIS placée silencieusement
     * dans [Plan.occurrences] : elle est dite ici et dans [Plan.discarded], et son
     * intervalle d'incertitude est retiré des créneaux libres (aucune séance
     * proposée par-dessus). L'utilisateur confirme l'horaire réel.
     */
    data class UnresolvedOccurrence(
        val engagementId: String,
        val label: String,
        val sport: String,
        val zoneId: String,
        /** ORIGIN = l'occurrence déclarée ; MOVE_TARGET = l'heure de déplacement. */
        val subject: Subject,
        val issue: CivilInstant.Issue,
        /** Jour civil et heure civile en cause, dans [zoneId]. */
        val localDate: LocalDate,
        val localStartMinute: Int,
        val minutes: Int,
        val cancelled: Boolean,
        /** Instants réels possibles (heure ambiguë : deux) ; vide pour une heure inexistante. */
        val candidateStarts: List<Long>,
        /** Origine résolue (si seule la cible du déplacement est en cause), sinon null. */
        val resolvedOriginStartAt: Long?,
        /** Cible de déplacement résolue (si seule l'origine est en cause), sinon null. */
        val resolvedMovedStartAt: Long?,
        /** Intervalle conservateur retiré des créneaux libres ; null si rien n'est occupé. */
        val blockedFrom: Long?,
        val blockedUntil: Long?,
        val reason: String,
    ) {
        enum class Subject { ORIGIN, MOVE_TARGET }
    }

    /**
     * P2 — EXCEPTIONS CONTRADICTOIRES : une même occurrence (jour d'origine) porte des
     * exceptions sémantiquement DIFFÉRENTES (annulation + déplacement, ou plusieurs
     * déplacements vers des cibles distinctes). [EngagementException] ne porte ni
     * horodatage ni révision : le moteur ne sait pas laquelle exprime la dernière volonté
     * et n'en choisit AUCUNE. L'occurrence n'est pas placée dans [Plan.occurrences] ;
     * l'origine ET chaque cible sont retirées des créneaux libres ([blocked]) ; la raison
     * est aussi dans [Plan.discarded]. Les exceptions d'entrée ne sont jamais modifiées.
     * Correction : rétablir la date (retirer ses exceptions) puis annuler OU déplacer.
     * Calculé, jamais persisté.
     */
    data class ContradictoryOccurrence(
        val engagementId: String,
        val label: String,
        val sport: String,
        val zoneId: String,
        /** Jour civil d'origine (fuseau de l'engagement) et heure civile déclarée. */
        val localDate: LocalDate,
        val localStartMinute: Int,
        val minutes: Int,
        /** Instant d'origine s'il est exact, sinon null (heure non résolue). */
        val originStartAt: Long?,
        /** Lectures candidates, une par exception sémantiquement distincte. */
        val candidates: List<Candidate>,
        /** Intervalles réels retirés des créneaux libres (origine + cibles, incertitude DST incluse). */
        val blocked: List<Pair<Long, Long>>,
        val reason: String,
    ) {
        data class Candidate(
            val kind: EngagementException.Kind,
            /** Identifiants des exceptions d'entrée équivalentes à cette lecture (doublons inclus). */
            val exceptionIds: List<String>,
            /** Déplacement : jour civil et heure civile cible ; null pour une annulation. */
            val targetDate: LocalDate?,
            val targetStartMinute: Int?,
            /** Déplacement : instant cible exact, sinon null (annulation ou heure non résolue). */
            val targetStartAt: Long?,
            /** Déplacement vers une heure inexistante/ambiguë, sinon null. */
            val targetIssue: CivilInstant.Issue?,
        )
    }

    /** Une séance complémentaire proposée, avec sa raison complète. */
    data class ProposedSession(
        val slot: FreeSlot,
        val proposal: SessionOnDemandProposal,
        /** Pourquoi CE créneau : affichable tel quel. */
        val reason: String,
        /**
         * Faits d'historique RÉELLEMENT utilisés pour choisir ce jour ; null quand la
         * préférence ne s'applique pas (pas de preuve suffisante, ou jour privilégié
         * indisponible) — le créneau est alors simplement « disponible ». Données
         * structurées : la formulation finale appartient à l'Experience (Claude).
         */
        val dayPreference: DayPreference? = null,
        /**
         * P2 — budget hebdomadaire DÉCLARÉ (minutes) pour le jour civil de ce créneau,
         * si l'appelant a fourni [StructuredAvailability.WeeklyAvailability] et que ce
         * jour y figure ; null = budget inconnu (jamais « indisponible »). La séance
         * proposée ne le dépasse jamais. Calculé, jamais persisté.
         */
        val declaredDayBudgetMinutes: Int? = null,
        /**
         * CW-PLANNING-002 — identifiant de l'objectif que [plan] parcourait au moment
         * de cette proposition. C'est l'objectif pour lequel le créneau a été cherché,
         * pas la liste [SessionOnDemandPlan.goalsServed] (une séance placée pour un
         * objectif peut en servir d'autres). Null seulement pour un appelant qui
         * construit la séance lui-même. Jamais déduit du titre ni de [reason].
         * Calculé ici ; WeekActions conserve cette attribution dans Source.recordId pour une nouvelle intention.
         */
        val placedForGoalId: String? = null,
    )

    /**
     * P2 — PRÉFÉRENCE DE JOUR issue de l'historique RÉALISÉ d'un objectif (calculée,
     * jamais persistée). Seuils : voir [PREFERENCE_WINDOW_DAYS] et suivants.
     */
    data class DayPreference(
        val goalId: String,
        /** Jours de semaine ISO privilégiés (1 = lundi … 7 = dimanche). */
        val weekdays: List<Int>,
        /** Séances pertinentes (dates civiles distinctes) par jour privilégié, sur la fenêtre. */
        val sessionsByWeekday: Map<Int, Int>,
        /** Total des séances pertinentes (dates civiles distinctes) sur la fenêtre. */
        val relevantSessions: Int,
        val windowDays: Int,
        val windowStart: Long,
        val windowEnd: Long,
        /** Dernière séance pertinente (epoch ms). */
        val lastRelevantAt: Long,
        /** Activités du journal qui fondent la préférence (jours privilégiés uniquement). */
        val evidenceActivityIds: List<String>,
        /** Jours civils de l'horizon (fuseau des réglages) qui portent un jour privilégié. */
        val dates: List<LocalDate>,
    )

    /**
     * CW-PLANNING-002 — refus structuré, complémentaire de [Plan.discarded].
     *
     * Les phrases historiques restent dans [Plan.discarded], inchangées. Ce refus ne
     * les relit pas : [code] n'est posé que si [facts] a été observé par le moteur.
     * [goalId] est l'objectif examiné, ou null pour un constat global (heure civile,
     * exceptions contradictoires, conflit d'engagements) — ces constats ne sont pas
     * attribués à un objectif. Calculé, jamais persisté.
     */
    data class PlanningRefusal(
        val goalId: String?,
        val code: Code,
        /**
         * true : aucune séance n'a été proposée pour [goalId] à cause de ce refus.
         * false : candidat écarté, le moteur a continué (une séance a pu être placée ensuite).
         * null : constat global, sans décision de placement d'objectif.
         */
        val terminal: Boolean?,
        val facts: Facts,
    ) {
        /** Codes stables. Ne pas les renommer : Codex et Claude s'y raccordent. */
        enum class Code {
            NO_COMPATIBLE_DISCIPLINE,
            NO_USABLE_SLOT,
            SLOTS_ALREADY_PAST,
            SLOT_TOO_SHORT,
            DECLARED_BUDGET_INSUFFICIENT,
            SESSION_ON_DEMAND_REFUSED,
            OTHER,
        }

        /** Sujet d'un constat global prouvé, uniquement quand [goalId] est null. */
        enum class UnscopedSubject {
            CIVIL_TIME_UNRESOLVED,
            CIVIL_WINDOW_HOUR_SKIPPED,
            CONTRADICTORY_EXCEPTIONS,
            ENGAGEMENT_CONFLICT,
        }

        /**
         * Faits réellement observés. Null = non établi (ni zéro, ni « absent » au sens produit).
         * Une liste n'est présente que si le moteur l'a produite.
         */
        data class Facts(
            val quality: String? = null,
            val slotDay: LocalDate? = null,
            val slotStartMinute: Int? = null,
            val slotMinutes: Int? = null,
            /** 20 : arrêt historique dans la boucle objectif. 30 : le créneau libre n'est pas créé. */
            val minimumMinutes: Int? = null,
            val observedGapMinutes: List<Int>? = null,
            val pastSlotStarts: Int? = null,
            val occupiedSlotStarts: Int? = null,
            val freeSlots: Int? = null,
            val holdingDays: List<LocalDate>? = null,
            /** Même ordre que [holdingDays] : objectif qui a déjà une séance ce jour-là. */
            val holdingGoalIds: List<String>? = null,
            val declaredBudgetMinutes: Int? = null,
            val weekdayIso: Int? = null,
            /** Bloqueurs de [SessionOnDemand], copiés tels quels, sans le préfixe « Objectif … ». */
            val sessionOnDemandBlockers: List<String>? = null,
            val composedMinutes: Int? = null,
            val requestedMinutes: Int? = null,
            /** Nom de [SessionKind], pas son libellé. */
            val sessionKind: String? = null,
            val laterCandidatesNotExamined: Int? = null,
            val daysWithoutUsableWindow: Int? = null,
            val provenSubject: UnscopedSubject? = null,
            val engagementIds: List<String>? = null,
            val engagementLabels: List<String>? = null,
            val localDate: LocalDate? = null,
            val localStartMinute: Int? = null,
            /** [CivilInstant.Issue.name] quand il est connu. */
            val civilIssue: String? = null,
            /** [UnresolvedOccurrence.Subject.name] quand il est connu. */
            val civilSubject: String? = null,
            val exceptionIds: List<String>? = null,
            val skippedCivilHours: List<String>? = null,
            val zoneId: String? = null,
            /** Civil rest applies to this candidate date only; it never cancels a declared club. */
            val declaredRest: Boolean? = null,
        )
    }

    data class Plan(
        /** Occurrences d'engagements sur l'horizon (annulées incluses, marquées). */
        val occurrences: List<EngagementOccurrence>,
        /** Séances complémentaires proposées, chacune avec sa raison. */
        val proposals: List<ProposedSession>,
        /** Propositions écartées avec leur raison — jamais silencieusement. */
        val discarded: List<String>,
        /** Bornes de l'horizon réellement planifié. */
        val horizonDays: Int,
        /** Occurrences à heure inexistante/ambiguë, dites et non placées (voir [UnresolvedOccurrence]). */
        val unresolved: List<UnresolvedOccurrence> = emptyList(),
        /** P2 — occurrences à exceptions contradictoires, dites et non placées (voir [ContradictoryOccurrence]). */
        val contradictions: List<ContradictoryOccurrence> = emptyList(),
        /**
         * CW-PLANNING-002 — identifiants réellement parcourus par [plan], dans cet ordre.
         * C'est [Coach.focusedGoals] : objectifs [GoalStatus.ACTIVE] ou [GoalStatus.MAINTAIN],
         * filtrés par [Settings.coachGoalIds] (null = tous), puis triés par identifiant.
         * [Goal.priority] n'entre pas dans cet ordre. Vide s'il n'y a aucun objectif suivi.
         */
        val examinedGoalIds: List<String> = emptyList(),
        /**
         * CW-PLANNING-002 — refus structurés. Complète [discarded] sans le remplacer ni le reformuler.
         */
        val refusals: List<PlanningRefusal> = emptyList(),
    )

    /**
     * Construit le planning sur [horizonDays] jours à partir de [nowAt] :
     * occurrences des engagements (récurrences hebdomadaires + ponctuels,
     * exceptions annulation/déplacement), créneaux libres dans les fenêtres
     * horaires des réglages ([Settings.windows]), puis propositions de séances
     * complémentaires pour les objectifs actifs ou maintenus — une par créneau adapté,
     * dans l'ordre de [Coach.focusedGoals] (identifiant, pas [Goal.priority]), sans
     * imposer un nombre fixe de séances.
     *
     * [disciplineProvider] mappe un objectif actif vers la discipline de séance
     * à proposer (ex. objectif course → SessionKind.RUN) ; null = le moteur
     * choisit selon la qualité de l'objectif.
     *
     * [weeklyAvailability] (P2, facultatif) : budgets de minutes par jour de semaine
     * ISO déclarés par l'utilisateur. null (défaut) = comportement historique
     * inchangé. Le jour de semaine est le jour CIVIL du créneau dans le fuseau des
     * réglages. Un jour non déclaré est inconnu (comportement historique pour ce
     * jour). Les engagements, créneaux passés, restrictions et règles de
     * récupération du moteur restent prioritaires ; la préférence de jour ne fait
     * qu'ordonner les candidats et ne contourne jamais un budget.
     */
    fun plan(
        pack: Pack,
        input: Input,
        engagements: List<SportEngagement>,
        nowAt: Long,
        horizonDays: Int = 7,
        weeklyAvailability: StructuredAvailability.WeeklyAvailability? = null,
        disciplineProvider: (Goal) -> SessionKind? = { null },
        /**
         * false (défaut) : comportement historique, horizon 1..31, propositions comprises.
         * true : seules les occurrences déclarées, horizon 1..1096. Aucune séance complémentaire.
         * Point de réception Codex : ne pas allonger [plan] au-delà de 31 jours sans ce drapeau.
         */
        commitmentsOnly: Boolean = false,
        /** Canonical calendar intentions, supplied separately from realized training facts. */
        plannedActivities: List<Activity> = emptyList(),
    ): Plan = plan(pack, input, engagements, nowAt, horizonDays, weeklyAvailability,
        disciplineProvider, commitmentsOnly, plannedActivities, proposalFromAt = nowAt)

    /** Same planner and observation clock; only candidate starts are narrowed to the reviewed period. */
    fun plan(
        pack: Pack,
        input: Input,
        engagements: List<SportEngagement>,
        nowAt: Long,
        horizonDays: Int = 7,
        weeklyAvailability: StructuredAvailability.WeeklyAvailability? = null,
        disciplineProvider: (Goal) -> SessionKind? = { null },
        /**
         * false (défaut) : comportement historique, horizon 1..31, propositions comprises.
         * true : seules les occurrences déclarées, horizon 1..1096. Aucune séance complémentaire.
         * Point de réception Codex : ne pas allonger [plan] au-delà de 31 jours sans ce drapeau.
         */
        commitmentsOnly: Boolean = false,
        /** Canonical calendar intentions, supplied separately from realized training facts. */
        plannedActivities: List<Activity> = emptyList(),
        /** Earliest proposed start; facts and civil-day decisions are still read at [nowAt]. */
        proposalFromAt: Long,
    ): Plan {
        val horizonLimit = if (commitmentsOnly) 1096 else 31
        require(horizonDays in 1..horizonLimit) {
            if (commitmentsOnly) "Horizon des engagements déclarés exigé (1..1096 jours)."
            else "Horizon de planification raisonnable exigé (1..31 jours)."
        }
        val zone = ZoneId.of(input.settings.zoneIfAny())
        // Horizon = jours CIVILS de l'utilisateur [aujourd'hui, aujourd'hui + horizonDays),
        // en instants réels : un engagement d'un autre fuseau est retenu si son
        // instant tombe dans cet horizon, même si sa date locale diffère.
        val today = Instant.ofEpochMilli(nowAt).atZone(zone).toLocalDate()
        val horizonStart = CivilInstant.startOfDay(today, zone)
        val horizonEnd = CivilInstant.startOfDay(today.plusDays(horizonDays.toLong()), zone)
        val occurrences = mutableListOf<EngagementOccurrence>()
        val unresolved = mutableListOf<UnresolvedOccurrence>()
        val contradictions = mutableListOf<ContradictoryOccurrence>()
        val discarded = mutableListOf<String>()
        val unscopedRefusals = mutableListOf<PlanningRefusal>()

        // 1. Occurrences : chaque engagement vivant, jour civil par jour civil, dans
        // SON fuseau ; l'heure civile déclarée est convertie par CivilInstant.
        engagements.filter { it.status == SportEngagement.Status.ACTIVE }.forEach { e ->
            val eZone = ZoneId.of(e.zoneId)
            val first = Instant.ofEpochMilli(horizonStart).atZone(eZone).toLocalDate()
            val last = Instant.ofEpochMilli(horizonEnd - 1).atZone(eZone).toLocalDate()
            var date = first
            while (!date.isAfter(last)) {
                val dayStartMs = CivilInstant.startOfDay(date, eZone)
                val nextDayStartMs = CivilInstant.startOfDay(date.plusDays(1), eZone)
                val matches = when (e.recurrence) {
                    SportEngagement.Recurrence.RECURRENT -> e.dayIso != null && date.dayOfWeek.value == e.dayIso
                    SportEngagement.Recurrence.ONE_OFF -> e.dayAt?.let { localDate(it, eZone) == date } == true
                }
                if (matches && inValidity(e, dayStartMs, nextDayStartMs, nowAt)) {
                    buildOccurrence(e, date, eZone, horizonStart, horizonEnd, occurrences, unresolved, contradictions)
                }
                date = date.plusDays(1)
            }
            // 1 bis. Occurrences dont l'ORIGINE est hors horizon (semaine précédente ou
            // suivante, au-delà de la borne) mais DÉPLACÉES dans l'horizon : elles
            // apparaissent à leur date de déplacement (movedTo), avec leur origine
            // (startAt) conservée comme référence. Aucun doublon : seules les
            // origines que la passe précédente n'a pas retenues sont examinées.
            e.exceptions.filter { it.kind == EngagementException.Kind.MOVED }
                .map { localDate(it.day, eZone) }.distinct().sorted()
                .forEach { originDate ->
                    val matches = when (e.recurrence) {
                        SportEngagement.Recurrence.RECURRENT -> e.dayIso != null && originDate.dayOfWeek.value == e.dayIso
                        SportEngagement.Recurrence.ONE_OFF -> e.dayAt?.let { localDate(it, eZone) == originDate } == true
                    }
                    val dayStartMs = CivilInstant.startOfDay(originDate, eZone)
                    val nextDayStartMs = CivilInstant.startOfDay(originDate.plusDays(1), eZone)
                    // Validité (fromAt/untilAt) évaluée sur le jour d'ORIGINE ; la règle
                    // « jour entièrement passé » ne s'applique pas à une origine passée
                    // dont le déplacement tombe dans l'horizon (qui commence aujourd'hui).
                    if (matches && inValidityRange(e, dayStartMs, nextDayStartMs)) {
                        buildOccurrence(e, originDate, eZone, horizonStart, horizonEnd, occurrences, unresolved, contradictions, movedInOnly = true)
                    }
                }
        }
        unresolved.forEach {
            discarded += it.reason
            unscopedRefusals += civilUnresolvedRefusal(it)
        }
        contradictions.forEach {
            discarded += it.reason
            unscopedRefusals += contradictionRefusal(it)
        }

        // 2. Conflits : deux engagements DISTINCTS dont les occurrences EFFECTIVES
        // (déplacement inclus, annulées exclues) se CHEVAUCHENT en instants réels —
        // dit, jamais résolu silencieusement (l'utilisateur décide), et le
        // placement continue ailleurs.
        // Cibles EXACTES de déplacement dont l'origine est non résolue : effectives,
        // donc incluses dans les conflits et les occupations (jamais masquées).
        val exactTargetsOfUnresolved = unresolved
            .filter { it.subject == UnresolvedOccurrence.Subject.ORIGIN && it.resolvedMovedStartAt != null }
            .map { EngagementOccurrence(it.engagementId, it.label, it.sport, it.resolvedMovedStartAt!!, it.minutes, cancelled = false, movedTo = null) }
        val effective = occurrences.filter { !it.cancelled }.map { it.movedTo ?: it } + exactTargetsOfUnresolved
        val conflicts = mutableListOf<String>()
        val conflictRefusals = mutableListOf<PlanningRefusal>()
        for (i in effective.indices) {
            for (j in i + 1 until effective.size) {
                val a = effective[i]
                val b = effective[j]
                if (a.engagementId == b.engagementId) continue
                val aEnd = a.startAt + a.minutes * 60_000L
                val bEnd = b.startAt + b.minutes * 60_000L
                if (a.startAt < bEnd && b.startAt < aEnd) {
                    val dayLabel = Instant.ofEpochMilli(minOf(a.startAt, b.startAt)).atZone(zone).toLocalDate()
                    conflicts += "Conflit de créneaux le $dayLabel : ${a.label} et ${b.label} se chevauchent — ajuste les engagements ; aucun placement automatique arbitraire."
                    conflictRefusals += PlanningRefusal(
                        goalId = null,
                        code = PlanningRefusal.Code.OTHER,
                        terminal = null,
                        facts = PlanningRefusal.Facts(
                            provenSubject = PlanningRefusal.UnscopedSubject.ENGAGEMENT_CONFLICT,
                            localDate = dayLabel,
                            engagementIds = listOf(a.engagementId, b.engagementId),
                            engagementLabels = listOf(a.label, b.label),
                            zoneId = zone.id,
                        ),
                    )
                }
            }
        }
        val seenConflicts = linkedSetOf<String>()
        conflicts.forEachIndexed { index, text ->
            if (seenConflicts.add(text)) {
                discarded += text
                unscopedRefusals += conflictRefusals[index]
            }
        }

        if (commitmentsOnly) {
            return Plan(
                occurrences.sortedBy { it.startAt },
                emptyList(),
                discarded.distinct(),
                horizonDays,
                unresolved.sortedBy { it.localDate },
                contradictions.sortedWith(compareBy({ it.localDate }, { it.engagementId })),
                emptyList(),
                unscopedRefusals.distinct(),
            )
        }

        // 3. Créneaux libres : fenêtres horaires des réglages (heures civiles du
        // fuseau utilisateur), hors engagements actifs (les occurrences annulées
        // libèrent leur créneau) et hors intervalles d'incertitude des heures non
        // résolues. Toutes les comparaisons se font en instants réels.
        val busy = occurrences.filter { !it.cancelled && it.movedTo == null }.map { it.startAt to it.startAt + it.minutes * 60_000L }
        val movedBusy = occurrences.mapNotNull { it.movedTo }.map { it.startAt to it.startAt + it.minutes * 60_000L }
        val uncertainBusy = unresolved.mapNotNull { u -> u.blockedFrom?.let { f -> u.blockedUntil?.let { t -> f to t } } }
        val targetBusy = exactTargetsOfUnresolved.map { it.startAt to it.startAt + it.minutes * 60_000L }
        val contradictionBusy = contradictions.flatMap { it.blocked }
        val currentPlanned = PlannedSessionFollowUp.pending(plannedActivities,input)
        val plannedBusy = plannedReservations(currentPlanned, nowAt, horizonStart, horizonEnd, zone, discarded)
        val allBusy = busy + movedBusy + uncertainBusy + targetBusy + contradictionBusy + plannedBusy
        val freeSlots = mutableListOf<FreeSlot>()
        // Des débuts de créneau ont-ils été écartés parce que déjà passés ? (raison de refus honnête)
        var pastSlotsSkipped = false
        var pastSlotStarts = 0
        var occupiedSlotStarts = 0
        var civilSkippedStarts = 0
        var daysWithoutUsableWindow = 0
        val shortGapMinutes = mutableListOf<Int>()
        for (offset in 0 until horizonDays) {
            val dayLocal = today.plusDays(offset.toLong())
            val dayStartMs = CivilInstant.startOfDay(dayLocal, zone)
            val windows = input.settings.windows
            if (windows.size < 2) {
                daysWithoutUsableWindow += 1
                continue
            }
            val fromMin = parseHm(windows[0])
            val toMin = parseHm(windows.last())
            if (fromMin == null || toMin == null || toMin <= fromMin) {
                daysWithoutUsableWindow += 1
                continue
            }
            // SPORT 54 — créneaux libres à durée RÉELLE : chaque créneau porte
            // le temps réellement disponible (minutes écoulées) jusqu'au prochain
            // engagement ou la fin RÉELLE de la fenêtre. Le placement exige que la
            // séance TIENNE entièrement. Pas de démarrage de 30 min (heure civile).
            val windowEnd = CivilInstant.windowEnd(dayLocal, toMin, zone)
            val skipped = mutableListOf<String>()
            var minute = fromMin
            while (minute + 30 <= toMin) {
                val slotStart = CivilInstant.exactOrNull(dayLocal, minute, zone)
                if (slotStart == null) {
                    // Heure inexistante ou ambiguë : aucun créneau inventé à cette heure.
                    skipped += formatHm(minute)
                    civilSkippedStarts += 1
                } else if (slotStart < windowEnd && slotStart < nowAt) {
                    pastSlotsSkipped = true
                    pastSlotStarts += 1
                } else if (slotStart < windowEnd && slotStart >= proposalFromAt) {
                    // Existing commitments remain visible. Candidate starts alone respect
                    // the requested period; it never advances the clock admitting facts.
                    val overlapsStart = allBusy.any { (start, end) -> slotStart < end && start <= slotStart }
                    if (!overlapsStart) {
                        val nextBusyStart = allBusy.filter { (start, _) -> start > slotStart }.minOfOrNull { it.first }
                        val freeUntilMs = minOf(nextBusyStart ?: windowEnd, windowEnd)
                        val freeMinutes = ((freeUntilMs - slotStart) / 60_000L).toInt()
                        if (freeMinutes >= 30) freeSlots += FreeSlot(dayStartMs, minute, freeMinutes, slotStart)
                        else if (freeMinutes >= 0) shortGapMinutes += freeMinutes
                    } else {
                        occupiedSlotStarts += 1
                    }
                }
                minute += 30
            }
            if (skipped.isNotEmpty()) {
                discarded += "Le $dayLocal, changement d'heure dans ${zone.id} : aucun créneau proposé à ${skipped.joinToString(", ")} (heure inexistante ou ambiguë) — aucun horaire inventé."
                unscopedRefusals += PlanningRefusal(
                    goalId = null,
                    code = PlanningRefusal.Code.OTHER,
                    terminal = null,
                    facts = PlanningRefusal.Facts(
                        provenSubject = PlanningRefusal.UnscopedSubject.CIVIL_WINDOW_HOUR_SKIPPED,
                        localDate = dayLocal,
                        skippedCivilHours = skipped.toList(),
                        zoneId = zone.id,
                    ),
                )
            }
        }
        val slotCensus = SlotCensus(pastSlotStarts, occupiedSlotStarts, civilSkippedStarts, shortGapMinutes.toList(), daysWithoutUsableWindow)

        // 4. Propositions complémentaires : un objectif à la fois, dans l'ordre de
        // Coach.focusedGoals (actif ou maintenu, filtre coachGoalIds, tri par
        // identifiant — pas par Goal.priority), une séance par jour au plus.
        // Trajectoire glissante : aucune dette — seules les propositions utiles
        // MAINTENANT sont émises.
        val goals = Coach.focusedGoals(input)
        val examinedGoalIds = goals.map { it.id }
        val proposals = mutableListOf<ProposedSession>()
        val goalRefusals = mutableListOf<PlanningRefusal>()
        val usedDays = mutableSetOf<LocalDate>()
        val restNotices = mutableSetOf<LocalDate>()
        val heldBy = linkedMapOf<LocalDate, String>()
        goalLoop@ for (goal in goals) {
            val kind = disciplineProvider(goal) ?: kindFor(goal)
            if (kind == null) {
                discarded += "Objectif ${goal.name} : aucune discipline de séance à la demande ne le sert directement — aucune proposition inventée."
                goalRefusals += PlanningRefusal(
                    goal.id, PlanningRefusal.Code.NO_COMPATIBLE_DISCIPLINE, terminal = true,
                    facts = PlanningRefusal.Facts(quality = goal.quality),
                )
                continue
            }
            val preference = preferredDays(pack, input, goal, nowAt, zone, today, horizonDays)
            val targetDays = preference?.dates ?: emptyList()
            // Candidats ORDONNÉS : créneaux libres des jours privilégiés d'abord (s'il
            // en reste), puis les autres créneaux libres — le premier candidat est
            // exactement le créneau retenu avant les budgets hebdomadaires.
            val unused = freeSlots.filter { localDate(it.dayAt, zone) !in usedDays }
            val preferredFirst = unused.filter { localDate(it.dayAt, zone) in targetDays }
            val candidates = if (preferredFirst.isEmpty()) unused else preferredFirst + (unused - preferredFirst.toSet())
            if (candidates.isEmpty()) {
                discarded += if (pastSlotsSkipped)
                    // Refus honnête : une partie des créneaux de l'horizon est déjà passée.
                    "Objectif ${goal.name} : aucun créneau libre restant dans l'horizon pour une séance complémentaire — les créneaux de tes fenêtres horaires sont déjà passés ou couverts par tes engagements ; élargis l'horizon ou les fenêtres."
                else
                    "Objectif ${goal.name} : aucun créneau libre dans l'horizon pour une séance complémentaire — les engagements et tes fenêtres horaires couvrent les disponibilités ; suspends un engagement ou élargis les fenêtres."
                slotAbsenceRefusal(goal.id, slotCensus, freeSlots, usedDays, heldBy, zone)?.let { goalRefusals += it }
                continue
            }
            // P2 — BUDGETS HEBDOMADAIRES DÉCLARÉS ([weeklyAvailability]). Jour de semaine
            // = jour CIVIL du créneau dans le fuseau des réglages (jamais UTC). Un jour
            // sans budget déclaré est INCONNU : comportement historique strict (premier
            // candidat, refus du moteur = objectif écarté). Un jour à budget déclaré
            // borne la séance ; si le moteur ne peut pas composer une séance complète
            // dans ce budget (son propre refus « Budget … insuffisant »), le candidat
            // suivant (autre jour) est examiné avant de conclure.
            val budgetRefusals = mutableListOf<String>()
            val budgetRefusedDays = mutableListOf<String>()
            val budgetFailedDays = mutableSetOf<LocalDate>()
            val budgetRefusalFacts = mutableListOf<PlanningRefusal>()
            val restRefusalFacts = mutableListOf<PlanningRefusal>()
            val restDays = mutableSetOf<LocalDate>()
            var chosen: Triple<FreeSlot, SessionOnDemandProposal, Int?>? = null
            var historicStop = false
            for ((index, slot) in candidates.withIndex()) {
                val slotDay = localDate(slot.dayAt, zone)
                if (slotDay in budgetFailedDays || slotDay in restDays) continue
                val dayDeclined = (slotDay == today && input.declined) ||
                    DayRestDecision.declined(input.decisions,input.activities.filter { it.at <= nowAt },slot.startAt,zone)
                if(dayDeclined && !input.live) {
                    restDays += slotDay
                    if(restNotices.add(slotDay)) discarded += "Repos choisi le $slotDay : aucune séance complémentaire ce jour-là ; les autres jours restent possibles, sans rattrapage."
                    restRefusalFacts += PlanningRefusal(goal.id,PlanningRefusal.Code.OTHER,terminal=false,
                        facts=PlanningRefusal.Facts(slotDay=slotDay,localDate=slotDay,zoneId=zone.id,declaredRest=true))
                    continue
                }
                val slotInput = if(input.declined == dayDeclined) input else input.copy(declined=dayDeclined)
                val declaredBudget = weeklyAvailability?.minutesByDay?.get(StructuredAvailability.dayOfWeek(slot.startAt, zone))
                val plannedMinutes = reservedMinutes(plannedBusy, slotDay, zone)
                val dayBudget = declaredBudget?.let { (it-plannedMinutes).coerceAtLeast(0) }
                var minutes = budgetFor(goal, input)
                // SPORT 54 : la séance doit TENIR dans le créneau — sinon le budget
                // est réduit au créneau disponible (jamais de chevauchement), et la
                // raison le dit ; sans créneau suffisant, l'écart est explicité.
                if (minutes > slot.minutes) {
                    minutes = slot.minutes
                    if (minutes < 20) {
                        discarded += "Objectif ${goal.name} : le seul créneau libre fait ${slot.minutes} min — trop court pour une séance complémentaire utile ; suspends un engagement ou élargis les fenêtres."
                        goalRefusals += PlanningRefusal(
                            goal.id, PlanningRefusal.Code.SLOT_TOO_SHORT, terminal = true,
                            facts = PlanningRefusal.Facts(
                                slotDay = slotDay,
                                slotStartMinute = slot.startMinute,
                                slotMinutes = slot.minutes,
                                minimumMinutes = 20,
                                laterCandidatesNotExamined = candidates.size - index - 1,
                            ),
                        )
                        historicStop = true
                        break
                    }
                }
                val budgetCaps = dayBudget != null && minutes > dayBudget
                // Budget sous le minimum d'une séance à la demande : le moteur le refuse
                // lui-même (« Durée demandée invalide ») — aucune règle dupliquée ici.
                if (budgetCaps) minutes = dayBudget
                val request = SessionOnDemandRequest(
                    kind = kind, minutes = minutes, bodyweightOnly = false, gymSetup = false,
                    focus = null, runKind = null, multisportKind = null,
                    sessionEquipment = emptySet(), excludedSports = emptySet(),
                    at = slot.startAt,
                )
                val proposal = SessionOnDemand.propose(pack, slotInput, nowAt, request)
                val plan = proposal.plan
                if (plan == null) {
                    if (budgetCaps) {
                        // Refus du moteur À CE BUDGET : jamais de dépassement, autre jour examiné.
                        val cap = checkNotNull(dayBudget)
                        budgetFailedDays += slotDay
                        budgetRefusedDays += "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, $cap min)"
                        budgetRefusals += if(plannedMinutes>0) "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, budget disponible $cap min après $plannedMinutes min déjà réservées (${declaredBudget} min déclarées) : ${proposal.blockers.joinToString(" ; ")})"
                        else "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, budget déclaré $cap min : ${proposal.blockers.joinToString(" ; ")})"
                        budgetRefusalFacts += budgetRefusal(goal.id, slotDay, declaredBudget, proposal.blockers, null, minutes, kind)
                        continue
                    }
                    proposal.blockers.forEach { b -> discarded += "Objectif ${goal.name} : $b" }
                    goalRefusals += PlanningRefusal(
                        goal.id, PlanningRefusal.Code.SESSION_ON_DEMAND_REFUSED, terminal = true,
                        facts = PlanningRefusal.Facts(
                            slotDay = slotDay,
                            slotStartMinute = slot.startMinute,
                            slotMinutes = slot.minutes,
                            requestedMinutes = minutes,
                            sessionKind = kind.name,
                            sessionOnDemandBlockers = proposal.blockers.takeIf { it.isNotEmpty() },
                        ),
                    )
                    historicStop = true
                    break
                }
                val adopted = currentPlanned.firstOrNull { activity ->
                    if (activity.at !in nowAt until horizonEnd || activity.targets.isEmpty()) return@firstOrNull false
                    val origin = PlannedSessionProvenance.read(activity) ?: return@firstOrNull false
                    if (PlannedSessionFollowUp.recipe(origin.planId) != PlannedSessionFollowUp.recipe(plan.plan.id)) return@firstOrNull false
                    runCatching {
                        val existing = WeekActions.adoptedPlan(activity)
                        if (origin.attributed) {
                            origin.goalId == goal.id && origin.programId == goal.programId && samePrescription(existing, plan.plan)
                        } else {
                            Coach.serves(pack, existing, goal) ||
                                (input.goals.singleOrNull()?.id == goal.id &&
                                    com.programmesport.chemin.c6.AmbitionAdoption.isAmbition(goal) && samePrescription(existing, plan.plan))
                        }
                    }.getOrDefault(false)
                }
                if(adopted!=null) {
                    discarded += "Objectif ${goal.name} : une séance de la même famille moteur est déjà prévue (${adopted.id}) dans cet horizon ; relis cette intention, aucune deuxième séance de rattrapage n’est ajoutée."
                    continue@goalLoop
                }
                if (dayBudget != null && plan.estimatedMinutes > dayBudget) {
                    // Garde défensive : une séance qui dépasserait le budget déclaré n'est jamais proposée.
                    budgetFailedDays += slotDay
                    budgetRefusedDays += "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, $dayBudget min)"
                    budgetRefusals += "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, budget ${if(plannedMinutes>0) "restant" else "déclaré"} $dayBudget min, séance composée de ${plan.estimatedMinutes} min)"
                    budgetRefusalFacts += budgetRefusal(goal.id, slotDay, declaredBudget, null, plan.estimatedMinutes, minutes, kind)
                    continue
                }
                chosen = Triple(slot, proposal, dayBudget)
                break
            }
            val budgetsTerminal = chosen == null && !historicStop
            val restTerminal = chosen == null && !historicStop && candidates.all { localDate(it.dayAt,zone) in restDays }
            goalRefusals += restRefusalFacts.map { if(restTerminal) it.copy(terminal=true) else it }
            goalRefusals += budgetRefusalFacts.map { if (budgetsTerminal) it.copy(terminal = true) else it }
            if (chosen == null) {
                if (!historicStop) {
                    discarded += if(restTerminal)
                        "Objectif ${goal.name} : les jours disponibles de cet horizon sont consacrés au repos choisi ; aucune séance ni dette de rattrapage n'est créée."
                    else if (budgetRefusals.isNotEmpty())
                        "Objectif ${goal.name} : aucune séance complète ne tient dans tes budgets déclarés sur les créneaux libres de l'horizon — ${budgetRefusals.joinToString(" ; ")}. Aucune séance au-delà de ton budget, aucune séance inventée."
                    else if (pastSlotsSkipped)
                        "Objectif ${goal.name} : aucun créneau libre restant dans l'horizon pour une séance complémentaire — les créneaux de tes fenêtres horaires sont déjà passés ou couverts par tes engagements ; élargis l'horizon ou les fenêtres."
                    else
                        "Objectif ${goal.name} : aucun créneau libre dans l'horizon pour une séance complémentaire — les engagements et tes fenêtres horaires couvrent les disponibilités ; suspends un engagement ou élargis les fenêtres."
                    if (budgetRefusals.isEmpty() && !restTerminal) {
                        slotAbsenceRefusal(goal.id, slotCensus, freeSlots, usedDays, heldBy, zone)?.let { goalRefusals += it }
                    }
                }
                continue
            }
            val (slot, proposal, dayBudget) = chosen
            val day = localDate(slot.dayAt, zone)
            usedDays += day
            heldBy[day] = goal.id
            // La préférence est « appliquée » seulement si le jour retenu est un jour privilégié.
            val applied = if (preference != null && day in targetDays) preference else null
            val reserved = reservedMinutes(plannedBusy, day, zone)
            val declaredDayBudget = weeklyAvailability?.minutesByDay?.get(StructuredAvailability.dayOfWeek(slot.startAt, zone))
            val budgetApplied = dayBudget != null && dayBudget < budgetFor(goal, input).coerceAtMost(slot.minutes)
            val reason = buildString {
                append("Séance complémentaire pour l'objectif ${goal.name}, placée le $day à ")
                append(formatHm(slot.startMinute))
                append(if(plannedBusy.isEmpty()) " : créneau libre en dehors de tes engagements" else " : créneau libre en dehors de tes engagements et séances prévues")
                if(reserved>0) append(", $reserved min déjà réservées ce jour" +
                    (dayBudget?.let { "; $it min de budget restant sur $declaredDayBudget min déclarées" } ?: ""))
                if (applied != null) {
                    val iso = day.dayOfWeek.value
                    append(", sur un jour que ton historique de réalisation privilégie (")
                    append("${applied.sessionsByWeekday[iso]} séances pertinentes réalisées le ${weekdayFr(iso)} sur les ${applied.windowDays} derniers jours)")
                }
                if (budgetApplied) {
                    append(", ajustée à ton budget ${if(reserved>0) "restant" else "déclaré"} de $dayBudget min pour le ${weekdayFr(day.dayOfWeek.value)}")
                }
                if (budgetRefusals.isNotEmpty()) {
                    append(" ; non placée plus tôt car aucune séance complète ne tenait dans ton budget déclaré ")
                    append(budgetRefusedDays.joinToString(", "))
                }
                append(".")
            }
            proposals += ProposedSession(slot, proposal, reason, applied, declaredDayBudget, placedForGoalId = goal.id)
        }

        return Plan(
            occurrences.sortedBy { it.startAt }, proposals, discarded.distinct(), horizonDays,
            unresolved.sortedBy { it.localDate },
            contradictions.sortedWith(compareBy({ it.localDate }, { it.engagementId })),
            examinedGoalIds, (unscopedRefusals + goalRefusals).distinct(),
        )
    }

    /** Reservations never enter Input.activities, exposure counts or fatigue replay. */
    private fun plannedReservations(activities: List<Activity>, now: Long, from: Long, until: Long,
        zone: ZoneId, notices: MutableList<String>): List<Pair<Long,Long>> = activities
        .filter { it.state==ActivityState.PLANNED }.distinct()
        .mapNotNull { activity ->
            val estimated=if(activity.targets.isEmpty()) 0L else
                runCatching { Coach.estimateMinutes(com.programmesport.Plan(activity.id,"Séance prévue",activity.sport,activity.targets)).toLong()*60 }
                    .getOrDefault(0L).coerceAtLeast(0)
            val seconds=maxOf(activity.duration?.takeIf { it>0 } ?: 0L,estimated)
            val interval=if(seconds>0) {
                if(activity.at>=until) return@mapNotNull null
                // Clip before arithmetic: a long reservation never overflows into a free slot.
                val end=if(activity.at>=from && seconds>(until-activity.at)/1000L) until
                    else runCatching { Math.addExact(activity.at,Math.multiplyExact(seconds,1000L)) }.getOrDefault(until)
                if(end<=now || end<=from) return@mapNotNull null
                maxOf(from,activity.at) to minOf(until,end)
            } else {
                val sourceDay=PlannedActivityCalendar.sourceDay(activity,zone)
                if(sourceDay.untilAt<=now || sourceDay.untilAt<=from || sourceDay.fromAt>=until) return@mapNotNull null
                notices += "Séance prévue « ${activity.sources.firstOrNull()?.name ?: "sans titre"} » le ${sourceDay.date} (${sourceDay.zone.id}) : durée inconnue ; ce jour reste réservé jusqu’à clarification, aucune durée n’est inventée."
                maxOf(from,sourceDay.fromAt) to minOf(until,sourceDay.untilAt)
            }
            interval.takeIf { it.second>it.first }
        }

    private fun reservedMinutes(intervals: List<Pair<Long,Long>>, day: LocalDate, zone: ZoneId): Int {
        val from=CivilInstant.startOfDay(day,zone)
        val until=CivilInstant.startOfDay(day.plusDays(1),zone)
        val clipped=intervals.mapNotNull { (a,b) -> (maxOf(a,from) to minOf(b,until)).takeIf { it.second>it.first } }.sortedBy { it.first }
        var end=from
        var millis=0L
        for((a,b) in clipped) {
            val begin=maxOf(a,end)
            if(b>begin) millis+=b-begin
            end=maxOf(end,b)
        }
        return ((millis+59_999L)/60_000L).toInt()
    }

    // — CW-PLANNING-002 : faits de refus, sans changer le placement —

    private data class SlotCensus(
        val pastSlotStarts: Int,
        val occupiedSlotStarts: Int,
        val civilSkippedStarts: Int,
        val shortGapMinutes: List<Int>,
        val daysWithoutUsableWindow: Int,
    )

    /**
     * Cause du « aucun créneau » pour [goalId], uniquement quand aucun candidat ne reste.
     * Une anomalie d'heure civile déjà portée par un refus sans objectif n'est pas
     * recopiée ici. Si plusieurs observations coexistent, le code est [PlanningRefusal.Code.OTHER] :
     * aucune cause unique n'est choisie.
     */
    private fun slotAbsenceRefusal(
        goalId: String,
        census: SlotCensus,
        freeSlots: List<FreeSlot>,
        usedDays: Set<LocalDate>,
        heldBy: Map<LocalDate, String>,
        zone: ZoneId,
    ): PlanningRefusal? {
        if (freeSlots.any { localDate(it.dayAt, zone) !in usedDays }) return null
        if (freeSlots.isNotEmpty()) {
            val days = usedDays.filter { d -> freeSlots.any { localDate(it.dayAt, zone) == d } }.sorted()
            return PlanningRefusal(
                goalId, PlanningRefusal.Code.NO_USABLE_SLOT, terminal = true,
                facts = PlanningRefusal.Facts(
                    freeSlots = freeSlots.size,
                    holdingDays = days,
                    holdingGoalIds = days.map { heldBy.getValue(it) },
                ),
            )
        }
        val past = census.pastSlotStarts
        val occupied = census.occupiedSlotStarts
        val short = census.shortGapMinutes
        val windowless = census.daysWithoutUsableWindow
        val civil = census.civilSkippedStarts
        if (past == 0 && occupied == 0 && short.isEmpty() && windowless == 0) {
            if (civil > 0) return null
            return PlanningRefusal(goalId, PlanningRefusal.Code.NO_USABLE_SLOT, true, PlanningRefusal.Facts(freeSlots = 0))
        }
        if (past > 0 && occupied == 0 && short.isEmpty() && windowless == 0 && civil == 0) {
            return PlanningRefusal(
                goalId, PlanningRefusal.Code.SLOTS_ALREADY_PAST, true,
                PlanningRefusal.Facts(pastSlotStarts = past, freeSlots = 0),
            )
        }
        if (occupied > 0 && past == 0 && short.isEmpty() && windowless == 0 && civil == 0) {
            return PlanningRefusal(
                goalId, PlanningRefusal.Code.NO_USABLE_SLOT, true,
                PlanningRefusal.Facts(occupiedSlotStarts = occupied, freeSlots = 0),
            )
        }
        if (short.isNotEmpty() && past == 0 && occupied == 0 && windowless == 0 && civil == 0) {
            return PlanningRefusal(
                goalId, PlanningRefusal.Code.SLOT_TOO_SHORT, true,
                PlanningRefusal.Facts(minimumMinutes = 30, observedGapMinutes = short, freeSlots = 0),
            )
        }
        if (windowless > 0 && past == 0 && occupied == 0 && short.isEmpty() && civil == 0) {
            return PlanningRefusal(
                goalId, PlanningRefusal.Code.NO_USABLE_SLOT, true,
                PlanningRefusal.Facts(freeSlots = 0, daysWithoutUsableWindow = windowless),
            )
        }
        if (civil > 0 && past == 0 && occupied == 0 && short.isEmpty() && windowless == 0) return null
        return PlanningRefusal(
            goalId, PlanningRefusal.Code.OTHER, terminal = true,
            facts = PlanningRefusal.Facts(
                pastSlotStarts = past.takeIf { it > 0 },
                occupiedSlotStarts = occupied.takeIf { it > 0 },
                observedGapMinutes = short.takeIf { it.isNotEmpty() },
                minimumMinutes = if (short.isNotEmpty()) 30 else null,
                freeSlots = 0,
                daysWithoutUsableWindow = windowless.takeIf { it > 0 },
            ),
        )
    }

    private fun budgetRefusal(
        goalId: String,
        day: LocalDate,
        declared: Int,
        blockers: List<String>?,
        composedMinutes: Int?,
        requestedMinutes: Int,
        kind: SessionKind,
    ) = PlanningRefusal(
        goalId, PlanningRefusal.Code.DECLARED_BUDGET_INSUFFICIENT, terminal = false,
        facts = PlanningRefusal.Facts(
            slotDay = day,
            weekdayIso = day.dayOfWeek.value,
            declaredBudgetMinutes = declared,
            sessionOnDemandBlockers = blockers?.takeIf { it.isNotEmpty() },
            composedMinutes = composedMinutes,
            requestedMinutes = requestedMinutes,
            sessionKind = kind.name,
        ),
    )

    private fun civilUnresolvedRefusal(u: UnresolvedOccurrence) = PlanningRefusal(
        goalId = null, code = PlanningRefusal.Code.OTHER, terminal = null,
        facts = PlanningRefusal.Facts(
            provenSubject = PlanningRefusal.UnscopedSubject.CIVIL_TIME_UNRESOLVED,
            engagementIds = listOf(u.engagementId),
            engagementLabels = listOf(u.label),
            localDate = u.localDate,
            localStartMinute = u.localStartMinute,
            slotMinutes = u.minutes,
            civilIssue = u.issue.name,
            civilSubject = u.subject.name,
            zoneId = u.zoneId,
        ),
    )

    private fun contradictionRefusal(c: ContradictoryOccurrence) = PlanningRefusal(
        goalId = null, code = PlanningRefusal.Code.OTHER, terminal = null,
        facts = PlanningRefusal.Facts(
            provenSubject = PlanningRefusal.UnscopedSubject.CONTRADICTORY_EXCEPTIONS,
            engagementIds = listOf(c.engagementId),
            engagementLabels = listOf(c.label),
            localDate = c.localDate,
            localStartMinute = c.localStartMinute,
            slotMinutes = c.minutes,
            exceptionIds = c.candidates.flatMap { it.exceptionIds }.distinct(),
            zoneId = c.zoneId,
        ),
    )

    // — occurrences —

    /**
     * Construit l'occurrence du jour civil [date] (fuseau [eZone]) : origine =
     * heure civile déclarée, déplacement = heure civile du jour civil de
     * déplacement, chacune convertie par [CivilInstant]. Une heure inexistante ou
     * ambiguë n'est jamais convertie en instant arbitraire : elle produit une
     * [UnresolvedOccurrence] (et aucune [EngagementOccurrence], pour ne jamais
     * exposer d'origine ou de déplacement inventé).
     */
    private fun buildOccurrence(
        e: SportEngagement,
        date: LocalDate,
        eZone: ZoneId,
        horizonStart: Long,
        horizonEnd: Long,
        out: MutableList<EngagementOccurrence>,
        unresolvedOut: MutableList<UnresolvedOccurrence>,
        contradictionsOut: MutableList<ContradictoryOccurrence>,
        movedInOnly: Boolean = false,
    ) {
        val origin = CivilInstant.resolve(date, e.startMinute, eZone)
        // Appartenance à l'horizon : instant d'origine (ou sa première lecture possible).
        val anchor = anchorOf(origin)
        val originInHorizon = anchor >= horizonStart && anchor < horizonEnd
        if (!movedInOnly && !originInHorizon) return
        if (movedInOnly && originInHorizon) return // déjà traitée par la passe de l'horizon
        // Exceptions de CE jour d'origine, regroupées par SENS (doublons identiques = une
        // seule lecture, quel que soit leur id). Plus d'une lecture = contradiction.
        val readings = e.exceptions.filter { localDate(it.day, eZone) == date }
            .groupBy { x ->
                if (x.kind == EngagementException.Kind.CANCELLED) Triple(x.kind, null, null)
                else Triple(x.kind, x.movedDay?.let { localDate(it, eZone) } ?: date, x.movedStartMinute ?: e.startMinute)
            }
        if (readings.size > 1) {
            contradiction(e, date, eZone, origin, originInHorizon, horizonStart, horizonEnd, readings, contradictionsOut)
            return
        }
        val cancelled = e.exceptions.any { it.kind == EngagementException.Kind.CANCELLED && localDate(it.day, eZone) == date }
        val moved = e.exceptions.firstOrNull { it.kind == EngagementException.Kind.MOVED && localDate(it.day, eZone) == date }
        val movedDate = moved?.let { m -> m.movedDay?.let { localDate(it, eZone) } ?: date }
        val movedMinute = moved?.let { m -> m.movedStartMinute ?: e.startMinute }
        val target = if (moved != null) CivilInstant.resolve(movedDate!!, movedMinute!!, eZone) else null
        if (movedInOnly) {
            // Origine hors horizon : retenue seulement si le déplacement tombe DANS l'horizon.
            if (target == null) return
            val t = anchorOf(target)
            if (t < horizonStart || t >= horizonEnd) return
        }

        val originAt = (origin as? CivilInstant.Resolution.Exact)?.at
        val targetAt = (target as? CivilInstant.Resolution.Exact)?.at
        if (originAt != null && (target == null || targetAt != null)) {
            val movedOccurrence = targetAt?.let { EngagementOccurrence(e.id, e.label, e.sport, it, e.minutes, cancelled = false, movedTo = null) }
            out += EngagementOccurrence(e.id, e.label, e.sport, originAt, e.minutes, cancelled, movedOccurrence)
            return
        }
        // Au moins une heure civile non résolue. Occupation conservatrice :
        // - la cible du déplacement occupe toujours (même règle historique que movedBusy) ;
        // - sans déplacement, l'origine occupe si elle n'est pas annulée.
        if (origin !is CivilInstant.Resolution.Exact) {
            val occupies = !cancelled && moved == null
            val block = if (occupies) CivilInstant.uncertaintyInterval(origin, e.minutes) else null
            unresolvedOut += unresolved(e, eZone, UnresolvedOccurrence.Subject.ORIGIN, origin, date, e.startMinute,
                cancelled, null, targetAt, block)
        }
        if (target != null && target !is CivilInstant.Resolution.Exact) {
            val block = CivilInstant.uncertaintyInterval(target, e.minutes)
            unresolvedOut += unresolved(e, eZone, UnresolvedOccurrence.Subject.MOVE_TARGET, target, movedDate!!, movedMinute!!,
                cancelled, originAt, null, block)
        }
    }

    /**
     * Occurrence à exceptions contradictoires : AUCUNE lecture n'est choisie (aucun ordre
     * fiable dans le modèle). Conservateur : l'origine et chaque cible sont bloquées
     * (intervalle d'incertitude si l'heure est inexistante/ambiguë). Retenue si l'origine
     * OU une cible tombe dans l'horizon ; jamais en double (passe de l'horizon / passe des
     * déplacements entrants, mêmes gardes que [buildOccurrence]).
     */
    private fun contradiction(
        e: SportEngagement, date: LocalDate, eZone: ZoneId, origin: CivilInstant.Resolution, originInHorizon: Boolean,
        horizonStart: Long, horizonEnd: Long,
        readings: Map<Triple<EngagementException.Kind, LocalDate?, Int?>, List<EngagementException>>,
        out: MutableList<ContradictoryOccurrence>,
    ) {
        fun interval(r: CivilInstant.Resolution): Pair<Long, Long> = when (r) {
            is CivilInstant.Resolution.Exact -> r.at to r.at + e.minutes * 60_000L
            else -> CivilInstant.uncertaintyInterval(r, e.minutes)
        }
        val candidates = readings.entries.sortedWith(compareBy({ it.key.first.ordinal }, { it.key.second }, { it.key.third })).map { (key, xs) ->
            val target = if (key.first == EngagementException.Kind.MOVED) CivilInstant.resolve(key.second!!, key.third!!, eZone) else null
            ContradictoryOccurrence.Candidate(
                key.first, xs.map { it.id }.sorted(), key.second, key.third,
                (target as? CivilInstant.Resolution.Exact)?.at, target?.let { CivilInstant.issueOf(it) },
            ) to target
        }
        val targetInHorizon = candidates.any { (_, t) -> t != null && anchorOf(t).let { it >= horizonStart && it < horizonEnd } }
        if (!originInHorizon && !targetInHorizon) return
        val blocked = (listOf(interval(origin)) + candidates.mapNotNull { (_, t) -> t?.let(::interval) }).distinct()
        val readingsFr = candidates.joinToString(" ; ") { (c, _) ->
            val ids = c.exceptionIds.joinToString(", ")
            if (c.kind == EngagementException.Kind.CANCELLED) "annulation (exception $ids)"
            else "déplacement au ${c.targetDate} à ${formatHm(c.targetStartMinute!!)}" +
                (if (c.targetIssue != null) " — heure ${if (c.targetIssue == CivilInstant.Issue.NONEXISTENT) "inexistante" else "ambiguë"} (changement d'heure)" else "") +
                " (exception $ids)"
        }
        val reason = "Exceptions contradictoires pour ${e.label} le $date à ${formatHm(e.startMinute)} (${eZone.id}) : $readingsFr. " +
            "Aucune n'est retenue : l'ordre de tes modifications n'est pas connu du moteur. Aucune séance n'est proposée sur le créneau d'origine " +
            "ni sur les créneaux de déplacement. Rétablis cette date puis annule-la ou déplace-la à nouveau."
        out += ContradictoryOccurrence(
            e.id, e.label, e.sport, eZone.id, date, e.startMinute, e.minutes,
            (origin as? CivilInstant.Resolution.Exact)?.at, candidates.map { it.first }, blocked, reason,
        )
    }

    private fun unresolved(
        e: SportEngagement, eZone: ZoneId, subject: UnresolvedOccurrence.Subject, r: CivilInstant.Resolution,
        date: LocalDate, minute: Int, cancelled: Boolean, originAt: Long?, movedAt: Long?, block: Pair<Long, Long>?,
    ): UnresolvedOccurrence {
        val issue = requireNotNull(CivilInstant.issueOf(r))
        val what = if (subject == UnresolvedOccurrence.Subject.ORIGIN) "l'occurrence" else "le déplacement"
        val hm = formatHm(minute)
        val reason = when (issue) {
            CivilInstant.Issue.NONEXISTENT ->
                "Changement d'heure : $what de ${e.label} le $date à $hm (${eZone.id}) n'existe pas (heure sautée) — aucun horaire inventé ; confirme l'heure réelle du cours."
            CivilInstant.Issue.AMBIGUOUS ->
                "Changement d'heure : $what de ${e.label} le $date à $hm (${eZone.id}) est ambiguë (heure répétée deux fois) — aucun des deux horaires n'est choisi ; confirme l'heure réelle du cours."
        }
        val candidates = (r as? CivilInstant.Resolution.Ambiguous)?.let { listOf(it.earlier, it.later) } ?: emptyList()
        return UnresolvedOccurrence(
            e.id, e.label, e.sport, eZone.id, subject, issue, date, minute, e.minutes, cancelled, candidates,
            originAt, movedAt, block?.first, block?.second, reason,
        )
    }

    private fun localDate(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    private fun inValidity(e: SportEngagement, dayStartMs: Long, nextDayStartMs: Long, nowAt: Long): Boolean =
        // Les jours entièrement passés ne sont pas planifiés.
        inValidityRange(e, dayStartMs, nextDayStartMs) && nextDayStartMs > nowAt

    private fun inValidityRange(e: SportEngagement, dayStartMs: Long, nextDayStartMs: Long): Boolean {
        val from = e.fromAt
        if (from != null && nextDayStartMs < from) return false
        val until = e.untilAt
        if (until != null && dayStartMs > until) return false
        return true
    }

    /** Instant d'appartenance à l'horizon : exact, première lecture ambiguë, ou instant du saut. */
    private fun anchorOf(r: CivilInstant.Resolution): Long = when (r) {
        is CivilInstant.Resolution.Exact -> r.at
        is CivilInstant.Resolution.Ambiguous -> r.earlier
        is CivilInstant.Resolution.Nonexistent -> r.transitionAt
    }

    // — petites aides —

    private fun parseHm(hm: String): Int? {
        val parts = hm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun formatHm(minute: Int): String =
        "%02d:%02d".format(minute / 60, minute % 60)

    /** Budget indicatif d'une séance complémentaire : celui des réglages, sinon un créneau de 45 min. */
    private fun budgetFor(goal: Goal, input: Input): Int =
        input.settings.coachMaxMinutes ?: 45

    // — P2 : jours privilégiés par l'historique réalisé —

    /** Fenêtre d'observation : 6 semaines glissantes avant nowAt. */
    const val PREFERENCE_WINDOW_DAYS = 42
    /** Minimum de séances pertinentes (dates civiles distinctes) dans la fenêtre. */
    const val PREFERENCE_MIN_SESSIONS = 4
    /** Minimum de semaines distinctes (= dates distinctes) sur un même jour de semaine. */
    const val PREFERENCE_MIN_WEEKS_PER_WEEKDAY = 3
    /** Récence : la dernière séance pertinente ET une séance du jour privilégié datent de ≤ 21 jours. */
    const val PREFERENCE_RECENCY_DAYS = 21

    /**
     * Jours privilégiés par l'historique RÉALISÉ de l'objectif — prudents et sans invention.
     *
     * Ne comptent que les activités du journal courant ([Input.activities], déjà réduites
     * par le journal : corrections = valeurs actuelles, suppressions absentes) qui sont
     * RÉALISÉES ([ActivityState.COMPLETED]), passées, vérifiées ([ReviewState.VERIFIED]),
     * sans conflit non arbitré, sans provenance estimée, et PERTINENTES pour l'objectif
     * selon la règle unique du Coach (via [countedByCoach] → API publique [CoachRecovery.review], qui écarte aussi les sorties
     * à durée rejetée, p. ex. GPX sans preuve d'effort). Le jour de semaine est celui du
     * LIEU de la séance ([Activity.zone], réglages à défaut).
     *
     * Un jour est privilégié s'il porte au moins [PREFERENCE_MIN_WEEKS_PER_WEEKDAY] séances
     * (semaines distinctes), au moins un tiers des séances de la fenêtre, et une séance
     * dans les [PREFERENCE_RECENCY_DAYS] derniers jours ; il faut en tout au moins
     * [PREFERENCE_MIN_SESSIONS] séances sur [PREFERENCE_WINDOW_DAYS] jours. Après une
     * interruption plus longue que la récence : aucune préférence (aucune dette, aucune
     * reconstruction). Sinon : null → premier créneau compatible, comportement inchangé.
     */
    private fun preferredDays(
        pack: Pack, input: Input, goal: Goal, nowAt: Long, zone: ZoneId, today: LocalDate, horizonDays: Int,
    ): DayPreference? {
        val windowStart = nowAt - PREFERENCE_WINDOW_DAYS * 86_400_000L
        val recentFrom = nowAt - PREFERENCE_RECENCY_DAYS * 86_400_000L
        val evidence = input.activities.asSequence()
            .filter { it.state == ActivityState.COMPLETED && it.at <= nowAt && it.at >= windowStart }
            .filter { it.reviewState == ReviewState.VERIFIED && it.conflicts.isEmpty() }
            .filter { a -> a.sources.none { it.origin == Origin.ESTIMATED } }
            .filter { countedByCoach(pack, input, it, goal, nowAt) }
            .distinctBy { it.id }
            .toList()
        if (evidence.isEmpty()) return null
        val lastAt = evidence.maxOf { it.at }
        if (lastAt < recentFrom) return null
        val byDate = evidence.groupBy { a ->
            val z = runCatching { ZoneId.of(a.zone) }.getOrNull() ?: zone
            Instant.ofEpochMilli(a.at).atZone(z).toLocalDate()
        }
        val sessions = byDate.size
        if (sessions < PREFERENCE_MIN_SESSIONS) return null
        val byWeekday = byDate.entries.groupBy { it.key.dayOfWeek.value }
        val preferred = byWeekday.filter { (_, days) ->
            days.size >= PREFERENCE_MIN_WEEKS_PER_WEEKDAY &&
                days.size * 3 >= sessions &&
                days.any { d -> d.value.any { it.at >= recentFrom } }
        }
        if (preferred.isEmpty()) return null
        val weekdays = preferred.keys.sorted()
        val dates = (0 until horizonDays).map { today.plusDays(it.toLong()) }.filter { it.dayOfWeek.value in weekdays }
        return DayPreference(
            goalId = goal.id,
            weekdays = weekdays,
            sessionsByWeekday = weekdays.associateWith { preferred.getValue(it).size },
            relevantSessions = sessions,
            windowDays = PREFERENCE_WINDOW_DAYS,
            windowStart = windowStart,
            windowEnd = nowAt,
            lastRelevantAt = lastAt,
            evidenceActivityIds = preferred.values.flatten().flatMap { e -> e.value.map { it.id } }.sorted(),
            dates = dates,
        )
    }

    /**
     * PORTAGE ANDROID — pertinence d'une activité pour [goal] selon la RÈGLE UNIQUE du Coach,
     * obtenue par son API PUBLIQUE [CoachRecovery.review] appliquée à cette seule activité :
     * elle est comptée si et seulement si le Coach la date comme dernière activité pertinente.
     * Aucune modification de CoachRecovery (sa fonction de pertinence reste privée côté
     * Android) et aucune règle dupliquée : le filtre Android de review (passée, entrée
     * d'entraînement observée, vérifiée, sans conflit, durée admissible) s'applique tel quel.
     */
    private fun countedByCoach(pack: Pack, input: Input, activity: Activity, goal: Goal, nowAt: Long): Boolean =
        CoachRecovery.review(pack, input.copy(activities = listOf(activity)), goal, nowAt).lastRelevantAt == activity.at

    private fun weekdayFr(iso: Int): String =
        listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")[iso - 1]

    /** Discipline de séance à la demande correspondant à la qualité d'un objectif. */
    private fun kindFor(goal: Goal): SessionKind? = when (goal.quality) {
        "run" -> SessionKind.RUN
        "mobility" -> SessionKind.MOBILITY
        "hybrid" -> SessionKind.HYROX
        "aerobic" -> null // plusieurs sports possibles : le moteur ne choisit pas arbitrairement.
        else -> SessionKind.STRENGTH
    }

    /** Fuseau des réglages (SPORT 53) ; absent = fuseau de l'appareil (Settings.civilZone, audit C) ;
     * déclaré mais illisible = UTC, dit explicitement au plan. */
    private fun Settings.zoneIfAny(): String =
        timeZoneId?.let { tz -> runCatching { ZoneId.of(tz); tz }.getOrNull() ?: "UTC" } ?: ZoneId.systemDefault().id

    internal fun zoneOf(settings: Settings): ZoneId = ZoneId.of(settings.zoneIfAny())
}
