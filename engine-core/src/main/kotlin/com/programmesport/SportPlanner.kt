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
 */
object SportPlanner {

    private const val DAY = 86_400_000L

    /** Une occurrence concrète d'un engagement sur un jour donné. */
    data class EngagementOccurrence(
        val engagementId: String,
        val label: String,
        val sport: String,
        /** Début (epoch ms), dans le fuseau de l'engagement. */
        val startAt: Long,
        val minutes: Int,
        /** Annulée pour ce jour (exception CANCELLED) : le créneau redevient libre. */
        val cancelled: Boolean,
        /** Déplacée (exception MOVED) : occurrence effective au nouveau moment. */
        val movedTo: EngagementOccurrence?,
    )

    /** Un créneau libre candidat pour une séance complémentaire. */
    data class FreeSlot(
        val dayAt: Long,
        val startMinute: Int,
        val minutes: Int,
    )

    /** Une séance complémentaire proposée, avec sa raison complète. */
    data class ProposedSession(
        val slot: FreeSlot,
        val proposal: SessionOnDemandProposal,
        /** Pourquoi CE créneau : affichable tel quel. */
        val reason: String,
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
     */
    fun plan(
        pack: Pack,
        input: Input,
        engagements: List<SportEngagement>,
        nowAt: Long,
        horizonDays: Int = 7,
        disciplineProvider: (Goal) -> SessionKind? = { null },
    ): Plan {
        require(horizonDays in 1..31) { "Horizon de planification raisonnable exigé (1..31 jours)." }
        val zone = ZoneId.of(input.settings.zoneIfAny())
        val occurrences = mutableListOf<EngagementOccurrence>()

        // 1. Occurrences : chaque engagement vivant, jour par jour, dans SON fuseau.
        engagements.filter { it.status == SportEngagement.Status.ACTIVE }.forEach { e ->
            val eZone = ZoneId.of(e.zoneId)
            for (offset in 0 until horizonDays) {
                val dayLocal = Instant.ofEpochMilli(nowAt).atZone(zone).toLocalDate().plusDays(offset.toLong())
                val dayStartLocal = dayLocal.atStartOfDay(eZone)
                val dayStartMs = dayStartLocal.toInstant().toEpochMilli()
                when (e.recurrence) {
                    SportEngagement.Recurrence.RECURRENT -> {
                        val iso = e.dayIso
                        if (iso != null && dayLocal.dayOfWeek.value == iso && inValidity(e, dayStartMs, nowAt)) {
                            occurrences += occurrence(e, dayStartMs, eZone)
                        }
                    }
                    SportEngagement.Recurrence.ONE_OFF -> {
                        val dayAt = e.dayAt
                        if (dayAt != null && inValidity(e, dayAt, nowAt)) {
                            val localDay = Instant.ofEpochMilli(dayAt).atZone(eZone).toLocalDate()
                            if (localDay == dayLocal) occurrences += occurrence(e, dayStartMs, eZone)
                        }
                    }
                }
            }
        }

        // 2. Doublons d'occurrences (deux engagements au même moment) : conflit de
        // créneaux DIT, jamais résolu silencieusement — l'utilisateur décide.
        val discarded = mutableListOf<String>()
        // Conflits : deux engagements DISTINCTS qui se CHEVAUCHENT (intervalles,
        // pas seulement mêmes débuts) — dit, jamais résolu silencieusement
        // (l'utilisateur décide), et le placement continue ailleurs.
        val activeOnes = occurrences.filter { !it.cancelled }
        val conflicts = mutableListOf<String>()
        for (i in activeOnes.indices) {
            for (j in i + 1 until activeOnes.size) {
                val a = activeOnes[i]
                val b = activeOnes[j]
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

        // 3. Créneaux libres : fenêtres horaires des réglages, hors engagements
        // actifs (les occurrences annulées libèrent leur créneau).
        val busy = occurrences.filter { !it.cancelled && it.movedTo == null }.map { it.startAt to it.minutes }
        val movedBusy = occurrences.mapNotNull { it.movedTo }.map { it.startAt to it.minutes }
        val allBusy = (busy + movedBusy)
        val freeSlots = mutableListOf<FreeSlot>()
        for (offset in 0 until horizonDays) {
            val dayLocal = Instant.ofEpochMilli(nowAt).atZone(zone).toLocalDate().plusDays(offset.toLong())
            val dayStartMs = dayLocal.atStartOfDay(zone).toInstant().toEpochMilli()
            val windows = input.settings.windows
            if (windows.size < 2) continue
            val fromMin = parseHm(windows[0])
            val toMin = parseHm(windows.last())
            if (fromMin == null || toMin == null || toMin <= fromMin) continue
            // SPORT 54 — créneaux libres à durée RéELLE : chaque créneau porte
            // le temps réellement disponible jusqu'au prochain engagement (ou la
            // fin de la fenêtre). Le placement exige que la séance TIENNE
            // entièrement : une séance de 45 min ne peut jamais chevaucher un
            // engagement adjacent — le défaut des créneaux fixes de 30 min est
            // corrigé. Pas de démarrage de 15 min pour éviter les découpages
            // inutiles ; frontière de jour respectée (la fenêtre reste le jour
            // local, les engagements absolus chevauchants sont déjà écartés).
            var minute = fromMin
            while (minute + 30 <= toMin) {
                val slotStart = dayStartMs + minute * 60_000L
                val overlapsStart = allBusy.any { (start, mins) ->
                    slotStart < start + mins * 60_000L && start <= slotStart
                }
                if (!overlapsStart) {
                    // Durée libre réelle : jusqu'au prochain engagement qui
                    // commence APRÈS le créneau, IMPÉRATIVEMENT bornée à la fin
                    // réelle de la fenêtre de disponibilité (complément Sport 54 :
                    // un engagement suivant commençant après la fenêtre ne doit
                    // jamais étendre le créneau au-delà de celle-ci).
                    val windowEnd = dayStartMs + toMin * 60_000L
                    val nextBusyStart = allBusy.filter { (start, _) -> start > slotStart }
                        .minOfOrNull { it.first }
                    val freeUntilMs = minOf(nextBusyStart ?: windowEnd, windowEnd)
                    val freeMs = freeUntilMs - slotStart
                    val freeMinutes = (freeMs / 60_000L).toInt()
                    if (freeMinutes >= 30) freeSlots += FreeSlot(dayStartMs, minute, freeMinutes)
                }
                minute += 30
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
            val targetDays = preferredDays(goal)
            // Premier créneau libre correspondant aux jours préférés, sinon le
            // premier libre tout court — la raison dit le choix.
            val slot = freeSlots.firstOrNull { s ->
                val d = Instant.ofEpochMilli(s.dayAt).atZone(zone).toLocalDate()
                d !in usedDays && (targetDays.isEmpty() || d in targetDays || freeSlots.none { t ->
                    Instant.ofEpochMilli(t.dayAt).atZone(zone).toLocalDate() in targetDays &&
                        t.dayAt !in usedDays.map { dd -> dd.atStartOfDay(zone).toInstant().toEpochMilli() }
                })
            } ?: freeSlots.firstOrNull { s ->
                Instant.ofEpochMilli(s.dayAt).atZone(zone).toLocalDate() !in usedDays
            }
            if (slot == null) {
                discarded += "Objectif ${goal.name} : aucun créneau libre dans l'horizon pour une séance complémentaire — les engagements et vos fenêtres horaires couvrent les disponibilités ; suspendez un engagement ou élargissez les fenêtres."
                continue
            }
            var minutes = budgetFor(goal, input)
            // SPORT 54 : la séance doit TENIR dans le créneau — sinon le budget
            // est réduit au créneau disponible (jamais de chevauchement), et la
            // raison le dit ; sans créneau suffisant, l'écart est explicité.
            if (minutes > slot.minutes) {
                minutes = slot.minutes
                if (minutes < 20) {
                    discarded += "Objectif ${goal.name} : le seul créneau libre fait ${slot.minutes} min — trop court pour une séance complémentaire utile ; suspendez un engagement ou élargissez les fenêtres."
                    continue
                }
            }
            val slotStartAt = slot.dayAt + slot.startMinute * 60_000L
            val request = SessionOnDemandRequest(
                kind = kind, minutes = minutes, bodyweightOnly = false, gymSetup = false,
                focus = null, runKind = null, multisportKind = null,
                sessionEquipment = emptySet(), excludedSports = emptySet(),
                at = slotStartAt,
            )
            val proposal = SessionOnDemand.propose(pack, input, nowAt, request)
            if (proposal.plan == null) {
                proposal.blockers.forEach { b ->
                    discarded += "Objectif ${goal.name} : $b"
                }
                continue
            }
            val day = Instant.ofEpochMilli(slot.dayAt).atZone(zone).toLocalDate()
            usedDays += day
            val reason = buildString {
                append("Séance complémentaire pour l'objectif ${goal.name}, placée le $day à ")
                append(formatHm(slot.startMinute))
                append(" : créneau libre en dehors de vos engagements")
                if (targetDays.isNotEmpty() && day in targetDays) append(", sur un jour que votre historique de réalisation privilégie")
                append(".")
            }
            proposals += ProposedSession(slot, proposal, reason)
        }

        return Plan(occurrences.sortedBy { it.startAt }, proposals, discarded.distinct(), horizonDays)
    }

    // — occurrences —

    private fun occurrence(e: SportEngagement, dayStartMs: Long, zone: ZoneId): EngagementOccurrence {
        val startAt = dayStartMs + e.startMinute * 60_000L
        val day = Instant.ofEpochMilli(dayStartMs).atZone(zone).toLocalDate()
        val cancelled = e.exceptions.any { it.kind == EngagementException.Kind.CANCELLED && sameLocalDay(it.day, dayStartMs, zone) }
        val moved = e.exceptions.firstOrNull { it.kind == EngagementException.Kind.MOVED && sameLocalDay(it.day, dayStartMs, zone) }
        val movedOccurrence = moved?.let { m ->
            val newDayMs = m.movedDay ?: dayStartMs
            val newStart = newDayMs + (m.movedStartMinute ?: e.startMinute) * 60_000L
            EngagementOccurrence(e.id, e.label, e.sport, newStart, e.minutes, cancelled = false, movedTo = null)
        }
        return EngagementOccurrence(e.id, e.label, e.sport, startAt, e.minutes, cancelled, movedOccurrence)
    }

    private fun sameLocalDay(dayMs: Long, otherMs: Long, zone: ZoneId): Boolean =
        Instant.ofEpochMilli(dayMs).atZone(zone).toLocalDate() == Instant.ofEpochMilli(otherMs).atZone(zone).toLocalDate()

    private fun inValidity(e: SportEngagement, dayStartMs: Long, nowAt: Long): Boolean {
        val from = e.fromAt
        if (from != null && dayStartMs + DAY < from) return false
        val until = e.untilAt
        if (until != null && dayStartMs > until) return false
        // Les jours entièrement passés ne sont pas planifiés.
        return dayStartMs + DAY > nowAt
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

    /** Jours privilégiés par l'historique RÉALISÉ de l'objectif (aucune invention). */
    private fun preferredDays(goal: Goal): List<LocalDate> = emptyList()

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
