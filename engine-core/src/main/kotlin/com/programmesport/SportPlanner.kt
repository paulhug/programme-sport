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
    )

    /**
     * Construit le planning sur [horizonDays] jours à partir de [nowAt] :
     * occurrences des engagements (récurrences hebdomadaires + ponctuels,
     * exceptions annulation/déplacement), créneaux libres dans les fenêtres
     * horaires des réglages ([Settings.windows]), puis propositions de séances
     * complémentaires pour les objectifs actifs — une par créneau adapté,
     * ordonnée par priorité d'objectif, sans imposer un nombre fixe de séances.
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
    ): Plan {
        require(horizonDays in 1..31) { "Horizon de planification raisonnable exigé (1..31 jours)." }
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
        unresolved.forEach { discarded += it.reason }
        contradictions.forEach { discarded += it.reason }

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
        for (i in effective.indices) {
            for (j in i + 1 until effective.size) {
                val a = effective[i]
                val b = effective[j]
                if (a.engagementId == b.engagementId) continue
                val aEnd = a.startAt + a.minutes * 60_000L
                val bEnd = b.startAt + b.minutes * 60_000L
                if (a.startAt < bEnd && b.startAt < aEnd) {
                    val dayLabel = Instant.ofEpochMilli(minOf(a.startAt, b.startAt)).atZone(zone).toLocalDate()
                    conflicts += "Conflit de créneaux le $dayLabel : ${a.label} et ${b.label} se chevauchent — ajustez les engagements ; aucun placement automatique arbitraire."
                }
            }
        }
        discarded += conflicts.distinct()

        // 3. Créneaux libres : fenêtres horaires des réglages (heures civiles du
        // fuseau utilisateur), hors engagements actifs (les occurrences annulées
        // libèrent leur créneau) et hors intervalles d'incertitude des heures non
        // résolues. Toutes les comparaisons se font en instants réels.
        val busy = occurrences.filter { !it.cancelled && it.movedTo == null }.map { it.startAt to it.startAt + it.minutes * 60_000L }
        val movedBusy = occurrences.mapNotNull { it.movedTo }.map { it.startAt to it.startAt + it.minutes * 60_000L }
        val uncertainBusy = unresolved.mapNotNull { u -> u.blockedFrom?.let { f -> u.blockedUntil?.let { t -> f to t } } }
        val targetBusy = exactTargetsOfUnresolved.map { it.startAt to it.startAt + it.minutes * 60_000L }
        val contradictionBusy = contradictions.flatMap { it.blocked }
        val allBusy = busy + movedBusy + uncertainBusy + targetBusy + contradictionBusy
        val freeSlots = mutableListOf<FreeSlot>()
        // Des débuts de créneau ont-ils été écartés parce que déjà passés ? (raison de refus honnête)
        var pastSlotsSkipped = false
        for (offset in 0 until horizonDays) {
            val dayLocal = today.plusDays(offset.toLong())
            val dayStartMs = CivilInstant.startOfDay(dayLocal, zone)
            val windows = input.settings.windows
            if (windows.size < 2) continue
            val fromMin = parseHm(windows[0])
            val toMin = parseHm(windows.last())
            if (fromMin == null || toMin == null || toMin <= fromMin) continue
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
                } else if (slotStart < windowEnd && slotStart < nowAt) {
                    pastSlotsSkipped = true
                } else if (slotStart < windowEnd) {
                    // Seules les propositions NOUVELLES sont filtrées : aucun créneau
                    // commençant avant nowAt ; les occurrences passées restent au plan.
                    val overlapsStart = allBusy.any { (start, end) -> slotStart < end && start <= slotStart }
                    if (!overlapsStart) {
                        val nextBusyStart = allBusy.filter { (start, _) -> start > slotStart }.minOfOrNull { it.first }
                        val freeUntilMs = minOf(nextBusyStart ?: windowEnd, windowEnd)
                        val freeMinutes = ((freeUntilMs - slotStart) / 60_000L).toInt()
                        if (freeMinutes >= 30) freeSlots += FreeSlot(dayStartMs, minute, freeMinutes, slotStart)
                    }
                }
                minute += 30
            }
            if (skipped.isNotEmpty()) {
                discarded += "Le $dayLocal, changement d'heure dans ${zone.id} : aucun créneau proposé à ${skipped.joinToString(", ")} (heure inexistante ou ambiguë) — aucun horaire inventé."
            }
        }

        // 4. Propositions complémentaires : un objectif actif à la fois, par
        // priorité (Coach.focusedGoals), une séance par jour au plus pour ne pas
        // imposer un volume arbitraire. Trajectoire glissante : aucune dette —
        // seules les propositions utiles MAINTENANT sont émises.
        val goals = Coach.focusedGoals(input)
        val proposals = mutableListOf<ProposedSession>()
        val usedDays = mutableSetOf<LocalDate>()
        for (goal in goals) {
            val kind = disciplineProvider(goal) ?: kindFor(goal)
            if (kind == null) {
                discarded += "Objectif ${goal.name} : aucune discipline de séance à la demande ne le sert directement — aucune proposition inventée."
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
                    "Objectif ${goal.name} : aucun créneau libre restant dans l'horizon pour une séance complémentaire — les créneaux de vos fenêtres horaires sont déjà passés ou couverts par vos engagements ; élargissez l'horizon ou les fenêtres."
                else
                    "Objectif ${goal.name} : aucun créneau libre dans l'horizon pour une séance complémentaire — les engagements et vos fenêtres horaires couvrent les disponibilités ; suspendez un engagement ou élargissez les fenêtres."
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
            var chosen: Triple<FreeSlot, SessionOnDemandProposal, Int?>? = null
            var historicStop = false
            for (slot in candidates) {
                val slotDay = localDate(slot.dayAt, zone)
                if (slotDay in budgetFailedDays) continue
                val dayBudget = weeklyAvailability?.minutesByDay?.get(StructuredAvailability.dayOfWeek(slot.startAt, zone))
                var minutes = budgetFor(goal, input)
                // SPORT 54 : la séance doit TENIR dans le créneau — sinon le budget
                // est réduit au créneau disponible (jamais de chevauchement), et la
                // raison le dit ; sans créneau suffisant, l'écart est explicité.
                if (minutes > slot.minutes) {
                    minutes = slot.minutes
                    if (minutes < 20) {
                        discarded += "Objectif ${goal.name} : le seul créneau libre fait ${slot.minutes} min — trop court pour une séance complémentaire utile ; suspendez un engagement ou élargissez les fenêtres."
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
                val proposal = SessionOnDemand.propose(pack, input, nowAt, request)
                val plan = proposal.plan
                if (plan == null) {
                    if (budgetCaps) {
                        // Refus du moteur À CE BUDGET : jamais de dépassement, autre jour examiné.
                        budgetFailedDays += slotDay
                        budgetRefusedDays += "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, $dayBudget min)"
                        budgetRefusals += "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, budget déclaré $dayBudget min : ${proposal.blockers.joinToString(" ; ")})"
                        continue
                    }
                    proposal.blockers.forEach { b -> discarded += "Objectif ${goal.name} : $b" }
                    historicStop = true
                    break
                }
                if (dayBudget != null && plan.estimatedMinutes > dayBudget) {
                    // Garde défensive : une séance qui dépasserait le budget déclaré n'est jamais proposée.
                    budgetFailedDays += slotDay
                    budgetRefusedDays += "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, $dayBudget min)"
                    budgetRefusals += "le $slotDay (${weekdayFr(slotDay.dayOfWeek.value)}, budget déclaré $dayBudget min, séance composée de ${plan.estimatedMinutes} min)"
                    continue
                }
                chosen = Triple(slot, proposal, dayBudget)
                break
            }
            if (chosen == null) {
                if (!historicStop) {
                    discarded += if (budgetRefusals.isNotEmpty())
                        "Objectif ${goal.name} : aucune séance complète ne tient dans vos budgets déclarés sur les créneaux libres de l'horizon — ${budgetRefusals.joinToString(" ; ")}. Aucune séance au-delà de votre budget, aucune séance inventée."
                    else if (pastSlotsSkipped)
                        "Objectif ${goal.name} : aucun créneau libre restant dans l'horizon pour une séance complémentaire — les créneaux de vos fenêtres horaires sont déjà passés ou couverts par vos engagements ; élargissez l'horizon ou les fenêtres."
                    else
                        "Objectif ${goal.name} : aucun créneau libre dans l'horizon pour une séance complémentaire — les engagements et vos fenêtres horaires couvrent les disponibilités ; suspendez un engagement ou élargissez les fenêtres."
                }
                continue
            }
            val (slot, proposal, dayBudget) = chosen
            val day = localDate(slot.dayAt, zone)
            usedDays += day
            // La préférence est « appliquée » seulement si le jour retenu est un jour privilégié.
            val applied = if (preference != null && day in targetDays) preference else null
            val budgetApplied = dayBudget != null && dayBudget < budgetFor(goal, input).coerceAtMost(slot.minutes)
            val reason = buildString {
                append("Séance complémentaire pour l'objectif ${goal.name}, placée le $day à ")
                append(formatHm(slot.startMinute))
                append(" : créneau libre en dehors de vos engagements")
                if (applied != null) {
                    val iso = day.dayOfWeek.value
                    append(", sur un jour que votre historique de réalisation privilégie (")
                    append("${applied.sessionsByWeekday[iso]} séances pertinentes réalisées le ${weekdayFr(iso)} sur les ${applied.windowDays} derniers jours)")
                }
                if (budgetApplied) {
                    append(", ajustée à votre budget déclaré de $dayBudget min pour le ${weekdayFr(day.dayOfWeek.value)}")
                }
                if (budgetRefusals.isNotEmpty()) {
                    append(" ; non placée plus tôt car aucune séance complète ne tenait dans votre budget déclaré ")
                    append(budgetRefusedDays.joinToString(", "))
                }
                append(".")
            }
            proposals += ProposedSession(slot, proposal, reason, applied, dayBudget)
        }

        return Plan(occurrences.sortedBy { it.startAt }, proposals, discarded.distinct(), horizonDays, unresolved.sortedBy { it.localDate },
            contradictions.sortedWith(compareBy({ it.localDate }, { it.engagementId })))
    }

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
            "Aucune n'est retenue : l'ordre de vos modifications n'est pas connu du moteur. Aucune séance n'est proposée sur le créneau d'origine " +
            "ni sur les créneaux de déplacement. Rétablissez cette date puis annulez-la ou déplacez-la à nouveau."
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
                "Changement d'heure : $what de ${e.label} le $date à $hm (${eZone.id}) n'existe pas (heure sautée) — aucun horaire inventé ; confirmez l'heure réelle du cours."
            CivilInstant.Issue.AMBIGUOUS ->
                "Changement d'heure : $what de ${e.label} le $date à $hm (${eZone.id}) est ambiguë (heure répétée deux fois) — aucun des deux horaires n'est choisi ; confirmez l'heure réelle du cours."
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

    /** Fuseau des réglages (SPORT 53) ; null/invalid = UTC, dit explicitement au plan. */
    private fun Settings.zoneIfAny(): String =
        timeZoneId?.let { tz -> runCatching { ZoneId.of(tz); tz }.getOrNull() } ?: "UTC"
}
